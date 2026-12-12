package com.lumi.player.data.yt

import com.lumi.player.data.model.YtResultType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YoutubeSearchParserTest {
    @Test
    fun parsesValidEntriesSkipsLiveAndMalformed() {
        val json = """
            {
              "entries": [
                {
                  "id": "abc12345678",
                  "title": "A song",
                  "uploader": "Artist",
                  "duration": 215,
                  "thumbnails": [
                    {"url": "https://small", "width": 120},
                    {"url": "https://big", "width": 720}
                  ]
                },
                {
                  "id": "live1234567",
                  "title": "Live radio",
                  "live_status": "is_live",
                  "duration": null
                },
                {
                  "id": "short",
                  "title": "Bad id"
                },
                {
                  "id": "valid9876543",
                  "title": "Fallback thumb",
                  "channel": "Some channel",
                  "thumbnails": []
                }
              ]
            }
        """.trimIndent()

        val results = YoutubeSearchParser.parse(json)

        assertEquals(2, results.size)
        assertEquals("A song", results[0].title)
        assertEquals("Artist", results[0].uploader)
        assertEquals(215L, results[0].durationSec)
        assertEquals("https://big", results[0].thumbnailUrl)
        assertEquals("Some channel", results[1].uploader)
        assertEquals("https://i.ytimg.com/vi/valid9876543/hqdefault.jpg", results[1].thumbnailUrl)
    }

    @Test
    fun normalizesNoiseAroundJson() {
        val json = """
            some log line
            {"entries":[{"id":"abcdef1","title":"Nice","duration":10}]}
            trailing log
        """.trimIndent()

        val result = YoutubeSearchParser.parse(json)

        assertEquals(1, result.size)
        assertEquals("Nice", result[0].title)
        assertEquals("YouTube", result[0].uploader)
    }

    @Test
    fun classifiesVideosShortsPlaylistsAndChannels() {
        val json = """
            {
              "entries": [
                {
                  "id": "video123456",
                  "title": "Long video",
                  "duration": 250,
                  "view_count": 2000000
                },
                {
                  "id": "short123456",
                  "title": "Short video",
                  "duration": 60,
                  "view_count": null
                },
                {
                  "id": "PL123456",
                  "title": "A playlist",
                  "ie_key": "YoutubePlaylist",
                  "url": "https://www.youtube.com/playlist?list=PL123456"
                },
                {
                  "id": "UC123456",
                  "title": "A channel",
                  "ie_key": "YoutubeChannel"
                },
                {
                  "id": "user123456",
                  "title": "A user",
                  "ie_key": "YoutubeUser"
                },
                {
                  "id": "list123456",
                  "title": "Flat playlist",
                  "_type": "playlist"
                },
                {
                  "id": "upcoming123",
                  "title": "Upcoming",
                  "live_status": "is_upcoming"
                }
              ]
            }
        """.trimIndent()

        val results = YoutubeSearchParser.parse(json)

        assertEquals(6, results.size)
        assertEquals(YtResultType.VIDEO, results[0].type)
        assertEquals(2_000_000L, results[0].viewCount)
        assertEquals(YtResultType.SHORT, results[1].type)
        assertNull(results[1].viewCount)
        assertEquals(YtResultType.PLAYLIST, results[2].type)
        assertEquals("https://www.youtube.com/playlist?list=PL123456", results[2].url)
        assertEquals(YtResultType.CHANNEL, results[3].type)
        assertEquals("https://www.youtube.com/channel/UC123456", results[3].url)
        assertEquals(YtResultType.CHANNEL, results[4].type)
        assertEquals(YtResultType.PLAYLIST, results[5].type)
    }

    @Test
    fun blankIdFallsBackToWatchUrlAndNeverEmitsBlankIds() {
        // Regresión del crash de scroll: ninguna entrada puede salir con videoId
        // en blanco (producía claves LazyColumn repetidas/blancas).
        val json = """
            {
              "entries": [
                {
                  "id": "",
                  "title": "Sin id explícito",
                  "url": "https://www.youtube.com/watch?v=abcDEF12345",
                  "duration": 200
                },
                {
                  "id": "   ",
                  "title": "Sin id ni url",
                  "duration": 120
                }
              ]
            }
        """.trimIndent()

        val results = YoutubeSearchParser.parse(json)

        assertEquals(1, results.size)
        assertEquals("abcDEF12345", results[0].videoId)
        assertEquals(YtResultType.VIDEO, results[0].type)
        assertTrue(results.all { it.videoId.isNotBlank() })
    }

    @Test
    fun emptyOrBrokenJsonReturnsEmptyList() {
        assertTrue(YoutubeSearchParser.parse("").isEmpty())
        assertTrue(YoutubeSearchParser.parse("not json").isEmpty())
        assertTrue(YoutubeSearchParser.parse("{}").isEmpty())
    }

    @Test
    fun parsesPlaylistTabEntries() {
        // Forma real de yt-dlp 2025.11.12 con --flat-playlist sobre
        // https://www.youtube.com/results?...&sp=EgIQAw%3D%3D (listas):
        // lockupViewModel/playlistRenderer -> url_result (ie_key YoutubeTab).
        val json = """
            {
              "entries": [
                {
                  "_type": "url",
                  "ie_key": "YoutubeTab",
                  "url": "https://www.youtube.com/playlist?list=PLx0aBcD123456789",
                  "id": "PLx0aBcD123456789",
                  "title": "Rock nacional clásico",
                  "duration": null,
                  "thumbnails": [
                    {"url": "https://i.ytimg.com/vi/thumbA/hqdefault.jpg", "width": 480},
                    {"url": "https://i.ytimg.com/vi/thumbB/hqdefault.jpg", "width": 336}
                  ]
                },
                {
                  "_type": "url",
                  "ie_key": "YoutubeTab",
                  "url": "https://www.youtube.com/playlist?list=PLfromUrl9876543",
                  "title": "Lista sin id explícito"
                }
              ]
            }
        """.trimIndent()

        val results = YoutubeSearchParser.parse(json)

        assertEquals(2, results.size)
        assertEquals(YtResultType.PLAYLIST, results[0].type)
        assertEquals("PLx0aBcD123456789", results[0].videoId)
        assertEquals("Rock nacional clásico", results[0].title)
        assertEquals(0L, results[0].durationSec)
        assertEquals("https://i.ytimg.com/vi/thumbA/hqdefault.jpg", results[0].thumbnailUrl)
        assertNull(results[0].viewCount)
        assertEquals(
            "https://www.youtube.com/playlist?list=PLx0aBcD123456789",
            results[0].url,
        )
        assertEquals(YtResultType.PLAYLIST, results[1].type)
        assertEquals("PLfromUrl9876543", results[1].videoId)
        assertEquals("https://www.youtube.com/playlist?list=PLfromUrl9876543", results[1].url)
    }

    @Test
    fun parsesChannelTabEntries() {
        // Forma real de yt-dlp 2025.11.12 con --flat-playlist sobre
        // https://www.youtube.com/results?...&sp=EgIQAg%3D%3D (canales):
        // channelRenderer -> _type url + ie_key YoutubeTab + channel_id.
        val json = """
            {
              "entries": [
                {
                  "_type": "url",
                  "ie_key": "YoutubeTab",
                  "url": "https://www.youtube.com/channel/UCabc123456789",
                  "id": "UCabc123456789",
                  "channel_id": "UCabc123456789",
                  "channel_url": "https://www.youtube.com/channel/UCabc123456789",
                  "title": "Canal de prueba",
                  "uploader": "Canal de prueba",
                  "uploader_id": "@canalprueba",
                  "channel_follower_count": 123000,
                  "thumbnails": [
                    {"url": "https://yt3.ggpht.com/avatar-small", "width": 88},
                    {"url": "https://yt3.ggpht.com/avatar-big", "width": 176}
                  ]
                },
                {
                  "_type": "url",
                  "ie_key": "YoutubeTab",
                  "url": "https://www.youtube.com/channel/UCfromUrl9876543",
                  "title": "Canal sin id explícito"
                }
              ]
            }
        """.trimIndent()

        val results = YoutubeSearchParser.parse(json)

        assertEquals(2, results.size)
        assertEquals(YtResultType.CHANNEL, results[0].type)
        assertEquals("UCabc123456789", results[0].videoId)
        assertEquals("Canal de prueba", results[0].title)
        assertEquals("@canalprueba", results[0].uploader)
        assertEquals(123000L, results[0].viewCount)
        assertEquals("https://yt3.ggpht.com/avatar-big", results[0].thumbnailUrl)
        assertEquals(0L, results[0].durationSec)
        assertEquals("https://www.youtube.com/channel/UCabc123456789", results[0].url)
        assertEquals(YtResultType.CHANNEL, results[1].type)
        assertEquals("UCfromUrl9876543", results[1].videoId)
    }
}
