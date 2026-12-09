package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.VideoItem

@Entity(tableName = "history")
data class HistoryEntity(
  @PrimaryKey val url: String,
  val title: String,
  val channel: String,
  val thumbnail: String,
  val duration: String,
  val views: String?,
  val playedAt: Long = System.currentTimeMillis(),
) {
  fun toVideoItem(): VideoItem =
    VideoItem(
      url = url,
      title = title,
      channel = channel,
      thumbnail = thumbnail,
      duration = duration,
      views = views,
    )
}

@Entity(tableName = "favorites")
data class FavoriteEntity(
  @PrimaryKey val url: String,
  val title: String,
  val channel: String,
  val thumbnail: String,
  val duration: String,
  val views: String?,
  val addedAt: Long = System.currentTimeMillis(),
) {
  fun toVideoItem(): VideoItem =
    VideoItem(
      url = url,
      title = title,
      channel = channel,
      thumbnail = thumbnail,
      duration = duration,
      views = views,
    )
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "playlist_items",
  foreignKeys =
    [
      ForeignKey(
        entity = PlaylistEntity::class,
        parentColumns = ["id"],
        childColumns = ["playlistId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index("playlistId")],
)
data class PlaylistItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val playlistId: Long,
  val url: String,
  val title: String,
  val channel: String,
  val thumbnail: String,
  val duration: String,
  val views: String?,
  val addedAt: Long = System.currentTimeMillis(),
) {
  fun toVideoItem(): VideoItem =
    VideoItem(
      url = url,
      title = title,
      channel = channel,
      thumbnail = thumbnail,
      duration = duration,
      views = views,
    )
}
