package com.example.data.remote

import com.example.model.FormatHelper
import com.example.model.StreamFormat
import com.example.model.StreamInfo
import com.example.model.VideoItem
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

class BackendApiClient(
  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .writeTimeout(15, TimeUnit.SECONDS)
      .build(),
) {
  private val json = Json { ignoreUnknownKeys = true; isLenient = true }

  fun normalizeBaseUrl(raw: String): String {
    val trimmed = raw.trim().trimEnd('/')
    if (trimmed.isEmpty()) return ""
    return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
      trimmed
    } else {
      "http://$trimmed"
    }
  }

  suspend fun fetchTrending(backendUrl: String): Result<List<VideoItem>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val base = normalizeBaseUrl(backendUrl)
        val parsed =
          base.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Invalid backend URL. Open Settings to configure it.")
        val url = parsed.newBuilder().addPathSegment("trending").build()
        val body = executeGet(url.toString())
        parseVideoList(body)
      }
    }

  suspend fun searchVideos(backendUrl: String, query: String): Result<List<VideoItem>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val base = normalizeBaseUrl(backendUrl)
        val parsed =
          base.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Invalid backend URL. Open Settings to configure it.")
        val url =
          parsed
            .newBuilder()
            .addPathSegment("search")
            .addQueryParameter("q", query.trim())
            .build()
        val body = executeGet(url.toString())
        parseVideoList(body)
      }
    }

  suspend fun fetchStream(backendUrl: String, video: VideoItem): Result<StreamInfo> =
    withContext(Dispatchers.IO) {
      runCatching {
        val base = normalizeBaseUrl(backendUrl)
        val parsed =
          base.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Invalid backend URL. Open Settings to configure it.")
        val url =
          parsed
            .newBuilder()
            .addPathSegment("stream")
            .addQueryParameter("url", video.url)
            .build()
        val body = executeGet(url.toString())
        parseStreamInfo(body, video)
      }
    }

  suspend fun testConnection(backendUrl: String): Result<Int> =
    withContext(Dispatchers.IO) {
      runCatching {
        val base = normalizeBaseUrl(backendUrl)
        val parsed =
          base.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Please enter a valid http:// or https:// URL.")
        val trendingUrl = parsed.newBuilder().addPathSegment("trending").build()
        val body = executeGet(trendingUrl.toString())
        parseVideoList(body).size
      }
    }

  private fun executeGet(url: String): String {
    val request =
      Request.Builder()
        .url(url)
        .header("Accept", "application/json")
        .get()
        .build()
    client.newCall(request).execute().use { response ->
      val body = response.body?.string().orEmpty()
      if (!response.isSuccessful) {
        val msg =
          body.takeIf { it.isNotBlank() && it.length < 180 }
            ?: "Server returned HTTP ${response.code}"
        throw IOException(msg)
      }
      return body
    }
  }

  internal fun parseVideoList(rawJson: String): List<VideoItem> {
    if (rawJson.isBlank()) return emptyList()
    val root = json.parseToJsonElement(rawJson)
    val array: JsonArray =
      when (root) {
        is JsonArray -> root
        is JsonObject -> {
          val candidate =
            root["results"]
              ?: root["videos"]
              ?: root["items"]
              ?: root["trending"]
              ?: root["data"]
          when (candidate) {
            is JsonArray -> candidate
            is JsonObject ->
              (candidate["results"] ?: candidate["videos"] ?: candidate["items"])?.jsonArray
                ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
          }
        }
        else -> JsonArray(emptyList())
      }

    return array.mapNotNull { element ->
      val obj = element as? JsonObject ?: return@mapNotNull null
      val rawUrl =
        obj.stringField("url", "video_url", "webpage_url", "link")
          ?: obj.stringField("id")?.let { id ->
            if (id.startsWith("http")) id else "https://www.youtube.com/watch?v=$id"
          }
          ?: return@mapNotNull null
      val title = obj.stringField("title", "name") ?: "Untitled Video"
      val channel =
        obj.stringField("channel", "uploader", "author", "channel_name", "artist")
          ?: "Unknown Channel"
      val thumbnail =
        obj.stringField("thumbnail", "thumb", "thumbnail_url", "poster")
          ?: obj["thumbnails"]
            ?.let { it as? JsonArray }
            ?.firstOrNull()
            ?.let { it as? JsonObject }
            ?.stringField("url")
          ?: ""
      val duration = parseDurationField(obj["duration"] ?: obj["length"] ?: obj["duration_string"])
      val views = obj.stringField("views", "view_count", "views_text")
      VideoItem(
        url = rawUrl,
        title = title,
        channel = channel,
        thumbnail = thumbnail,
        duration = duration,
        views = views,
      )
    }
  }

  internal fun parseStreamInfo(rawJson: String, fallbackVideo: VideoItem): StreamInfo {
    val rootObj = json.parseToJsonElement(rawJson).jsonObject
    val obj = (rootObj["data"] as? JsonObject) ?: rootObj
    val title = obj.stringField("title") ?: fallbackVideo.title
    val thumbnail = obj.stringField("thumbnail", "thumb") ?: fallbackVideo.thumbnail
    val channel =
      obj.stringField("channel", "uploader", "author") ?: fallbackVideo.channel
    val duration =
      parseDurationField(obj["duration"]).ifBlank { fallbackVideo.duration }

    val formatsArray = obj["formats"] as? JsonArray ?: JsonArray(emptyList())
    val formats =
      formatsArray.mapNotNull { el ->
        val fmtObj = el as? JsonObject ?: return@mapNotNull null
        val quality = fmtObj.stringField("quality", "resolution", "format_note", "label") ?: "auto"
        val audioUrl = fmtObj.stringField("audio_url", "audioUrl", "audio")
        val videoUrl = fmtObj.stringField("video_url", "videoUrl", "url", "video")
        if (audioUrl.isNullOrBlank() && videoUrl.isNullOrBlank()) return@mapNotNull null
        StreamFormat(
          quality = quality,
          audioUrl = audioUrl,
          videoUrl = videoUrl,
        )
      }

    return StreamInfo(
      videoUrl = fallbackVideo.url,
      title = title,
      thumbnail = thumbnail,
      channel = channel,
      duration = duration,
      formats = FormatHelper.sortFormats(formats),
    )
  }

  private fun JsonObject.stringField(vararg keys: String): String? {
    for (key in keys) {
      val el = this[key] ?: continue
      if (el is JsonPrimitive) {
        val str = el.contentOrNull?.trim()
        if (!str.isNullOrEmpty() && str != "null") return str
      }
    }
    return null
  }

  private fun parseDurationField(element: JsonElement?): String {
    val prim = element as? JsonPrimitive ?: return ""
    val num = prim.longOrNull
    if (num != null && num >= 0) {
      return FormatHelper.formatDurationFromSeconds(num)
    }
    val raw = prim.contentOrNull?.trim().orEmpty()
    if (raw.isEmpty() || raw == "null") return ""
    val asLong = raw.toLongOrNull()
    return if (asLong != null) FormatHelper.formatDurationFromSeconds(asLong) else raw
  }
}
