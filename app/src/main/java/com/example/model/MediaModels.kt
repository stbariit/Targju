package com.example.model

import kotlinx.serialization.Serializable

@Serializable
data class VideoItem(
  val url: String,
  val title: String,
  val channel: String,
  val thumbnail: String,
  val duration: String,
  val views: String? = null,
)

@Serializable
data class StreamFormat(
  val quality: String,
  val audioUrl: String? = null,
  val videoUrl: String? = null,
)

@Serializable
data class StreamInfo(
  val videoUrl: String,
  val title: String,
  val thumbnail: String,
  val channel: String,
  val duration: String,
  val formats: List<StreamFormat>,
)

data class QueueItem(
  val video: VideoItem,
  val streamInfo: StreamInfo? = null,
  val selectedQuality: String = "720p",
)

enum class ThemeMode(val label: String) {
  DARK("Dark"),
  LIGHT("Light"),
  SYSTEM("System"),
}

enum class SleepTimerOption(val minutes: Int, val label: String) {
  OFF(0, "Off"),
  MIN_15(15, "15 min"),
  MIN_30(30, "30 min"),
  MIN_45(45, "45 min"),
  MIN_60(60, "60 min"),
}

data class PlaylistWithCount(
  val id: Long,
  val name: String,
  val createdAt: Long,
  val itemCount: Int,
  val coverThumbnail: String?,
)

data class PlaylistTrack(
  val entryId: Long,
  val playlistId: Long,
  val video: VideoItem,
  val addedAt: Long,
)

object FormatHelper {
  private val qualityOrder = listOf("1080p", "720p", "480p", "360p", "240p", "144p")

  fun sortFormats(formats: List<StreamFormat>): List<StreamFormat> {
    return formats.sortedByDescending { fmt ->
      val normalized = fmt.quality.lowercase().trim()
      val digits = Regex("(\\d+)").find(normalized)?.groupValues?.getOrNull(1)?.toIntOrNull()
      digits ?: -1
    }
  }

  fun pickBestFormat(
    formats: List<StreamFormat>,
    preferredQuality: String,
  ): StreamFormat? {
    if (formats.isEmpty()) return null
    val exact = formats.firstOrNull { it.quality.equals(preferredQuality, ignoreCase = true) }
    if (exact != null) return exact

    val prefNum = Regex("(\\d+)").find(preferredQuality)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 720
    val videoFormats = formats.filter { !it.videoUrl.isNullOrBlank() }
    val candidates = videoFormats.ifEmpty { formats }
    return candidates.minByOrNull { fmt ->
      val num = Regex("(\\d+)").find(fmt.quality)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
      kotlin.math.abs(num - prefNum)
    } ?: candidates.first()
  }

  fun pickAudioFormat(formats: List<StreamFormat>): StreamFormat? {
    return formats.firstOrNull { !it.audioUrl.isNullOrBlank() }
      ?: formats.firstOrNull { !it.videoUrl.isNullOrBlank() }
  }

  fun formatDurationFromSeconds(totalSeconds: Long): String {
    if (totalSeconds <= 0L) return "0:00"
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
      String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
      String.format("%d:%02d", minutes, seconds)
    }
  }

  fun formatMillis(ms: Long): String {
    if (ms <= 0L) return "0:00"
    return formatDurationFromSeconds(ms / 1000L)
  }

  val standardQualities: List<String> = qualityOrder
}
