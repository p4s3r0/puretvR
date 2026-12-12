package com.puretv.twitch.core.stream

import com.puretv.twitch.core.adblock.MediaPlaylistCleaner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HlsPlaylistRoutesTest {
    @Test
    fun masterRoutesVideoAndAlternateAudioThroughTheFilter() {
        val master = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="sound",NAME="English",URI="audio/main.m3u8"
            #EXT-X-I-FRAME-STREAM-INF:BANDWIDTH=200000,URI="iframes.m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=4000000,RESOLUTION=1920x1080,AUDIO="sound"
            https://cdn.example.net/session/live.m3u8?sig=a%2Bb%25
        """.trimIndent()
        val routed = routeHlsMaster("https://cdn.example.net/session/master.m3u8?token=master", master)

        assertTrue(routed.content.contains("URI=\"media-0.m3u8\""))
        assertTrue(routed.content.contains("URI=\"media-1.m3u8\""))
        assertTrue(routed.content.endsWith("media-2.m3u8"))
        assertEquals("https://cdn.example.net/session/audio/main.m3u8", routed.media.getValue("media-0.m3u8").url)
        assertEquals("https://cdn.example.net/session/iframes.m3u8", routed.media.getValue("media-1.m3u8").url)
        assertEquals("https://cdn.example.net/session/live.m3u8?sig=a%2Bb%25", routed.media.getValue("media-2.m3u8").url)
        assertNull(routed.media.getValue("media-2.m3u8").quality)
    }

    @Test
    fun muxedVideoKeepsItsQualityForBackupSelection() {
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=4000000,RESOLUTION=1920x1080,FRAME-RATE=60.000
            source.m3u8
        """.trimIndent()

        val route = routeHlsMaster("https://cdn.example.net/session/master.m3u8", master).media.values.single()
        assertEquals(MediaPlaylistCleaner.VariantQuality("1920x1080", 60.0), route.quality)
    }

    @Test
    fun mediaResolvesKeysAndSegmentsAndRemovesUnfilteredRenditionHints() {
        val raw = """
            #EXTM3U
            #EXT-X-KEY:METHOD=AES-128,URI="/keys/key.bin?sig=a%2Bb"
            #EXT-X-MAP:URI="init.mp4"
            #EXT-X-PART:DURATION=0.25,URI="live.part"
            #EXTINF:2,
            next.ts
            #EXT-X-RENDITION-REPORT:URI="another.m3u8",LAST-MSN=42
            #EXT-X-TWITCH-PREFETCH:next-prefetch.ts
        """.trimIndent()

        val media = rebaseHlsMedia("https://backup.example.net/variant/live.m3u8?token=old", raw)
        assertTrue(media.contains("URI=\"https://backup.example.net/keys/key.bin?sig=a%2Bb\""))
        assertTrue(media.contains("URI=\"https://backup.example.net/variant/init.mp4\""))
        assertTrue(media.contains("https://backup.example.net/variant/next.ts"))
        assertFalse(media.contains("token=old"))
        assertFalse(media.contains("another.m3u8"))
        assertFalse(media.contains("live.part"))
        assertFalse(media.contains("next-prefetch.ts"))
    }

    @Test
    fun rejectsNonHttpsSegment() {
        assertFailsWith<IllegalStateException> {
            rebaseHlsMedia("https://cdn.example.net/live.m3u8", "#EXTM3U\n#EXTINF:2,\nhttp://cdn.example.net/live.ts")
        }
    }

    @Test
    fun markedEmptyOrFailedWindowsAreNeverPlayable() {
        fun result(strategy: MediaPlaylistCleaner.Strategy, body: String) = MediaPlaylistCleaner.Result(body, strategy)
        val valid = "#EXTM3U\n#EXTINF:2,\nhttps://cdn.example.net/content.ts"
        assertEquals(valid, result(MediaPlaylistCleaner.Strategy.BACKUP, valid).protectedHlsContent())
        assertNull(result(MediaPlaylistCleaner.Strategy.FAILED, valid).protectedHlsContent())
        assertNull(result(MediaPlaylistCleaner.Strategy.STRIP, "#EXTM3U\n#EXT-X-TARGETDURATION:2").protectedHlsContent())
        assertNull(result(MediaPlaylistCleaner.Strategy.STRIP, "$valid\n#EXT-X-CUE-OUT:30").protectedHlsContent())
    }
}
