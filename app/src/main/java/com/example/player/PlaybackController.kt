package com.example.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.local.LibraryRepository
import com.example.data.local.SettingsRepository
import com.example.data.remote.BackendApiClient
import com.example.model.FormatHelper
import com.example.model.QueueItem
import com.example.model.SleepTimerOption
import com.example.model.StreamFormat
import com.example.model.StreamInfo
import com.example.model.VideoItem
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUiState(
  val queue: List<QueueItem> = emptyList(),
  val currentIndex: Int = -1,
  val currentStream: StreamInfo? = null,
  val selectedQuality: String = "720p",
  val isAudioOnly: Boolean = false,
  val isPlaying: Boolean = false,
  val isBuffering: Boolean = false,
  val isLoadingStream: Boolean = false,
  val currentPositionMs: Long = 0L,
  val durationMs: Long = 0L,
  val bufferedPositionMs: Long = 0L,
  val playbackSpeed: Float = 1.0f,
  val autoplayEnabled: Boolean = true,
  val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
  val sleepTimerRemainingSeconds: Long = 0L,
  val playerError: String? = null,
) {
  val currentItem: QueueItem?
    get() = queue.getOrNull(currentIndex)

  val activeVideo: VideoItem?
    get() = currentItem?.video

  val hasNext: Boolean
    get() = currentIndex in 0 until (queue.size - 1)

  val hasPrevious: Boolean
    get() = currentIndex > 0
}

class PlaybackController(
  private val context: Context,
  private val apiClient: BackendApiClient,
  private val settingsRepository: SettingsRepository,
  private val libraryRepository: LibraryRepository,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private val _state = MutableStateFlow(PlayerUiState())
  val state: StateFlow<PlayerUiState> = _state.asStateFlow()

  private val _mediaController = MutableStateFlow<MediaController?>(null)
  val mediaController: StateFlow<MediaController?> = _mediaController.asStateFlow()

  private var controllerFuture: ListenableFuture<MediaController>? = null
  private var progressJob: Job? = null
  private var sleepTimerJob: Job? = null
  private var loadStreamJob: Job? = null
  private var pendingLoad: (() -> Unit)? = null

  init {
    scope.launch {
      settingsRepository.settingsFlow.collect { settings ->
        _state.update { it.copy(autoplayEnabled = settings.autoplayEnabled) }
      }
    }
    connectToService()
  }

  fun connectToService() {
    if (controllerFuture != null) return
    val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
    val future = MediaController.Builder(context, token).buildAsync()
    controllerFuture = future
    future.addListener(
      {
        runCatching { future.get() }
          .onSuccess { controller ->
            _mediaController.value = controller
            attachListener(controller)
            syncFromController(controller)
            startProgressPolling()
            pendingLoad?.invoke()
            pendingLoad = null
          }
      },
      MoreExecutors.directExecutor(),
    )
  }

  private fun attachListener(controller: MediaController) {
    controller.addListener(
      object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
          _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          _state.update {
            it.copy(
              isBuffering = playbackState == Player.STATE_BUFFERING,
              durationMs = controller.duration.coerceAtLeast(0L),
            )
          }
        }

        override fun onPlayerError(error: PlaybackException) {
          _state.update {
            it.copy(
              isBuffering = false,
              isPlaying = false,
              playerError = error.localizedMessage ?: "Playback failed for this stream.",
            )
          }
        }
      }
    )
  }

  private fun syncFromController(controller: MediaController) {
    _state.update {
      it.copy(
        isPlaying = controller.isPlaying,
        isBuffering = controller.playbackState == Player.STATE_BUFFERING,
        currentPositionMs = controller.currentPosition.coerceAtLeast(0L),
        durationMs = controller.duration.coerceAtLeast(0L),
        bufferedPositionMs = controller.bufferedPosition.coerceAtLeast(0L),
        playbackSpeed = controller.playbackParameters.speed,
      )
    }
  }

  private fun startProgressPolling() {
    progressJob?.cancel()
    progressJob =
      scope.launch {
        while (isActive) {
          val ctrl = _mediaController.value
          if (ctrl != null) {
            _state.update {
              it.copy(
                currentPositionMs = ctrl.currentPosition.coerceAtLeast(0L),
                durationMs = ctrl.duration.coerceAtLeast(0L),
                bufferedPositionMs = ctrl.bufferedPosition.coerceAtLeast(0L),
                isPlaying = ctrl.isPlaying,
              )
            }
          }
          delay(400L)
        }
      }
  }

  fun playVideoNow(video: VideoItem) {
    val existingIdx = _state.value.queue.indexOfFirst { it.video.url == video.url }
    if (existingIdx >= 0) {
      playQueueIndex(existingIdx)
    } else {
      val currentQueue = _state.value.queue.toMutableList()
      val insertAt = (_state.value.currentIndex + 1).coerceIn(0, currentQueue.size)
      currentQueue.add(insertAt, QueueItem(video = video))
      _state.update { it.copy(queue = currentQueue, currentIndex = insertAt) }
      loadAndPlayIndex(insertAt)
    }
  }

  fun playAll(videos: List<VideoItem>, startIndex: Int = 0) {
    if (videos.isEmpty()) return
    val clamped = startIndex.coerceIn(0, videos.lastIndex)
    val items = videos.map { QueueItem(video = it) }
    _state.update { it.copy(queue = items, currentIndex = clamped) }
    loadAndPlayIndex(clamped)
  }

  fun addToQueue(video: VideoItem) {
    val current = _state.value.queue
    if (current.any { it.video.url == video.url }) return
    val updated = current + QueueItem(video = video)
    _state.update { it.copy(queue = updated) }
    if (_state.value.currentIndex == -1 && updated.isNotEmpty()) {
      _state.update { it.copy(currentIndex = 0) }
      loadAndPlayIndex(0)
    }
  }

  fun playNextInQueue(video: VideoItem) {
    val current = _state.value.queue.filterNot { it.video.url == video.url }.toMutableList()
    val currentActive = _state.value.currentItem?.video
    val activeIdx =
      if (currentActive != null) current.indexOfFirst { it.video.url == currentActive.url }
      else -1
    val insertIdx = if (activeIdx >= 0) activeIdx + 1 else 0
    current.add(insertIdx, QueueItem(video = video))
    _state.update {
      it.copy(
        queue = current,
        currentIndex = if (activeIdx >= 0) activeIdx else 0,
      )
    }
    if (activeIdx < 0) {
      loadAndPlayIndex(0)
    }
  }

  fun removeFromQueue(index: Int) {
    val current = _state.value.queue.toMutableList()
    if (index !in current.indices) return
    val currentIdx = _state.value.currentIndex
    current.removeAt(index)
    when {
      current.isEmpty() -> {
        _mediaController.value?.stop()
        _mediaController.value?.clearMediaItems()
        _state.update {
          it.copy(
            queue = emptyList(),
            currentIndex = -1,
            currentStream = null,
            isPlaying = false,
            currentPositionMs = 0L,
            durationMs = 0L,
          )
        }
      }
      index == currentIdx -> {
        val nextIdx = index.coerceAtMost(current.lastIndex)
        _state.update { it.copy(queue = current, currentIndex = nextIdx) }
        loadAndPlayIndex(nextIdx)
      }
      index < currentIdx -> {
        _state.update { it.copy(queue = current, currentIndex = currentIdx - 1) }
      }
      else -> {
        _state.update { it.copy(queue = current) }
      }
    }
  }

  fun clearQueue() {
    _mediaController.value?.stop()
    _mediaController.value?.clearMediaItems()
    _state.update {
      it.copy(
        queue = emptyList(),
        currentIndex = -1,
        currentStream = null,
        isPlaying = false,
        currentPositionMs = 0L,
        durationMs = 0L,
        playerError = null,
      )
    }
  }

  fun playQueueIndex(index: Int) {
    if (index !in _state.value.queue.indices) return
    _state.update { it.copy(currentIndex = index) }
    loadAndPlayIndex(index)
  }

  fun hasNext(): Boolean = _state.value.hasNext

  fun hasPrevious(): Boolean = _state.value.hasPrevious

  fun playNext() {
    val nextIndex = _state.value.currentIndex + 1
    if (nextIndex in _state.value.queue.indices) {
      playQueueIndex(nextIndex)
    }
  }

  fun playPrevious() {
    val ctrl = _mediaController.value
    if (ctrl != null && ctrl.currentPosition > 3_000L) {
      ctrl.seekTo(0L)
      return
    }
    val prevIndex = _state.value.currentIndex - 1
    if (prevIndex in _state.value.queue.indices) {
      playQueueIndex(prevIndex)
    } else {
      ctrl?.seekTo(0L)
    }
  }

  fun onTrackEnded() {
    if (_state.value.autoplayEnabled && hasNext()) {
      playNext()
    }
  }

  fun togglePlayPause() {
    val ctrl = _mediaController.value ?: return
    if (ctrl.isPlaying) {
      ctrl.pause()
    } else {
      if (ctrl.playbackState == Player.STATE_ENDED) {
        ctrl.seekTo(0L)
      }
      ctrl.play()
    }
  }

  fun seekTo(positionMs: Long) {
    val ctrl = _mediaController.value ?: return
    val clamped = positionMs.coerceIn(0L, ctrl.duration.coerceAtLeast(0L))
    ctrl.seekTo(clamped)
    _state.update { it.copy(currentPositionMs = clamped) }
  }

  fun seekBy(deltaMs: Long) {
    val ctrl = _mediaController.value ?: return
    val target = (ctrl.currentPosition + deltaMs).coerceIn(0L, ctrl.duration.coerceAtLeast(0L))
    ctrl.seekTo(target)
    _state.update { it.copy(currentPositionMs = target) }
  }

  fun setPlaybackSpeed(speed: Float) {
    val ctrl = _mediaController.value ?: return
    ctrl.setPlaybackSpeed(speed)
    _state.update { it.copy(playbackSpeed = speed) }
  }

  fun toggleAudioOnly() {
    val newAudioOnly = !_state.value.isAudioOnly
    _state.update { it.copy(isAudioOnly = newAudioOnly) }
    val stream = _state.value.currentStream ?: return
    val ctrl = _mediaController.value ?: return
    val pos = ctrl.currentPosition.coerceAtLeast(0L)
    val shouldPlay = ctrl.isPlaying || ctrl.playWhenReady
    val format = pickActiveFormat(stream, _state.value.selectedQuality, newAudioOnly)
    if (format != null) {
      loadMediaIntoController(stream, format, newAudioOnly, pos, shouldPlay)
    }
  }

  fun selectQuality(quality: String) {
    val stream = _state.value.currentStream ?: return
    val format = FormatHelper.pickBestFormat(stream.formats, quality) ?: return
    _state.update { it.copy(selectedQuality = format.quality) }
    val ctrl = _mediaController.value ?: return
    val pos = ctrl.currentPosition.coerceAtLeast(0L)
    val shouldPlay = ctrl.isPlaying || ctrl.playWhenReady
    loadMediaIntoController(stream, format, _state.value.isAudioOnly, pos, shouldPlay)
  }

  fun toggleAutoplay() {
    val next = !_state.value.autoplayEnabled
    _state.update { it.copy(autoplayEnabled = next) }
    scope.launch { settingsRepository.setAutoplayEnabled(next) }
  }

  fun setSleepTimer(option: SleepTimerOption) {
    sleepTimerJob?.cancel()
    if (option == SleepTimerOption.OFF) {
      _state.update {
        it.copy(sleepTimerOption = SleepTimerOption.OFF, sleepTimerRemainingSeconds = 0L)
      }
      return
    }
    var remaining = option.minutes * 60L
    _state.update {
      it.copy(sleepTimerOption = option, sleepTimerRemainingSeconds = remaining)
    }
    sleepTimerJob =
      scope.launch {
        while (remaining > 0 && isActive) {
          delay(1_000L)
          remaining -= 1L
          _state.update { it.copy(sleepTimerRemainingSeconds = remaining) }
        }
        if (remaining <= 0L) {
          _mediaController.value?.pause()
          _state.update {
            it.copy(
              sleepTimerOption = SleepTimerOption.OFF,
              sleepTimerRemainingSeconds = 0L,
              isPlaying = false,
            )
          }
        }
      }
  }

  fun retryCurrentStream() {
    val idx = _state.value.currentIndex
    if (idx in _state.value.queue.indices) {
      loadAndPlayIndex(idx)
    }
  }

  private fun loadAndPlayIndex(index: Int) {
    val queueItem = _state.value.queue.getOrNull(index) ?: return
    loadStreamJob?.cancel()
    loadStreamJob =
      scope.launch {
        _state.update {
          it.copy(isLoadingStream = true, playerError = null, currentPositionMs = 0L)
        }
        val settings = settingsRepository.settingsFlow.first()
        val cachedStream = queueItem.streamInfo
        val streamResult =
          if (cachedStream != null && cachedStream.formats.isNotEmpty()) {
            Result.success(cachedStream)
          } else {
            apiClient.fetchStream(settings.backendUrl, queueItem.video)
          }

        streamResult
          .onSuccess { stream ->
            val updatedQueue = _state.value.queue.toMutableList()
            if (index in updatedQueue.indices) {
              updatedQueue[index] = updatedQueue[index].copy(streamInfo = stream)
            }
            val chosenFormat =
              pickActiveFormat(stream, settings.preferredQuality, _state.value.isAudioOnly)
            if (chosenFormat == null) {
              _state.update {
                it.copy(
                  queue = updatedQueue,
                  currentStream = stream,
                  isLoadingStream = false,
                  playerError = "No playable streams returned by backend.",
                )
              }
              return@onSuccess
            }
            _state.update {
              it.copy(
                queue = updatedQueue,
                currentStream = stream,
                selectedQuality = chosenFormat.quality,
                isLoadingStream = false,
                playerError = null,
              )
            }
            libraryRepository.recordHistory(queueItem.video)
            loadMediaIntoController(
              stream = stream,
              format = chosenFormat,
              audioOnly = _state.value.isAudioOnly,
              startPositionMs = 0L,
              playWhenReady = true,
            )
          }
          .onFailure { err ->
            _state.update {
              it.copy(
                isLoadingStream = false,
                playerError = err.message ?: "Could not load stream from backend.",
              )
            }
          }
      }
  }

  private fun pickActiveFormat(
    stream: StreamInfo,
    preferredQuality: String,
    audioOnly: Boolean,
  ): StreamFormat? {
    return if (audioOnly) {
      FormatHelper.pickAudioFormat(stream.formats)
    } else {
      FormatHelper.pickBestFormat(stream.formats, preferredQuality)
        ?: FormatHelper.pickAudioFormat(stream.formats)
    }
  }

  private fun loadMediaIntoController(
    stream: StreamInfo,
    format: StreamFormat,
    audioOnly: Boolean,
    startPositionMs: Long,
    playWhenReady: Boolean,
  ) {
    val ctrl = _mediaController.value
    if (ctrl == null) {
      pendingLoad = {
        loadMediaIntoController(stream, format, audioOnly, startPositionMs, playWhenReady)
      }
      connectToService()
      return
    }
    val primaryUrl =
      if (audioOnly) {
        format.audioUrl?.takeIf { it.isNotBlank() }
          ?: format.videoUrl?.takeIf { it.isNotBlank() }
      } else {
        format.videoUrl?.takeIf { it.isNotBlank() }
          ?: format.audioUrl?.takeIf { it.isNotBlank() }
      } ?: return

    val extras =
      Bundle().apply {
        putString(PlaybackService.EXTRA_VIDEO_URL, format.videoUrl)
        putString(PlaybackService.EXTRA_AUDIO_URL, format.audioUrl)
        putBoolean(PlaybackService.EXTRA_AUDIO_ONLY, audioOnly)
      }

    val metadata =
      MediaMetadata.Builder()
        .setTitle(stream.title)
        .setArtist(stream.channel)
        .setArtworkUri(stream.thumbnail.takeIf { it.isNotBlank() }?.let(Uri::parse))
        .setExtras(extras)
        .build()

    val mediaItem =
      MediaItem.Builder()
        .setMediaId(stream.videoUrl)
        .setUri(primaryUrl)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(primaryUrl)).build())
        .setMediaMetadata(metadata)
        .build()

    ctrl.setMediaItem(mediaItem, startPositionMs)
    ctrl.setPlaybackSpeed(_state.value.playbackSpeed)
    ctrl.prepare()
    ctrl.playWhenReady = playWhenReady
  }
}
