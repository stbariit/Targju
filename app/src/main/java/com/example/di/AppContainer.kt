package com.example.di

import android.content.Context
import com.example.data.local.LibraryRepository
import com.example.data.local.PulseDatabase
import com.example.data.local.SettingsRepository
import com.example.data.remote.BackendApiClient
import com.example.player.PlaybackController

class AppContainer private constructor(context: Context) {
  private val appContext = context.applicationContext

  val apiClient: BackendApiClient by lazy { BackendApiClient() }
  val settingsRepository: SettingsRepository by lazy { SettingsRepository(appContext) }
  val database: PulseDatabase by lazy { PulseDatabase.getInstance(appContext) }
  val libraryRepository: LibraryRepository by lazy { LibraryRepository(database.pulseDao()) }
  val playbackController: PlaybackController by lazy {
    PlaybackController(
      context = appContext,
      apiClient = apiClient,
      settingsRepository = settingsRepository,
      libraryRepository = libraryRepository,
    )
  }

  companion object {
    @Volatile private var INSTANCE: AppContainer? = null

    fun get(context: Context): AppContainer {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE ?: AppContainer(context).also { INSTANCE = it }
        }
    }
  }
}
