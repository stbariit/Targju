package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.session.MediaController
import com.example.data.local.AppSettings
import com.example.di.AppContainer
import com.example.model.PlaylistTrack
import com.example.model.PlaylistWithCount
import com.example.model.SleepTimerOption
import com.example.model.ThemeMode
import com.example.model.VideoItem
import com.example.player.PlayerUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
  val searchQuery: String = "",
  val activeSearchTerm: String? = null,
  val videos: List<VideoItem> = emptyList(),
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
)

sealed interface ConnectionTestState {
  data object Idle : ConnectionTestState
  data object Testing : ConnectionTestState
  data class Success(val count: Int) : ConnectionTestState
  data class Error(val message: String) : ConnectionTestState
}

class PulseStreamViewModel(application: Application) : AndroidViewModel(application) {
  private val container = AppContainer.get(application)
  private val apiClient = container.apiClient
  private val settingsRepo = container.settingsRepository
  private val libraryRepo = container.libraryRepository
  private val playbackController = container.playbackController

  private val _homeState = MutableStateFlow(HomeUiState(isLoading = true))
  val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

  private val _isPlayerExpanded = MutableStateFlow(false)
  val isPlayerExpanded: StateFlow<Boolean> = _isPlayerExpanded.asStateFlow()

  private val _isFullscreen = MutableStateFlow(false)
  val isFullscreen: StateFlow<Boolean> = _isFullscreen.asStateFlow()

  private val _playlistPickerVideo = MutableStateFlow<VideoItem?>(null)
  val playlistPickerVideo: StateFlow<VideoItem?> = _playlistPickerVideo.asStateFlow()

  private val _connectionTestState = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
  val connectionTestState: StateFlow<ConnectionTestState> = _connectionTestState.asStateFlow()

  private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

  val playerState: StateFlow<PlayerUiState> = playbackController.state
  val mediaController: StateFlow<MediaController?> = playbackController.mediaController

  val settings: StateFlow<AppSettings> =
    settingsRepo.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue = AppSettings(),
    )

  val favorites: StateFlow<List<VideoItem>> =
    libraryRepo.favorites.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val favoriteUrls: StateFlow<Set<String>> =
    libraryRepo.favoriteUrls.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptySet(),
    )

  val history: StateFlow<List<VideoItem>> =
    libraryRepo.history.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val playlists: StateFlow<List<PlaylistWithCount>> =
    libraryRepo.playlists.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  init {
    loadTrending()
  }

  fun loadTrending() {
    viewModelScope.launch {
      _homeState.update {
        it.copy(isLoading = true, errorMessage = null, activeSearchTerm = null)
      }
      val url = settingsRepo.settingsFlow.first().backendUrl
      apiClient
        .fetchTrending(url)
        .onSuccess { list ->
          _homeState.update {
            it.copy(videos = list, isLoading = false, errorMessage = null)
          }
        }
        .onFailure { err ->
          _homeState.update {
            it.copy(
              isLoading = false,
              errorMessage = err.message ?: "Unable to connect to backend server.",
            )
          }
        }
    }
  }

  fun onSearchQueryChange(query: String) {
    _homeState.update { it.copy(searchQuery = query) }
  }

  fun submitSearch() {
    val q = _homeState.value.searchQuery.trim()
    if (q.isEmpty()) {
      loadTrending()
      return
    }
    viewModelScope.launch {
      _homeState.update {
        it.copy(isLoading = true, errorMessage = null, activeSearchTerm = q)
      }
      val url = settingsRepo.settingsFlow.first().backendUrl
      apiClient
        .searchVideos(url, q)
        .onSuccess { list ->
          _homeState.update {
            it.copy(videos = list, isLoading = false, errorMessage = null)
          }
        }
        .onFailure { err ->
          _homeState.update {
            it.copy(
              isLoading = false,
              errorMessage = err.message ?: "Search request failed.",
            )
          }
        }
    }
  }

  fun clearSearch() {
    _homeState.update { it.copy(searchQuery = "", activeSearchTerm = null) }
    loadTrending()
  }

  fun playVideo(video: VideoItem, expandPlayer: Boolean = true) {
    playbackController.playVideoNow(video)
    if (expandPlayer) {
      _isPlayerExpanded.value = true
    }
  }

  fun playAll(videos: List<VideoItem>, startIndex: Int = 0, expandPlayer: Boolean = true) {
    if (videos.isEmpty()) return
    playbackController.playAll(videos, startIndex)
    if (expandPlayer) {
      _isPlayerExpanded.value = true
    }
  }

  fun addToQueue(video: VideoItem) {
    playbackController.addToQueue(video)
    _snackbarEvents.tryEmit("Added \"${video.title}\" to queue")
  }

  fun playNextInQueue(video: VideoItem) {
    playbackController.playNextInQueue(video)
    _snackbarEvents.tryEmit("Playing \"${video.title}\" next")
  }

  fun playQueueIndex(index: Int) = playbackController.playQueueIndex(index)

  fun removeFromQueue(index: Int) = playbackController.removeFromQueue(index)

  fun clearQueue() {
    playbackController.clearQueue()
    _isPlayerExpanded.value = false
    _isFullscreen.value = false
  }

  fun setPlayerExpanded(expanded: Boolean) {
    _isPlayerExpanded.value = expanded
    if (!expanded) _isFullscreen.value = false
  }

  fun setFullscreen(fullscreen: Boolean) {
    _isFullscreen.value = fullscreen
  }

  fun togglePlayPause() = playbackController.togglePlayPause()

  fun seekTo(ms: Long) = playbackController.seekTo(ms)

  fun seekBy(deltaMs: Long) = playbackController.seekBy(deltaMs)

  fun playNext() = playbackController.playNext()

  fun playPrevious() = playbackController.playPrevious()

  fun toggleAudioOnly() = playbackController.toggleAudioOnly()

  fun selectQuality(quality: String) = playbackController.selectQuality(quality)

  fun setPlaybackSpeed(speed: Float) = playbackController.setPlaybackSpeed(speed)

  fun setSleepTimer(option: SleepTimerOption) {
    playbackController.setSleepTimer(option)
    val msg =
      if (option == SleepTimerOption.OFF) "Sleep timer turned off"
      else "Sleep timer set for ${option.label}"
    _snackbarEvents.tryEmit(msg)
  }

  fun toggleAutoplay() = playbackController.toggleAutoplay()

  fun retryStream() = playbackController.retryCurrentStream()

  fun toggleFavorite(video: VideoItem) {
    viewModelScope.launch {
      val added = libraryRepo.toggleFavorite(video)
      _snackbarEvents.tryEmit(
        if (added) "Saved to Favorites" else "Removed from Favorites"
      )
    }
  }

  fun removeHistoryItem(url: String) {
    viewModelScope.launch { libraryRepo.removeHistoryItem(url) }
  }

  fun clearHistory() {
    viewModelScope.launch {
      libraryRepo.clearHistory()
      _snackbarEvents.tryEmit("Watch history cleared")
    }
  }

  fun openPlaylistPicker(video: VideoItem) {
    _playlistPickerVideo.value = video
  }

  fun dismissPlaylistPicker() {
    _playlistPickerVideo.value = null
  }

  fun observePlaylistTracks(playlistId: Long): Flow<List<PlaylistTrack>> =
    libraryRepo.observePlaylistTracks(playlistId)

  fun createPlaylist(name: String, alsoAddVideo: VideoItem? = null) {
    viewModelScope.launch {
      val id = libraryRepo.createPlaylist(name)
      if (id > 0 && alsoAddVideo != null) {
        libraryRepo.addToPlaylist(id, alsoAddVideo)
        _playlistPickerVideo.value = null
        _snackbarEvents.tryEmit("Created \"$name\" and added track")
      } else if (id > 0) {
        _snackbarEvents.tryEmit("Playlist \"$name\" created")
      }
    }
  }

  fun renamePlaylist(id: Long, name: String) {
    viewModelScope.launch { libraryRepo.renamePlaylist(id, name) }
  }

  fun deletePlaylist(id: Long) {
    viewModelScope.launch {
      libraryRepo.deletePlaylist(id)
      _snackbarEvents.tryEmit("Playlist deleted")
    }
  }

  fun addVideoToPlaylist(playlistId: Long, playlistName: String, video: VideoItem) {
    viewModelScope.launch {
      val added = libraryRepo.addToPlaylist(playlistId, video)
      _playlistPickerVideo.value = null
      _snackbarEvents.tryEmit(
        if (added) "Added to \"$playlistName\"" else "Already in \"$playlistName\""
      )
    }
  }

  fun removeFromPlaylist(entryId: Long) {
    viewModelScope.launch { libraryRepo.removeFromPlaylist(entryId) }
  }

  fun saveBackendUrl(rawUrl: String) {
    val normalized = apiClient.normalizeBaseUrl(rawUrl)
    viewModelScope.launch {
      settingsRepo.setBackendUrl(normalized)
      _connectionTestState.value = ConnectionTestState.Idle
      _snackbarEvents.tryEmit("Backend URL saved")
      if (_homeState.value.activeSearchTerm == null) {
        loadTrending()
      }
    }
  }

  fun testBackendConnection(rawUrl: String) {
    viewModelScope.launch {
      _connectionTestState.value = ConnectionTestState.Testing
      apiClient
        .testConnection(rawUrl)
        .onSuccess { count ->
          _connectionTestState.value = ConnectionTestState.Success(count)
        }
        .onFailure { err ->
          _connectionTestState.value =
            ConnectionTestState.Error(err.message ?: "Connection failed")
        }
    }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { settingsRepo.setThemeMode(mode) }
  }

  fun setPreferredQuality(quality: String) {
    viewModelScope.launch { settingsRepo.setPreferredQuality(quality) }
  }

  fun setAutoplayEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepo.setAutoplayEnabled(enabled) }
  }
}
