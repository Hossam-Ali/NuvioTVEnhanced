package com.nuvio.tv.domain.model

/**
 * The TMDB metadata language to default to when the user has not chosen one: the device's own
 * language (an Arabic device gets Arabic overviews), falling back to English for anything that is
 * not a plain two-letter ISO-639-1 code TMDB understands.
 */
fun defaultTmdbLanguage(): String =
    java.util.Locale.getDefault().language.lowercase(java.util.Locale.US).takeIf { it.length == 2 } ?: "en"

data class TmdbSettings(
    val enabled: Boolean = false,
    val modernHomeEnabled: Boolean = false,
    val enrichContinueWatching: Boolean = true,
    // TMDB language preference (ISO-639-1, defaults to the device language)
    val language: String = defaultTmdbLanguage(),
    // Group: Artwork (logo, backdrop)
    val useArtwork: Boolean = true,
    // Group: Basic Info (description, genres, rating)
    val useBasicInfo: Boolean = true,
    // Group: Details (runtime, status, country, language)
    val useDetails: Boolean = true,
    // Group: Credits (cast with photos, director, writer)
    val useCredits: Boolean = true,
    // Group: Production companies
    val useProductions: Boolean = true,
    // Group: Networks (logo)
    val useNetworks: Boolean = true,
    // Group: Episodes (episode titles, overviews, thumbnails)
    val useEpisodes: Boolean = true,
    val useSeasonPosters: Boolean = false,
    // Group: Trailers (TMDB trailer candidates merged into detail metadata)
    val useTrailers: Boolean = true,
    // Group: Recommendations (more like this)
    val useMoreLikeThis: Boolean = true,
    // Group: Collections
    val useCollections: Boolean = true
)
