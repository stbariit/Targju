package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.model.PlaylistTrack
import com.example.model.PlaylistWithCount
import com.example.model.VideoItem
import com.example.ui.components.EmptyIllustrationCard
import kotlinx.coroutines.flow.Flow

@Composable
fun LibraryScreen(
  playlists: List<PlaylistWithCount>,
  favorites: List<VideoItem>,
  history: List<VideoItem>,
  observePlaylistTracks: (Long) -> Flow<List<PlaylistTrack>>,
  onPlayVideo: (VideoItem) -> Unit,
  onPlayAll: (List<VideoItem>, Int) -> Unit,
  onCreatePlaylist: (String) -> Unit,
  onDeletePlaylist: (Long) -> Unit,
  onRemoveFromPlaylist: (Long) -> Unit,
  onToggleFavorite: (VideoItem) -> Unit,
  onRemoveHistoryItem: (String) -> Unit,
  onClearHistory: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  var openedPlaylist by remember { mutableStateOf<PlaylistWithCount?>(null) }
  var showCreateDialog by remember { mutableStateOf(false) }

  if (openedPlaylist != null) {
    val activePlaylist = openedPlaylist!!
    BackHandler { openedPlaylist = null }
    val tracks by
      observePlaylistTracks(activePlaylist.id).collectAsStateWithLifecycle(initialValue = emptyList())

    Column(modifier = modifier.fillMaxSize()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = { openedPlaylist = null }) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to playlists")
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = activePlaylist.name,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${tracks.size} tracks",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (tracks.isNotEmpty()) {
          Button(
            onClick = { onPlayAll(tracks.map { it.video }, 0) },
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Play All")
          }
        }
      }

      if (tracks.isEmpty()) {
        EmptyIllustrationCard(
          title = "Playlist is Empty",
          subtitle = "Add videos to \"${activePlaylist.name}\" from Discover or the player.",
        )
      } else {
        LazyColumn(
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          itemsIndexed(tracks, key = { _, item -> item.entryId }) { index, track ->
            CompactTrackRow(
              video = track.video,
              onClick = { onPlayAll(tracks.map { it.video }, index) },
              trailingIcon = {
                IconButton(onClick = { onRemoveFromPlaylist(track.entryId) }) {
                  Icon(
                    Icons.Rounded.Delete,
                    contentDescription = "Remove from playlist",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              },
            )
          }
        }
      }
    }
    return
  }

  Column(modifier = modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Your Library",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.weight(1f),
      )
      if (selectedTab == 0) {
        Button(
          onClick = { showCreateDialog = true },
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          modifier = Modifier.testTag("library_new_playlist_button"),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("New")
        }
      } else if (selectedTab == 1 && favorites.isNotEmpty()) {
        Button(
          onClick = { onPlayAll(favorites, 0) },
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
          Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Play All")
        }
      } else if (selectedTab == 2 && history.isNotEmpty()) {
        TextButton(
          onClick = onClearHistory,
          modifier = Modifier.testTag("library_clear_history_button"),
        ) {
          Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Clear")
        }
      }
    }

    val tabs = listOf("Playlists", "Favorites", "History")
    SingleChoiceSegmentedButtonRow(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
      tabs.forEachIndexed { index, label ->
        SegmentedButton(
          selected = selectedTab == index,
          onClick = { selectedTab = index },
          shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
          modifier = Modifier.testTag("library_tab_$label"),
        ) {
          Text(label)
        }
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    when (selectedTab) {
      0 -> {
        if (playlists.isEmpty()) {
          EmptyIllustrationCard(
            title = "No Playlists Yet",
            subtitle = "Create custom playlists to organize music mixes and watch-later videos.",
            actionLabel = "Create Playlist",
            onAction = { showCreateDialog = true },
          )
        } else {
          LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(playlists, key = { it.id }) { playlist ->
              Surface(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { openedPlaylist = playlist },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(
                    modifier =
                      Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (!playlist.coverThumbnail.isNullOrBlank()) {
                      AsyncImage(
                        model = playlist.coverThumbnail,
                        contentDescription = playlist.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                      )
                    } else {
                      Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp),
                      )
                    }
                  }
                  Spacer(modifier = Modifier.width(12.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = playlist.name,
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                      text = "${playlist.itemCount} videos",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  IconButton(onClick = { onDeletePlaylist(playlist.id) }) {
                    Icon(
                      Icons.Rounded.Delete,
                      contentDescription = "Delete playlist",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }

      1 -> {
        if (favorites.isEmpty()) {
          EmptyIllustrationCard(
            title = "No Favorites Saved",
            subtitle = "Tap the heart icon on any video to save it locally for quick access.",
          )
        } else {
          LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(favorites, key = { it.url }) { video ->
              CompactTrackRow(
                video = video,
                onClick = { onPlayVideo(video) },
                trailingIcon = {
                  IconButton(onClick = { onToggleFavorite(video) }) {
                    Icon(
                      Icons.Rounded.Favorite,
                      contentDescription = "Remove favorite",
                      tint = MaterialTheme.colorScheme.primary,
                    )
                  }
                },
              )
            }
          }
        }
      }

      2 -> {
        if (history.isEmpty()) {
          EmptyIllustrationCard(
            title = "No Watch History",
            subtitle = "Videos and audio tracks you play will appear here automatically.",
          )
        } else {
          LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(history, key = { it.url }) { video ->
              CompactTrackRow(
                video = video,
                onClick = { onPlayVideo(video) },
                trailingIcon = {
                  IconButton(onClick = { onRemoveHistoryItem(video.url) }) {
                    Icon(
                      Icons.Rounded.Delete,
                      contentDescription = "Remove from history",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                },
              )
            }
          }
        }
      }
    }
  }

  if (showCreateDialog) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showCreateDialog = false },
      title = { Text("Create Playlist") },
      text = {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Playlist name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("create_playlist_dialog_input"),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            if (name.isNotBlank()) {
              onCreatePlaylist(name.trim())
              showCreateDialog = false
            }
          },
          enabled = name.isNotBlank(),
        ) {
          Text("Create")
        }
      },
      dismissButton = {
        TextButton(onClick = { showCreateDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }
}

@Composable
private fun CompactTrackRow(
  video: VideoItem,
  onClick: () -> Unit,
  trailingIcon: @Composable () -> Unit,
) {
  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .clickable(onClick = onClick),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier
            .width(92.dp)
            .height(54.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
      ) {
        if (video.thumbnail.isNotBlank()) {
          AsyncImage(
            model = video.thumbnail,
            contentDescription = video.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        if (video.duration.isNotBlank()) {
          Surface(
            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
            shape = RoundedCornerShape(4.dp),
            color = MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
          ) {
            Text(
              text = video.duration,
              style = MaterialTheme.typography.labelSmall,
              modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
          }
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = video.title,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = video.channel,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      trailingIcon()
    }
  }
}
