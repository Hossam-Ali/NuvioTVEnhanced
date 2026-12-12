package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.ui.screens.player.autosync.AutoSyncState
import com.nuvio.tv.ui.screens.player.autosync.AutoSyncVia
import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleSyncActionsTest {
    private fun panel(override: AutoSyncOverride? = null) =
        SubtitleSyncPanelState(subtitleUrl = "https://subs/a.srt", override = override)

    @Test
    fun `active embedded sync only offers turning it off`() {
        assertEquals(
            listOf(SubtitleSyncAction.DISABLE),
            subtitleSyncActions(panel(), AutoSyncState.SYNCED, AutoSyncVia.EMBEDDED, embeddedSynced = true),
        )
        assertEquals(
            listOf(SubtitleSyncAction.DISABLE),
            subtitleSyncActions(panel(), AutoSyncState.IN_PROGRESS, AutoSyncVia.EMBEDDED, embeddedSynced = false),
        )
    }

    @Test
    fun `turned off subtitle only offers turning it back on`() {
        assertEquals(
            listOf(SubtitleSyncAction.ENABLE),
            subtitleSyncActions(
                panel(override = AutoSyncOverride.DISABLED),
                AutoSyncState.DISABLED,
                AutoSyncVia.EMBEDDED,
                embeddedSynced = true,
            ),
        )
    }
}
