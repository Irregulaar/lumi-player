package com.lumi.player.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadOptionsTest {
    @Test
    fun audioSelector_prefersM4a() {
        assertEquals("ba[acodec^=mp3]/ba[ext=m4a]/ba/b", audioFormatSelector())
    }

    @Test
    fun videoSelector_usesHeightAndH264Fallbacks() {
        val selector = videoFormatSelector(720)
        assertTrue(selector.contains("height<=720"))
        assertTrue(selector.contains("vcodec^=avc1"))
        assertTrue(selector.contains("ext=mp4"))
    }

    @Test
    fun qualityLabels_areReadable() {
        assertEquals("MP3", DownloadQualities.label(DownloadKind.AUDIO, DownloadQualities.MP3))
        assertEquals("1080p", DownloadQualities.label(DownloadKind.VIDEO, DownloadQualities.VIDEO_1080))
        assertEquals(1080, DownloadQualities.heightFor(DownloadQualities.VIDEO_1080))
        assertEquals(4, DownloadQualities.options.size)
    }
}
