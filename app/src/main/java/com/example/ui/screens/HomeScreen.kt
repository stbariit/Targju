package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.VideoItem
import com.example.ui.HomeUiState
import com.example.ui.components.EmptyIllustrationCard
import com.example.ui.components.VideoCard

@Composable
fun HomeScreen(
  homeState: HomeUiState,
  backendUrl: String,
  favoriteUrls: Set<String>,
  onSearchQueryChange: (String) -> Unit,
  onSubmitSearch: () -> Unit,
  onClearSearch: () -> Unit,
  onRefresh: () -> Unit,
  onOpenSettings: () -> Unit,
  onVideoClick: (VideoItem) -> Unit,
  onPlayNext: (VideoItem) -> Unit,
  onAddToQueue: (VideoItem) -> Unit,
  onToggleFavorite: (VideoItem) -> Unit,
  onAddToPlaylist: (VideoItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val focusManager = LocalFocusManager.current

  Column(modifier = modifier.fillMaxSize()) {
    // Top Brand Header + Search Bar
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(
            Brush.verticalGradient(
              colors =
                listOf(
                  MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                  MaterialTheme.colorScheme.background,
                )
            )
          )
          .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          modifier = Modifier.size(34.dp),
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.primary,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.LocalFireDepartment,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "PulseStream",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = backendUrl.ifBlank { "No backend configured" },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(
          onClick = onRefresh,
          modifier = Modifier.testTag("home_refresh_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = "Refresh feed",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = onOpenSettings,
          modifier = Modifier.testTag("home_settings_shortcut"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = "Open settings",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      OutlinedTextField(
        value = homeState.searchQuery,
        onValueChange = onSearchQueryChange,
        placeholder = { Text("Search videos, music, channels…") },
        leadingIcon = {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Search",
            tint = MaterialTheme.colorScheme.primary,
          )
        },
        trailingIcon = {
          AnimatedVisibility(visible = homeState.searchQuery.isNotEmpty() || homeState.activeSearchTerm != null) {
            IconButton(
              onClick = {
                focusManager.clearFocus()
                onClearSearch()
              },
              modifier = Modifier.testTag("search_clear_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Clear search",
              )
            }
          }
        },
        singleLine = true,
        shape = CircleShape,
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
          ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions =
          KeyboardActions(
            onSearch = {
              focusManager.clearFocus()
              onSubmitSearch()
            }
          ),
        modifier = Modifier.fillMaxWidth().testTag("home_search_input"),
      )
    }

    // Content Body
    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
      val columns = if (maxWidth >= 640.dp) 2 else 1

      when {
        homeState.isLoading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.height(12.dp))
              Text(
                text =
                  if (homeState.activeSearchTerm != null)
                    "Searching \"${homeState.activeSearchTerm}\"…"
                  else "Loading trending videos…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        homeState.errorMessage != null -> {
          BackendErrorCard(
            errorMessage = homeState.errorMessage,
            backendUrl = backendUrl,
            onRetry = onRefresh,
            onOpenSettings = onOpenSettings,
          )
        }

        homeState.videos.isEmpty() -> {
          EmptyIllustrationCard(
            title =
              if (homeState.activeSearchTerm != null) "No matching videos"
              else "Trending feed is empty",
            subtitle =
              if (homeState.activeSearchTerm != null)
                "Try another search query or switch back to Trending."
              else "Your backend returned 0 trending items. Pull to refresh or check Settings.",
            actionLabel = if (homeState.activeSearchTerm != null) "Back to Trending" else "Refresh",
            onAction = if (homeState.activeSearchTerm != null) onClearSearch else onRefresh,
          )
        }

        else -> {
          LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize().testTag("home_video_list"),
          ) {
            item(span = { GridItemSpan(columns) }) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text =
                    if (homeState.activeSearchTerm != null)
                      "Results for \"${homeState.activeSearchTerm}\""
                    else "Trending Now",
                  style = MaterialTheme.typography.titleLarge,
                  color = MaterialTheme.colorScheme.onBackground,
                  modifier = Modifier.weight(1f),
                )
                if (homeState.activeSearchTerm != null) {
                  TextButton(onClick = onClearSearch) {
                    Text("Trending")
                  }
                } else {
                  Text(
                    text = "${homeState.videos.size} videos",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            items(homeState.videos, key = { it.url }) { video ->
              VideoCard(
                video = video,
                isFavorite = video.url in favoriteUrls,
                onClick = { onVideoClick(video) },
                onPlayNext = { onPlayNext(video) },
                onAddToQueue = { onAddToQueue(video) },
                onToggleFavorite = { onToggleFavorite(video) },
                onAddToPlaylist = { onAddToPlaylist(video) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun BackendErrorCard(
  errorMessage: String,
  backendUrl: String,
  onRetry: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_empty_library),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier
          .fillMaxWidth(0.65f)
          .aspectRatio(4f / 3f)
          .clip(MaterialTheme.shapes.large),
    )
    Spacer(modifier = Modifier.height(16.dp))
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.CloudOff,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.error,
      )
      Text(
        text = "Couldn't Reach Backend",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = "Server: ${backendUrl.ifBlank { "Not configured" }}\n$errorMessage",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(18.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      OutlinedButton(
        onClick = onOpenSettings,
        modifier = Modifier.testTag("error_configure_backend_button"),
      ) {
        Text("Backend URL")
      }
      Button(
        onClick = onRetry,
        modifier = Modifier.testTag("error_retry_button"),
      ) {
        Text("Retry")
      }
    }
  }
}
