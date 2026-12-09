package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn as AndroidOptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.model.FormatHelper
import com.example.model.SleepTimerOption
import com.example.model.VideoItem
import com.example.player.PlayerUiState
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
  playerState: PlayerUiState,
  mediaController: MediaController?,
  isFullscreen: Boolean,
  isFavorite: Boolean,
  onCollapse: () -> Unit,
  onToggleFullscreen: (Boolean) -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSeekBy: (Long) -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onToggleAudioOnly: () -> Unit,
  onSelectQuality: (String) -> Unit,
  onSelectSpeed: (Float) -> Unit,
  onSelectSleepTimer: (SleepTimerOption) -> Unit,
  onToggleAutoplay: () -> Unit,
  onToggleFavorite: (VideoItem) -> Unit,
  onAddToPlaylist: (VideoItem) -> Unit,
  onOpenQueue: () -> Unit,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val activeVideo = playerState.activeVideo

  var showQualitySheet by remember { mutableStateOf(false) }
  var showSpeedSheet by remember { mutableStateOf(false) }
  var showSleepSheet by remember { mutableStateOf(false) }
  var controlsVisible by remember { mutableStateOf(true) }

  // Back gesture exits fullscreen first, otherwise collapses player
  BackHandler {
    if (isFullscreen) {
      onToggleFullscreen(false)
    } else {
      onCollapse()
    }
  }

  // Handle orientation & system bars for fullscreen video mode
  DisposableEffect(isFullscreen) {
    val activity = context as? Activity
    if (activity != null) {
      val window = activity.window
      val controller = WindowCompat.getInsetsController(window, window.decorView)
      if (isFullscreen) {
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        controller.systemBarsBehavior =
          WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
      } else {
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        controller.show(WindowInsetsCompat.Type.systemBars())
      }
    }
    onDispose {
      val act = context as? Activity
      if (act != null && isFullscreen) {
        act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        WindowCompat.getInsetsController(act.window, act.window.decorView)
          .show(WindowInsetsCompat.Type.systemBars())
      }
    }
  }

  // Auto-hide fullscreen overlay controls after 3.5s when playing
  LaunchedEffect(isFullscreen, controlsVisible, playerState.isPlaying) {
    if (isFullscreen && controlsVisible && playerState.isPlaying) {
      delay(3500L)
      controlsVisible = false
    }
  }

  if (isFullscreen) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color.Black)
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
          ) {
            controlsVisible = !controlsVisible
          },
    ) {
      if (!playerState.isAudioOnly) {
        VideoSurfaceView(
          mediaController = mediaController,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        AudioOnlyStage(
          title = activeVideo?.title.orEmpty(),
          thumbnail = playerState.currentStream?.thumbnail ?: activeVideo?.thumbnail.orEmpty(),
          isPlaying = playerState.isPlaying,
          modifier = Modifier.fillMaxSize(),
        )
      }

      AnimatedVisibility(
        visible = controlsVisible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .background(Color.Black.copy(alpha = 0.45f))
              .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = playerState.currentStream?.title ?: activeVideo?.title.orEmpty(),
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color.White.copy(alpha = 0.16f),
              modifier =
                Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { showQualitySheet = true },
            ) {
              Text(
                text = if (playerState.isAudioOnly) "AUDIO" else playerState.selectedQuality,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
              onClick = { onToggleFullscreen(false) },
              modifier = Modifier.testTag("player_exit_fullscreen"),
            ) {
              Icon(
                imageVector = Icons.Rounded.FullscreenExit,
                contentDescription = "Exit fullscreen",
                tint = Color.White,
              )
            }
          }

          Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(onClick = { onSeekBy(-10_000L) }) {
              Icon(
                Icons.Rounded.Replay10,
                contentDescription = "Rewind 10 seconds",
                tint = Color.White,
                modifier = Modifier.size(34.dp),
              )
            }
            FilledIconButton(
              onClick = onTogglePlayPause,
              modifier = Modifier.size(64.dp),
              colors =
                IconButtonDefaults.filledIconButtonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
              Icon(
                imageVector =
                  if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                modifier = Modifier.size(34.dp),
              )
            }
            IconButton(onClick = { onSeekBy(10_000L) }) {
              Icon(
                Icons.Rounded.Forward10,
                contentDescription = "Forward 10 seconds",
                tint = Color.White,
                modifier = Modifier.size(34.dp),
              )
            }
          }

          PlayerSeekBar(
            positionMs = playerState.currentPositionMs,
            durationMs = playerState.durationMs,
            onSeekTo = onSeekTo,
            lightText = true,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
          )
        }
      }
    }
  } else {
    Surface(
      modifier = modifier.fillMaxSize().testTag("full_player_screen"),
      color = MaterialTheme.colorScheme.background,
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState()),
      ) {
        // Top Bar
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onCollapse,
            modifier = Modifier.testTag("player_collapse_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.ExpandMore,
              contentDescription = "Minimize player",
            )
          }
          Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = if (playerState.isAudioOnly) "AUDIO STREAM" else "NOW PLAYING",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = activeVideo?.channel.orEmpty(),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          IconButton(
            onClick = onOpenQueue,
            modifier = Modifier.testTag("player_queue_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
              contentDescription = "Open queue",
            )
          }
        }

        // Video Viewport OR Audio-Only Cover Stage
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp)
              .aspectRatio(16f / 9f)
              .clip(MaterialTheme.shapes.large)
              .background(Color.Black),
          contentAlignment = Alignment.Center,
        ) {
          if (playerState.isAudioOnly) {
            AudioOnlyStage(
              title = activeVideo?.title.orEmpty(),
              thumbnail = playerState.currentStream?.thumbnail ?: activeVideo?.thumbnail.orEmpty(),
              isPlaying = playerState.isPlaying,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            VideoSurfaceView(
              mediaController = mediaController,
              modifier = Modifier.fillMaxSize(),
            )
          }

          if (playerState.isLoadingStream || playerState.isBuffering) {
            Box(
              modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
          }

          if (playerState.playerError != null) {
            Column(
              modifier =
                Modifier
                  .fillMaxSize()
                  .background(Color.Black.copy(alpha = 0.78f))
                  .padding(16.dp),
              verticalArrangement = Arrangement.Center,
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = playerState.playerError,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(modifier = Modifier.height(10.dp))
              Button(onClick = onRetry) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Retry")
              }
            }
          }

          // Top-right Fullscreen & Quality badge overlay
          Row(
            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color.Black.copy(alpha = 0.72f),
              modifier =
                Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .clickable(enabled = playerState.currentStream != null) {
                    showQualitySheet = true
                  }
                  .testTag("player_quality_badge"),
            ) {
              Text(
                text = if (playerState.isAudioOnly) "AUDIO" else playerState.selectedQuality,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
              )
            }

            if (!playerState.isAudioOnly) {
              Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.72f),
                modifier =
                  Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { onToggleFullscreen(true) }
                    .testTag("player_fullscreen_button"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.Fullscreen,
                    contentDescription = "Fullscreen",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Title & Favorite / Playlist quick actions
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = playerState.currentStream?.title ?: activeVideo?.title.orEmpty(),
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onBackground,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = playerState.currentStream?.channel ?: activeVideo?.channel.orEmpty(),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          if (activeVideo != null) {
            IconButton(
              onClick = { onToggleFavorite(activeVideo) },
              modifier = Modifier.testTag("player_favorite_button"),
            ) {
              Icon(
                imageVector =
                  if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                tint =
                  if (isFavorite) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
              onClick = { onAddToPlaylist(activeVideo) },
              modifier = Modifier.testTag("player_add_playlist_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                contentDescription = "Add to playlist",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Seekbar
        PlayerSeekBar(
          positionMs = playerState.currentPositionMs,
          durationMs = playerState.durationMs,
          onSeekTo = onSeekTo,
          lightText = false,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Main Transport Controls
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onPrevious,
            enabled = playerState.hasPrevious || playerState.currentPositionMs > 3000L,
            modifier = Modifier.size(48.dp).testTag("player_prev_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.SkipPrevious,
              contentDescription = "Previous",
              modifier = Modifier.size(30.dp),
            )
          }

          FilledTonalIconButton(
            onClick = { onSeekBy(-10_000L) },
            modifier = Modifier.size(48.dp).testTag("player_rew10_button"),
          ) {
            Icon(Icons.Rounded.Replay10, contentDescription = "Rewind 10 seconds")
          }

          FilledIconButton(
            onClick = onTogglePlayPause,
            modifier = Modifier.size(68.dp).testTag("player_play_pause_button"),
            colors =
              IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
          ) {
            Icon(
              imageVector =
                if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (playerState.isPlaying) "Pause" else "Play",
              modifier = Modifier.size(34.dp),
            )
          }

          FilledTonalIconButton(
            onClick = { onSeekBy(10_000L) },
            modifier = Modifier.size(48.dp).testTag("player_fwd10_button"),
          ) {
            Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10 seconds")
          }

          IconButton(
            onClick = onNext,
            enabled = playerState.hasNext,
            modifier = Modifier.size(48.dp).testTag("player_next_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.SkipNext,
              contentDescription = "Next",
              modifier = Modifier.size(30.dp),
            )
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Feature Control Chips (Audio-Only, Quality, Speed, Sleep Timer)
        FlowRow(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = playerState.isAudioOnly,
            onClick = onToggleAudioOnly,
            label = { Text(if (playerState.isAudioOnly) "Audio Only" else "Video Mode") },
            leadingIcon = {
              Icon(
                imageVector =
                  if (playerState.isAudioOnly) Icons.Rounded.Headphones else Icons.Rounded.Videocam,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            },
            modifier = Modifier.testTag("player_audio_only_toggle"),
          )

          FilterChip(
            selected = false,
            onClick = { showQualitySheet = true },
            enabled = playerState.currentStream != null,
            label = { Text("Quality: ${playerState.selectedQuality}") },
            leadingIcon = {
              Icon(
                Icons.Rounded.HighQuality,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            },
            modifier = Modifier.testTag("player_quality_chip"),
          )

          FilterChip(
            selected = playerState.playbackSpeed != 1.0f,
            onClick = { showSpeedSheet = true },
            label = { Text("${playerState.playbackSpeed}x") },
            leadingIcon = {
              Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            modifier = Modifier.testTag("player_speed_chip"),
          )

          FilterChip(
            selected = playerState.sleepTimerOption != SleepTimerOption.OFF,
            onClick = { showSleepSheet = true },
            label = {
              Text(
                if (playerState.sleepTimerRemainingSeconds > 0L)
                  FormatHelper.formatDurationFromSeconds(playerState.sleepTimerRemainingSeconds)
                else "Sleep"
              )
            },
            leadingIcon = {
              Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            modifier = Modifier.testTag("player_sleep_chip"),
          )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Autoplay & Up Next Card
        Surface(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Autoplay Next",
                  style = MaterialTheme.typography.titleSmall,
                )
                Text(
                  text = "Lock-screen & screen-off audio stay active",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = playerState.autoplayEnabled,
                onCheckedChange = { onToggleAutoplay() },
              )
            }

            val nextItem = playerState.queue.getOrNull(playerState.currentIndex + 1)
            if (nextItem != null) {
              Spacer(modifier = Modifier.height(10.dp))
              Surface(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .clickable(onClick = onNext),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainer,
              ) {
                Row(
                  modifier = Modifier.padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "UP NEXT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Text(
                    text = nextItem.video.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Play next",
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(28.dp))
      }
    }
  }

  // Quality Selector Sheet
  if (showQualitySheet) {
    val formats = playerState.currentStream?.formats.orEmpty()
    ModalBottomSheet(
      onDismissRequest = { showQualitySheet = false },
      containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text("Video Quality", style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(12.dp))
        if (formats.isEmpty()) {
          Text(
            text = "No selectable quality formats available.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          formats.forEach { fmt ->
            val selected =
              fmt.quality.equals(playerState.selectedQuality, ignoreCase = true) &&
                !playerState.isAudioOnly
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(MaterialTheme.shapes.small)
                  .clickable {
                    if (playerState.isAudioOnly) onToggleAudioOnly()
                    onSelectQuality(fmt.quality)
                    showQualitySheet = false
                  }
                  .padding(horizontal = 12.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = fmt.quality,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color =
                  if (selected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              if (selected) {
                Icon(
                  Icons.Rounded.Check,
                  contentDescription = "Selected",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }

  // Playback Speed Sheet
  if (showSpeedSheet) {
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    ModalBottomSheet(
      onDismissRequest = { showSpeedSheet = false },
      containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text("Playback Speed", style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(12.dp))
        speeds.forEach { speed ->
          val selected = playerState.playbackSpeed == speed
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable {
                  onSelectSpeed(speed)
                  showSpeedSheet = false
                }
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = if (speed == 1.0f) "1.0x (Normal)" else "${speed}x",
              style = MaterialTheme.typography.titleMedium,
              color =
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            if (selected) {
              Icon(
                Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }

  // Sleep Timer Sheet
  if (showSleepSheet) {
    ModalBottomSheet(
      onDismissRequest = { showSleepSheet = false },
      containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text("Sleep Timer", style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "Automatically pause playback after a set time",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        SleepTimerOption.entries.forEach { option ->
          val selected = playerState.sleepTimerOption == option
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable {
                  onSelectSleepTimer(option)
                  showSleepSheet = false
                }
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = option.label,
              style = MaterialTheme.typography.titleMedium,
              color =
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            if (selected) {
              Icon(
                Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}

@AndroidOptIn(UnstableApi::class)
@Composable
private fun VideoSurfaceView(
  mediaController: MediaController?,
  modifier: Modifier = Modifier,
) {
  AndroidView(
    factory = { ctx ->
      PlayerView(ctx).apply {
        useController = false
        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        layoutParams =
          ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          )
        player = mediaController
      }
    },
    update = { view ->
      if (view.player !== mediaController) {
        view.player = mediaController
      }
    },
    onRelease = { view -> view.player = null },
    modifier = modifier,
  )
}

@Composable
private fun AudioOnlyStage(
  title: String,
  thumbnail: String,
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "audioPulse")
  val pulseScale by
    infiniteTransition.animateFloat(
      initialValue = 0.96f,
      targetValue = if (isPlaying) 1.06f else 0.96f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(1400),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulseScale",
    )

  Box(modifier = modifier, contentAlignment = Alignment.Center) {
    Image(
      painter = painterResource(id = R.drawable.img_audio_cover),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(
            Brush.radialGradient(
              colors =
                listOf(
                  MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                  Color.Black.copy(alpha = 0.72f),
                )
            )
          ),
    )

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier =
          Modifier
            .size(116.dp)
            .scale(pulseScale)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
      ) {
        if (thumbnail.isNotBlank()) {
          AsyncImage(
            model = thumbnail,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Icon(
            imageVector = Icons.Rounded.Headphones,
            contentDescription = "Audio mode",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
          )
        }
      }
      Spacer(modifier = Modifier.height(10.dp))
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Icon(
            Icons.Rounded.Headphones,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = "AUDIO ONLY",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
          )
        }
      }
    }
  }
}

@Composable
private fun PlayerSeekBar(
  positionMs: Long,
  durationMs: Long,
  onSeekTo: (Long) -> Unit,
  lightText: Boolean,
  modifier: Modifier = Modifier,
) {
  var isDragging by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(0f) }

  val currentFraction =
    if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
  val displayFraction = if (isDragging) dragFraction else currentFraction
  val displayMs = if (isDragging) (dragFraction * durationMs).toLong() else positionMs

  Column(modifier = modifier) {
    Slider(
      value = displayFraction,
      onValueChange = {
        isDragging = true
        dragFraction = it
      },
      onValueChangeFinished = {
        isDragging = false
        onSeekTo((dragFraction * durationMs).toLong())
      },
      colors =
        SliderDefaults.colors(
          thumbColor = MaterialTheme.colorScheme.primary,
          activeTrackColor = MaterialTheme.colorScheme.primary,
          inactiveTrackColor =
            if (lightText) Color.White.copy(alpha = 0.3f)
            else MaterialTheme.colorScheme.surfaceContainerHighest,
        ),
      modifier = Modifier.fillMaxWidth().testTag("player_seek_slider"),
    )
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = FormatHelper.formatMillis(displayMs),
        style = MaterialTheme.typography.labelMedium,
        color = if (lightText) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = FormatHelper.formatMillis(durationMs),
        style = MaterialTheme.typography.labelMedium,
        color = if (lightText) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
