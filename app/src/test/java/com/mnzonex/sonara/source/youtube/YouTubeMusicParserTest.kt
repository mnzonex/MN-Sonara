package com.mnzonex.sonara.source.youtube

import com.mnzonex.sonara.source.youtube.innertube.Parse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeMusicParserTest {
    @Test
    fun durationParserHandlesCommonFormatsAndRejectsMalformedValues() {
        assertEquals(189_000L, Parse.durationMs("3:09"))
        assertEquals(3_723_000L, Parse.durationMs("1:02:03"))
        assertNull(Parse.durationMs("3:9"))
        assertNull(Parse.durationMs("live"))
    }

    @Test
    fun preservesAnExistingYouTubeThumbnailInsteadOfAssumingHq720Exists() {
        val original = "https://i.ytimg.com/vi/video789/hqdefault.jpg?width=544"
        assertEquals(
            "https://i.ytimg.com/vi/video789/hqdefault.jpg",
            Parse.upscale(original)
        )
    }

    @Test
    fun readsContinuationTokensFromBothYouTubeResponseShapes() {
        val direct = Json.parseToJsonElement(
            """{"continuations":[{"nextContinuationData":{"continuation":"next-page-token"}}]}"""
        )
        assertEquals("next-page-token", Parse.continuationToken(direct))

        val appended = Json.parseToJsonElement(
            """{"contents":[{"continuationItemRenderer":{"continuationEndpoint":{"continuationCommand":{"token":"appended-token"}}}}]}"""
        )
        assertEquals("appended-token", Parse.continuationToken(appended))
        assertNull(Parse.continuationToken(Json.parseToJsonElement("{}")))
    }

    @Test
    fun missingRendererReturnsNoItemInsteadOfCrashing() {
        assertNull(Parse.responsiveItem(Json.parseToJsonElement("{}")))
        assertNull(Parse.twoRowItem(Json.parseToJsonElement("""{"contents":[]}""")))
        assertTrue(Parse.shelf(Json.parseToJsonElement("{}")) == null)
    }

    @Test
    fun parsesSongRowsWithoutAssumingOptionalMetadataExists() {
        val row = Json.parseToJsonElement(
            """
            {
              "musicResponsiveListItemRenderer": {
                "flexColumns": [
                  {
                    "musicResponsiveListItemFlexColumnRenderer": {
                      "text": {
                        "runs": [
                          {
                            "text": "Test Track",
                            "navigationEndpoint": {
                              "watchEndpoint": { "videoId": "video123" }
                            }
                          }
                        ]
                      }
                    }
                  },
                  {
                    "musicResponsiveListItemFlexColumnRenderer": {
                      "text": {
                        "runs": [
                          {
                            "text": "Test Artist",
                            "navigationEndpoint": {
                              "browseEndpoint": { "browseId": "UCartist123" }
                            }
                          }
                        ]
                      }
                    }
                  }
                ],
                "playlistItemData": { "videoId": "video123" }
              }
            }
            """.trimIndent()
        )

        val song = Parse.responsiveItem(row) as com.mnzonex.sonara.source.youtube.model.Song
        assertEquals("video123", song.id)
        assertEquals("Test Track", song.title)
        assertEquals("Test Artist", song.artistLine)
        assertNull(song.album)
        assertEquals("https://i.ytimg.com/vi/video123/hqdefault.jpg", song.thumbnail)
    }

    @Test
    fun splitsArtistAlbumAndDurationUsingYouTubeMusicSeparators() {
        val row = Json.parseToJsonElement(
            """
            {
              "musicResponsiveListItemRenderer": {
                "flexColumns": [
                  {
                    "musicResponsiveListItemFlexColumnRenderer": {
                      "text": {
                        "runs": [
                          {
                            "text": "Separated Track",
                            "navigationEndpoint": {
                              "watchEndpoint": { "videoId": "video456" }
                            }
                          }
                        ]
                      }
                    }
                  },
                  {
                    "musicResponsiveListItemFlexColumnRenderer": {
                      "text": {
                        "runs": [
                          {
                            "text": "Separated Artist",
                            "navigationEndpoint": {
                              "browseEndpoint": { "browseId": "UCartist456" }
                            }
                          },
                          { "text": " • " },
                          {
                            "text": "Separated Album",
                            "navigationEndpoint": {
                              "browseEndpoint": { "browseId": "MPREb456" }
                            }
                          },
                          { "text": " • " },
                          { "text": "3:09" }
                        ]
                      }
                    }
                  }
                ],
                "playlistItemData": { "videoId": "video456" }
              }
            }
            """.trimIndent()
        )

        val song = Parse.responsiveItem(row) as com.mnzonex.sonara.source.youtube.model.Song
        assertEquals("Separated Artist", song.artistLine)
        assertEquals("Separated Album", song.album?.title)
        assertEquals(189_000L, song.durationMs)
    }
}
