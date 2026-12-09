package com.example.data.local

import com.example.model.PlaylistTrack
import com.example.model.PlaylistWithCount
import com.example.model.VideoItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LibraryRepository(private val dao: PulseDao) {
  val history: Flow<List<VideoItem>> =
    dao.observeHistory().map { list -> list.map { it.toVideoItem() } }

  val favorites: Flow<List<VideoItem>> =
    dao.observeFavorites().map { list -> list.map { it.toVideoItem() } }

  val favoriteUrls: Flow<Set<String>> =
    dao.observeFavoriteUrls().map { it.toSet() }

  val playlists: Flow<List<PlaylistWithCount>> =
    dao.observePlaylists().map { rows ->
      rows.map {
        PlaylistWithCount(
          id = it.id,
          name = it.name,
          createdAt = it.createdAt,
          itemCount = it.itemCount,
          coverThumbnail = it.coverThumbnail,
        )
      }
    }

  suspend fun recordHistory(video: VideoItem) {
    dao.upsertHistory(
      HistoryEntity(
        url = video.url,
        title = video.title,
        channel = video.channel,
        thumbnail = video.thumbnail,
        duration = video.duration,
        views = video.views,
        playedAt = System.currentTimeMillis(),
      )
    )
  }

  suspend fun removeHistoryItem(url: String) = dao.deleteHistoryItem(url)

  suspend fun clearHistory() = dao.clearHistory()

  suspend fun toggleFavorite(video: VideoItem): Boolean {
    val currentlyFav = dao.isFavorite(video.url)
    if (currentlyFav) {
      dao.deleteFavorite(video.url)
      return false
    } else {
      dao.insertFavorite(
        FavoriteEntity(
          url = video.url,
          title = video.title,
          channel = video.channel,
          thumbnail = video.thumbnail,
          duration = video.duration,
          views = video.views,
          addedAt = System.currentTimeMillis(),
        )
      )
      return true
    }
  }

  suspend fun createPlaylist(name: String): Long {
    val clean = name.trim()
    if (clean.isEmpty()) return -1L
    return dao.insertPlaylist(PlaylistEntity(name = clean))
  }

  suspend fun renamePlaylist(id: Long, name: String) {
    val clean = name.trim()
    if (clean.isNotEmpty()) dao.renamePlaylist(id, clean)
  }

  suspend fun deletePlaylist(id: Long) = dao.deletePlaylist(id)

  fun observePlaylistTracks(playlistId: Long): Flow<List<PlaylistTrack>> =
    dao.observePlaylistItems(playlistId).map { list ->
      list.map {
        PlaylistTrack(
          entryId = it.id,
          playlistId = it.playlistId,
          video = it.toVideoItem(),
          addedAt = it.addedAt,
        )
      }
    }

  suspend fun addToPlaylist(playlistId: Long, video: VideoItem): Boolean {
    if (dao.isInPlaylist(playlistId, video.url)) return false
    dao.insertPlaylistItem(
      PlaylistItemEntity(
        playlistId = playlistId,
        url = video.url,
        title = video.title,
        channel = video.channel,
        thumbnail = video.thumbnail,
        duration = video.duration,
        views = video.views,
      )
    )
    return true
  }

  suspend fun removeFromPlaylist(entryId: Long) = dao.deletePlaylistItem(entryId)
}
