package com.nuvio.tv.ui.screens.player

import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareVideoDecoderSelectorTest {

    private fun decoder(name: String, mimeType: String, softwareOnly: Boolean): MediaCodecInfo =
        MediaCodecInfo.newInstance(
            name,
            mimeType,
            mimeType,
            null,
            !softwareOnly,
            softwareOnly,
            !softwareOnly,
            false,
            false,
        )

    /** No codec string and no size: every decoder of the type reports the format as supported. */
    private fun format(mimeType: String): Format = Format.Builder().setSampleMimeType(mimeType).build()

    private fun names(format: Format, vararg decoders: MediaCodecInfo): List<String> =
        hardwareFirstVideoDecoders(format, decoders.filter { it.mimeType == format.sampleMimeType }).map { it.name }

    private data class FakeDecoder(val name: String, val software: Boolean, val vp9Profiles: Set<Int>)

    private fun vp9Profile(codecs: String): Int = codecs.split('.')[1].toInt()

    private fun vp9(codecs: String, decoders: List<FakeDecoder>): List<String> =
        hardwareFirstVideoDecoders(MimeTypes.VIDEO_VP9, decoders, { it.software }) {
            vp9Profile(codecs) in it.vp9Profiles
        }.map { it.name }

    @Test
    fun `VP9 profile 2 on profile-0-only hardware keeps the software decoder`() {
        val box = listOf(
            FakeDecoder("c2.vendor.vp9.decoder", software = false, vp9Profiles = setOf(0)),
            FakeDecoder("c2.android.vp9.decoder", software = true, vp9Profiles = setOf(0, 2)),
        )
        assertEquals(listOf("c2.vendor.vp9.decoder", "c2.android.vp9.decoder"), vp9("vp09.02.40.10", box))
        assertEquals(listOf("c2.vendor.vp9.decoder"), vp9("vp09.00.40.08", box))
    }

    @Test
    fun `software is dropped as soon as one hardware decoder supports the format`() {
        val box = listOf(
            FakeDecoder("OMX.vendor.vp9.decoder", software = false, vp9Profiles = setOf(0)),
            FakeDecoder("c2.vendor.vp9.decoder", software = false, vp9Profiles = setOf(0, 2)),
            FakeDecoder("c2.android.vp9.decoder", software = true, vp9Profiles = setOf(0, 2)),
        )
        assertEquals(listOf("OMX.vendor.vp9.decoder", "c2.vendor.vp9.decoder"), vp9("vp09.02.40.10", box))
    }

    @Test
    fun `a capability check that fails counts as not supported and keeps the whole list`() {
        // The JVM stubs make media3's size check throw here.
        val sized = Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H265).setWidth(7680).setHeight(4320).build()
        val decoders = listOf(
            decoder("c2.amlogic.hevc.decoder", MimeTypes.VIDEO_H265, softwareOnly = false),
            decoder("c2.android.hevc.decoder", MimeTypes.VIDEO_H265, softwareOnly = true),
        )
        assertEquals(decoders.map { it.name }, hardwareFirstVideoDecoders(sized, decoders).map { it.name })
    }

    @Test
    fun `software HEVC and H264 are dropped when the hardware supports the format`() {
        val decoders = arrayOf(
            decoder("c2.amlogic.hevc.decoder", MimeTypes.VIDEO_H265, softwareOnly = false),
            decoder("c2.android.hevc.decoder", MimeTypes.VIDEO_H265, softwareOnly = true),
            decoder("OMX.amlogic.avc.decoder.awesome2", MimeTypes.VIDEO_H264, softwareOnly = false),
            decoder("OMX.google.h264.decoder", MimeTypes.VIDEO_H264, softwareOnly = true),
            decoder("c2.android.avc.decoder", MimeTypes.VIDEO_H264, softwareOnly = true),
        )
        assertEquals(listOf("c2.amlogic.hevc.decoder"), names(format(MimeTypes.VIDEO_H265), *decoders))
        assertEquals(listOf("OMX.amlogic.avc.decoder.awesome2"), names(format(MimeTypes.VIDEO_H264), *decoders))
    }

    @Test
    fun `software stays when it is the only decoder for the type`() {
        val decoders = arrayOf(
            decoder("c2.android.vp9.decoder", MimeTypes.VIDEO_VP9, softwareOnly = true),
            decoder("c2.android.av1.decoder", MimeTypes.VIDEO_AV1, softwareOnly = true),
        )
        assertEquals(listOf("c2.android.vp9.decoder"), names(format(MimeTypes.VIDEO_VP9), *decoders))
        assertEquals(listOf("c2.android.av1.decoder"), names(format(MimeTypes.VIDEO_AV1), *decoders))
    }

    @Test
    fun `Android's software AV1 stays when the hardware AV1 decoder cannot take the stream`() {
        val decoders = listOf("c2.amlogic.av1.decoder" to false, "c2.android.av1.decoder" to true)
        val kept = hardwareFirstVideoDecoders(MimeTypes.VIDEO_AV1, decoders, { it.second }) { it.second }
        assertEquals(decoders, kept)
        val dropped = hardwareFirstVideoDecoders(MimeTypes.VIDEO_AV1, decoders, { it.second }) { true }
        assertEquals(listOf(decoders[0]), dropped)
    }

    @Test
    fun `name prefix catches a software decoder the flag misses`() {
        val decoders = arrayOf(
            decoder("c2.mtk.hevc.decoder", MimeTypes.VIDEO_H265, softwareOnly = false),
            decoder("c2.android.hevc.decoder", MimeTypes.VIDEO_H265, softwareOnly = false),
        )
        assertEquals(listOf("c2.mtk.hevc.decoder"), names(format(MimeTypes.VIDEO_H265), *decoders))
    }

    @Test
    fun `hardware order is kept`() {
        val decoders = arrayOf(
            decoder("c2.amlogic.dolby-vision.dvhe.decoder", MimeTypes.VIDEO_DOLBY_VISION, softwareOnly = false),
            decoder("c2.android.dv.decoder", MimeTypes.VIDEO_DOLBY_VISION, softwareOnly = true),
            decoder("c2.amlogic.dolby-vision.dvav.decoder", MimeTypes.VIDEO_DOLBY_VISION, softwareOnly = false),
        )
        assertEquals(
            listOf("c2.amlogic.dolby-vision.dvhe.decoder", "c2.amlogic.dolby-vision.dvav.decoder"),
            names(format(MimeTypes.VIDEO_DOLBY_VISION), *decoders),
        )
    }

    @Test
    fun `other video types are untouched`() {
        val decoders = arrayOf(
            decoder("c2.amlogic.vc1.decoder", "video/vc1", softwareOnly = false),
            decoder("c2.amlogic.vc1.decoder.sw", "video/vc1", softwareOnly = true),
            decoder("c2.amlogic.mpeg2.decoder", MimeTypes.VIDEO_MPEG2, softwareOnly = false),
            decoder("c2.android.mpeg2.decoder", MimeTypes.VIDEO_MPEG2, softwareOnly = true),
        )
        assertEquals(listOf("c2.amlogic.vc1.decoder", "c2.amlogic.vc1.decoder.sw"), names(format("video/vc1"), *decoders))
        assertEquals(
            listOf("c2.amlogic.mpeg2.decoder", "c2.android.mpeg2.decoder"),
            names(format(MimeTypes.VIDEO_MPEG2), *decoders),
        )
    }

    @Test
    fun `empty list stays empty`() {
        assertTrue(hardwareFirstVideoDecoders(format(MimeTypes.VIDEO_H265), emptyList()).isEmpty())
    }

    @Test
    fun `decoder names in the log line`() {
        val softwareOnly = setOf("c2.amlogic.vc1.decoder.sw")
        assertTrue(isSoftwareVideoDecoderName("c2.android.hevc.decoder", emptySet()))
        assertTrue(isSoftwareVideoDecoderName("OMX.google.h264.decoder", emptySet()))
        assertTrue(isSoftwareVideoDecoderName("libdav1d", emptySet()))
        assertTrue(isSoftwareVideoDecoderName("libgav1", emptySet()))
        assertTrue(isSoftwareVideoDecoderName("C2.AMLOGIC.VC1.DECODER.SW", softwareOnly))
        assertFalse(isSoftwareVideoDecoderName("c2.amlogic.hevc.decoder", softwareOnly))
        assertFalse(isSoftwareVideoDecoderName("c2.amlogic.dolby-vision.dvhe.decoder", softwareOnly))
        assertFalse(isSoftwareVideoDecoderName("amstream_dves_hevc.sideband", softwareOnly))
        assertFalse(isSoftwareVideoDecoderName("OMX.MTK.VIDEO.DECODER.HEVC", softwareOnly))
    }

    private fun dolbyVision(codecs: String): Format =
        Format.Builder().setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION).setCodecs(codecs).build()

    /** The Google TV Streamer's, in its order, with the Dolby Vision profiles each lists. */
    private val streamer = listOf(
        "c2.mtk.dvav.ser.decoder" to listOf(512),
        "c2.mtk.dvav1.decoder" to listOf(1024),
        "c2.mtk.dvhe.dtr.decoder" to listOf(16),
        "c2.mtk.dvhe.sth.decoder" to listOf(256),
        "c2.mtk.dvhe.stn.decoder" to listOf(32),
    )
    private val hevc = listOf("c2.mtk.hevc.decoder" to emptyList<Int>())

    private fun dv7(
        decoders: List<Pair<String, List<Int>>>,
        playBaseLayer: Boolean = false,
    ): List<String> = dolbyVision7Decoders(
        decoders = decoders,
        hevc = { hevc },
        playBaseLayer = playBaseLayer,
        supportsFormat = { 128 in it.second },
        canDecodeHevc = { canDecodeHevcDolbyVision(it.second) },
    ).map { it.first }

    @Test
    fun `Dolby Vision profile 7 plays its base layer where the first decoder is for H264`() {
        assertEquals("c2.mtk.hevc.decoder", dv7(streamer).first())
        assertEquals(6, dv7(streamer).size)
    }

    @Test
    fun `a decoder that takes profile 7, or may, keeps its place`() {
        val shield = listOf("OMX.Nvidia.DOVI.decode" to listOf(32, 128))
        val unlisted = listOf("c2.amlogic.dolby-vision.dvhe.decoder" to listOf(256))
        assertEquals(shield.map { it.first }, dv7(shield))
        assertEquals(unlisted.map { it.first }, dv7(unlisted))
        assertEquals(listOf("no.profiles"), dv7(listOf("no.profiles" to emptyList())))
    }

    @Test
    fun `asking for the base layer plays it whatever Dolby Vision decoders there are`() {
        assertEquals("c2.mtk.hevc.decoder", dv7(streamer, playBaseLayer = true).first())
        assertEquals("c2.mtk.hevc.decoder", dv7(listOf("OMX.Nvidia.DOVI.decode" to listOf(128)), playBaseLayer = true).first())
    }

    @Test
    fun `without a Dolby Vision decoder the base layer is played`() {
        assertEquals(listOf("c2.mtk.hevc.decoder"), dv7(emptyList()))
    }

    @Test
    fun `only profile 7 is recognised as such`() {
        assertTrue(isDolbyVisionProfile7(dolbyVision("dvhe.07.06")))
        assertTrue(isDolbyVisionProfile7(dolbyVision("dvh1.07.06")))
        assertFalse(isDolbyVisionProfile7(dolbyVision("dvhe.05.06")))
        assertFalse(isDolbyVisionProfile7(dolbyVision("dvhe.08.06")))
        assertFalse(isDolbyVisionProfile7(format(MimeTypes.VIDEO_H265)))
        assertFalse(isDolbyVisionProfile7(format(MimeTypes.VIDEO_DOLBY_VISION)))
    }

    @Test
    fun `only a box that may take profile 7 gets its Dolby Vision data`() {
        assertFalse(canDecodeDolbyVision7(streamer.map { it.second }))
        assertTrue(canDecodeDolbyVision7(listOf(listOf(32, 128))))
        assertTrue(canDecodeDolbyVision7(listOf(listOf(512), listOf(128))))
        assertTrue(canDecodeDolbyVision7(listOf(listOf(256))))
        assertFalse(canDecodeDolbyVision7(emptyList<List<Int>>()))
    }

    @Test
    fun `real-surface startup gate is scoped strictly to c2 mtk decoders`() {
        assertTrue(requiresRealSurfaceForInitialCodec("c2.mtk.hevc.decoder"))
        assertTrue(requiresRealSurfaceForInitialCodec("c2.mtk.avc.decoder"))
        assertTrue(requiresRealSurfaceForInitialCodec("c2.mtk.vp9.decoder"))
        assertTrue(requiresRealSurfaceForInitialCodec("c2.mtk.av1.decoder"))
        assertTrue(requiresRealSurfaceForInitialCodec("c2.mtk.dolby.vision.decoder"))
        assertTrue(requiresRealSurfaceForInitialCodec("c2.mtk.hevc.decoder.secure"))
        assertTrue(requiresRealSurfaceForInitialCodec("C2.MTK.HEVC.DECODER"))

        assertFalse(requiresRealSurfaceForInitialCodec("OMX.MTK.VIDEO.DECODER.AVC"))
        assertFalse(requiresRealSurfaceForInitialCodec("OMX.MTK.VIDEO.DECODER.HEVC"))
        assertFalse(requiresRealSurfaceForInitialCodec("OMX.Nvidia.h264.decode"))
        assertFalse(requiresRealSurfaceForInitialCodec("c2.rtk.hevc.decoder"))
        assertFalse(requiresRealSurfaceForInitialCodec("c2.amlogic.hevc.decoder"))
        assertFalse(requiresRealSurfaceForInitialCodec("c2.qti.hevc.decoder"))
        assertFalse(requiresRealSurfaceForInitialCodec("c2.android.hevc.decoder"))
        assertFalse(requiresRealSurfaceForInitialCodec("OMX.google.h264.decoder"))
        assertFalse(requiresRealSurfaceForInitialCodec("c2.mtk"))
    }

    @Test
    fun `startup gate stays inactive until an off-display surface is actually blocked`() {
        val timeouts = mutableListOf<Long>()
        val gate = HardwareVideoStartupGate(
            surfaceWaitTimeoutMs = 2_000L,
            onSurfaceWaitTimeout = { timeouts.add(it) },
        )
        gate.onEnabled(hasCodec = false, tunneling = false)

        // Non-c2.mtk decoders (or starts where displaySurface is already attached) never block an
        // off-display surface, so isAwaitingRealSurface stays false and isReady passes through.
        assertFalse(gate.isAwaitingRealSurface)
        assertTrue(gate.isReady(superReady = true, tunneling = false, hasCodec = false, nowMs = 1_000L))
        assertTrue(gate.isReady(superReady = true, tunneling = false, hasCodec = false, nowMs = 10_000L))
        assertFalse(gate.isReady(superReady = false, tunneling = false, hasCodec = false, nowMs = 10_000L))
        assertFalse(gate.timedOutWaitingForSurface)
        assertTrue(timeouts.isEmpty())

        // If upstream Media3 itself disallows placeholder/detached surfaces (superAllowed = false),
        // the gate does not claim ownership of readiness.
        assertFalse(gate.shouldAllowOffDisplaySurface(hasCodec = false, superAllowed = false, nowMs = 11_000L))
        assertFalse(gate.isAwaitingRealSurface)
        assertTrue(gate.isReady(superReady = true, tunneling = false, hasCodec = false, nowMs = 11_000L))
    }

    @Test
    fun `startup gate blocks off-display surfaces and premature readiness until first codec init`() {
        val gate = HardwareVideoStartupGate()
        gate.onEnabled(hasCodec = false, tunneling = false)

        // Cold start before display surface: refuse placeholder/detached surfaces and hold READY.
        assertFalse(gate.shouldAllowOffDisplaySurface(hasCodec = false, superAllowed = true, nowMs = 1_000L))
        assertTrue(gate.isAwaitingRealSurface)
        assertFalse(gate.isReady(superReady = true, tunneling = false, hasCodec = false, nowMs = 1_500L))
        assertFalse(gate.isReady(superReady = false, tunneling = false, hasCodec = false, nowMs = 1_500L))

        // Real surface arrived and initialized the codec: follow super readiness and allow parking.
        gate.onCodecInitialized()
        assertTrue(gate.hasInitializedCodec)
        assertFalse(gate.isAwaitingRealSurface)
        assertFalse(gate.timedOutWaitingForSurface)
        assertTrue(gate.shouldAllowOffDisplaySurface(hasCodec = true, superAllowed = true, nowMs = 2_000L))
        assertFalse(gate.shouldAllowOffDisplaySurface(hasCodec = true, superAllowed = false, nowMs = 2_000L))
        assertFalse(gate.isReady(superReady = false, tunneling = false, hasCodec = true, nowMs = 2_000L))
        assertTrue(gate.isReady(superReady = true, tunneling = false, hasCodec = true, nowMs = 2_000L))
    }

    @Test
    fun `startup gate preserves upstream readiness if codec is released after startup`() {
        val gate = HardwareVideoStartupGate()
        gate.onEnabled(hasCodec = false, tunneling = false)
        gate.onCodecInitialized()

        // Surface loss or background reclamation releases the codec mid-session. Do not recreate a
        // new c2.mtk codec on a placeholder surface while backgrounded, and keep isAwaitingRealSurface
        // false so a paused player does not enter STATE_BUFFERING.
        assertFalse(
            gate.shouldAllowOffDisplaySurface(
                hasCodec = false,
                superAllowed = true,
                nowMs = 1_000L,
                isInBackground = true,
            ),
        )
        assertFalse(gate.isAwaitingRealSurface)
        assertTrue(gate.isReady(superReady = true, tunneling = false, hasCodec = false, nowMs = 1_000L, isInBackground = true))
        assertFalse(gate.isReady(superReady = false, tunneling = false, hasCodec = false, nowMs = 1_000L, isInBackground = true))
    }

    @Test
    fun `startup gate keeps initialized state across non-tunneled re-enable when codec was released on disable`() {
        val gate = HardwareVideoStartupGate()
        gate.onEnabled(hasCodec = false, tunneling = false)
        gate.onCodecInitialized()

        // Mid-session track reselection on a decoder that releases instead of flushing in
        // onDisabled() calls onEnabled() with codec == null. Do not re-arm the gate and drop a
        // paused backgrounded player into STATE_BUFFERING.
        gate.onEnabled(hasCodec = false, tunneling = false)
        assertTrue(gate.hasInitializedCodec)
        assertFalse(gate.isAwaitingRealSurface)
        assertFalse(
            gate.shouldAllowOffDisplaySurface(
                hasCodec = false,
                superAllowed = true,
                nowMs = 5_000L,
                isInBackground = true,
            ),
        )
        assertFalse(gate.isAwaitingRealSurface)
        assertTrue(gate.isReady(superReady = true, tunneling = false, hasCodec = false, nowMs = 5_000L, isInBackground = true))

        // Retained live codec across onDisabled -> onEnabled also keeps hasInitializedCodec true.
        gate.onEnabled(hasCodec = true, tunneling = false)
        assertTrue(gate.hasInitializedCodec)
        assertFalse(gate.isAwaitingRealSurface)
    }

    @Test
    fun `startup gate re-arms on tunneled-to-non-tunneled transition and on renderer reset`() {
        val gate = HardwareVideoStartupGate()
        gate.onEnabled(hasCodec = false, tunneling = true)
        gate.onCodecInitialized()

        // Switching tunneling off causes MediaCodecVideoRenderer.onEnabled() to release the
        // retained tunneled codec; re-arm the gate so the new non-tunneled c2.mtk codec waits for
        // a real surface.
        gate.onEnabled(hasCodec = false, tunneling = false)
        assertFalse(gate.hasInitializedCodec)
        assertFalse(gate.isAwaitingRealSurface)
        assertFalse(gate.shouldAllowOffDisplaySurface(hasCodec = false, superAllowed = true, nowMs = 1_000L))
        assertTrue(gate.isAwaitingRealSurface)
        assertFalse(gate.isReady(superReady = true, tunneling = false, hasCodec = false, nowMs = 1_000L))

        gate.onCodecInitialized()
        gate.onReset()
        assertFalse(gate.hasInitializedCodec)
        assertFalse(gate.isAwaitingRealSurface)
        assertFalse(gate.timedOutWaitingForSurface)
        assertFalse(gate.shouldAllowOffDisplaySurface(hasCodec = false, superAllowed = true, nowMs = 2_000L))
        assertTrue(gate.isAwaitingRealSurface)
        assertFalse(gate.isReady(superReady = true, tunneling = false, hasCodec = false, nowMs = 2_000L))
    }

    @Test
    fun `startup gate falls back to upstream surface and readiness after foreground timeout`() {
        val timeouts = mutableListOf<Long>()
        val gate = HardwareVideoStartupGate(
            surfaceWaitTimeoutMs = 2_000L,
            onSurfaceWaitTimeout = { timeouts.add(it) },
        )
        gate.onEnabled(hasCodec = false, tunneling = false)

        // Blocks up to the timeout window (e.g. a 1.5 s late surface still stays gated).
        assertFalse(gate.shouldAllowOffDisplaySurface(hasCodec = false, superAllowed = true, nowMs = 10_000L))
        assertTrue(gate.isAwaitingRealSurface)
        assertFalse(gate.isReady(superReady = true, tunneling = false, hasCodec = false, nowMs = 11_500L))
        assertFalse(gate.shouldAllowOffDisplaySurface(hasCodec = false, superAllowed = true, nowMs = 11_999L))
        assertFalse(gate.timedOutWaitingForSurface)
        assertTrue(timeouts.isEmpty())

        // Once 2 s elapse in foreground without a surface, drop the gate and notify once.
        assertTrue(gate.shouldAllowOffDisplaySurface(hasCodec = false, superAllowed = true, nowMs = 12_000L))
        assertTrue(gate.timedOutWaitingForSurface)
        assertFalse(gate.isAwaitingRealSurface)
        assertEquals(listOf(2_000L), timeouts)

        // Gate stays dropped (respecting superAllowed / superReady) without logging again.
        assertFalse(gate.shouldAllowOffDisplaySurface(hasCodec = false, superAllowed = false, nowMs = 13_000L))
        assertTrue(gate.isReady(superReady = true, tunneling = false, hasCodec = false, nowMs = 13_000L))
        assertFalse(gate.isReady(superReady = false, tunneling = false, hasCodec = false, nowMs = 13_000L))
        assertEquals(listOf(2_000L), timeouts)

        // Renderer reset re-arms the gate for the next playback, and expiry inside isReady() also
        // clears isAwaitingRealSurface.
        gate.onReset()
        gate.onEnabled(hasCodec = false, tunneling = false)
        assertFalse(gate.timedOutWaitingForSurface)
        assertFalse(gate.shouldAllowOffDisplaySurface(hasCodec = false, superAllowed = true, nowMs = 20_000L))
        assertTrue(gate.isAwaitingRealSurface)
        assertTrue(gate.isReady(superReady = true, tunneling = false, hasCodec = false, nowMs = 22_000L))
        assertTrue(gate.timedOutWaitingForSurface)
        assertFalse(gate.isAwaitingRealSurface)
        assertEquals(listOf(2_000L, 2_000L), timeouts)
    }

    @Test
    fun `startup gate pauses timeout while backgrounded and ignores slow network before ready`() {
        val timeouts = mutableListOf<Long>()
        val gate = HardwareVideoStartupGate(
            surfaceWaitTimeoutMs = 2_000L,
            onSurfaceWaitTimeout = { timeouts.add(it) },
        )
        gate.onEnabled(hasCodec = false, tunneling = false)

        // Slow network (superReady = false for 10 s) must not start or expire the surface timer.
        assertFalse(gate.isReady(superReady = false, tunneling = false, hasCodec = false, nowMs = 1_000L))
        assertFalse(gate.isReady(superReady = false, tunneling = false, hasCodec = false, nowMs = 11_000L))
        assertFalse(gate.isAwaitingRealSurface)
        assertFalse(gate.timedOutWaitingForSurface)

        // Start waiting in foreground, then leave for Home for 60 s: backgrounding resets the timer
        // so returning gets a fresh 2 s window for SurfaceView to attach.
        assertFalse(gate.shouldAllowOffDisplaySurface(hasCodec = false, superAllowed = true, nowMs = 12_000L, isInBackground = false))
        assertTrue(gate.isAwaitingRealSurface)
        assertFalse(gate.shouldAllowOffDisplaySurface(hasCodec = false, superAllowed = true, nowMs = 13_500L, isInBackground = true))
        assertFalse(gate.shouldAllowOffDisplaySurface(hasCodec = false, superAllowed = true, nowMs = 73_500L, isInBackground = true))
        assertTrue(gate.isAwaitingRealSurface)
        assertFalse(gate.timedOutWaitingForSurface)
        assertTrue(timeouts.isEmpty())

        // Returning to foreground starts a fresh 2 s window; surface attaches before timeout or
        // falls back after 2 s.
        assertFalse(gate.shouldAllowOffDisplaySurface(hasCodec = false, superAllowed = true, nowMs = 74_000L, isInBackground = false))
        assertFalse(gate.isReady(superReady = true, tunneling = false, hasCodec = false, nowMs = 75_500L, isInBackground = false))
        assertTrue(timeouts.isEmpty())
        assertTrue(gate.shouldAllowOffDisplaySurface(hasCodec = false, superAllowed = true, nowMs = 76_000L, isInBackground = false))
        assertFalse(gate.isAwaitingRealSurface)
        assertEquals(listOf(2_000L), timeouts)
    }

    @Test
    fun `tunneled renderer keeps super readiness and surface behavior regardless of codec state`() {
        val gate = HardwareVideoStartupGate()
        gate.onEnabled(hasCodec = false, tunneling = true)

        for (superReady in listOf(false, true)) {
            for (hasCodec in listOf(false, true)) {
                assertEquals(
                    superReady,
                    gate.isReady(superReady = superReady, tunneling = true, hasCodec = hasCodec, nowMs = 1_000L),
                )
                assertEquals(
                    superReady,
                    gate.shouldAllowOffDisplaySurface(
                        hasCodec = hasCodec,
                        superAllowed = superReady,
                        tunneling = true,
                        nowMs = 1_000L,
                    ),
                )
                assertFalse(gate.isAwaitingRealSurface)
            }
        }
    }
}
