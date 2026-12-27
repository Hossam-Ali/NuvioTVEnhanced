package com.nuvio.tv.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

// Ported from upstream's WatchedSeriesTestFixtures.kt (that file depends on upstream-only APIs,
// so only this self-contained store is kept here for ProfileDataStoreFactoryStartupIoTest).

/** In-memory Preferences store with optional read failures, read/update gates, and scope-cancellation hook. */
internal class HookedPreferencesStore(
    initial: Preferences,
    vararg readFailures: Throwable,
    private val holdFirstRead: Boolean = false,
    private val holdFirstUpdate: Boolean = false,
    private val onFirstRead: () -> Unit = {}
) : DataStore<Preferences> {
    private val state = MutableStateFlow(initial)
    private val failures = ArrayDeque(readFailures.toList())
    private val firstRead = CompletableDeferred<Unit>()
    private val firstUpdate = CompletableDeferred<Unit>()
    var reads = 0; private set
    var updates = 0; private set
    var updateDispatcher: ContinuationInterceptor? = null; private set
    val value: Preferences get() = state.value

    fun releaseFirstRead() { firstRead.complete(Unit) }
    fun releaseFirstUpdate() { firstUpdate.complete(Unit) }
    fun cancelScope() { firstUpdate.cancel(CancellationException("DataStore scope cancelled")) }

    override val data: Flow<Preferences> = flow {
        failures.removeFirstOrNull()?.let { throw it }
        val first = reads++ == 0
        val snapshot = state.value
        if (first) { onFirstRead(); if (holdFirstRead) firstRead.await() }
        emit(snapshot)
    }

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        updateDispatcher = currentCoroutineContext()[ContinuationInterceptor]
        if (updates++ == 0 && holdFirstUpdate) firstUpdate.await()
        return transform(state.value).also { state.value = it }
    }
}
