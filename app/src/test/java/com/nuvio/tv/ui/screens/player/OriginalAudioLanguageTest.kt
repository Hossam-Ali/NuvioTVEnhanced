package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.data.local.AudioLanguageOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OriginalAudioLanguageTest {

    @Test
    fun `Original prefers the title's language over the TV's`() {
        val languages = resolvePreferredAudioLanguages(
            preferredAudioLanguage = AudioLanguageOption.ORIGINAL,
            secondaryPreferredAudioLanguage = null,
            deviceLanguages = listOf("en"),
            contentOriginalLanguage = "ar"
        )
        assertEquals(listOf("ar"), languages)
    }

    @Test
    fun `Original without the title's language falls back to the TV's`() {
        val languages = resolvePreferredAudioLanguages(
            preferredAudioLanguage = AudioLanguageOption.ORIGINAL,
            secondaryPreferredAudioLanguage = null,
            deviceLanguages = listOf("en"),
            contentOriginalLanguage = null
        )
        assertEquals(listOf("en"), languages)
    }

    @Test
    fun `only settings that use Original follow the title's language`() {
        assertTrue(followsOriginalAudioLanguage(AudioLanguageOption.ORIGINAL, null))
        assertTrue(followsOriginalAudioLanguage(AudioLanguageOption.DEVICE, AudioLanguageOption.ORIGINAL))
        assertFalse(followsOriginalAudioLanguage(AudioLanguageOption.DEVICE, null))
        assertFalse(followsOriginalAudioLanguage("ar", "en"))
    }

    @Test
    fun `audio tracks are described with the playing one marked`() {
        val tracks = listOf(
            TrackInfo(index = 0, name = "Arabic", language = "ar", codec = "audio/mp4a-latm", channelCount = 2),
            TrackInfo(index = 1, name = "English", language = "en", codec = "audio/mp4a-latm", channelCount = 2),
            TrackInfo(index = 2, name = "Track 3", language = null)
        )
        assertEquals("ar/mp4a-latm 2ch, en/mp4a-latm 2ch*, und/?", describeAudioTracks(tracks, selectedIndex = 1))
    }
}
