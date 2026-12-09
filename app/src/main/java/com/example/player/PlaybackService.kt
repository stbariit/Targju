package com.example.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.R
import com.example.di.AppContainer
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

  private var mediaSession: MediaSession? = null
  private lateinit var exoPlayer: ExoPlayer

  override fun onCreate() {
    super.onCreate()
    ensureNotificationChannel()

    val controller = AppContainer.get(this).playbackController

    val httpFactory =
      DefaultHttpDataSource.Factory()
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(30_000)
        .setUserAgent("PulseStream/1.0 (Android)")

    val defaultSourceFactory = DefaultMediaSourceFactory(this).setDataSourceFactory(httpFactory)

    val mergingFactory =
      object : MediaSource.Factory {
        override fun setDrmSessionManagerProvider(
          drmSessionManagerProvider:
            androidx.media3.exoplayer.drm.DrmSessionManagerProvider,
        ): MediaSource.Factory {
          defaultSourceFactory.setDrmSessionManagerProvider(drmSessionManagerProvider)
          return this
        }

        override fun setLoadErrorHandlingPolicy(
          loadErrorHandlingPolicy: androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy,
        ): MediaSource.Factory {
          defaultSourceFactory.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
          return this
        }

        override fun getSupportedTypes(): IntArray = defaultSourceFactory.supportedTypes

        override fun createMediaSource(mediaItem: MediaItem): MediaSource {
          val extras = mediaItem.mediaMetadata.extras
          val videoUrl = extras?.getString(EXTRA_VIDEO_URL)
          val audioUrl = extras?.getString(EXTRA_AUDIO_URL)
          val audioOnly = extras?.getBoolean(EXTRA_AUDIO_ONLY, false) ?: false

          if (
            !audioOnly &&
              !videoUrl.isNullOrBlank() &&
              !audioUrl.isNullOrBlank() &&
              videoUrl != audioUrl
          ) {
            val videoSource =
              defaultSourceFactory.createMediaSource(MediaItem.fromUri(videoUrl))
            val audioSource =
              defaultSourceFactory.createMediaSource(MediaItem.fromUri(audioUrl))
            return MergingMediaSource(true, true, videoSource, audioSource)
          }
          return defaultSourceFactory.createMediaSource(mediaItem)
        }
      }

    val audioAttributes =
      AudioAttributes.Builder()
        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
        .setUsage(C.USAGE_MEDIA)
        .build()

    exoPlayer =
      ExoPlayer.Builder(this)
        .setMediaSourceFactory(mergingFactory)
        .setAudioAttributes(audioAttributes, true)
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .build()

    exoPlayer.addListener(
      object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
          if (playbackState == Player.STATE_ENDED) {
            controller.onTrackEnded()
          }
        }
      }
    )

    val forwardingPlayer =
      object : ForwardingPlayer(exoPlayer) {
        override fun getAvailableCommands(): Player.Commands {
          return super.getAvailableCommands()
            .buildUpon()
            .add(COMMAND_SEEK_TO_NEXT)
            .add(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
            .add(COMMAND_SEEK_TO_PREVIOUS)
            .add(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
            .build()
        }

        override fun isCommandAvailable(command: Int): Boolean {
          return when (command) {
            COMMAND_SEEK_TO_NEXT,
            COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> controller.hasNext()
            COMMAND_SEEK_TO_PREVIOUS,
            COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> true
            else -> super.isCommandAvailable(command)
          }
        }

        override fun hasNextMediaItem(): Boolean = controller.hasNext()

        override fun hasPreviousMediaItem(): Boolean =
          controller.hasPrevious() || currentPosition > 3_000L

        override fun seekToNext() {
          controller.playNext()
        }

        override fun seekToNextMediaItem() {
          controller.playNext()
        }

        override fun seekToPrevious() {
          if (currentPosition > 3_000L) {
            seekTo(0L)
          } else if (controller.hasPrevious()) {
            controller.playPrevious()
          } else {
            seekTo(0L)
          }
        }

        override fun seekToPreviousMediaItem() {
          seekToPrevious()
        }
      }

    val openAppIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val sessionActivityPendingIntent =
      PendingIntent.getActivity(
        this,
        100,
        openAppIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    mediaSession =
      MediaSession.Builder(this, forwardingPlayer)
        .setSessionActivity(sessionActivityPendingIntent)
        .setCallback(
          object : MediaSession.Callback {
            override fun onAddMediaItems(
              mediaSession: MediaSession,
              controllerInfo: MediaSession.ControllerInfo,
              mediaItems: MutableList<MediaItem>,
            ): ListenableFuture<MutableList<MediaItem>> {
              val resolved =
                mediaItems
                  .map { item ->
                    val uri = item.requestMetadata.mediaUri ?: item.localConfiguration?.uri
                    if (uri != null) {
                      item.buildUpon().setUri(uri).build()
                    } else {
                      item
                    }
                  }
                  .toMutableList()
              return Futures.immediateFuture(resolved)
            }
          }
        )
        .build()
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
    return mediaSession
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    val player = mediaSession?.player
    if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    mediaSession?.run {
      exoPlayer.release()
      release()
      mediaSession = null
    }
    super.onDestroy()
  }

  private fun ensureNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java)
      val existing = manager.getNotificationChannel(NOTIFICATION_CHANNEL_ID)
      if (existing == null) {
        val channel =
          NotificationChannel(
              NOTIFICATION_CHANNEL_ID,
              getString(R.string.notification_channel_name),
              NotificationManager.IMPORTANCE_LOW,
            )
            .apply {
              description = getString(R.string.notification_channel_desc)
              setShowBadge(false)
            }
        manager.createNotificationChannel(channel)
      }
    }
  }

  companion object {
    const val EXTRA_VIDEO_URL = "extra_video_url"
    const val EXTRA_AUDIO_URL = "extra_audio_url"
    const val EXTRA_AUDIO_ONLY = "extra_audio_only"
    const val NOTIFICATION_CHANNEL_ID = "pulsestream_playback"
  }
}
