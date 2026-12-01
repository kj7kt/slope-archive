package com.mediawave.viewer

import android.Manifest
import android.accounts.AccountManager
import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mediawave.viewer.data.BottomTab
import com.mediawave.viewer.data.GalleryAudioItem
import com.mediawave.viewer.data.GalleryCategory
import com.mediawave.viewer.data.GalleryGridItem
import com.mediawave.viewer.data.LinkedChatExcerpt
import com.mediawave.viewer.data.PlayerTrack
import com.mediawave.viewer.playback.PlaybackNotificationHelper
import com.mediawave.viewer.ui.MediaWaveUiState
import com.mediawave.viewer.ui.MediaWaveViewModel
import com.mediawave.viewer.ui.components.AssetImage
import com.mediawave.viewer.ui.components.FolderSourceSelectionDialog
import com.mediawave.viewer.ui.components.GoogleDriveBrowserDialog
import com.mediawave.viewer.ui.components.LightboxImageDialog
import com.mediawave.viewer.ui.components.LocalArchiveUserName
import com.mediawave.viewer.ui.components.MediaWaveBottomBar
import com.mediawave.viewer.ui.components.MediaWaveNavigationRail
import com.mediawave.viewer.ui.components.PlaybackSettingsDialog
import com.mediawave.viewer.ui.components.RoomDetailPlaceholder
import com.mediawave.viewer.ui.formatDurationSeconds
import com.mediawave.viewer.ui.screens.GalleryDetailPane
import com.mediawave.viewer.ui.screens.GalleryScreen
import com.mediawave.viewer.ui.screens.OnboardingScreen
import com.mediawave.viewer.ui.screens.PlayerScreen
import com.mediawave.viewer.ui.screens.RoomsScreen
import com.mediawave.viewer.ui.screens.SettingsScreen
import com.mediawave.viewer.ui.screens.TimelineScreen
import com.mediawave.viewer.ui.screens.VoiceCallMode
import com.mediawave.viewer.ui.theme.SlopeTheme
import com.mediawave.viewer.ui.util.calculateAdaptiveInfo
import com.mediawave.viewer.ui.util.rememberWindowLayoutInfo

@Composable
fun MainNavigation(viewModel: MediaWaveViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = SlopeTheme.colors
    val context = LocalContext.current
    var hasNotificationPermission by remember {
        mutableStateOf(PlaybackNotificationHelper.hasNotificationPermission(context))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || PlaybackNotificationHelper.hasNotificationPermission(context)
        if (granted) {
            viewModel.showToast("通知が許可されました")
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.importDeviceFolderTree(treeUri)
        }
    }

    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { zipUri ->
        if (zipUri != null) {
            viewModel.importZipArchiveUri(zipUri)
        }
    }

    val launchZipPicker: () -> Unit = {
        zipPickerLauncher.launch(
            arrayOf(
                "application/zip",
                "application/x-zip-compressed",
                "application/octet-stream"
            )
        )
    }

    val googleAccountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val accountName = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            if (!accountName.isNullOrBlank()) {
                viewModel.signInWithDeviceGoogleAccount(accountName)
            }
        }
    }

    val googleConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.onGoogleConsentResult(result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(state.pendingConsentIntent) {
        val intent = state.pendingConsentIntent
        if (intent != null) {
            runCatching {
                googleConsentLauncher.launch(intent)
            }.onFailure {
                viewModel.onGoogleConsentResult(false)
            }
        }
    }

    val activeRoom = state.activeTimelineRoomId?.let { id ->
        state.rooms.find { it.id == id }
    }
    val isOverlayPlayerVisible = state.isPlayerVisible && state.currentTrack != null

    val layoutInfo by rememberWindowLayoutInfo()
    var selectedGalleryItem by remember { mutableStateOf<GalleryGridItem?>(null) }
    var selectedGalleryAudioItem by remember { mutableStateOf<GalleryAudioItem?>(null) }

    CompositionLocalProvider(LocalArchiveUserName provides state.userName) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(colors.surfaceCanvas)) {
        val adaptiveInfo = remember(maxWidth, layoutInfo) {
            calculateAdaptiveInfo(maxWidth, layoutInfo)
        }
        val isExpanded = adaptiveInfo.isExpanded

        BackHandler(
            enabled = state.incomingCallEvent != null ||
                state.activePlaybackSettingsRoomId != null ||
                state.showGoogleDriveBrowser ||
                state.showFolderSourceDialog ||
                state.showGalleryDateDialog ||
                state.showGalleryRoomDialog ||
                state.showPlaylistDialog ||
                state.lightboxPreview != null ||
                state.showCastDialog ||
                state.isGallerySelectionMode ||
                (isOverlayPlayerVisible && state.isPlayerExpanded) ||
                activeRoom != null ||
                state.selectedTab != BottomTab.ROOMS
        ) {
            when {
                state.incomingCallEvent != null -> viewModel.declineIncomingCall()
                state.activePlaybackSettingsRoomId != null -> viewModel.closePlaybackSettings()
                state.showGoogleDriveBrowser -> {
                    if (!viewModel.navigateUpGoogleDriveFolder()) {
                        viewModel.closeGoogleDriveBrowser()
                    }
                }
                state.showFolderSourceDialog -> viewModel.closeFolderSourceDialog()
                state.showGalleryDateDialog -> viewModel.closeGalleryDateDialog()
                state.showGalleryRoomDialog -> viewModel.closeGalleryRoomDialog()
                state.showPlaylistDialog -> viewModel.closePlaylistDialog()
                state.lightboxPreview != null -> viewModel.closeLightbox()
                state.showCastDialog -> viewModel.closeCastDialog()
                state.isGallerySelectionMode -> viewModel.clearGallerySelection()
                isOverlayPlayerVisible && state.isPlayerExpanded -> viewModel.collapsePlayer()
                activeRoom != null -> viewModel.closeRoomTimeline()
                state.selectedTab != BottomTab.ROOMS -> viewModel.selectTab(BottomTab.ROOMS)
            }
        }

        if (isExpanded) {
            Row(modifier = Modifier.fillMaxSize()) {
                MediaWaveNavigationRail(
                    selectedTab = state.selectedTab,
                    onSelectTab = { viewModel.selectTab(it) },
                    onAddFolderClick = { viewModel.openFolderSourceDialog() }
                )

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (state.selectedTab) {
                        BottomTab.ROOMS -> {
                            Row(modifier = Modifier.fillMaxSize()) {
                                RoomsScreen(
                                    state = state,
                                    selectedRoomId = activeRoom?.id,
                                    onSearchChange = { viewModel.updateRoomSearch(it) },
                                    onSelectTagFilter = { viewModel.selectRoomTagFilter(it) },
                                    onOpenRoom = { roomId -> viewModel.openRoomTimeline(roomId) },
                                    onSelectDeviceFolder = { viewModel.openFolderSourceDialog() },
                                    onSelectZipArchive = launchZipPicker,
                                    onSelectGoogleDriveFolder = { viewModel.openGoogleDriveBrowser() },
                                    modifier = Modifier.width(356.dp).fillMaxHeight()
                                )

                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(colors.outlineVariant)
                                )

                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    if (activeRoom != null) {
                                        TimelineScreen(
                                            room = activeRoom,
                                            state = state,
                                            onBack = { viewModel.closeRoomTimeline() },
                                            onOpenGallery = { viewModel.openGalleryFromTimeline() },
                                            onSelectFilter = { viewModel.selectTimelineFilter(it) },
                                            onToggleMessageFavorite = { viewModel.toggleMessageFavorite(it) },
                                            onToggleVoicePlay = { msgId, asset -> viewModel.toggleInlineVoicePlayback(msgId, asset) },
                                            onSeekVoiceFraction = { viewModel.seekPlayerFraction(it) },
                                            onCycleVoiceSpeed = { viewModel.cycleInlineSpeed() },
                                            onOpenTrackInPlayer = { trackId -> viewModel.openTrackInPlayer(trackId) },
                                            onOpenPhotoLightbox = { asset, title, badge, playlist ->
                                                viewModel.openLightbox(asset, title, badge, customPlaylist = playlist)
                                            },
                                            onSavePhotos = { photos -> viewModel.savePhotosToDownloads(photos) },
                                            onToggleSearchBar = { viewModel.toggleTimelineSearchBar() },
                                            onUpdateSearchQuery = { viewModel.updateTimelineSearchQuery(it) },
                                            onRescanFolders = { viewModel.rescanAllFolders() },
                                            onRemoveRoom = { viewModel.removeRoom(activeRoom.id) },
                                            onOpenPlaybackSettings = { viewModel.openPlaybackSettings(activeRoom.id) },
                                            onTogglePeekFullArchive = { viewModel.togglePeekFullArchive(activeRoom.id) },
                                            showBackButton = false,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        RoomDetailPlaceholder(
                                            onSelectFirstRoom = {
                                                state.rooms.firstOrNull()?.id?.let { viewModel.openRoomTimeline(it) }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        BottomTab.GALLERY -> {
                            Row(modifier = Modifier.fillMaxSize()) {
                                val isAudioCategory = state.galleryCategory == GalleryCategory.AUDIO
                                val validSelectedAudio = selectedGalleryAudioItem?.let { sel ->
                                    state.galleryAudioItems.firstOrNull { it.id == sel.id }
                                }
                                val validSelectedGrid = selectedGalleryItem?.let { sel ->
                                    state.galleryGridItems.firstOrNull { it.id == sel.id }
                                }
                                val currentSelectedAudio: GalleryAudioItem? = when {
                                    isAudioCategory -> validSelectedAudio ?: state.galleryAudioItems.firstOrNull()
                                    validSelectedAudio != null -> validSelectedAudio
                                    else -> null
                                }
                                val currentSelectedGrid: GalleryGridItem? = when {
                                    isAudioCategory -> null
                                    currentSelectedAudio != null -> null
                                    else -> validSelectedGrid ?: state.galleryGridItems.firstOrNull()
                                }
                                GalleryScreen(
                                    state = state,
                                    onSelectCategory = { cat ->
                                        viewModel.selectGalleryCategory(cat)
                                        if (cat == GalleryCategory.AUDIO) {
                                            selectedGalleryItem = null
                                        } else if (cat == GalleryCategory.PHOTO || cat == GalleryCategory.VIDEO) {
                                            selectedGalleryAudioItem = null
                                        }
                                    },
                                    onToggleSortOrder = { viewModel.toggleGallerySortOrder() },
                                    onToggleFavoritesFilter = { viewModel.toggleGalleryFavoritesFilter() },
                                    onToggleAudioFavorite = { viewModel.toggleAudioFavorite(it) },
                                    onToggleGridFavorite = { viewModel.toggleGridFavorite(it) },
                                    onOpenDateFilterDialog = { viewModel.openGalleryDateDialog() },
                                    onCloseDateFilterDialog = { viewModel.closeGalleryDateDialog() },
                                    onSelectDateFilter = { key, label -> viewModel.selectGalleryDateFilter(key, label) },
                                    onOpenRoomFilterDialog = { viewModel.openGalleryRoomDialog() },
                                    onCloseRoomFilterDialog = { viewModel.closeGalleryRoomDialog() },
                                    onSelectRoomFilter = { roomId, label -> viewModel.selectGalleryRoomFilter(roomId, label) },
                                    onToggleSearchBar = { viewModel.toggleGallerySearchBar() },
                                    onUpdateSearchQuery = { viewModel.updateGallerySearchQuery(it) },
                                    onToggleSelectionMode = { viewModel.toggleGallerySelectionMode() },
                                    onToggleItemSelection = { viewModel.toggleGalleryItemSelection(it) },
                                    onSelectAllVisibleItems = { viewModel.selectAllVisibleGalleryItems(it) },
                                    onClearSelection = { viewModel.clearGallerySelection() },
                                    onBatchFavoriteSelected = { viewModel.batchFavoriteSelectedGalleryItems() },
                                    onDownloadSelectedOrVisible = { viewModel.downloadSelectedOrVisibleGalleryMedia(it) },
                                    onOpenAddMediaDialog = { viewModel.openFolderSourceDialog() },
                                    onOpenTrackInPlayer = { trackId -> viewModel.openTrackInPlayer(trackId) },
                                    onOpenLightbox = { asset, title, badge -> viewModel.openLightbox(asset, title, badge) },
                                    onShowToast = { viewModel.showToast(it) },
                                    isDualPane = true,
                                    selectedItemId = currentSelectedGrid?.id,
                                    selectedAudioItemId = currentSelectedAudio?.id,
                                    onSelectItem = { item ->
                                        selectedGalleryItem = item
                                        selectedGalleryAudioItem = null
                                    },
                                    onSelectAudioItem = { audio ->
                                        selectedGalleryAudioItem = audio
                                        selectedGalleryItem = null
                                    },
                                    modifier = Modifier.weight(1.35f).fillMaxHeight()
                                )

                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(colors.outlineVariant)
                                )

                                GalleryDetailPane(
                                    selectedItem = currentSelectedGrid,
                                    selectedAudioItem = currentSelectedAudio,
                                    onToggleFavorite = { id ->
                                        if (currentSelectedGrid != null && currentSelectedGrid.id == id) {
                                            viewModel.toggleGridFavorite(id)
                                        } else {
                                            viewModel.toggleAudioFavorite(id)
                                        }
                                    },
                                    onOpenLightbox = { asset, title, badge -> viewModel.openLightbox(asset, title, badge) },
                                    onOpenPlayer = { trackId -> if (trackId != null) viewModel.openTrackInPlayer(trackId) },
                                    onSaveMedia = { assets -> viewModel.downloadSelectedOrVisibleGalleryMedia(assets) },
                                    onOpenRoom = { roomId ->
                                        viewModel.selectTab(BottomTab.ROOMS)
                                        viewModel.openRoomTimeline(roomId)
                                    },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }

                        BottomTab.SETTINGS -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                SettingsScreen(
                                    state = state,
                                    onUpdateUserName = { viewModel.setUserName(it, showFeedback = true) },
                                    onReopenOnboarding = { viewModel.reopenOnboarding() },
                                    onOpenPlaybackSettings = { viewModel.openPlaybackSettings(it) },
                                    onSelectThemeMode = { viewModel.setThemeMode(it) },
                                    onSelectAccentColor = { viewModel.setAccentColor(it) },
                                    onSelectAppIcon = { viewModel.selectAppIcon(it) },
                                    onOpenAddFolder = { viewModel.openFolderSourceDialog() },
                                    onOpenGoogleDriveBrowser = { viewModel.openGoogleDriveBrowser() },
                                    onClearCache = { viewModel.clearMediaCache() },
                                    onRescanFolders = { viewModel.rescanAllFolders() },
                                    onRemoveRoom = { viewModel.removeRoom(it) },
                                    modifier = Modifier.widthIn(max = 680.dp).fillMaxHeight()
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (activeRoom != null) {
                TimelineScreen(
                    room = activeRoom,
                    state = state,
                    onBack = { viewModel.closeRoomTimeline() },
                    onOpenGallery = { viewModel.openGalleryFromTimeline() },
                    onSelectFilter = { viewModel.selectTimelineFilter(it) },
                    onToggleMessageFavorite = { viewModel.toggleMessageFavorite(it) },
                    onToggleVoicePlay = { msgId, asset -> viewModel.toggleInlineVoicePlayback(msgId, asset) },
                    onSeekVoiceFraction = { viewModel.seekPlayerFraction(it) },
                    onCycleVoiceSpeed = { viewModel.cycleInlineSpeed() },
                    onOpenTrackInPlayer = { trackId -> viewModel.openTrackInPlayer(trackId) },
                    onOpenPhotoLightbox = { asset, title, badge, playlist ->
                        viewModel.openLightbox(asset, title, badge, customPlaylist = playlist)
                    },
                    onSavePhotos = { photos -> viewModel.savePhotosToDownloads(photos) },
                    onToggleSearchBar = { viewModel.toggleTimelineSearchBar() },
                    onUpdateSearchQuery = { viewModel.updateTimelineSearchQuery(it) },
                    onRescanFolders = { viewModel.rescanAllFolders() },
                    onRemoveRoom = { viewModel.removeRoom(activeRoom.id) },
                    onOpenPlaybackSettings = { viewModel.openPlaybackSettings(activeRoom.id) },
                    onTogglePeekFullArchive = { viewModel.togglePeekFullArchive(activeRoom.id) }
                )
            } else {
                Scaffold(
                    containerColor = colors.surfaceCanvas,
                    bottomBar = {
                        MediaWaveBottomBar(
                            selectedTab = state.selectedTab,
                            onSelectTab = { viewModel.selectTab(it) }
                        )
                    }
                ) { innerPadding ->
                    val miniPlayerExtraPadding = if (isOverlayPlayerVisible && !state.isPlayerExpanded) 74.dp else 0.dp
                    val contentModifier = Modifier.padding(
                        bottom = innerPadding.calculateBottomPadding() + miniPlayerExtraPadding
                    )
                    when (state.selectedTab) {
                        BottomTab.ROOMS -> RoomsScreen(
                            state = state,
                            onSearchChange = { viewModel.updateRoomSearch(it) },
                            onSelectTagFilter = { viewModel.selectRoomTagFilter(it) },
                            onOpenRoom = { roomId -> viewModel.openRoomTimeline(roomId) },
                            onSelectDeviceFolder = { viewModel.openFolderSourceDialog() },
                            onSelectZipArchive = launchZipPicker,
                            onSelectGoogleDriveFolder = { viewModel.openGoogleDriveBrowser() },
                            modifier = contentModifier
                        )

                        BottomTab.GALLERY -> GalleryScreen(
                            state = state,
                            onSelectCategory = { viewModel.selectGalleryCategory(it) },
                            onToggleSortOrder = { viewModel.toggleGallerySortOrder() },
                            onToggleFavoritesFilter = { viewModel.toggleGalleryFavoritesFilter() },
                            onToggleAudioFavorite = { viewModel.toggleAudioFavorite(it) },
                            onToggleGridFavorite = { viewModel.toggleGridFavorite(it) },
                            onOpenDateFilterDialog = { viewModel.openGalleryDateDialog() },
                            onCloseDateFilterDialog = { viewModel.closeGalleryDateDialog() },
                            onSelectDateFilter = { key, label -> viewModel.selectGalleryDateFilter(key, label) },
                            onOpenRoomFilterDialog = { viewModel.openGalleryRoomDialog() },
                            onCloseRoomFilterDialog = { viewModel.closeGalleryRoomDialog() },
                            onSelectRoomFilter = { roomId, label -> viewModel.selectGalleryRoomFilter(roomId, label) },
                            onToggleSearchBar = { viewModel.toggleGallerySearchBar() },
                            onUpdateSearchQuery = { viewModel.updateGallerySearchQuery(it) },
                            onToggleSelectionMode = { viewModel.toggleGallerySelectionMode() },
                            onToggleItemSelection = { viewModel.toggleGalleryItemSelection(it) },
                            onSelectAllVisibleItems = { viewModel.selectAllVisibleGalleryItems(it) },
                            onClearSelection = { viewModel.clearGallerySelection() },
                            onBatchFavoriteSelected = { viewModel.batchFavoriteSelectedGalleryItems() },
                            onDownloadSelectedOrVisible = { viewModel.downloadSelectedOrVisibleGalleryMedia(it) },
                            onOpenAddMediaDialog = { viewModel.openFolderSourceDialog() },
                            onOpenTrackInPlayer = { trackId -> viewModel.openTrackInPlayer(trackId) },
                            onOpenLightbox = { asset, title, badge -> viewModel.openLightbox(asset, title, badge) },
                            onShowToast = { viewModel.showToast(it) },
                            modifier = contentModifier
                        )

                        BottomTab.SETTINGS -> SettingsScreen(
                            state = state,
                            onUpdateUserName = { viewModel.setUserName(it, showFeedback = true) },
                            onReopenOnboarding = { viewModel.reopenOnboarding() },
                            onOpenPlaybackSettings = { viewModel.openPlaybackSettings(it) },
                            onSelectThemeMode = { viewModel.setThemeMode(it) },
                            onSelectAccentColor = { viewModel.setAccentColor(it) },
                            onSelectAppIcon = { viewModel.selectAppIcon(it) },
                            onOpenAddFolder = { viewModel.openFolderSourceDialog() },
                            onOpenGoogleDriveBrowser = { viewModel.openGoogleDriveBrowser() },
                            onClearCache = { viewModel.clearMediaCache() },
                            onRescanFolders = { viewModel.rescanAllFolders() },
                            onRemoveRoom = { viewModel.removeRoom(it) },
                            modifier = contentModifier
                        )
                    }
                }
            }
        }

        // Sleek Floating Mini-Player Overlay
        AnimatedVisibility(
            visible = isOverlayPlayerVisible && !state.isPlayerExpanded,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = if (isExpanded) {
                Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 24.dp, bottom = 20.dp)
                    .widthIn(max = 380.dp)
            } else {
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        start = 12.dp,
                        end = 12.dp,
                        bottom = if (activeRoom != null) 14.dp else 74.dp
                    )
            }
        ) {
            state.currentTrack?.let { track ->
                CollapsedMiniPlayerOverlay(
                    track = track,
                    state = state,
                    onExpand = { viewModel.expandPlayer() },
                    onTogglePlayPause = { viewModel.togglePlayerPlayPause() },
                    onDismissPlayer = { viewModel.dismissPlayer() }
                )
            }
        }

        // Call-Style Voice Screen Overlay (Full-screen on phone, Centered 2-col modal on Tablet/Fold)
        AnimatedVisibility(
            visible = isOverlayPlayerVisible && state.isPlayerExpanded,
            enter = slideInVertically(initialOffsetY = { it / 3 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 3 }) + fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            PlayerScreen(
                state = state,
                isExpanded = isExpanded,
                onTogglePlayPause = { viewModel.togglePlayerPlayPause() },
                onSeekFraction = { viewModel.seekPlayerFraction(it) },
                onSkipPrevious = { viewModel.skipPreviousTrack() },
                onSkipNext = { viewModel.skipNextTrack() },
                onToggleFavorite = { viewModel.toggleCurrentTrackFavorite() },
                onCycleSpeed = { viewModel.cyclePlayerSpeed() },
                onToggleRepeat = { viewModel.toggleRepeat() },
                onAttachVideoSurface = { surface -> viewModel.attachVideoSurface(surface) },
                onDetachVideoSurface = { surface -> viewModel.detachVideoSurface(surface) },
                onDownloadTrack = { viewModel.downloadCurrentTrack() },
                onShareTrack = { viewModel.shareCurrentTrack() },
                onOpenLinkedRoom = { roomId ->
                    viewModel.collapsePlayer()
                    viewModel.selectTab(BottomTab.ROOMS)
                    viewModel.openRoomTimeline(roomId)
                },
                onCollapse = { viewModel.collapsePlayer() },
                onDismissPlayer = { viewModel.dismissPlayer() },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Playback Per-Member Settings Dialog
        state.activePlaybackSettingsRoomId?.let { targetRoomId ->
            val targetRoom = state.rooms.firstOrNull { it.id == targetRoomId }
            if (targetRoom != null) {
                val targetMessages = remember(state.messages, targetRoomId) {
                    state.messages.filter { it.roomId == targetRoomId }
                }
                PlaybackSettingsDialog(
                    room = targetRoom,
                    roomMessages = targetMessages,
                    existingConfig = state.playbackConfigs[targetRoomId],
                    hasNotificationPermission = hasNotificationPermission,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onSave = { config -> viewModel.saveRoomPlaybackConfig(config) },
                    onTestNotification5s = {
                        viewModel.triggerTestPlaybackNotification(targetRoomId, isVoice = false, delaySeconds = 5)
                    },
                    onTestIncomingCallNow = {
                        viewModel.triggerImmediateTestIncomingCall(targetRoomId)
                    },
                    onTestIncomingCall5s = {
                        viewModel.triggerTestPlaybackNotification(targetRoomId, isVoice = true, delaySeconds = 5)
                    },
                    onDismiss = { viewModel.closePlaybackSettings() }
                )
            }
        }

        // Foreground Incoming Voice Call Overlay (VoiceCallMode.INCOMING_CALL)
        AnimatedVisibility(
            visible = state.incomingCallEvent != null,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it / 4 }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 4 }),
            modifier = Modifier.fillMaxSize()
        ) {
            state.incomingCallEvent?.let { callEvent ->
                val matchedRoom = state.rooms.firstOrNull { it.id == callEvent.roomId }
                val incomingTrack = remember(callEvent, matchedRoom) {
                    PlayerTrack(
                        id = callEvent.trackId ?: "incoming_${callEvent.eventId}",
                        title = "ボイスメッセージ",
                        artist = callEvent.roomTitle,
                        artistRole = matchedRoom?.tagLabel ?: "アーカイブプレイバック",
                        artworkAsset = callEvent.avatarAsset ?: matchedRoom?.primaryAvatarAsset.orEmpty(),
                        audioAsset = "",
                        qualityOverlayBadge = "VOICE",
                        tags = emptyList(),
                        totalSeconds = 30,
                        initialPositionSeconds = 0,
                        linkedChat = LinkedChatExcerpt(
                            roomId = callEvent.roomId,
                            senderName = callEvent.roomTitle,
                            avatarAsset = callEvent.avatarAsset ?: matchedRoom?.primaryAvatarAsset.orEmpty(),
                            timestamp = callEvent.originalTimeLabel,
                            excerpt = "${callEvent.roomTitle} からのボイスメッセージ着信"
                        ),
                        transcript = emptyList()
                    )
                }
                val incomingState = remember(state, incomingTrack) {
                    state.copy(
                        tracks = listOf(incomingTrack),
                        currentTrackIndex = 0,
                        isPlayerPlaying = false
                    )
                }
                PlayerScreen(
                    state = incomingState,
                    isExpanded = isExpanded,
                    callMode = VoiceCallMode.INCOMING_CALL,
                    onAnswerIncomingCall = { viewModel.answerIncomingCall() },
                    onDeclineIncomingCall = { viewModel.declineIncomingCall() },
                    onTogglePlayPause = { viewModel.answerIncomingCall() },
                    onSeekFraction = {},
                    onSkipPrevious = {},
                    onSkipNext = {},
                    onToggleFavorite = {},
                    onCycleSpeed = {},
                    onToggleRepeat = {},
                    onOpenLinkedRoom = { roomId ->
                        viewModel.declineIncomingCall()
                        viewModel.selectTab(BottomTab.ROOMS)
                        viewModel.openRoomTimeline(roomId)
                    },
                    onCollapse = { viewModel.declineIncomingCall() },
                    onDismissPlayer = { viewModel.declineIncomingCall() },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // First-Launch 3-Step Onboarding Wizard Overlay
        AnimatedVisibility(
            visible = !state.hasCompletedOnboarding,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            OnboardingScreen(
                state = state,
                isExpanded = isExpanded,
                onUpdateUserName = { viewModel.setUserName(it, showFeedback = false) },
                onSelectThemeMode = { viewModel.setThemeMode(it) },
                onSelectAccentColor = { viewModel.setAccentColor(it) },
                onPickDeviceFolder = { folderPickerLauncher.launch(null) },
                onPickZipArchive = launchZipPicker,
                onOpenGoogleDriveBrowser = { viewModel.openGoogleDriveBrowser() },
                onComplete = { viewModel.completeOnboarding() },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Folder Source Selection Dialog
        if (state.showFolderSourceDialog) {
            FolderSourceSelectionDialog(
                accountLabel = state.googleDriveAccountLabel,
                onSelectLocalDeviceFolder = {
                    viewModel.closeFolderSourceDialog()
                    folderPickerLauncher.launch(null)
                },
                onSelectZipArchive = {
                    viewModel.closeFolderSourceDialog()
                    launchZipPicker()
                },
                onSelectGoogleDriveFolder = {
                    viewModel.openGoogleDriveBrowser()
                },
                onDismiss = { viewModel.closeFolderSourceDialog() }
            )
        }

        // Google Drive Browser Dialog (Developer flavor only)
        if (BuildConfig.ENABLE_DIRECT_DRIVE && state.showGoogleDriveBrowser) {
            GoogleDriveBrowserDialog(
                state = state,
                onRequestDeviceAccountSignIn = {
                    runCatching {
                        @Suppress("DEPRECATION")
                        val intent = AccountManager.newChooseAccountIntent(
                            null,
                            null,
                            arrayOf("com.google"),
                            null,
                            null,
                            null,
                            null
                        )
                        googleAccountPickerLauncher.launch(intent)
                    }.onFailure {
                        viewModel.showToast("端末のアカウント選択画面を開けませんでした。「OAuthトークン設定」をご利用ください")
                    }
                },
                onSaveManualCredentials = { token, apiKey ->
                    viewModel.saveGoogleDriveManualCredentials(token, apiKey)
                },
                onSignOut = { viewModel.signOutGoogleDrive() },
                onSelectRootTab = { rootId -> viewModel.selectGoogleDriveRootTab(rootId) },
                onNavigateIntoFolder = { folder -> viewModel.navigateIntoGoogleDriveFolder(folder) },
                onNavigateToBreadcrumb = { idx -> viewModel.navigateToGoogleDriveBreadcrumb(idx) },
                onNavigateUp = { viewModel.navigateUpGoogleDriveFolder() },
                onSearchOrOpenInput = { input -> viewModel.searchOrOpenGoogleDriveInput(input) },
                onImportFolder = { folderId, folderName ->
                    viewModel.importGoogleDriveFolder(folderId, folderName)
                },
                onDismiss = { viewModel.closeGoogleDriveBrowser() }
            )
        }

        // Unified Fullscreen Photo & Video Viewer (100% Opaque Obsidian)
        state.lightboxPreview?.let { preview ->
            LightboxImageDialog(
                items = preview.items,
                currentIndex = preview.currentIndex,
                onNext = { viewModel.nextLightboxMedia() },
                onPrevious = { viewModel.previousLightboxMedia() },
                onSelectIndex = { viewModel.setLightboxMediaIndex(it) },
                onSaveMedia = { assetPath -> viewModel.downloadSelectedOrVisibleGalleryMedia(listOf(assetPath)) },
                onDismiss = { lastPosSec -> viewModel.closeLightbox(lastPosSec) }
            )
        }

        // Floating Toast Banner
        AnimatedVisibility(
            visible = state.statusToastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 74.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = colors.surfaceCard,
                shadowElevation = 8.dp
            ) {
                Text(
                    text = state.statusToastMessage.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textPrimary,
                    modifier = Modifier
                        .border(1.dp, colors.outlineVariant, CircleShape)
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                )
            }
        }
    }
    }
}

@Composable
private fun CollapsedMiniPlayerOverlay(
    track: PlayerTrack,
    state: MediaWaveUiState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onDismissPlayer: () -> Unit
) {
    val colors = SlopeTheme.colors
    val progress = (state.currentPositionSeconds.toFloat() / track.totalSeconds.coerceAtLeast(1))
        .coerceIn(0f, 1f)
    var dragUpPx by remember { mutableFloatStateOf(0f) }

    val callBarBg = Color(0xFF131D28) // 100% opaque deep slate active-call bar
    val callBarBorder = Color(0xFF283B4F)
    val callTeal = Color(0xFF2DD4BF)

    val avatarAsset = remember(track.linkedChat.avatarAsset, track.artworkAsset) {
        val candidate = track.linkedChat.avatarAsset.ifBlank { track.artworkAsset }
        val lower = candidate.lowercase(java.util.Locale.ROOT)
        val isImage = candidate.isNotBlank() &&
            !candidate.startsWith("stitch/") &&
            !candidate.startsWith("audio#") &&
            !lower.endsWith(".mp3") &&
            !lower.endsWith(".m4a") &&
            !lower.endsWith(".wav") &&
            !lower.endsWith(".mp4")
        if (isImage) candidate else null
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = callBarBg,
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, callBarBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onExpand)
            .pointerInput(onExpand) {
                detectVerticalDragGestures(
                    onDragStart = { dragUpPx = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        if (dragAmount < 0f) {
                            change.consume()
                            dragUpPx += -dragAmount
                            if (dragUpPx > 24f) {
                                dragUpPx = 0f
                                onExpand()
                            }
                        }
                    },
                    onDragEnd = { dragUpPx = 0f },
                    onDragCancel = { dragUpPx = 0f }
                )
            }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.size(40.dp)) {
                    if (avatarAsset != null) {
                        AssetImage(
                            assetPath = avatarAsset,
                            contentDescription = track.artist,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .border(1.5.dp, if (state.isPlayerPlaying) callTeal else callBarBorder, CircleShape),
                            contentScale = ContentScale.Crop,
                            maxDim = 140
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(Color(0xFF1D2C3D))
                                .border(1.5.dp, if (state.isPlayerPlaying) callTeal else callBarBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = null,
                                tint = callTeal,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Active Call Dot Indicator
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(callBarBg)
                            .padding(1.5.dp)
                            .clip(CircleShape)
                            .background(if (state.isPlayerPlaying) callTeal else Color(0xFF64748B))
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = track.artist.ifBlank { track.title },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF8FAFC),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${if (state.isPlayerPlaying) "通話中" else "一時停止"} • ${formatDurationSeconds(state.currentPositionSeconds)} / ${formatDurationSeconds(track.totalSeconds)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = if (state.isPlayerPlaying) callTeal else Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.accentPrimary)
                        .clickable(onClick = onTogglePlayPause),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlayerPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (state.isPlayerPlaying) "一時停止" else "再生",
                        tint = colors.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0x33EF4444))
                        .clickable(onClick = onDismissPlayer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CallEnd,
                        contentDescription = "通話を終了",
                        tint = Color(0xFFFCA5A5),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color(0xFF1F2F40))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(colors.accentPrimary)
                )
            }
        }
    }
}
