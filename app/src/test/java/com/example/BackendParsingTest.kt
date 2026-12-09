package com.example

import com.example.data.remote.BackendApiClient
import com.example.model.FormatHelper
import com.example.model.StreamFormat
import com.example.model.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class BackendParsingTest {
  private val api = BackendApiClient()

  @Test
  fun parseVideoList_supportsArrayAndObjectWrappers() {
    val arrayJson =
      """
      [
        {
          "url": "https://example.com/watch?v=1",
          "title": "Lo-fi Beats",
          "channel": "Chill Studio",
          "thumbnail": "https://example.com/thumb.jpg",
          "duration": 245
        }
      ]
      """.trimIndent()
    val parsedArray = api.parseVideoList(arrayJson)
    assertEquals(1, parsedArray.size)
    assertEquals("Lo-fi Beats", parsedArray[0].title)
    assertEquals("4:05", parsedArray[0].duration)

    val wrappedJson =
      """
      {
        "results": [
          {
            "id": "abc123",
            "title": "Night Drive Synth",
            "uploader": "SynthFM",
            "thumb": "https://example.com/2.jpg",
            "duration": "12:34"
          }
        ]
      }
      """.trimIndent()
    val parsedWrapped = api.parseVideoList(wrappedJson)
    assertEquals(1, parsedWrapped.size)
    assertEquals("https://www.youtube.com/watch?v=abc123", parsedWrapped[0].url)
    assertEquals("SynthFM", parsedWrapped[0].channel)
    assertEquals("12:34", parsedWrapped[0].duration)
  }

  @Test
  fun parseStreamInfo_extractsAndSortsFormats() {
    val video =
      VideoItem(
        url = "https://example.com/v1",
        title = "Fallback Title",
        channel = "Fallback Channel",
        thumbnail = "",
        duration = "3:00",
      )
    val streamJson =
      """
      {
        "title": "4K Drone Reel",
        "thumbnail": "https://example.com/poster.jpg",
        "formats": [
          {"quality": "144p", "audio_url": "https://cdn/a144.m4a", "video_url": "https://cdn/v144.mp4"},
          {"quality": "1080p", "audio_url": "https://cdn/a1080.m4a", "video_url": "https://cdn/v1080.mp4"},
          {"quality": "720p", "audio_url": "https://cdn/a720.m4a", "video_url": "https://cdn/v720.mp4"}
        ]
      }
      """.trimIndent()

    val info = api.parseStreamInfo(streamJson, video)
    assertEquals("4K Drone Reel", info.title)
    assertEquals(3, info.formats.size)
    assertEquals("1080p", info.formats[0].quality)
    assertEquals("720p", info.formats[1].quality)
    assertEquals("144p", info.formats[2].quality)
  }

  @Test
  fun formatHelper_picksPreferredOrClosestQuality() {
    val formats =
      listOf(
        StreamFormat("1080p", "a1080", "v1080"),
        StreamFormat("480p", "a480", "v480"),
        StreamFormat("144p", "a144", "v144"),
      )
    val exact = FormatHelper.pickBestFormat(formats, "480p")
    assertNotNull(exact)
    assertEquals("480p", exact?.quality)

    val closest = FormatHelper.pickBestFormat(formats, "720p")
    assertNotNull(closest)
    assertEquals("480p", closest?.quality)
  }
}
