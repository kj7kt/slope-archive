package com.mediawave.viewer

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mediawave.viewer.data.AppIconManager
import com.mediawave.viewer.playback.PlaybackForegroundBridge
import com.mediawave.viewer.playback.PlaybackNotificationHelper
import com.mediawave.viewer.ui.MediaWaveViewModel
import com.mediawave.viewer.ui.theme.MediaWaveTheme

class MainActivity : ComponentActivity() {

  private val viewModel: MediaWaveViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    PlaybackNotificationHelper.ensureChannels(this)
    dispatchPlaybackIntent(intent)

    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
    )
    setContent {
      val state by viewModel.uiState.collectAsStateWithLifecycle()
      MediaWaveTheme(
        themeMode = state.themeMode,
        accentColor = state.accentColor
      ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
          MainNavigation(viewModel = viewModel)
        }
      }
    }
  }

  override fun onStart() {
    super.onStart()
    PlaybackForegroundBridge.setForeground(true)
    viewModel.refreshPlaybackClockNow()
  }

  override fun onStop() {
    PlaybackForegroundBridge.setForeground(false)
    if (!isChangingConfigurations) {
      AppIconManager.applyPendingIconIfNeeded(applicationContext)
    }
    super.onStop()
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    dispatchPlaybackIntent(intent)
  }

  private fun dispatchPlaybackIntent(intent: Intent?) {
    // Only accept playback deep-link extras from our own internal PendingIntent targeting MainActivity
    if (intent?.component?.className != MainActivity::class.java.name) return
    val roomId = intent.getStringExtra(PlaybackNotificationHelper.EXTRA_PLAYBACK_ROOM_ID)
    if (roomId.isNullOrBlank()) return
    val trackId = intent.getStringExtra(PlaybackNotificationHelper.EXTRA_PLAYBACK_TRACK_ID)
    val isVoice = intent.getBooleanExtra(PlaybackNotificationHelper.EXTRA_PLAYBACK_IS_VOICE, false)
    viewModel.handlePlaybackDeepLinkIntent(
      roomId = roomId,
      trackId = trackId,
      isVoice = isVoice
    )
    // Consume extra so config change doesn't re-trigger
    intent.removeExtra(PlaybackNotificationHelper.EXTRA_PLAYBACK_ROOM_ID)
  }
}
