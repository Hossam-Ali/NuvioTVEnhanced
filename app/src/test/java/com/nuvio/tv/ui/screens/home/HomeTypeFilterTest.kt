package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.domain.model.WatchProgress
import com.nuvio.tv.ui.navigation.Screen
import com.nuvio.tv.ui.util.StableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class HomeTypeFilterTest {

    private val movieRow = row("movies", apiType = "movie", catalog("m1", "movie"), catalog("m2", "movie"))
    private val seriesRow = row("series", apiType = "series", catalog("s1", "series"))
    private val mixedRow = row("mixed", apiType = null, catalog("m3", "movie"), catalog("s2", "series"))
    private val continueRow = row(
        MODERN_CONTINUE_WATCHING_ROW_KEY,
        apiType = null,
        continueWatching("m4", "movie"),
        continueWatching("s3", "series")
    )
    private val presentation = listOf(continueRow, movieRow, seriesRow, mixedRow).let { rows ->
        ModernHomePresentationState(StableList(rows), buildCarouselRowLookups(rows))
    }

    @Test
    fun `all shows home unchanged`() {
        assertSame(presentation, presentation.filteredFor(HomeTypeFilter.ALL))
    }

    @Test
    fun `movies keeps film catalogs and films from mixed rows and continue watching`() {
        val shown = presentation.filteredFor(HomeTypeFilter.MOVIES)
        assertEquals(listOf(MODERN_CONTINUE_WATCHING_ROW_KEY, "movies", "mixed"), shown.rows.list.map { it.key })
        assertEquals(listOf("m4"), shown.rows.list[0].ids())
        assertEquals(listOf("m3"), shown.rows.list[2].ids())
        assertEquals(setOf(MODERN_CONTINUE_WATCHING_ROW_KEY, "movies", "mixed"), shown.lookups.activeRowKeys.toSet())
    }

    @Test
    fun `series keeps series catalogs and series from mixed rows and continue watching`() {
        val shown = presentation.filteredFor(HomeTypeFilter.SERIES)
        assertEquals(listOf(MODERN_CONTINUE_WATCHING_ROW_KEY, "series", "mixed"), shown.rows.list.map { it.key })
        assertEquals(listOf("s3"), shown.rows.list[0].ids())
        assertEquals(listOf("s2"), shown.rows.list[2].ids())
    }

    @Test
    fun `a typed catalog not loaded yet stays so it can still load`() {
        val loading = row("later", apiType = "series").copy(isLoading = true)
        assertSame(loading, loading.filteredFor(HomeTypeFilter.SERIES))
        assertNull(loading.filteredFor(HomeTypeFilter.MOVIES))
    }

    @Test
    fun `tabs open home with their filter`() {
        assertEquals(HomeTypeFilter.MOVIES, HomeTypeFilterState.filterForTab(HomeTypeFilterState.MOVIES_TAB))
        assertEquals(HomeTypeFilter.ALL, HomeTypeFilterState.filterForTab(Screen.Home.route))
        assertNull(HomeTypeFilterState.filterForTab(Screen.Library.route))
        assertEquals(Screen.Home.route, HomeTypeFilterState.routeForTab(HomeTypeFilterState.SERIES_TAB))
        assertEquals(Screen.Library.route, HomeTypeFilterState.routeForTab(Screen.Library.route))
        assertEquals(HomeTypeFilterState.SERIES_TAB, HomeTypeFilterState.tabFor(HomeTypeFilter.SERIES))
    }

    private fun HeroCarouselRow.ids() = items.list.map { it.title }

    private fun row(key: String, apiType: String?, vararg items: ModernCarouselItem) = HeroCarouselRow(
        key = key,
        title = key,
        globalRowIndex = 0,
        items = StableList(items.toList()),
        apiType = apiType
    )

    private fun continueWatching(id: String, type: String) = catalog(id, type).copy(
        payload = ModernPayload.ContinueWatching(
            ContinueWatchingItem.InProgress(
                WatchProgress(
                    contentId = id,
                    contentType = type,
                    name = id,
                    poster = null,
                    backdrop = null,
                    logo = null,
                    videoId = id,
                    season = null,
                    episode = null,
                    episodeTitle = null,
                    position = 1_000L,
                    duration = 6_000_000L,
                    lastWatched = 1L
                )
            )
        )
    )

    private fun catalog(id: String, type: String) = ModernCarouselItem(
        key = "item_$id",
        title = id,
        subtitle = null,
        imageUrl = null,
        heroPreview = HeroPreview(
            title = id,
            logo = null,
            description = null,
            contentTypeText = null,
            yearText = null,
            imdbText = null,
            genres = StableList(),
            poster = null,
            backdrop = null,
            imageUrl = null
        ),
        payload = ModernPayload.Catalog(
            focusKey = id,
            itemId = id,
            itemType = type,
            addonBaseUrl = "https://example.test/manifest.json",
            trailerTitle = id,
            trailerReleaseInfo = null,
            trailerApiType = type
        )
    )
}
