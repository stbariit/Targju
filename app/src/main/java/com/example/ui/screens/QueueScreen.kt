package com.example.ui.screens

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.player.PlayerUiState
import com.example.ui.components.EmptyIllustrationCard

@Composable
fun QueueScreen(
  playerState: PlayerUiState,
  onPlayIndex: (Int) -> Unit,
  onRemoveIndex: (Int) -> Unit,
  onClearQueue: () -> Unit,
  onToggleAutoplay: () -> Unit,
  onPlayPrevious: () -> Unit,
  onPlayNext: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxSize()) {
    // Header
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Playback Queue",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "${playerState.queue.size} items in queue",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (playerState.queue.isNotEmpty()) {
        IconButton(
          onClick = onPlayPrevious,
          enabled = playerState.hasPrevious,
          modifier = Modifier.testTag("queue_prev_button"),
        ) {
          Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track")
        }
        IconButton(
          onClick = onPlayNext,
          enabled = playerState.hasNext,
          modifier = Modifier.testTag("queue_next_button"),
        ) {
          Icon(Icons.Rounded.SkipNext, contentDescription = "Next track")
        }
        TextButton(
          onClick = onClearQueue,
          modifier = Modifier.testTag("queue_clear_button"),
        ) {
          Icon(
            Icons.Rounded.DeleteSweep,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("Clear")
        }
      }
    }

    // Autoplay toggle strip
    Surface(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      shape = MaterialTheme.shapes.medium,
      color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Autoplay Next",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Automatically advance through the queue",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = playerState.autoplayEnabled,
          onCheckedChange = { onToggleAutoplay() },
          modifier = Modifier.testTag("queue_autoplay_switch"),
        )
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    if (playerState.queue.isEmpty()) {
      EmptyIllustrationCard(
        title = "Your Queue is Empty",
        subtitle = "Tap any video or use its menu to queue tracks for continuous playback.",
      )
    } else {
      LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize().testTag("queue_list"),
      ) {
        itemsIndexed(
          items = playerState.queue,
          key = { index, item -> "${index}_${item.video.url}" },
        ) { index, item ->
          val isCurrent = index == playerState.currentIndex
          Surface(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable { onPlayIndex(index) },
            shape = MaterialTheme.shapes.medium,
            color =
              if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
              else MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = if (isCurrent) 4.dp else 0.dp,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier
                    .width(86.dp)
                    .height(50.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
              ) {
                if (item.video.thumbnail.isNotBlank()) {
                  AsyncImage(
                    model = item.video.thumbnail,
                    contentDescription = item.video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                }
                if (isCurrent) {
                  Box(
                    modifier =
                      Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.GraphicEq,
                      contentDescription = "Now playing",
                      tint = MaterialTheme.colorScheme.onPrimary,
                    )
                  }
                }
              }

              Spacer(modifier = Modifier.width(12.dp))

              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = item.video.title,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                  color =
                    if (isCurrent) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = "${item.video.channel}${if (item.video.duration.isNotBlank()) " • ${item.video.duration}" else ""}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              IconButton(
                onClick = { onRemoveIndex(index) },
                modifier = Modifier.testTag("queue_remove_$index"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = "Remove from queue",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}
