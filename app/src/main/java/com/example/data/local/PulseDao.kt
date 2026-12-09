package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class PlaylistSummaryRow(
  val id: Long,
  val name: String,
  val createdAt: Long,
  val itemCount: Int,
  val coverThumbnail: String?,
)

@Dao
interface PulseDao {
  // History
  @Query("SELECT * FROM history ORDER BY playedAt DESC LIMIT 100")
  fun observeHistory(): Flow<List<HistoryEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertHistory(item: HistoryEntity)

  @Query("DELETE FROM history WHERE url = :url")
  suspend fun deleteHistoryItem(url: String)

  @Query("DELETE FROM history")
  suspend fun clearHistory()

  // Favorites
  @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
  fun observeFavorites(): Flow<List<FavoriteEntity>>

  @Query("SELECT url FROM favorites")
  fun observeFavoriteUrls(): Flow<List<String>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertFavorite(item: FavoriteEntity)

  @Query("DELETE FROM favorites WHERE url = :url")
  suspend fun deleteFavorite(url: String)

  @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE url = :url)")
  suspend fun isFavorite(url: String): Boolean

  // Playlists
  @Query(
    """
    SELECT p.id, p.name, p.createdAt,
      (SELECT COUNT(*) FROM playlist_items pi WHERE pi.playlistId = p.id) AS itemCount,
      (SELECT pi2.thumbnail FROM playlist_items pi2 WHERE pi2.playlistId = p.id ORDER BY pi2.addedAt DESC LIMIT 1) AS coverThumbnail
    FROM playlists p
    ORDER BY p.createdAt DESC
    """
  )
  fun observePlaylists(): Flow<List<PlaylistSummaryRow>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPlaylist(playlist: PlaylistEntity): Long

  @Query("UPDATE playlists SET name = :name WHERE id = :id")
  suspend fun renamePlaylist(id: Long, name: String)

  @Query("DELETE FROM playlists WHERE id = :id")
  suspend fun deletePlaylist(id: Long)

  @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY addedAt ASC")
  fun observePlaylistItems(playlistId: Long): Flow<List<PlaylistItemEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPlaylistItem(item: PlaylistItemEntity)

  @Query("DELETE FROM playlist_items WHERE id = :entryId")
  suspend fun deletePlaylistItem(entryId: Long)

  @Query("SELECT EXISTS(SELECT 1 FROM playlist_items WHERE playlistId = :playlistId AND url = :url)")
  suspend fun isInPlaylist(playlistId: Long, url: String): Boolean
}
