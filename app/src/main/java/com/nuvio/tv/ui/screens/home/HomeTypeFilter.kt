package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.ui.navigation.Screen
import com.nuvio.tv.ui.util.asStable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What Home shows: everything, only films or only series. */
enum class HomeTypeFilter { ALL, MOVIES, SERIES }

/**
 * The Movies and Series tabs are Home with a filter, not screens of their own: they share Home's
 * loaded catalogs, so switching tabs loads nothing again.
 */
object HomeTypeFilterState {
    /** Tab ids for the menu. They are not nav routes: picking one opens Home with the filter. */
    const val MOVIES_TAB = "home_tab_movies"
    const val SERIES_TAB = "home_tab_series"

    private val _filter = MutableStateFlow(HomeTypeFilter.ALL)
    val filter: StateFlow<HomeTypeFilter> = _filter.asStateFlow()

    /** Sets the filter; true when it changed. */
    fun set(filter: HomeTypeFilter): Boolean {
        if (_filter.value == filter) return false
        _filter.value = filter
        return true
    }

    /** The filter a menu entry stands for, or null when the entry is not one of Home's tabs. */
    fun filterForTab(tab: String): HomeTypeFilter? = when (tab) {
        Screen.Home.route -> HomeTypeFilter.ALL
        MOVIES_TAB -> HomeTypeFilter.MOVIES
        SERIES_TAB -> HomeTypeFilter.SERIES
        else -> null
    }

    /** The nav route a menu entry opens. */
    fun routeForTab(tab: String): String = if (filterForTab(tab) != null) Screen.Home.route else tab

    /** The menu entry to mark as selected while Home is showing. */
    fun tabFor(filter: HomeTypeFilter): String = when (filter) {
        HomeTypeFilter.ALL -> Screen.Home.route
        HomeTypeFilter.MOVIES -> MOVIES_TAB
        HomeTypeFilter.SERIES -> SERIES_TAB
    }
}

internal fun HomeTypeFilter.accepts(type: String?): Boolean = when (this) {
    HomeTypeFilter.ALL -> true
    HomeTypeFilter.MOVIES -> type.equals("movie", ignoreCase = true)
    HomeTypeFilter.SERIES -> isSeriesType(type)
}

/** The type a row is for, when its catalog says so. */
private fun knownRowType(apiType: String?): Boolean =
    apiType.equals("movie", ignoreCase = true) || isSeriesType(apiType)

private fun ModernCarouselItem.matches(filter: HomeTypeFilter): Boolean = when (val payload = payload) {
    is ModernPayload.Catalog -> filter.accepts(payload.itemType)
    is ModernPayload.ContinueWatching -> filter.accepts(payload.item.contentType())
    // A folder can hold films and series alike.
    is ModernPayload.CollectionFolder -> false
}

/**
 * The rows for [filter]. A catalog for one type is kept or dropped whole, even before its titles
 * load, so it still loads when scrolled to. Other rows (Continue Watching, mixed catalogs) keep
 * only their titles of that type; Home itself shows everything.
 */
internal fun HeroCarouselRow.filteredFor(filter: HomeTypeFilter): HeroCarouselRow? {
    if (filter == HomeTypeFilter.ALL) return this
    if (knownRowType(apiType)) return takeIf { filter.accepts(apiType) }
    val kept = items.list.filter { it.matches(filter) }
    if (kept.isEmpty()) return null
    return if (kept.size == items.list.size) this else copy(items = kept.asStable())
}

internal fun ModernHomePresentationState.filteredFor(filter: HomeTypeFilter): ModernHomePresentationState {
    if (filter == HomeTypeFilter.ALL) return this
    val rows = rows.list.mapNotNull { it.filteredFor(filter) }
    return ModernHomePresentationState(
        rows = rows.asStable(),
        lookups = buildCarouselRowLookups(rows)
    )
}
