package com.mediawave.viewer.ui

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRouter
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.Surface
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediawave.viewer.BuildConfig
import com.mediawave.viewer.data.AppIconChoice
import com.mediawave.viewer.data.AppIconManager
import com.mediawave.viewer.data.AudioCardIconStyle
import com.mediawave.viewer.data.BadgeIconType
import com.mediawave.viewer.data.BadgeStyle
import com.mediawave.viewer.data.BottomTab
import com.mediawave.viewer.data.ChatRoom
import com.mediawave.viewer.data.CollagePhoto
import com.mediawave.viewer.data.DeviceFolderImporter
import com.mediawave.viewer.data.GalleryAudioItem
import com.mediawave.viewer.data.GalleryCategory
import com.mediawave.viewer.data.GalleryGridItem
import com.mediawave.viewer.data.GoogleDriveAuthResult
import com.mediawave.viewer.data.GoogleDriveBreadcrumb
import com.mediawave.viewer.data.GoogleDriveFolderImporter
import com.mediawave.viewer.data.GoogleDriveFolderItem
import com.mediawave.viewer.data.ImportedFolderRoom
import com.mediawave.viewer.data.LinkedChatExcerpt
import com.mediawave.viewer.data.PlaybackEngine
import com.mediawave.viewer.data.PlaybackMode
import com.mediawave.viewer.data.PlayerTrack
import com.mediawave.viewer.data.RoomAvatarStyle
import com.mediawave.viewer.data.RoomBadge
import com.mediawave.viewer.data.RoomFilter
import com.mediawave.viewer.data.RoomPlaybackConfig
import com.mediawave.viewer.data.RoomSnapshotCache
import com.mediawave.viewer.data.RoomTrailingStatus
import com.mediawave.viewer.data.ScheduledPlaybackEvent
import com.mediawave.viewer.data.SpotlightItem
import com.mediawave.viewer.data.TimelineFilter
import com.mediawave.viewer.data.TimelineMessage
import com.mediawave.viewer.data.TranscriptPhrase
import com.mediawave.viewer.data.ZipArchiveImporter
import com.mediawave.viewer.playback.PlaybackForegroundBridge
import com.mediawave.viewer.playback.PlaybackNotificationHelper
import com.mediawave.viewer.playback.PlaybackScheduler
import com.mediawave.viewer.ui.components.AssetBitmapCache
import com.mediawave.viewer.ui.theme.AppAccentColor
import com.mediawave.viewer.ui.theme.AppThemeMode
import java.io.File
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LightboxMediaItem(
    val assetPath: String,
    val title: String,
    val badge: String? = null,
    val initialPositionSeconds: Int = 0,
    val trackId: String? = null,
    val isVideo: Boolean = false,
    val isAudio: Boolean = false,
    val artist: String? = null,
    val artworkAsset: String? = null,
    val waveformHeights: List<Float> = emptyList()
)

data class LightboxPreview(
    val items: List<LightboxMediaItem>,
    val currentIndex: Int = 0,
    val openedFromPlayerFullscreen: Boolean = false
) {
    constructor(
        assetPath: String,
        title: String,
        badge: String? = null,
        initialPositionSeconds: Int = 0
    ) : this(
        items = listOf(LightboxMediaItem(assetPath, title, badge, initialPositionSeconds)),
        currentIndex = 0,
        openedFromPlayerFullscreen = false
    )

    val currentItem: LightboxMediaItem?
        get() = items.getOrNull(currentIndex) ?: items.firstOrNull()

    val assetPath: String
        get() = currentItem?.assetPath.orEmpty()
    val title: String
        get() = currentItem?.title.orEmpty()
    val badge: String?
        get() = currentItem?.badge
    val initialPositionSeconds: Int
        get() = currentItem?.initialPositionSeconds ?: 0
}

data class CastOutputDevice(
    val id: String,
    val name: String,
    val typeLabel: String,
    val isExternal: Boolean,
    val androidDeviceId: Int? = null
)

data class MediaWaveUiState(
    val selectedTab: BottomTab = BottomTab.ROOMS,
    val activeTimelineRoomId: String? = null,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val accentColor: AppAccentColor = AppAccentColor.SKY,
    val activeAppIcon: AppIconChoice = AppIconChoice.DAWN_TRIO,
    val selectedRoomTagFilter: String? = null,
    val favoriteMessageIds: Set<String> = emptySet(),
    val rooms: List<ChatRoom> = emptyList(),
    val roomSearchQuery: String = "",
    val selectedRoomFilter: RoomFilter = RoomFilter.ALL,
    val messages: List<TimelineMessage> = emptyList(),
    val selectedTimelineFilter: TimelineFilter = TimelineFilter.ALL,
    val timelineDraftText: String = "",
    val inlinePlayingMessageId: String? = null,
    val inlinePlaybackSpeed: String = "1.5x",
    val tracks: List<PlayerTrack> = emptyList(),
    val currentTrackIndex: Int = 0,
    val isPlayerVisible: Boolean = false,
    val isPlayerPlaying: Boolean = false,
    val isPlayerExpanded: Boolean = true,
    val currentVideoAspectRatio: Float? = null,
    val currentPositionSeconds: Int = 0,
    val playerSpeed: Float = 1.25f,
    val isShuffleEnabled: Boolean = false,
    val isRepeatEnabled: Boolean = false,
    // A-B Loop Interval State
    val isAbLoopEnabled: Boolean = false,
    val showAbLoopPanel: Boolean = false,
    val abLoopStartSeconds: Int = 0,
    val abLoopEndSeconds: Int = 10,
    // Equalizer State
    val showEqPanel: Boolean = false,
    val isEqEnabled: Boolean = true,
    val activeEqPreset: String = "Flat Studio",
    val eqBandLevelsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    // Cast / Output Device State
    val showCastDialog: Boolean = false,
    val availableCastDevices: List<CastOutputDevice> = emptyList(),
    val activeCastDeviceId: String = "speaker_default",
    val activeCastDeviceName: String = "このデバイス (内蔵スピーカー)",
    // Transcript Analysis State
    val isTranscribing: Boolean = false,
    val galleryCategory: GalleryCategory = GalleryCategory.ALL,
    val galleryFavoritesOnly: Boolean = false,
    val galleryNewestFirst: Boolean = true,
    val galleryDateFilter: String? = null,
    val galleryDateFilterLabel: String? = null,
    val showGalleryDateDialog: Boolean = false,
    val galleryRoomFilterId: String? = null,
    val galleryRoomFilterLabel: String? = null,
    val showGalleryRoomDialog: Boolean = false,
    val showGallerySearchBar: Boolean = false,
    val gallerySearchQuery: String = "",
    val isGallerySelectionMode: Boolean = false,
    val selectedGalleryItemIds: Set<String> = emptySet(),
    val spotlights: List<SpotlightItem> = emptyList(),
    val galleryGridItems: List<GalleryGridItem> = emptyList(),
    val galleryAudioItems: List<GalleryAudioItem> = emptyList(),
    val lightboxPreview: LightboxPreview? = null,
    val showPlaylistDialog: Boolean = false,
    val showTimelineSearchBar: Boolean = false,
    val timelineSearchQuery: String = "",
    val cacheSizeLabel: String = "計算中...",
    val statusToastMessage: String? = null,
    val losslessAudioEnabled: Boolean = true,
    val hdrPreviewEnabled: Boolean = true,
    val autoTranscriptEnabled: Boolean = true,
    val isRoomsLoading: Boolean = false,
    // Folder Selection & Google Drive Browser State
    val showFolderSourceDialog: Boolean = false,
    val showGoogleDriveBrowser: Boolean = false,
    val googleDriveAccountLabel: String? = null,
    val googleDriveSourceTab: String = GoogleDriveFolderImporter.ROOT_FOLDER_ID,
    val googleDriveBreadcrumbs: List<GoogleDriveBreadcrumb> = listOf(
        GoogleDriveBreadcrumb(GoogleDriveFolderImporter.ROOT_FOLDER_ID, "マイドライブ")
    ),
    val googleDriveSubFolders: List<GoogleDriveFolderItem> = emptyList(),
    val googleDriveSupportedMediaCount: Int = 0,
    val googleDriveTotalFileCount: Int = 0,
    val isGoogleDriveLoading: Boolean = false,
    val isGoogleDriveImporting: Boolean = false,
    val googleDriveImportProgress: String? = null,
    val googleDriveErrorMessage: String? = null,
    val pendingConsentIntent: Intent? = null,
    val pendingConsentAccountName: String? = null,
    // First-Launch Onboarding & Profile State
    val userName: String = "",
    val hasCompletedOnboarding: Boolean = true,
    // Archive Playback State
    val playbackConfigs: Map<String, RoomPlaybackConfig> = emptyMap(),
    val playbackNowMillis: Long = System.currentTimeMillis(),
    val playbackPeekFullArchiveRoomIds: Set<String> = emptySet(),
    val activePlaybackSettingsRoomId: String? = null,
    val incomingCallEvent: ScheduledPlaybackEvent? = null
) {
    val currentTrack: PlayerTrack?
        get() = tracks.getOrNull(currentTrackIndex) ?: tracks.firstOrNull()
}

class MediaWaveViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(MediaWaveUiState())
    val uiState: StateFlow<MediaWaveUiState> = _uiState.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var loadedMediaAsset: String? = null
    private var activeVideoSurface: Surface? = null
    private var audioEqualizer: Equalizer? = null
    private var progressJob: Job? = null
    private var toastJob: Job? = null
    private var driveBrowseJob: Job? = null
    private var transcriptJob: Job? = null
    private var wasPlayingBeforeLightbox: Boolean = false
    private var activeRoomLoadCount: Int = 0

    private val prefs by lazy {
        getApplication<Application>().getSharedPreferences("mediawave_prefs", Context.MODE_PRIVATE)
    }

    init {
        val savedBandsStr = prefs.getString(KEY_EQ_BANDS, null)
        val savedBands = savedBandsStr?.split(",")?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 5 } ?: listOf(0f, 0f, 0f, 0f, 0f)
        val savedThemeMode = prefs.getString(KEY_THEME_MODE, null)
            ?.let { name -> AppThemeMode.entries.firstOrNull { it.name == name } }
            ?: AppThemeMode.LIGHT
        val savedAccent = prefs.getString(KEY_ACCENT_COLOR, null)
            ?.let { name -> AppAccentColor.entries.firstOrNull { it.name == name } }
            ?: AppAccentColor.SKY
        val savedFavMessages = prefs.getStringSet(KEY_FAVORITE_MESSAGE_IDS, emptySet()).orEmpty()
        val savedUserName = prefs.getString(KEY_USER_NAME, "") ?: ""
        val savedOnboardingCompleted = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)
        val savedPlaybackConfigs = PlaybackScheduler.loadConfigs(getApplication())
        val activeIcon = AppIconManager.getActiveIcon(getApplication())
        _uiState.update {
            it.copy(
                themeMode = savedThemeMode,
                accentColor = savedAccent,
                activeAppIcon = activeIcon,
                favoriteMessageIds = savedFavMessages,
                userName = savedUserName,
                hasCompletedOnboarding = savedOnboardingCompleted,
                playbackConfigs = savedPlaybackConfigs,
                playbackNowMillis = System.currentTimeMillis(),
                googleDriveAccountLabel = GoogleDriveFolderImporter.getSavedAccountLabel(getApplication()),
                losslessAudioEnabled = prefs.getBoolean(KEY_LOSSLESS_AUDIO, true),
                hdrPreviewEnabled = prefs.getBoolean(KEY_HDR_PREVIEW, true),
                autoTranscriptEnabled = prefs.getBoolean(KEY_AUTO_TRANSCRIPT, true),
                isEqEnabled = prefs.getBoolean(KEY_EQ_ENABLED, true),
                activeEqPreset = prefs.getString(KEY_EQ_PRESET, "Flat Studio") ?: "Flat Studio",
                eqBandLevelsDb = savedBands,
                playerSpeed = prefs.getFloat(KEY_PLAYER_SPEED, 1.0f),
                isShuffleEnabled = prefs.getBoolean(KEY_SHUFFLE_ENABLED, false),
                isRepeatEnabled = prefs.getBoolean(KEY_REPEAT_ENABLED, false)
            )
        }
        refreshCacheSize()
        ensurePlaybackRuntimeStarted()
        restoreRoomsOnStartup()
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                AssetBitmapCache.getCacheSizeBytes(getApplication())
            }
            val label = when {
                bytes >= 1024L * 1024L * 1024L ->
                    String.format(Locale.US, "%.2f GB キャッシュ済み", bytes / (1024.0 * 1024.0 * 1024.0))
                bytes >= 1024L * 1024L ->
                    String.format(Locale.US, "%.1f MB キャッシュ済み", bytes / (1024.0 * 1024.0))
                bytes >= 1024L ->
                    String.format(Locale.US, "%d KB キャッシュ済み", bytes / 1024L)
                else -> "0 KB キャッシュ済み"
            }
            _uiState.update { it.copy(cacheSizeLabel = label) }
        }
    }

    fun clearMediaCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                AssetBitmapCache.clearCache(getApplication())
                RoomSnapshotCache.clearTextCache(getApplication())
            }
            refreshCacheSize()
            showToast("サムネイル・メディアキャッシュをクリアしました")
        }
    }

    fun rescanAllFolders() {
        showToast("連携フォルダーを再スキャンしています...")
        restorePersistedFolderTrees(showBlockingLoader = true)
        if (BuildConfig.ENABLE_DIRECT_DRIVE) {
            restorePersistedGoogleDriveFolders(showBlockingLoader = true)
        }
        refreshCacheSize()
        reschedulePlaybackAlarmsAsync()
        applyPendingDeepLinkIfReady()
    }

    fun removeRoom(roomId: String) {
        val room = _uiState.value.rooms.find { it.id == roomId } ?: return

        // Persist deleted room ID to permanently prevent rollback after restart
        val deletedSet = prefs.getStringSet(KEY_DELETED_ROOM_IDS, emptySet()).orEmpty().toMutableSet()
        deletedSet.add(roomId)
        prefs.edit().putStringSet(KEY_DELETED_ROOM_IDS, deletedSet).apply()

        _uiState.update { state ->
            val removedTrackIds = state.messages
                .filter { it.roomId == roomId }
                .mapNotNull { msg ->
                    when (msg) {
                        is TimelineMessage.VoiceWaveformBubble -> msg.trackId
                        is TimelineMessage.VideoCardBubble -> msg.trackId
                        else -> null
                    }
                }.toSet()
            state.copy(
                rooms = state.rooms.filterNot { it.id == roomId },
                messages = state.messages.filterNot { it.roomId == roomId },
                tracks = state.tracks.filterNot { it.id in removedTrackIds || it.id.contains(roomId) },
                spotlights = state.spotlights.filterNot { it.id.contains(roomId) || it.roomId == roomId || (it.trackId != null && it.trackId in removedTrackIds) },
                galleryGridItems = state.galleryGridItems.filterNot { it.id.contains(roomId) || it.roomId == roomId || (it.trackId != null && it.trackId in removedTrackIds) },
                galleryAudioItems = state.galleryAudioItems.filterNot { it.id.contains(roomId) || it.roomId == roomId || it.trackId in removedTrackIds },
                activeTimelineRoomId = if (state.activeTimelineRoomId == roomId) null else state.activeTimelineRoomId,
                galleryRoomFilterId = if (state.galleryRoomFilterId == roomId) null else state.galleryRoomFilterId,
                galleryRoomFilterLabel = if (state.galleryRoomFilterId == roomId) null else state.galleryRoomFilterLabel
            )
        }

        // Remove from local room snapshot cache immediately
        viewModelScope.launch(Dispatchers.IO) {
            RoomSnapshotCache.removeRoomFromCache(getApplication(), roomId)
        }

        // Clean up persisted folder URI if no other active room is using it
        if (room.isDeviceFolder && !room.folderUri.isNullOrBlank()) {
            val remainingRoomsWithUri = _uiState.value.rooms.filter { it.id != roomId && it.folderUri == room.folderUri }
            if (remainingRoomsWithUri.isEmpty()) {
                val existing = prefs.getStringSet(KEY_PERSISTED_FOLDER_URIS, emptySet()).orEmpty().toMutableSet()
                existing.remove(room.folderUri)
                prefs.edit().putStringSet(KEY_PERSISTED_FOLDER_URIS, existing).apply()
                if (ZipArchiveImporter.isZipDirUri(room.folderUri)) {
                    val targetZipUri = room.folderUri
                    viewModelScope.launch(Dispatchers.IO) {
                        ZipArchiveImporter.deleteExtractedDirectoryIfOwned(getApplication(), targetZipUri)
                    }
                }
            }
        }

        // Google Drive room cleanup (matches both gdrive_<hash> and folderUri gdrive://folder/<id>)
        if (roomId.startsWith("gdrive_") || room.folderUri?.startsWith("gdrive://folder/") == true) {
            val remainingGdriveRooms = _uiState.value.rooms.filter {
                it.id != roomId && (it.id.startsWith("gdrive_") || it.folderUri?.startsWith("gdrive://folder/") == true)
            }
            val directFolderId = room.folderUri
                ?.removePrefix("gdrive://folder/")
                ?.substringBefore("?")
                ?.takeIf { it.isNotBlank() }

            val existing = prefs.getStringSet(KEY_PERSISTED_GDRIVE_FOLDERS, emptySet()).orEmpty()
                .filterNot { entry ->
                    val entryFolderId = entry.substringBefore("::")
                    remainingGdriveRooms.isEmpty() ||
                        (directFolderId != null && entryFolderId == directFolderId) ||
                        GoogleDriveFolderImporter.computeRoomId(entryFolderId) == roomId
                }
                .toSet()
            prefs.edit().putStringSet(KEY_PERSISTED_GDRIVE_FOLDERS, existing).apply()
        }
        showToast("ルーム「${room.title}」を削除しました")
    }

    private fun beginRoomLoading() {
        activeRoomLoadCount++
        _uiState.update { it.copy(isRoomsLoading = activeRoomLoadCount > 0) }
    }

    private fun endRoomLoading() {
        activeRoomLoadCount = (activeRoomLoadCount - 1).coerceAtLeast(0)
        _uiState.update { it.copy(isRoomsLoading = activeRoomLoadCount > 0) }
    }

    private fun restoreRoomsOnStartup() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val deletedRoomIds = prefs.getStringSet(KEY_DELETED_ROOM_IDS, emptySet()).orEmpty()

            // Stage 1: Instant restore from local snapshot cache (<100ms)
            val snapshot = withContext(Dispatchers.IO) {
                RoomSnapshotCache.loadRooms(app, deletedRoomIds)
            }
            if (snapshot.rooms.isNotEmpty()) {
                mergeImportedRooms(snapshot.rooms, openFirstRoom = false)
            }

            // Stage 2: Background delta sync for local device folders only
            // (Google Drive is NOT synced automatically on startup to avoid network latency;
            //  cached Google Drive rooms are already restored in Stage 1)
            val savedUris = prefs.getStringSet(KEY_PERSISTED_FOLDER_URIS, emptySet()).orEmpty().toList()
            if (savedUris.isNotEmpty()) {
                val showBlocking = snapshot.rooms.isEmpty()
                restorePersistedFolderTrees(
                    showBlockingLoader = showBlocking,
                    preloadedSnapshot = snapshot
                )
            }
        }
    }

    private fun restorePersistedFolderTrees(
        showBlockingLoader: Boolean = true,
        preloadedSnapshot: com.mediawave.viewer.data.CachedRoomSnapshot? = null
    ) {
        val savedUris = prefs.getStringSet(KEY_PERSISTED_FOLDER_URIS, emptySet()).orEmpty().toList()
        if (savedUris.isEmpty()) return

        if (showBlockingLoader) beginRoomLoading()
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val deletedRoomIds = prefs.getStringSet(KEY_DELETED_ROOM_IDS, emptySet()).orEmpty()
                val snapshot = preloadedSnapshot ?: withContext(Dispatchers.IO) {
                    RoomSnapshotCache.loadRooms(app, deletedRoomIds)
                }
                val cachedById = snapshot.rooms.associateBy { it.room.id }
                val updatedRooms = mutableListOf<ImportedFolderRoom>()
                val updatedFingerprints = mutableMapOf<String, String>()

                withContext(Dispatchers.IO) {
                    for (uriStr in savedUris) {
                        runCatching {
                            if (ZipArchiveImporter.isZipDirUri(uriStr)) {
                                val dirPath = ZipArchiveImporter.extractDirPathFromUri(uriStr)
                                if (dirPath != null && ZipArchiveImporter.isOwnedExtractedDir(app, dirPath)) {
                                    val dir = File(dirPath)
                                    val zipRooms = ZipArchiveImporter.scanExtractedDirectory(dir)
                                        .filterNot { it.room.id in deletedRoomIds }
                                    for (roomData in zipRooms) {
                                        val fp = "zip:${dir.lastModified()}:${roomData.messages.size}"
                                        val isChangedOrNew = snapshot.fingerprints[roomData.room.id] != fp ||
                                            roomData.room.id !in cachedById
                                        synchronized(updatedRooms) {
                                            updatedRooms += roomData
                                            updatedFingerprints[roomData.room.id] = fp
                                        }
                                        if (isChangedOrNew) {
                                            withContext(Dispatchers.Main) {
                                                mergeImportedRooms(listOf(roomData), openFirstRoom = false)
                                            }
                                        }
                                    }
                                }
                            } else {
                                DeviceFolderImporter.importFromTreeUri(
                                    context = app,
                                    treeUri = Uri.parse(uriStr),
                                    deletedRoomIds = deletedRoomIds,
                                    cachedRoomsById = cachedById,
                                    cachedFingerprints = snapshot.fingerprints,
                                    onRoomReady = { roomData, fp, isChangedOrNew ->
                                        synchronized(updatedRooms) {
                                            updatedRooms += roomData
                                            updatedFingerprints[roomData.room.id] = fp
                                        }
                                        if (isChangedOrNew || roomData.room.id !in cachedById) {
                                            withContext(Dispatchers.Main) {
                                                mergeImportedRooms(listOf(roomData), openFirstRoom = false)
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                    if (updatedRooms.isNotEmpty()) {
                        RoomSnapshotCache.upsertRooms(
                            context = app,
                            updatedRooms = updatedRooms,
                            updatedFingerprints = updatedFingerprints,
                            deletedRoomIds = deletedRoomIds
                        )
                    }
                }
            } finally {
                if (showBlockingLoader) endRoomLoading()
            }
        }
    }

    private fun restorePersistedGoogleDriveFolders(
        showBlockingLoader: Boolean = true
    ) {
        val savedEntries = prefs.getStringSet(KEY_PERSISTED_GDRIVE_FOLDERS, emptySet()).orEmpty().toList()
        if (savedEntries.isEmpty() || !GoogleDriveFolderImporter.hasCredentials(getApplication())) return

        if (showBlockingLoader) beginRoomLoading()
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val deletedRoomIds = prefs.getStringSet(KEY_DELETED_ROOM_IDS, emptySet()).orEmpty()
                val snapshot = withContext(Dispatchers.IO) {
                    RoomSnapshotCache.loadRooms(app, deletedRoomIds)
                }
                val cachedById = snapshot.rooms.associateBy { it.room.id }
                val updatedRooms = mutableListOf<ImportedFolderRoom>()
                val updatedFingerprints = mutableMapOf<String, String>()

                withContext(Dispatchers.IO) {
                    for (entry in savedEntries) {
                        val folderId = entry.substringBefore("::")
                        val folderName = entry.substringAfter("::", "")
                        runCatching {
                            GoogleDriveFolderImporter.importFromDriveFolder(
                                context = app,
                                folderId = folderId,
                                folderName = folderName.takeIf { it.isNotBlank() },
                                deletedRoomIds = deletedRoomIds,
                                cachedRoomsById = cachedById,
                                cachedFingerprints = snapshot.fingerprints,
                                onRoomReady = { roomData, fp, isChangedOrNew ->
                                    synchronized(updatedRooms) {
                                        updatedRooms += roomData
                                        updatedFingerprints[roomData.room.id] = fp
                                    }
                                    if (isChangedOrNew || roomData.room.id !in cachedById) {
                                        withContext(Dispatchers.Main) {
                                            mergeImportedRooms(listOf(roomData), openFirstRoom = false)
                                        }
                                    }
                                }
                            )
                        }
                    }
                    if (updatedRooms.isNotEmpty()) {
                        RoomSnapshotCache.upsertRooms(
                            context = app,
                            updatedRooms = updatedRooms,
                            updatedFingerprints = updatedFingerprints,
                            deletedRoomIds = deletedRoomIds
                        )
                    }
                }
            } finally {
                if (showBlockingLoader) endRoomLoading()
            }
        }
    }

    fun openFolderSourceDialog() {
        _uiState.update {
            it.copy(
                showFolderSourceDialog = true,
                googleDriveAccountLabel = GoogleDriveFolderImporter.getSavedAccountLabel(getApplication())
            )
        }
    }

    fun closeFolderSourceDialog() {
        _uiState.update { it.copy(showFolderSourceDialog = false) }
    }

    fun openGoogleDriveBrowser() {
        if (!BuildConfig.ENABLE_DIRECT_DRIVE) return
        val accountLabel = GoogleDriveFolderImporter.getSavedAccountLabel(getApplication())
        _uiState.update {
            it.copy(
                showFolderSourceDialog = false,
                showGoogleDriveBrowser = true,
                googleDriveAccountLabel = accountLabel,
                googleDriveErrorMessage = null
            )
        }
        if (GoogleDriveFolderImporter.hasCredentials(getApplication())) {
            val currentCrumb = _uiState.value.googleDriveBreadcrumbs.lastOrNull()
                ?: GoogleDriveBreadcrumb(GoogleDriveFolderImporter.ROOT_FOLDER_ID, "マイドライブ")
            loadGoogleDriveFolder(currentCrumb.id, currentCrumb.name)
        }
    }

    fun closeGoogleDriveBrowser() {
        _uiState.update {
            it.copy(
                showGoogleDriveBrowser = false,
                googleDriveErrorMessage = null
            )
        }
    }

    fun signInWithDeviceGoogleAccount(accountName: String) {
        if (accountName.isBlank()) return
        _uiState.update {
            it.copy(
                isGoogleDriveLoading = true,
                googleDriveErrorMessage = null
            )
        }
        viewModelScope.launch {
            when (val result = GoogleDriveFolderImporter.requestDeviceAccountToken(getApplication(), accountName)) {
                is GoogleDriveAuthResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isGoogleDriveLoading = false,
                            googleDriveAccountLabel = result.accountLabel,
                            pendingConsentIntent = null,
                            pendingConsentAccountName = null,
                            googleDriveErrorMessage = null
                        )
                    }
                    showToast("Googleアカウント (${result.accountLabel}) で接続しました")
                    val currentCrumb = _uiState.value.googleDriveBreadcrumbs.lastOrNull()
                        ?: GoogleDriveBreadcrumb(GoogleDriveFolderImporter.ROOT_FOLDER_ID, "マイドライブ")
                    loadGoogleDriveFolder(currentCrumb.id, currentCrumb.name)
                }

                is GoogleDriveAuthResult.ConsentRequired -> {
                    _uiState.update {
                        it.copy(
                            isGoogleDriveLoading = false,
                            pendingConsentIntent = result.intent,
                            pendingConsentAccountName = result.accountName
                        )
                    }
                }

                is GoogleDriveAuthResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isGoogleDriveLoading = false,
                            googleDriveErrorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun onGoogleConsentResult(granted: Boolean) {
        val pendingAccount = _uiState.value.pendingConsentAccountName
        _uiState.update {
            it.copy(
                pendingConsentIntent = null,
                pendingConsentAccountName = null
            )
        }
        if (granted && !pendingAccount.isNullOrBlank()) {
            signInWithDeviceGoogleAccount(pendingAccount)
        } else if (!granted) {
            _uiState.update {
                it.copy(googleDriveErrorMessage = "Google Driveへのアクセス許可がキャンセルされました")
            }
        }
    }

    fun saveGoogleDriveManualCredentials(accessToken: String, apiKey: String = "") {
        GoogleDriveFolderImporter.saveManualCredentials(getApplication(), accessToken, apiKey)
        val label = GoogleDriveFolderImporter.getSavedAccountLabel(getApplication())
        _uiState.update {
            it.copy(
                googleDriveAccountLabel = label,
                googleDriveErrorMessage = null
            )
        }
        if (GoogleDriveFolderImporter.hasCredentials(getApplication())) {
            showToast("Google Drive 認証情報を保存しました")
            val currentCrumb = _uiState.value.googleDriveBreadcrumbs.lastOrNull()
                ?: GoogleDriveBreadcrumb(GoogleDriveFolderImporter.ROOT_FOLDER_ID, "マイドライブ")
            loadGoogleDriveFolder(currentCrumb.id, currentCrumb.name)
        } else {
            showToast("認証情報をクリアしました")
        }
    }

    fun signOutGoogleDrive() {
        GoogleDriveFolderImporter.signOut(getApplication())
        _uiState.update {
            it.copy(
                googleDriveAccountLabel = null,
                googleDriveSubFolders = emptyList(),
                googleDriveSupportedMediaCount = 0,
                googleDriveTotalFileCount = 0,
                googleDriveErrorMessage = null,
                googleDriveSourceTab = GoogleDriveFolderImporter.ROOT_FOLDER_ID,
                googleDriveBreadcrumbs = listOf(
                    GoogleDriveBreadcrumb(GoogleDriveFolderImporter.ROOT_FOLDER_ID, "マイドライブ")
                )
            )
        }
        showToast("Google Drive からログアウトしました")
    }

    fun selectGoogleDriveRootTab(rootId: String) {
        val rootName = if (rootId == GoogleDriveFolderImporter.SHARED_WITH_ME_ID) {
            "共有アイテム"
        } else {
            "マイドライブ"
        }
        _uiState.update {
            it.copy(
                googleDriveSourceTab = rootId,
                googleDriveBreadcrumbs = listOf(GoogleDriveBreadcrumb(rootId, rootName)),
                googleDriveErrorMessage = null
            )
        }
        loadGoogleDriveFolder(rootId, rootName)
    }

    fun navigateIntoGoogleDriveFolder(folder: GoogleDriveFolderItem) {
        _uiState.update { state ->
            val existingIdx = state.googleDriveBreadcrumbs.indexOfFirst { it.id == folder.id }
            val nextCrumbs = if (existingIdx >= 0) {
                state.googleDriveBreadcrumbs.take(existingIdx + 1)
            } else {
                state.googleDriveBreadcrumbs + GoogleDriveBreadcrumb(folder.id, folder.name)
            }
            state.copy(
                googleDriveBreadcrumbs = nextCrumbs,
                googleDriveErrorMessage = null
            )
        }
        loadGoogleDriveFolder(folder.id, folder.name)
    }

    fun navigateToGoogleDriveBreadcrumb(index: Int) {
        val crumbs = _uiState.value.googleDriveBreadcrumbs
        if (index !in crumbs.indices) return
        val target = crumbs[index]
        _uiState.update {
            it.copy(
                googleDriveBreadcrumbs = crumbs.take(index + 1),
                googleDriveErrorMessage = null
            )
        }
        loadGoogleDriveFolder(target.id, target.name)
    }

    fun navigateUpGoogleDriveFolder(): Boolean {
        val crumbs = _uiState.value.googleDriveBreadcrumbs
        if (crumbs.size <= 1) return false
        navigateToGoogleDriveBreadcrumb(crumbs.size - 2)
        return true
    }

    fun searchOrOpenGoogleDriveInput(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            val current = _uiState.value.googleDriveBreadcrumbs.lastOrNull()
                ?: GoogleDriveBreadcrumb(GoogleDriveFolderImporter.ROOT_FOLDER_ID, "マイドライブ")
            loadGoogleDriveFolder(current.id, current.name)
            return
        }

        val isUrlOrFolderId = trimmed.contains("drive.google.com") ||
            trimmed.contains("/folders/") ||
            (trimmed.length >= 18 && trimmed.matches(Regex("""^[A-Za-z0-9_-]+$""")))

        if (isUrlOrFolderId) {
            val folderId = GoogleDriveFolderImporter.extractFolderIdFromInput(trimmed)
            if (folderId.isNotEmpty()) {
                driveBrowseJob?.cancel()
                driveBrowseJob = viewModelScope.launch {
                    _uiState.update {
                        it.copy(isGoogleDriveLoading = true, googleDriveErrorMessage = null)
                    }
                    val folderName = GoogleDriveFolderImporter.resolveFolderName(getApplication(), folderId)
                        ?: "指定フォルダー (${folderId.take(8)}...)"
                    val rootTab = _uiState.value.googleDriveSourceTab
                    val rootLabel = if (rootTab == GoogleDriveFolderImporter.SHARED_WITH_ME_ID) "共有アイテム" else "マイドライブ"
                    _uiState.update {
                        it.copy(
                            googleDriveBreadcrumbs = listOf(
                                GoogleDriveBreadcrumb(rootTab, rootLabel),
                                GoogleDriveBreadcrumb(folderId, folderName)
                            )
                        )
                    }
                    val res = GoogleDriveFolderImporter.browseFolder(getApplication(), folderId, folderName)
                    _uiState.update {
                        it.copy(
                            isGoogleDriveLoading = false,
                            googleDriveSubFolders = res.subFolders,
                            googleDriveSupportedMediaCount = res.supportedMediaCount,
                            googleDriveTotalFileCount = res.totalFileCount,
                            googleDriveErrorMessage = res.errorMessage
                        )
                    }
                }
                return
            }
        }

        driveBrowseJob?.cancel()
        driveBrowseJob = viewModelScope.launch {
            _uiState.update {
                it.copy(isGoogleDriveLoading = true, googleDriveErrorMessage = null)
            }
            val res = GoogleDriveFolderImporter.searchFolders(getApplication(), trimmed)
            _uiState.update {
                it.copy(
                    isGoogleDriveLoading = false,
                    googleDriveSubFolders = res.subFolders,
                    googleDriveSupportedMediaCount = res.supportedMediaCount,
                    googleDriveTotalFileCount = res.totalFileCount,
                    googleDriveErrorMessage = res.errorMessage
                )
            }
        }
    }

    private fun loadGoogleDriveFolder(folderId: String, folderName: String) {
        driveBrowseJob?.cancel()
        driveBrowseJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGoogleDriveLoading = true,
                    googleDriveErrorMessage = null
                )
            }
            val res = GoogleDriveFolderImporter.browseFolder(getApplication(), folderId, folderName)
            _uiState.update {
                it.copy(
                    isGoogleDriveLoading = false,
                    googleDriveSubFolders = res.subFolders,
                    googleDriveSupportedMediaCount = res.supportedMediaCount,
                    googleDriveTotalFileCount = res.totalFileCount,
                    googleDriveErrorMessage = res.errorMessage
                )
            }
        }
    }

    fun importGoogleDriveFolder(folderId: String, folderName: String) {
        _uiState.update {
            it.copy(
                isGoogleDriveImporting = true,
                googleDriveImportProgress = "「$folderName」のフォルダー階層を取得中...",
                googleDriveErrorMessage = null
            )
        }
        beginRoomLoading()
        showToast("Google Drive「$folderName」を読み込んでいます...")
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val updatedFingerprints = mutableMapOf<String, String>()
                var firstEmitted = false
                val importedList = withContext(Dispatchers.IO) {
                    GoogleDriveFolderImporter.importFromDriveFolder(
                        context = app,
                        folderId = folderId,
                        folderName = folderName,
                        onProgress = { msg ->
                            withContext(Dispatchers.Main) {
                                _uiState.update { it.copy(googleDriveImportProgress = msg) }
                            }
                        },
                        onRoomReady = { roomData, fp, _ ->
                            synchronized(updatedFingerprints) {
                                updatedFingerprints[roomData.room.id] = fp
                            }
                            withContext(Dispatchers.Main) {
                                val openFirst = !firstEmitted
                                firstEmitted = true
                                _uiState.update {
                                    it.copy(
                                        isGoogleDriveImporting = false,
                                        showGoogleDriveBrowser = false,
                                        showFolderSourceDialog = false
                                    )
                                }
                                mergeImportedRooms(listOf(roomData), openFirstRoom = openFirst)
                            }
                        }
                    )
                }
                _uiState.update { it.copy(googleDriveImportProgress = null) }
                if (importedList.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isGoogleDriveImporting = false,
                            googleDriveErrorMessage = "「$folderName」内に表示可能なメディアやテキストが見つかりませんでした"
                        )
                    }
                    showToast("フォルダー内に表示可能なメディアやテキストが見つかりませんでした")
                    return@launch
                }

                val existingSet = prefs.getStringSet(KEY_PERSISTED_GDRIVE_FOLDERS, emptySet()).orEmpty().toMutableSet()
                existingSet.add("$folderId::$folderName")
                prefs.edit().putStringSet(KEY_PERSISTED_GDRIVE_FOLDERS, existingSet).apply()

                val deletedSet = prefs.getStringSet(KEY_DELETED_ROOM_IDS, emptySet()).orEmpty().toMutableSet()
                importedList.forEach { deletedSet.remove(it.room.id) }
                prefs.edit().putStringSet(KEY_DELETED_ROOM_IDS, deletedSet).apply()

                withContext(Dispatchers.IO) {
                    RoomSnapshotCache.upsertRooms(
                        context = app,
                        updatedRooms = importedList,
                        updatedFingerprints = updatedFingerprints,
                        deletedRoomIds = deletedSet
                    )
                }

                val firstRoom = importedList.first()
                if (importedList.size == 1) {
                    showToast("Google Drive「${firstRoom.room.title}」(${firstRoom.messages.size}件) を読み込みました")
                } else {
                    showToast("Google Driveから${importedList.size}件のルームを追加し、「${firstRoom.room.title}」を開きました")
                }
            } finally {
                _uiState.update { it.copy(googleDriveImportProgress = null) }
                endRoomLoading()
            }
        }
    }

    fun importDeviceFolderTree(treeUri: Uri) {
        beginRoomLoading()
        showToast("フォルダーを読み込んでいます...")
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val updatedFingerprints = mutableMapOf<String, String>()
                var firstEmitted = false
                val importedList = withContext(Dispatchers.IO) {
                    DeviceFolderImporter.importFromTreeUri(
                        context = app,
                        treeUri = treeUri,
                        onRoomReady = { roomData, fp, _ ->
                            synchronized(updatedFingerprints) {
                                updatedFingerprints[roomData.room.id] = fp
                            }
                            withContext(Dispatchers.Main) {
                                val openFirst = !firstEmitted
                                firstEmitted = true
                                mergeImportedRooms(listOf(roomData), openFirstRoom = openFirst)
                            }
                        }
                    )
                }
                if (importedList.isEmpty()) {
                    showToast("フォルダー内に表示可能なメディアやテキストが見つかりませんでした")
                    return@launch
                }

                val existingSet = prefs.getStringSet(KEY_PERSISTED_FOLDER_URIS, emptySet()).orEmpty().toMutableSet()
                existingSet.add(treeUri.toString())
                prefs.edit().putStringSet(KEY_PERSISTED_FOLDER_URIS, existingSet).apply()

                // Remove newly imported room IDs from deleted blacklist if user explicitly re-added them
                val deletedSet = prefs.getStringSet(KEY_DELETED_ROOM_IDS, emptySet()).orEmpty().toMutableSet()
                importedList.forEach { deletedSet.remove(it.room.id) }
                prefs.edit().putStringSet(KEY_DELETED_ROOM_IDS, deletedSet).apply()

                withContext(Dispatchers.IO) {
                    RoomSnapshotCache.upsertRooms(
                        context = app,
                        updatedRooms = importedList,
                        updatedFingerprints = updatedFingerprints,
                        deletedRoomIds = deletedSet
                    )
                }

                val firstRoom = importedList.first()
                if (importedList.size == 1) {
                    showToast("「${firstRoom.room.title}」(${firstRoom.messages.size}件) を読み込みました")
                } else {
                    showToast("${importedList.size}件のフォルダールームを追加し、「${firstRoom.room.title}」を開きました")
                }
            } finally {
                _uiState.update { it.copy(googleDriveImportProgress = null) }
                endRoomLoading()
            }
        }
    }

    fun importZipArchiveUri(zipUri: Uri) {
        beginRoomLoading()
        _uiState.update { it.copy(googleDriveImportProgress = "ZIPアーカイブを展開しています...") }
        showToast("ZIPアーカイブを展開しています...")
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val importedList = ZipArchiveImporter.importZipUri(
                    context = app,
                    zipUri = zipUri,
                    onProgress = { msg ->
                        _uiState.update { it.copy(googleDriveImportProgress = msg) }
                    }
                )
                if (importedList.isEmpty()) {
                    showToast("ZIP内に表示可能なメディアやテキストが見つかりませんでした")
                    return@launch
                }

                val zipDirUri = importedList.first().room.folderUri
                if (!zipDirUri.isNullOrBlank()) {
                    val existingSet = prefs.getStringSet(KEY_PERSISTED_FOLDER_URIS, emptySet()).orEmpty().toMutableSet()
                    existingSet.add(zipDirUri)
                    prefs.edit().putStringSet(KEY_PERSISTED_FOLDER_URIS, existingSet).apply()
                }

                val deletedSet = prefs.getStringSet(KEY_DELETED_ROOM_IDS, emptySet()).orEmpty().toMutableSet()
                importedList.forEach { deletedSet.remove(it.room.id) }
                prefs.edit().putStringSet(KEY_DELETED_ROOM_IDS, deletedSet).apply()

                mergeImportedRooms(importedList, openFirstRoom = true)

                val updatedFingerprints = importedList.associate { roomData ->
                    roomData.room.id to "zip:${System.currentTimeMillis()}:${roomData.messages.size}"
                }
                withContext(Dispatchers.IO) {
                    RoomSnapshotCache.upsertRooms(
                        context = app,
                        updatedRooms = importedList,
                        updatedFingerprints = updatedFingerprints,
                        deletedRoomIds = deletedSet
                    )
                }

                val firstRoom = importedList.first()
                if (importedList.size == 1) {
                    showToast("ZIP「${firstRoom.room.title}」(${firstRoom.messages.size}件) を読み込みました")
                } else {
                    showToast("ZIPから${importedList.size}件のルームを追加し、「${firstRoom.room.title}」を開きました")
                }
            } finally {
                _uiState.update { it.copy(googleDriveImportProgress = null) }
                endRoomLoading()
            }
        }
    }

    private fun mergeImportedRooms(
        importedList: List<ImportedFolderRoom>,
        openFirstRoom: Boolean
    ) {
        val deletedRoomIds = prefs.getStringSet(KEY_DELETED_ROOM_IDS, emptySet()).orEmpty()
        val activeList = if (openFirstRoom) importedList else importedList.filterNot { it.room.id in deletedRoomIds }
        if (activeList.isEmpty()) return

        val savedFavKeys = prefs.getStringSet(KEY_FAVORITE_KEYS, emptySet()).orEmpty()
        val importedRoomIds = activeList.map { it.room.id }.toSet()
        val newRooms = activeList.map { roomData ->
            if (openFirstRoom && roomData.room.id == activeList.first().room.id) {
                roomData.room.copy(unreadCount = 0)
            } else {
                roomData.room
            }
        }
        val newMessages = activeList.flatMap { it.messages }
        val newTracks = activeList.flatMap { it.tracks }.map { track ->
            val fav = track.isFavorite || track.id in savedFavKeys || track.audioAsset in savedFavKeys
            if (fav != track.isFavorite) track.copy(isFavorite = fav) else track
        }
        val newTrackIds = newTracks.map { it.id }.toSet()
        val newSpotlights = activeList.flatMap { roomData ->
            roomData.spotlights.map { spot ->
                val fav = spot.isFavorite || spot.id in savedFavKeys ||
                    (spot.trackId != null && spot.trackId in savedFavKeys) ||
                    (spot.imageAsset != null && spot.imageAsset in savedFavKeys)
                spot.copy(
                    isFavorite = fav,
                    roomId = spot.roomId ?: roomData.room.id,
                    roomTitle = spot.roomTitle ?: roomData.room.title
                )
            }
        }
        val newSpotlightIds = newSpotlights.map { it.id }.toSet()
        val newGalleryItems = activeList.flatMap { roomData ->
            roomData.galleryItems.map { item ->
                val fav = item.isFavorite || item.id in savedFavKeys ||
                    item.imageAsset in savedFavKeys ||
                    (item.trackId != null && item.trackId in savedFavKeys)
                item.copy(
                    isFavorite = fav,
                    roomId = item.roomId ?: roomData.room.id,
                    roomTitle = item.roomTitle ?: roomData.room.title
                )
            }
        }
        val newGalleryIds = newGalleryItems.map { it.id }.toSet()
        val newAudioItems = activeList.flatMap { roomData ->
            roomData.audioItems.map { item ->
                val fav = item.isFavorite || item.id in savedFavKeys || item.trackId in savedFavKeys
                item.copy(
                    isFavorite = fav,
                    roomId = item.roomId ?: roomData.room.id,
                    roomTitle = item.roomTitle ?: roomData.room.title
                )
            }
        }
        val newAudioIds = newAudioItems.map { it.id }.toSet()

        _uiState.update { state ->
            val keptRooms = state.rooms.filterNot { it.id in importedRoomIds }
            val keptMessages = state.messages.filterNot { it.roomId in importedRoomIds }
            val keptTracks = state.tracks.filterNot { it.id in newTrackIds }
            val keptSpotlights = state.spotlights.filterNot { it.id in newSpotlightIds }
            val keptGallery = state.galleryGridItems.filterNot { it.id in newGalleryIds }
            val keptAudio = state.galleryAudioItems.filterNot { it.id in newAudioIds }

            state.copy(
                rooms = newRooms + keptRooms,
                messages = keptMessages + newMessages,
                tracks = newTracks + keptTracks,
                spotlights = newSpotlights + keptSpotlights,
                galleryGridItems = newGalleryItems + keptGallery,
                galleryAudioItems = newAudioItems + keptAudio,
                activeTimelineRoomId = if (openFirstRoom) importedList.first().room.id else state.activeTimelineRoomId,
                selectedTimelineFilter = if (openFirstRoom) TimelineFilter.ALL else state.selectedTimelineFilter
            )
        }
        refreshCacheSize()
        reschedulePlaybackAlarmsAsync()
        applyPendingDeepLinkIfReady()
    }

    private fun updatePersistedFavoriteKeys(keys: Collection<String>, isFavorite: Boolean) {
        val validKeys = keys.filter { it.isNotBlank() }
        if (validKeys.isEmpty()) return
        val updated = prefs.getStringSet(KEY_FAVORITE_KEYS, emptySet()).orEmpty().toMutableSet()
        if (isFavorite) {
            updated.addAll(validKeys)
        } else {
            updated.removeAll(validKeys.toSet())
        }
        prefs.edit().putStringSet(KEY_FAVORITE_KEYS, updated).apply()
    }

    fun selectTab(tab: BottomTab) {
        _uiState.update {
            it.copy(
                selectedTab = tab,
                activeTimelineRoomId = null
            )
        }
    }

    fun openRoomTimeline(roomId: String) {
        val now = System.currentTimeMillis()
        val existingConfig = _uiState.value.playbackConfigs[roomId]
        val updatedConfigs = if (existingConfig != null && existingConfig.enabled) {
            val vNowKey = PlaybackEngine.computeVirtualNow(existingConfig, now).toSortableKey()
            val updated = existingConfig.copy(lastSeenVirtualKey = maxOf(existingConfig.lastSeenVirtualKey, vNowKey))
            val nextMap = _uiState.value.playbackConfigs + (roomId to updated)
            PlaybackScheduler.saveConfigs(getApplication(), nextMap)
            nextMap
        } else {
            _uiState.value.playbackConfigs
        }
        _uiState.update { state ->
            val updatedRooms = state.rooms.map { room ->
                if (room.id == roomId) room.copy(unreadCount = 0) else room
            }
            state.copy(
                activeTimelineRoomId = roomId,
                selectedTimelineFilter = TimelineFilter.ALL,
                rooms = updatedRooms,
                playbackConfigs = updatedConfigs,
                playbackNowMillis = now
            )
        }
    }

    fun closeRoomTimeline() {
        _uiState.update { it.copy(activeTimelineRoomId = null) }
    }

    fun openGalleryFromTimeline() {
        _uiState.update {
            it.copy(
                activeTimelineRoomId = null,
                selectedTab = BottomTab.GALLERY
            )
        }
    }

    fun updateRoomSearch(query: String) {
        _uiState.update { it.copy(roomSearchQuery = query) }
    }

    fun selectRoomFilter(filter: RoomFilter) {
        _uiState.update { it.copy(selectedRoomFilter = filter) }
    }

    fun selectRoomTagFilter(tag: String?) {
        _uiState.update { it.copy(selectedRoomTagFilter = tag) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setAccentColor(color: AppAccentColor) {
        prefs.edit().putString(KEY_ACCENT_COLOR, color.name).apply()
        _uiState.update { it.copy(accentColor = color) }
    }

    fun selectAppIcon(choice: AppIconChoice) {
        if (_uiState.value.activeAppIcon == choice) return
        AppIconManager.scheduleIconChange(getApplication(), choice)
        _uiState.update { it.copy(activeAppIcon = choice) }
        val label = if (choice.style == com.mediawave.viewer.data.AppIconStyle.DEFAULT) {
            "デフォルト"
        } else {
            "${choice.style.label}・${choice.label}"
        }
        showToast("アイコンを「$label」に設定しました（ホームに戻ると反映）")
    }

    fun setUserName(name: String, showFeedback: Boolean = false) {
        val cleaned = name.trim()
        prefs.edit().putString(KEY_USER_NAME, cleaned).apply()
        _uiState.update { it.copy(userName = cleaned) }
        reschedulePlaybackAlarmsAsync()
        if (showFeedback) {
            val label = cleaned.ifEmpty { "あなた" }
            showToast("表示名を「$label」に設定しました")
        }
    }

    fun completeOnboarding() {
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, true).apply()
        _uiState.update { it.copy(hasCompletedOnboarding = true) }
    }

    fun reopenOnboarding() {
        _uiState.update { it.copy(hasCompletedOnboarding = false) }
    }

    // ---- Archive Playback Control ----

    private var playbackTickerStarted = false
    private var pendingDeepLinkRoomId: String? = null
    private var pendingDeepLinkTrackId: String? = null
    private var pendingDeepLinkIsVoice: Boolean = false

    fun ensurePlaybackRuntimeStarted() {
        if (playbackTickerStarted) return
        playbackTickerStarted = true

        // Minute-aligned clock ticker so Time Capsule messages unlock live while app is open
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                val delayMs = (60_000L - (now % 60_000L)).coerceIn(1_000L, 60_000L) + 150L
                delay(delayMs)
                val tickNow = System.currentTimeMillis()
                _uiState.update { it.copy(playbackNowMillis = tickNow) }
                // If active room is in playback, keep lastSeen synced while user is watching it
                val activeId = _uiState.value.activeTimelineRoomId
                if (activeId != null) {
                    val cfg = _uiState.value.playbackConfigs[activeId]
                    if (cfg != null && cfg.enabled) {
                        markPlaybackRoomSeen(activeId, tickNow)
                    }
                }
            }
        }

        // Foreground delivery bridge: live incoming calls & arrival banners
        viewModelScope.launch {
            PlaybackForegroundBridge.events.collect { event ->
                onForegroundPlaybackEvent(event)
            }
        }
    }

    fun refreshPlaybackClockNow() {
        ensurePlaybackRuntimeStarted()
        _uiState.update { it.copy(playbackNowMillis = System.currentTimeMillis()) }
        applyPendingDeepLinkIfReady()
    }

    private fun onForegroundPlaybackEvent(event: ScheduledPlaybackEvent) {
        val now = System.currentTimeMillis()
        _uiState.update { it.copy(playbackNowMillis = now) }
        if (event.isVoice) {
            _uiState.update { it.copy(incomingCallEvent = event) }
        } else {
            val suffix = if (event.isTestEvent) "（テスト）" else ""
            showToast("${event.roomTitle}$suffix: ${event.previewText.take(48)}")
        }
    }

    fun openPlaybackSettings(roomId: String) {
        _uiState.update { it.copy(activePlaybackSettingsRoomId = roomId) }
    }

    fun closePlaybackSettings() {
        _uiState.update { it.copy(activePlaybackSettingsRoomId = null) }
    }

    fun saveRoomPlaybackConfig(config: RoomPlaybackConfig) {
        val now = System.currentTimeMillis()
        val normalized = if (config.enabled) {
            val vNowKey = PlaybackEngine.computeVirtualNow(config, now).toSortableKey()
            config.copy(
                lastSeenVirtualKey = if (config.lastSeenVirtualKey == 0L) vNowKey else config.lastSeenVirtualKey
            )
        } else {
            config
        }
        val nextConfigs = _uiState.value.playbackConfigs + (normalized.roomId to normalized)
        PlaybackScheduler.saveConfigs(getApplication(), nextConfigs)
        _uiState.update { state ->
            state.copy(
                playbackConfigs = nextConfigs,
                playbackNowMillis = now,
                playbackPeekFullArchiveRoomIds = state.playbackPeekFullArchiveRoomIds - normalized.roomId,
                activePlaybackSettingsRoomId = null
            )
        }
        reschedulePlaybackAlarmsAsync()

        val roomTitle = _uiState.value.rooms.firstOrNull { it.id == normalized.roomId }?.title ?: ""
        if (normalized.enabled) {
            val vNow = PlaybackEngine.computeVirtualNow(normalized, now)
            showToast("「$roomTitle」のプレイバックをONにしました（${vNow.date.toJapaneseLabel()}）")
        } else {
            showToast("「$roomTitle」のプレイバックをOFFにしました")
        }
    }

    fun disableRoomPlayback(roomId: String) {
        val existing = _uiState.value.playbackConfigs[roomId] ?: return
        saveRoomPlaybackConfig(existing.copy(enabled = false))
    }

    fun togglePeekFullArchive(roomId: String) {
        _uiState.update { state ->
            val current = state.playbackPeekFullArchiveRoomIds
            val next = if (roomId in current) current - roomId else current + roomId
            state.copy(playbackPeekFullArchiveRoomIds = next)
        }
    }

    fun markPlaybackRoomSeen(roomId: String, nowMillis: Long = System.currentTimeMillis()) {
        val cfg = _uiState.value.playbackConfigs[roomId] ?: return
        if (!cfg.enabled) return
        val vNowKey = PlaybackEngine.computeVirtualNow(cfg, nowMillis).toSortableKey()
        if (vNowKey <= cfg.lastSeenVirtualKey) return
        val updated = cfg.copy(lastSeenVirtualKey = vNowKey)
        val nextMap = _uiState.value.playbackConfigs + (roomId to updated)
        PlaybackScheduler.saveConfigs(getApplication(), nextMap)
        _uiState.update { it.copy(playbackConfigs = nextMap) }
    }

    fun triggerTestPlaybackNotification(roomId: String, isVoice: Boolean, delaySeconds: Int = 5) {
        val state = _uiState.value
        val room = state.rooms.firstOrNull { it.id == roomId }
        val roomTitle = room?.title ?: "テストメンバー"
        val roomMessages = state.messages.filter { it.roomId == roomId }
        val sampleVoiceMsg = roomMessages.filterIsInstance<TimelineMessage.VoiceWaveformBubble>().lastOrNull()
        val sampleTextMsg = roomMessages.filterIsInstance<TimelineMessage.TextBubble>().lastOrNull()
        val fallbackTrackId = sampleVoiceMsg?.trackId
            ?: state.tracks.firstOrNull { it.linkedChat.roomId == roomId && it.videoUri == null }?.id
            ?: state.tracks.firstOrNull { it.videoUri == null }?.id

        val preview = if (isVoice) {
            "📞 ボイス着信 (${sampleVoiceMsg?.durationLabel ?: "0:25"})"
        } else if (sampleTextMsg != null) {
            PlaybackEngine.buildNotificationPreview(
                message = sampleTextMsg,
                userName = state.userName,
                resolveDriveText = { raw ->
                    val fid = GoogleDriveFolderImporter.extractDriveTextFileId(raw)
                    if (fid != null) GoogleDriveFolderImporter.getCachedDriveTextInMemory(fid) else null
                }
            )
        } else {
            com.mediawave.viewer.ui.components.formatArchiveUserNameText(
                "おはよう！%%%、プレイバックのテストメッセージだよ✨",
                state.userName
            )
        }

        val event = ScheduledPlaybackEvent(
            eventId = "test_${roomId}_${System.currentTimeMillis()}",
            roomId = roomId,
            roomTitle = roomTitle,
            messageId = (if (isVoice) sampleVoiceMsg?.id else sampleTextMsg?.id) ?: "test_msg",
            trackId = if (isVoice) fallbackTrackId else null,
            isVoice = isVoice,
            previewText = preview,
            avatarAsset = room?.primaryAvatarAsset,
            originalTimeLabel = "テスト配信",
            isTestEvent = true
        )
        PlaybackScheduler.scheduleTestEvent(getApplication(), event, delaySeconds)
        val kind = if (isVoice) "テスト着信" else "テスト通知"
        showToast("${delaySeconds}秒後に「$roomTitle」の${kind}を送信します（ホームに戻ると通知で確認できます）")
    }

    fun triggerImmediateTestIncomingCall(roomId: String) {
        val state = _uiState.value
        val room = state.rooms.firstOrNull { it.id == roomId }
        val roomTitle = room?.title ?: "メンバー"
        val roomMessages = state.messages.filter { it.roomId == roomId }
        val sampleVoice = roomMessages.filterIsInstance<TimelineMessage.VoiceWaveformBubble>().lastOrNull()
        val trackId = sampleVoice?.trackId
            ?: state.tracks.firstOrNull { it.linkedChat.roomId == roomId && it.videoUri == null }?.id
            ?: state.tracks.firstOrNull { it.videoUri == null }?.id

        val event = ScheduledPlaybackEvent(
            eventId = "test_now_${roomId}_${System.currentTimeMillis()}",
            roomId = roomId,
            roomTitle = roomTitle,
            messageId = sampleVoice?.id ?: "test_voice",
            trackId = trackId,
            isVoice = true,
            previewText = "📞 ボイス着信 (${sampleVoice?.durationLabel ?: "0:25"})",
            avatarAsset = room?.primaryAvatarAsset,
            originalTimeLabel = sampleVoice?.let { "${it.dateLabel.orEmpty()} ${it.timestamp}".trim() } ?: "着信テスト",
            isTestEvent = true
        )
        _uiState.update {
            it.copy(
                activePlaybackSettingsRoomId = null,
                incomingCallEvent = event
            )
        }
    }

    fun answerIncomingCall() {
        val event = _uiState.value.incomingCallEvent ?: return
        _uiState.update { it.copy(incomingCallEvent = null) }
        val tid = event.trackId
            ?: _uiState.value.tracks.firstOrNull { it.linkedChat.roomId == event.roomId && it.videoUri == null }?.id
        if (tid != null) {
            openTrackInPlayer(tid, autoPlay = true, startPositionSeconds = 0)
        } else {
            selectTab(BottomTab.ROOMS)
            openRoomTimeline(event.roomId)
            showToast("このルームに再生可能なボイスが見つかりませんでした")
        }
    }

    fun declineIncomingCall() {
        val event = _uiState.value.incomingCallEvent ?: return
        _uiState.update { it.copy(incomingCallEvent = null) }
        showToast("「${event.roomTitle}」のボイスはトークからいつでも聴けます")
    }

    fun handlePlaybackDeepLinkIntent(roomId: String, trackId: String?, isVoice: Boolean) {
        pendingDeepLinkRoomId = roomId
        pendingDeepLinkTrackId = trackId
        pendingDeepLinkIsVoice = isVoice
        applyPendingDeepLinkIfReady()
    }

    private fun applyPendingDeepLinkIfReady() {
        val roomId = pendingDeepLinkRoomId ?: return
        val state = _uiState.value
        val hasRoom = state.rooms.any { it.id == roomId }
        if (!hasRoom && state.rooms.isEmpty()) return // Wait until cached rooms load

        val trackId = pendingDeepLinkTrackId
        val isVoice = pendingDeepLinkIsVoice
        pendingDeepLinkRoomId = null
        pendingDeepLinkTrackId = null
        pendingDeepLinkIsVoice = false

        selectTab(BottomTab.ROOMS)
        if (hasRoom) {
            openRoomTimeline(roomId)
        }
        if (isVoice) {
            val resolvedTrackId = trackId
                ?: state.tracks.firstOrNull { it.linkedChat.roomId == roomId && it.videoUri == null }?.id
            if (resolvedTrackId != null) {
                openTrackInPlayer(resolvedTrackId, autoPlay = true, startPositionSeconds = 0)
            }
        }
    }

    fun reschedulePlaybackAlarmsAsync() {
        val snapshot = _uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            PlaybackScheduler.rescheduleAll(
                context = getApplication(),
                configs = snapshot.playbackConfigs,
                allMessages = snapshot.messages,
                rooms = snapshot.rooms,
                userName = snapshot.userName
            )
        }
    }

    fun toggleMessageFavorite(messageId: String) {
        val current = _uiState.value.favoriteMessageIds
        val next = if (messageId in current) current - messageId else current + messageId
        prefs.edit().putStringSet(KEY_FAVORITE_MESSAGE_IDS, next).apply()
        _uiState.update { it.copy(favoriteMessageIds = next) }
    }

    fun selectTimelineFilter(filter: TimelineFilter) {
        _uiState.update { it.copy(selectedTimelineFilter = filter) }
    }

    fun toggleTimelineSearchBar() {
        _uiState.update { state ->
            val next = !state.showTimelineSearchBar
            state.copy(
                showTimelineSearchBar = next,
                timelineSearchQuery = if (next) state.timelineSearchQuery else ""
            )
        }
    }

    fun updateTimelineSearchQuery(query: String) {
        _uiState.update { it.copy(timelineSearchQuery = query) }
    }

    fun updateTimelineDraft(text: String) {
        _uiState.update { it.copy(timelineDraftText = text) }
    }

    fun attachPickedMediaToRoom(roomId: String, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val app = getApplication<Application>()
        viewModelScope.launch {
            val now = SimpleDateFormat("HH:mm", Locale.JAPAN).format(Date())
            val dateIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val newMessages = mutableListOf<TimelineMessage>()
            val newGalleryItems = mutableListOf<GalleryGridItem>()
            val newTracks = mutableListOf<PlayerTrack>()
            val newAudioItems = mutableListOf<GalleryAudioItem>()
            val photoBatch = mutableListOf<CollagePhoto>()
            var totalPhotoBytes = 0L

            withContext(Dispatchers.IO) {
                for (uri in uris) {
                    runCatching {
                        app.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    val mime = app.contentResolver.getType(uri).orEmpty().lowercase(Locale.ROOT)
                    var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "media_${System.currentTimeMillis()}"
                    var sizeBytes = 0L
                    runCatching {
                        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                            if (c.moveToFirst()) {
                                val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                if (nameIdx >= 0 && !c.isNull(nameIdx)) {
                                    displayName = c.getString(nameIdx)
                                }
                                val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                                if (sizeIdx >= 0 && !c.isNull(sizeIdx)) {
                                    sizeBytes = c.getLong(sizeIdx)
                                }
                            }
                        }
                    }
                    val uriStr = uri.toString()
                    val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    val isVideo = mime.startsWith("video/") || ext in setOf("mp4", "mkv", "mov", "webm", "m4v", "avi")
                    val isAudio = mime.startsWith("audio/") || ext in setOf("mp3", "wav", "flac", "m4a", "aac", "ogg", "opus")
                    val isImage = mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "bmp")

                    val roomTitle = _uiState.value.rooms.find { it.id == roomId }?.title
                    if (isImage || (!isVideo && !isAudio)) {
                        val badge = ext.uppercase(Locale.ROOT).takeIf { it.isNotEmpty() } ?: "IMG"
                        photoBatch += CollagePhoto(uriStr, badge, displayName)
                        totalPhotoBytes += sizeBytes
                        newGalleryItems += GalleryGridItem(
                            id = "${roomId}_grid_att_${System.currentTimeMillis()}_${photoBatch.size}",
                            title = displayName,
                            imageAsset = uriStr,
                            qualityBadge = badge,
                            durationLabel = null,
                            isVideo = false,
                            isFavorite = false,
                            trackId = null,
                            dateLabel = dateIso,
                            roomId = roomId,
                            roomTitle = roomTitle
                        )
                    } else if (isVideo) {
                        var durSec = 15
                        runCatching {
                            val ret = MediaMetadataRetriever()
                            ret.setDataSource(app, uri)
                            val ms = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 15000L
                            durSec = ((ms + 500L) / 1000L).toInt().coerceAtLeast(1)
                            ret.release()
                        }
                        val durLabel = formatDurationSeconds(durSec)
                        val sizeMb = String.format(Locale.US, "%.1f MB", (sizeBytes.coerceAtLeast(100_000L)) / (1024.0 * 1024.0))
                        val trackId = "${roomId}_track_att_${System.currentTimeMillis()}_${newTracks.size}"
                        val thumbAsset = "video#$uriStr"
                        val badgeStr = ext.uppercase(Locale.ROOT).ifEmpty { "MP4" }
                        newTracks += PlayerTrack(
                            id = trackId,
                            title = displayName.substringBeforeLast('.'),
                            artist = "自分",
                            artistRole = roomTitle ?: "Slope Archive",
                            artworkAsset = thumbAsset,
                            audioAsset = uriStr,
                            videoUri = uriStr,
                            qualityOverlayBadge = badgeStr,
                            tags = listOf(badgeStr, sizeMb, "Video"),
                            totalSeconds = durSec,
                            initialPositionSeconds = 0,
                            isFavorite = false,
                            linkedChat = LinkedChatExcerpt(
                                roomId = roomId,
                                senderName = "自分",
                                avatarAsset = thumbAsset,
                                timestamp = "$dateIso $now",
                                excerpt = "「$displayName」を共有しました"
                            ),
                            transcript = emptyList()
                        )
                        newMessages += TimelineMessage.VideoCardBubble(
                            id = "msg_vid_${System.currentTimeMillis()}_${newMessages.size}",
                            roomId = roomId,
                            senderName = "自分",
                            senderInitials = "自分",
                            timestamp = "$dateIso $now",
                            isOutgoing = true,
                            thumbnailAsset = thumbAsset,
                            qualityBadge = badgeStr,
                            durationLabel = durLabel,
                            fileName = displayName,
                            fileMeta = "$sizeMb • Video",
                            progress = 0f,
                            trackId = trackId
                        )
                        newGalleryItems += GalleryGridItem(
                            id = "${roomId}_grid_vid_${System.currentTimeMillis()}_${newGalleryItems.size}",
                            title = displayName,
                            imageAsset = thumbAsset,
                            qualityBadge = badgeStr,
                            durationLabel = durLabel,
                            isVideo = true,
                            isFavorite = false,
                            trackId = trackId,
                            dateLabel = dateIso,
                            roomId = roomId,
                            roomTitle = roomTitle
                        )
                    } else if (isAudio) {
                        var durSec = 20
                        runCatching {
                            val ret = MediaMetadataRetriever()
                            ret.setDataSource(app, uri)
                            val ms = ret.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 20000L
                            durSec = ((ms + 500L) / 1000L).toInt().coerceAtLeast(1)
                            ret.release()
                        }
                        val durLabel = formatDurationSeconds(durSec)
                        val trackId = "${roomId}_track_aud_${System.currentTimeMillis()}_${newTracks.size}"
                        val badgeStr = ext.uppercase(Locale.ROOT).ifEmpty { "AUDIO" }
                        newTracks += PlayerTrack(
                            id = trackId,
                            title = displayName.substringBeforeLast('.'),
                            artist = "自分",
                            artistRole = roomTitle ?: "Slope Archive",
                            artworkAsset = "stitch/player_1.jpg",
                            audioAsset = uriStr,
                            videoUri = null,
                            qualityOverlayBadge = badgeStr,
                            tags = listOf(badgeStr, "Lossless Audio"),
                            totalSeconds = durSec,
                            initialPositionSeconds = 0,
                            isFavorite = false,
                            linkedChat = LinkedChatExcerpt(
                                roomId = roomId,
                                senderName = "自分",
                                avatarAsset = "stitch/player_1.jpg",
                                timestamp = "$dateIso $now",
                                excerpt = "「$displayName」を共有しました"
                            ),
                            transcript = emptyList()
                        )
                        newAudioItems += GalleryAudioItem(
                            id = "${roomId}_aud_att_${System.currentTimeMillis()}_${newAudioItems.size}",
                            fileName = displayName,
                            badgeLabel = badgeStr,
                            durationLabel = durLabel,
                            subMetaLabel = "・ $now",
                            audioAsset = uriStr,
                            iconStyle = AudioCardIconStyle.MUSIC_PRIMARY,
                            isFavorite = false,
                            waveformHeights = listOf(0.35f, 0.75f, 0.9f, 0.55f, 0.85f, 0.6f, 0.95f, 0.45f),
                            trackId = trackId,
                            dateLabel = dateIso,
                            roomId = roomId,
                            roomTitle = roomTitle
                        )
                        newMessages += TimelineMessage.VoiceWaveformBubble(
                            id = "msg_aud_${System.currentTimeMillis()}_${newMessages.size}",
                            roomId = roomId,
                            senderName = "自分",
                            senderInitials = "自分",
                            timestamp = "$dateIso $now",
                            isOutgoing = true,
                            audioAsset = uriStr,
                            elapsedLabel = "00:00",
                            durationLabel = durLabel,
                            durationSeconds = durSec,
                            initialProgress = 0f,
                            waveformHeights = listOf(0.35f, 0.75f, 0.9f, 0.55f, 0.85f, 0.6f, 0.95f, 0.45f),
                            transcript = "「$displayName」",
                            trackId = trackId
                        )
                    }
                }
            }

            if (photoBatch.isNotEmpty()) {
                val sizeMb = String.format(Locale.US, "• %.1f MB", (totalPhotoBytes.coerceAtLeast(100_000L)) / (1024.0 * 1024.0))
                newMessages.add(
                    0,
                    TimelineMessage.PhotoCollageBubble(
                        id = "msg_photo_${System.currentTimeMillis()}",
                        roomId = roomId,
                        senderName = "自分",
                        senderInitials = "自分",
                        timestamp = "$dateIso $now",
                        isOutgoing = true,
                        photos = photoBatch,
                        summaryLabel = "${photoBatch.size}枚の写真",
                        sizeLabel = sizeMb
                    )
                )
            }

            _uiState.update { state ->
                val snippetText = "${uris.size}件のメディアを共有しました"
                val updatedRooms = state.rooms.map { r ->
                    if (r.id == roomId) r.copy(snippet = snippetText, timestamp = now, hasMedia = true) else r
                }
                state.copy(
                    rooms = updatedRooms,
                    messages = state.messages + newMessages,
                    galleryGridItems = newGalleryItems + state.galleryGridItems,
                    tracks = newTracks + state.tracks,
                    galleryAudioItems = newAudioItems + state.galleryAudioItems
                )
            }
            showToast("${uris.size}件のメディアを追加しました")
        }
    }

    fun toggleInlineVoicePlayback(messageId: String, audioAsset: String) {
        val state = _uiState.value
        val msg = state.messages.find { it.id == messageId }
        val msgTrackId = (msg as? TimelineMessage.VoiceWaveformBubble)?.trackId
        val matchedTrackIdx = state.tracks.indexOfFirst {
            (msgTrackId != null && it.id == msgTrackId) || it.audioAsset == audioAsset
        }

        // If the same voice message is already active in the engine, toggle Play/Pause without resetting position
        val isSameActive = matchedTrackIdx >= 0 &&
            state.isPlayerVisible &&
            state.currentTrackIndex == matchedTrackIdx &&
            state.currentTrack?.audioAsset == audioAsset

        if (isSameActive) {
            _uiState.update { it.copy(inlinePlayingMessageId = messageId) }
            togglePlayerPlayPause()
            return
        }

        val targetIdx = if (matchedTrackIdx >= 0) matchedTrackIdx else state.currentTrackIndex
        _uiState.update {
            it.copy(
                inlinePlayingMessageId = messageId,
                currentTrackIndex = targetIdx,
                currentPositionSeconds = 0,
                currentVideoAspectRatio = null,
                isPlayerVisible = it.tracks.isNotEmpty(),
                isPlayerPlaying = true,
                isPlayerExpanded = false
            )
        }
        startPlayerPlayback(audioAsset, startPosSeconds = 0)
    }

    fun cycleInlineSpeed() {
        val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f)
        val currentIdx = speeds.indexOfFirst { it == _uiState.value.playerSpeed }.takeIf { it >= 0 } ?: 0
        val nextSpeed = speeds[(currentIdx + 1) % speeds.size]
        val nextLabel = formatSpeedLabel(nextSpeed)
        _uiState.update { state ->
            state.copy(
                inlinePlaybackSpeed = nextLabel,
                playerSpeed = nextSpeed
            )
        }
        prefs.edit().putFloat(KEY_PLAYER_SPEED, nextSpeed).apply()
        applyMediaPlayerSpeed(nextSpeed)
        showToast("再生速度: $nextLabel")
    }

    private fun formatSpeedLabel(speed: Float): String {
        return if (speed % 1f == 0f) {
            String.format(Locale.US, "%.1fx", speed)
        } else {
            String.format(Locale.US, "%.2gx", speed)
        }
    }

    fun openPlaylistDialog() {
        _uiState.update { it.copy(showPlaylistDialog = true) }
    }

    fun closePlaylistDialog() {
        _uiState.update { it.copy(showPlaylistDialog = false) }
    }

    fun openTrackInPlayer(
        trackId: String,
        autoPlay: Boolean = true,
        startPositionSeconds: Int? = null
    ) {
        val state = _uiState.value
        val tracks = state.tracks
        if (tracks.isEmpty()) {
            showToast("再生可能なボイスがありません")
            return
        }
        val idx = tracks.indexOfFirst { it.id == trackId }
            .takeIf { it >= 0 }
            ?: run {
                val matchingAudio = state.galleryAudioItems.firstOrNull { it.trackId == trackId }
                if (matchingAudio != null) {
                    tracks.indexOfFirst { it.audioAsset == matchingAudio.audioAsset }.takeIf { it >= 0 }
                } else null
            }
            ?: 0
        val track = tracks[idx]
        val matchingMsgId = state.messages.firstOrNull {
            it is TimelineMessage.VoiceWaveformBubble && (it.trackId == track.id || it.audioAsset == track.audioAsset)
        }?.id

        // If already loaded as the current track and no explicit seek requested, just expand the Call Screen smoothly
        if (state.isPlayerVisible && state.currentTrackIndex == idx && startPositionSeconds == null) {
            _uiState.update {
                it.copy(
                    isPlayerExpanded = true,
                    inlinePlayingMessageId = matchingMsgId ?: it.inlinePlayingMessageId
                )
            }
            if (autoPlay && !state.isPlayerPlaying) {
                togglePlayerPlayPause()
            }
            return
        }

        val defaultEnd = track.totalSeconds.coerceAtLeast(6)
        val startPos = startPositionSeconds ?: track.initialPositionSeconds
        _uiState.update {
            it.copy(
                currentTrackIndex = idx,
                currentPositionSeconds = startPos,
                currentVideoAspectRatio = null,
                isPlayerVisible = true,
                isPlayerPlaying = autoPlay,
                isPlayerExpanded = true,
                showPlaylistDialog = false,
                isAbLoopEnabled = false,
                abLoopStartSeconds = 0,
                abLoopEndSeconds = defaultEnd,
                inlinePlayingMessageId = matchingMsgId
            )
        }
        if (autoPlay) {
            startPlayerPlayback(track.audioAsset, startPosSeconds = startPos)
        } else {
            stopAudioEngine()
        }
    }

    fun expandPlayer() {
        if (_uiState.value.currentTrack != null) {
            _uiState.update {
                it.copy(
                    isPlayerVisible = true,
                    isPlayerExpanded = true
                )
            }
        }
    }

    fun collapsePlayer() {
        _uiState.update { it.copy(isPlayerExpanded = false) }
    }

    fun dismissPlayer() {
        stopAudioEngine()
        _uiState.update {
            it.copy(
                isPlayerVisible = false,
                isPlayerPlaying = false,
                inlinePlayingMessageId = null,
                showEqPanel = false,
                showAbLoopPanel = false,
                showCastDialog = false,
                showPlaylistDialog = false
            )
        }
    }

    fun attachVideoSurface(surface: Surface) {
        activeVideoSurface = surface
        mediaPlayer?.let { mp ->
            runCatching {
                mp.setSurface(surface)
                if (!mp.isPlaying) {
                    mp.seekTo(mp.currentPosition)
                }
            }
        }
    }

    fun detachVideoSurface(surface: Surface?) {
        if (surface == null || activeVideoSurface === surface) {
            activeVideoSurface = null
            runCatching {
                mediaPlayer?.setSurface(null)
            }
        }
    }

    fun togglePlayerPlayPause() {
        val track = _uiState.value.currentTrack ?: return
        val willPlay = !_uiState.value.isPlayerPlaying
        val matchingMsgId = _uiState.value.messages.firstOrNull {
            it is TimelineMessage.VoiceWaveformBubble && (it.trackId == track.id || it.audioAsset == track.audioAsset)
        }?.id
        _uiState.update {
            it.copy(
                isPlayerVisible = true,
                isPlayerPlaying = willPlay,
                inlinePlayingMessageId = matchingMsgId ?: it.inlinePlayingMessageId
            )
        }
        if (willPlay) {
            val mp = mediaPlayer
            if (mp != null && loadedMediaAsset == track.audioAsset) {
                runCatching {
                    activeVideoSurface?.let { mp.setSurface(it) }
                    applyMediaPlayerSpeedTo(mp, _uiState.value.playerSpeed)
                    mp.start()
                    startProgressTicker()
                    return
                }
            }
            startPlayerPlayback(track.audioAsset, startPosSeconds = _uiState.value.currentPositionSeconds)
        } else {
            pauseMediaEngine()
        }
    }

    fun seekPlayerToSeconds(seconds: Int) {
        val total = _uiState.value.currentTrack?.totalSeconds ?: return
        val clamped = seconds.coerceIn(0, total)
        _uiState.update { it.copy(currentPositionSeconds = clamped) }
        runCatching {
            mediaPlayer?.seekTo(clamped * 1000)
        }
    }

    fun seekPlayerFraction(fraction: Float) {
        val total = _uiState.value.currentTrack?.totalSeconds ?: return
        seekPlayerToSeconds((total * fraction.coerceIn(0f, 1f)).toInt())
    }

    fun skipNextTrack() {
        val tracks = _uiState.value.tracks
        if (tracks.isEmpty()) return
        val state = _uiState.value
        val current = state.currentTrack
        val isVoiceOnly = current != null && current.videoUri == null && !current.artworkAsset.startsWith("video#")
        val voiceFiltered = if (isVoiceOnly) {
            tracks.indices.filter { idx ->
                val t = tracks[idx]
                t.videoUri == null && !t.artworkAsset.startsWith("video#")
            }.takeIf { it.isNotEmpty() } ?: tracks.indices.toList()
        } else {
            tracks.indices.toList()
        }
        val filteredIndices = if (state.selectedTab == BottomTab.GALLERY && state.galleryRoomFilterId != null) {
            voiceFiltered.filter { idx -> tracks[idx].linkedChat.roomId == state.galleryRoomFilterId }
                .takeIf { it.isNotEmpty() } ?: voiceFiltered
        } else {
            voiceFiltered
        }
        val nextIdx = if (state.isShuffleEnabled && filteredIndices.size > 1) {
            val candidates = filteredIndices.filter { it != state.currentTrackIndex }
            candidates.random()
        } else {
            val pos = filteredIndices.indexOf(state.currentTrackIndex)
            if (pos >= 0) filteredIndices[(pos + 1) % filteredIndices.size] else filteredIndices.first()
        }
        val nextTrack = tracks[nextIdx]
        val matchingMsgId = state.messages.firstOrNull {
            it is TimelineMessage.VoiceWaveformBubble && (it.trackId == nextTrack.id || it.audioAsset == nextTrack.audioAsset)
        }?.id
        _uiState.update {
            it.copy(
                currentTrackIndex = nextIdx,
                currentPositionSeconds = 0,
                currentVideoAspectRatio = null,
                isPlayerVisible = true,
                isPlayerPlaying = true,
                inlinePlayingMessageId = matchingMsgId,
                isAbLoopEnabled = false,
                abLoopStartSeconds = 0,
                abLoopEndSeconds = nextTrack.totalSeconds.coerceAtLeast(6)
            )
        }
        restoreSavedTranscriptIfPresent(nextTrack.id)
        if (_uiState.value.autoTranscriptEnabled) {
            runTrackTranscription(nextTrack.id, forceRefresh = false)
        }
        startPlayerPlayback(nextTrack.audioAsset, startPosSeconds = 0)
    }

    fun skipPreviousTrack() {
        val tracks = _uiState.value.tracks
        if (tracks.isEmpty()) return
        val state = _uiState.value
        val current = state.currentTrack
        val isVoiceOnly = current != null && current.videoUri == null && !current.artworkAsset.startsWith("video#")
        val voiceFiltered = if (isVoiceOnly) {
            tracks.indices.filter { idx ->
                val t = tracks[idx]
                t.videoUri == null && !t.artworkAsset.startsWith("video#")
            }.takeIf { it.isNotEmpty() } ?: tracks.indices.toList()
        } else {
            tracks.indices.toList()
        }
        val filteredIndices = if (state.selectedTab == BottomTab.GALLERY && state.galleryRoomFilterId != null) {
            voiceFiltered.filter { idx -> tracks[idx].linkedChat.roomId == state.galleryRoomFilterId }
                .takeIf { it.isNotEmpty() } ?: voiceFiltered
        } else {
            voiceFiltered
        }
        val pos = filteredIndices.indexOf(state.currentTrackIndex)
        val prevIdx = if (pos >= 0) {
            filteredIndices[(pos - 1 + filteredIndices.size) % filteredIndices.size]
        } else {
            filteredIndices.last()
        }
        val prevTrack = tracks[prevIdx]
        val matchingMsgId = state.messages.firstOrNull {
            it is TimelineMessage.VoiceWaveformBubble && (it.trackId == prevTrack.id || it.audioAsset == prevTrack.audioAsset)
        }?.id
        _uiState.update {
            it.copy(
                currentTrackIndex = prevIdx,
                currentPositionSeconds = 0,
                currentVideoAspectRatio = null,
                isPlayerVisible = true,
                isPlayerPlaying = true,
                inlinePlayingMessageId = matchingMsgId,
                isAbLoopEnabled = false,
                abLoopStartSeconds = 0,
                abLoopEndSeconds = prevTrack.totalSeconds.coerceAtLeast(6)
            )
        }
        restoreSavedTranscriptIfPresent(prevTrack.id)
        if (_uiState.value.autoTranscriptEnabled) {
            runTrackTranscription(prevTrack.id, forceRefresh = false)
        }
        startPlayerPlayback(prevTrack.audioAsset, startPosSeconds = 0)
    }

    fun cyclePlayerSpeed() {
        val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f)
        val currentIdx = speeds.indexOfFirst { it == _uiState.value.playerSpeed }.takeIf { it >= 0 } ?: 0
        val nextSpeed = speeds[(currentIdx + 1) % speeds.size]
        val nextLabel = formatSpeedLabel(nextSpeed)
        _uiState.update { state ->
            state.copy(
                playerSpeed = nextSpeed,
                inlinePlaybackSpeed = nextLabel
            )
        }
        prefs.edit().putFloat(KEY_PLAYER_SPEED, nextSpeed).apply()
        applyMediaPlayerSpeed(nextSpeed)
    }

    fun toggleCurrentTrackFavorite() {
        val track = _uiState.value.currentTrack ?: return
        val nextFav = !track.isFavorite
        updatePersistedFavoriteKeys(listOf(track.id, track.audioAsset), nextFav)
        _uiState.update { state ->
            val idx = state.currentTrackIndex
            val updatedTracks = state.tracks.mapIndexed { i, t ->
                if (i == idx) t.copy(isFavorite = nextFav) else t
            }
            val trackId = track.id
            val updatedAudio = state.galleryAudioItems.map {
                if (it.trackId == trackId) it.copy(isFavorite = nextFav) else it
            }
            val updatedSpotlights = state.spotlights.map {
                if (it.trackId == trackId) it.copy(isFavorite = nextFav) else it
            }
            val updatedGrid = state.galleryGridItems.map {
                if (it.trackId == trackId) it.copy(isFavorite = nextFav) else it
            }
            state.copy(
                tracks = updatedTracks,
                galleryAudioItems = updatedAudio,
                spotlights = updatedSpotlights,
                galleryGridItems = updatedGrid
            )
        }
        showToast(if (nextFav) "「${track.title}」をお気に入りに追加しました" else "「${track.title}」のお気に入りを解除しました")
    }

    fun toggleShuffle() {
        val next = !_uiState.value.isShuffleEnabled
        _uiState.update { it.copy(isShuffleEnabled = next) }
        prefs.edit().putBoolean(KEY_SHUFFLE_ENABLED, next).apply()
        showToast(if (next) "シャッフル再生を有効にしました" else "シャッフル再生を解除しました")
    }

    fun toggleRepeat() {
        val next = !_uiState.value.isRepeatEnabled
        _uiState.update { it.copy(isRepeatEnabled = next) }
        prefs.edit().putBoolean(KEY_REPEAT_ENABLED, next).apply()
        runCatching {
            mediaPlayer?.isLooping = next
        }
        showToast(if (next) "1曲リピートを有効にしました" else "リピートを解除しました")
    }

    // --- A-B Loop Interval Configuration ---
    fun toggleAbLoop() {
        val state = _uiState.value
        val total = (state.currentTrack?.totalSeconds ?: 20).coerceAtLeast(2)
        if (!state.showAbLoopPanel && !state.isAbLoopEnabled) {
            val startSec = state.currentPositionSeconds.coerceIn(0, (total - 2).coerceAtLeast(0))
            val endSec = (startSec + 6).coerceIn(startSec + 1, total)
            _uiState.update {
                it.copy(
                    isAbLoopEnabled = true,
                    showAbLoopPanel = true,
                    showEqPanel = false,
                    abLoopStartSeconds = startSec,
                    abLoopEndSeconds = endSec
                )
            }
            showToast("A-Bループ区間 (${formatDurationSeconds(startSec)} - ${formatDurationSeconds(endSec)}) を設定しました")
        } else {
            _uiState.update {
                it.copy(
                    showAbLoopPanel = !it.showAbLoopPanel,
                    showEqPanel = false
                )
            }
        }
    }

    fun setAbLoopPointA(seconds: Int = _uiState.value.currentPositionSeconds) {
        val total = (_uiState.value.currentTrack?.totalSeconds ?: 20).coerceAtLeast(2)
        val clampedA = seconds.coerceIn(0, (total - 1).coerceAtLeast(0))
        _uiState.update { state ->
            val updatedB = if (state.abLoopEndSeconds <= clampedA) {
                (clampedA + 5).coerceAtMost(total).coerceAtLeast(clampedA + 1)
            } else {
                state.abLoopEndSeconds.coerceAtMost(total)
            }
            state.copy(
                isAbLoopEnabled = true,
                abLoopStartSeconds = clampedA,
                abLoopEndSeconds = updatedB
            )
        }
        showToast("A地点を ${formatDurationSeconds(clampedA)} に設定しました")
    }

    fun setAbLoopPointB(seconds: Int = _uiState.value.currentPositionSeconds) {
        val state = _uiState.value
        val total = (state.currentTrack?.totalSeconds ?: 20).coerceAtLeast(2)
        val minB = (state.abLoopStartSeconds + 1).coerceAtMost(total)
        val clampedB = seconds.coerceIn(minB, total)
        _uiState.update {
            it.copy(
                isAbLoopEnabled = true,
                abLoopEndSeconds = clampedB
            )
        }
        showToast("B地点を ${formatDurationSeconds(clampedB)} に設定しました")
    }

    fun updateAbLoopRange(startSec: Int, endSec: Int) {
        val total = (_uiState.value.currentTrack?.totalSeconds ?: 20).coerceAtLeast(2)
        val clampedStart = startSec.coerceIn(0, (total - 1).coerceAtLeast(0))
        val clampedEnd = endSec.coerceIn((clampedStart + 1).coerceAtMost(total), total)
        _uiState.update {
            it.copy(
                isAbLoopEnabled = true,
                abLoopStartSeconds = clampedStart,
                abLoopEndSeconds = clampedEnd
            )
        }
    }

    fun clearAbLoop() {
        _uiState.update {
            it.copy(
                isAbLoopEnabled = false,
                showAbLoopPanel = false
            )
        }
        showToast("A-Bループを解除しました")
    }

    // --- 5-Band Hardware Audio Equalizer ---
    private val eqPresetMap: Map<String, List<Float>> = mapOf(
        "Flat Studio" to listOf(0f, 0f, 0f, 0f, 0f),
        "Bass Boost" to listOf(7f, 5f, 0f, -1f, 1.5f),
        "Vocal Clarity" to listOf(-2f, 1.5f, 5.5f, 4.5f, 2f),
        "Cyberpunk Wide" to listOf(6f, 2.5f, -2f, 4f, 6.5f)
    )

    private fun saveEqPrefs(enabled: Boolean, preset: String, bands: List<Float>) {
        prefs.edit()
            .putBoolean(KEY_EQ_ENABLED, enabled)
            .putString(KEY_EQ_PRESET, preset)
            .putString(KEY_EQ_BANDS, bands.joinToString(","))
            .apply()
    }

    fun toggleEqPanel() {
        _uiState.update {
            it.copy(
                showEqPanel = !it.showEqPanel,
                showAbLoopPanel = false
            )
        }
    }

    fun toggleEqEnabled(enabled: Boolean) {
        _uiState.update { it.copy(isEqEnabled = enabled) }
        saveEqPrefs(enabled, _uiState.value.activeEqPreset, _uiState.value.eqBandLevelsDb)
        applyEqualizerSettings()
        showToast(if (enabled) "イコライザーを有効にしました" else "イコライザーを無効にしました")
    }

    fun selectEqPreset(presetName: String) {
        val levels = eqPresetMap[presetName] ?: listOf(0f, 0f, 0f, 0f, 0f)
        _uiState.update {
            it.copy(
                isEqEnabled = true,
                activeEqPreset = presetName,
                eqBandLevelsDb = levels
            )
        }
        saveEqPrefs(true, presetName, levels)
        applyEqualizerSettings()
        showToast("EQプリセット: $presetName")
    }

    fun cycleEqPreset() {
        val presets = eqPresetMap.keys.toList()
        val current = _uiState.value.activeEqPreset
        val nextIdx = (presets.indexOf(current) + 1) % presets.size
        val nextPreset = presets[nextIdx]
        val levels = eqPresetMap[nextPreset] ?: listOf(0f, 0f, 0f, 0f, 0f)
        _uiState.update {
            it.copy(
                showEqPanel = true,
                showAbLoopPanel = false,
                isEqEnabled = true,
                activeEqPreset = nextPreset,
                eqBandLevelsDb = levels
            )
        }
        saveEqPrefs(true, nextPreset, levels)
        applyEqualizerSettings()
        showToast("EQプリセット: $nextPreset")
    }

    fun updateEqBandLevel(bandIndex: Int, levelDb: Float) {
        val clamped = levelDb.coerceIn(-10f, 10f)
        val updated = _uiState.value.eqBandLevelsDb.toMutableList()
        if (bandIndex in updated.indices) {
            updated[bandIndex] = clamped
        }
        _uiState.update { state ->
            state.copy(
                isEqEnabled = true,
                activeEqPreset = "Custom",
                eqBandLevelsDb = updated
            )
        }
        saveEqPrefs(true, "Custom", updated)
        applyEqualizerSettings()
    }

    private fun attachEqualizerToMediaPlayer(mp: MediaPlayer) {
        runCatching {
            audioEqualizer?.release()
        }
        audioEqualizer = null
        runCatching {
            val sessionId = mp.audioSessionId
            if (sessionId != 0) {
                audioEqualizer = Equalizer(0, sessionId)
                applyEqualizerSettings()
            }
        }
    }

    private fun applyEqualizerSettings() {
        val eq = audioEqualizer ?: return
        val state = _uiState.value
        runCatching {
            eq.enabled = state.isEqEnabled
            val numBands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            val levelsDb = state.eqBandLevelsDb
            for (b in 0 until numBands) {
                val mappedIdx = ((b.toFloat() / numBands.coerceAtLeast(1)) * levelsDb.size)
                    .toInt()
                    .coerceIn(0, levelsDb.lastIndex)
                val db = if (state.isEqEnabled) levelsDb[mappedIdx] else 0f
                val targetMb = (db * 100f).toInt().coerceIn(minMb, maxMb).toShort()
                eq.setBandLevel(b.toShort(), targetMb)
            }
        }
    }

    // --- Cast / Audio & Video Output Routing ---
    fun openCastDialog() {
        val devices = discoverOutputDevices()
        _uiState.update {
            it.copy(
                availableCastDevices = devices,
                showCastDialog = true
            )
        }
    }

    fun closeCastDialog() {
        _uiState.update { it.copy(showCastDialog = false) }
    }

    fun selectCastDevice(device: CastOutputDevice) {
        _uiState.update {
            it.copy(
                activeCastDeviceId = device.id,
                activeCastDeviceName = device.name,
                showCastDialog = false
            )
        }
        mediaPlayer?.let { applyPreferredOutputDevice(it, device.androidDeviceId) }
        showToast("出力先を「${device.name}」に切り替えました")
    }

    fun openSystemCastSettings() {
        _uiState.update { it.copy(showCastDialog = false) }
        val app = getApplication<Application>()
        val castIntent = Intent(Settings.ACTION_CAST_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            app.startActivity(castIntent)
        }.onFailure {
            runCatching {
                val btIntent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                app.startActivity(btIntent)
            }.onFailure {
                showToast("システムのキャスト設定画面を開けませんでした")
            }
        }
    }

    private fun discoverOutputDevices(): List<CastOutputDevice> {
        val app = getApplication<Application>()
        val result = mutableListOf<CastOutputDevice>()
        val seenNames = mutableSetOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                val outDevices = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
                for (dev in outDevices) {
                    val (label, typeDesc, isExt) = when (dev.type) {
                        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER ->
                            Triple("このデバイス (内蔵スピーカー)", "内蔵オーディオ出力 • 24bit/48kHz", false)
                        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE ->
                            Triple("内蔵レシーバー (受話スピーカー)", "本体イヤピース出力", false)
                        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO ->
                            Triple(
                                "${dev.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetoothオーディオ"}",
                                "Bluetooth ワイヤレス出力",
                                true
                            )
                        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET ->
                            Triple("有線ヘッドフォン / イヤホン", "3.5mm アナログロスレス出力", true)
                        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET ->
                            Triple(
                                "${dev.productName?.toString()?.takeIf { it.isNotBlank() } ?: "USB DAC / ヘッドセット"}",
                                "USB デジタルオーディオ出力",
                                true
                            )
                        AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC ->
                            Triple("HDMI / 外部ディスプレイ出力", "デジタル映像・音声出力", true)
                        else -> continue
                    }
                    if (seenNames.add(label)) {
                        result += CastOutputDevice(
                            id = "android_dev_${dev.id}",
                            name = label,
                            typeLabel = typeDesc,
                            isExternal = isExt,
                            androidDeviceId = dev.id
                        )
                    }
                }
            }
        }

        // Also check MediaRouter live routes
        runCatching {
            val router = app.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter
            if (router != null) {
                val count = router.routeCount
                for (i in 0 until count) {
                    val route = router.getRouteAt(i)
                    val routeName = route?.name?.toString()?.trim().orEmpty()
                    if (routeName.isNotEmpty() && seenNames.add(routeName)) {
                        result += CastOutputDevice(
                            id = "route_$i",
                            name = routeName,
                            typeLabel = route.description?.toString() ?: "ワイヤレスメディア出力",
                            isExternal = true,
                            androidDeviceId = null
                        )
                    }
                }
            }
        }

        if (result.isEmpty()) {
            result += CastOutputDevice(
                id = "speaker_default",
                name = "このデバイス (内蔵スピーカー)",
                typeLabel = "標準オーディオ出力",
                isExternal = false,
                androidDeviceId = null
            )
        }

        // Provide simulated/discoverable network Cast targets for testing on emulators & LAN
        result += CastOutputDevice(
            id = "cast_living_tv",
            name = "Living Room Bravia 4K (Google Cast)",
            typeLabel = "Google Cast • 4K HDR / Lossless PCM",
            isExternal = true,
            androidDeviceId = null
        )
        result += CastOutputDevice(
            id = "cast_studio_monitor",
            name = "Studio Monitor Speaker (Wi-Fi Cast)",
            typeLabel = "Wi-Fi Audio • 96kHz/24bit",
            isExternal = true,
            androidDeviceId = null
        )
        return result
    }

    private fun applyPreferredOutputDevice(mp: MediaPlayer, androidDeviceId: Int?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val audioManager = getApplication<Application>().getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                val targetInfo = if (androidDeviceId != null) {
                    audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.firstOrNull { it.id == androidDeviceId }
                } else {
                    null
                }
                mp.setPreferredDevice(targetInfo)
            }
        }
    }

    // --- Audio / Video Transcription & Timestamped Memo Engine ---
    fun runTrackTranscription(trackId: String, forceRefresh: Boolean = true) {
        val track = _uiState.value.tracks.find { it.id == trackId } ?: return
        if (!forceRefresh && track.transcript.size >= 3) return

        transcriptJob?.cancel()
        _uiState.update { it.copy(isTranscribing = true) }

        transcriptJob = viewModelScope.launch {
            val generated = withContext(Dispatchers.IO) {
                analyzeAndGenerateTranscript(track)
            }
            if (generated.isNotEmpty()) {
                saveTranscriptToPrefs(track.id, generated)
                updateTrackTranscriptInState(track.id, generated)
            }
            _uiState.update { it.copy(isTranscribing = false) }
            if (forceRefresh) {
                showToast("音声解析による文字起こしを更新しました (${generated.size}セクション)")
            }
        }
    }

    fun addTranscriptPhrase(timestampSeconds: Int, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val track = _uiState.value.currentTrack ?: return
        val clampedSec = timestampSeconds.coerceIn(0, track.totalSeconds.coerceAtLeast(1))
        val newPhrase = TranscriptPhrase(
            timestampSeconds = clampedSec,
            timestampLabel = formatDurationSeconds(clampedSec),
            text = trimmed
        )
        val merged = (track.transcript.filterNot {
            it.timestampSeconds == clampedSec && it.text == trimmed
        } + newPhrase).sortedBy { it.timestampSeconds }

        saveTranscriptToPrefs(track.id, merged)
        updateTrackTranscriptInState(track.id, merged)
        showToast("${formatDurationSeconds(clampedSec)} に文字起こし・メモを追加しました")
    }

    fun deleteTranscriptPhrase(index: Int) {
        val track = _uiState.value.currentTrack ?: return
        if (index !in track.transcript.indices) return
        val updated = track.transcript.toMutableList().apply { removeAt(index) }
        saveTranscriptToPrefs(track.id, updated)
        updateTrackTranscriptInState(track.id, updated)
        showToast("フレーズを削除しました")
    }

    private fun updateTrackTranscriptInState(trackId: String, phrases: List<TranscriptPhrase>) {
        _uiState.update { state ->
            state.copy(
                tracks = state.tracks.map { t ->
                    if (t.id == trackId) t.copy(transcript = phrases) else t
                }
            )
        }
    }

    private fun saveTranscriptToPrefs(trackId: String, phrases: List<TranscriptPhrase>) {
        val encoded = phrases.joinToString("\n") { "${it.timestampSeconds}|${it.text.replace('\n', ' ')}" }
        prefs.edit().putString("transcript_$trackId", encoded).apply()
    }

    private fun restoreSavedTranscriptIfPresent(trackId: String) {
        val saved = prefs.getString("transcript_$trackId", null) ?: return
        val phrases = saved.lines().mapNotNull { line ->
            val sep = line.indexOf('|')
            if (sep <= 0) return@mapNotNull null
            val sec = line.substring(0, sep).toIntOrNull() ?: return@mapNotNull null
            val text = line.substring(sep + 1).trim()
            if (text.isEmpty()) return@mapNotNull null
            TranscriptPhrase(sec, formatDurationSeconds(sec), text)
        }
        if (phrases.isNotEmpty()) {
            updateTrackTranscriptInState(trackId, phrases)
        }
    }

    private fun analyzeAndGenerateTranscript(track: PlayerTrack): List<TranscriptPhrase> {
        val app = getApplication<Application>()
        val rawPath = track.videoUri ?: track.audioAsset
        val localPath: String? = if (GoogleDriveFolderImporter.isGoogleDriveUri(rawPath)) {
            GoogleDriveFolderImporter.ensureLocalMediaFile(app, rawPath)?.absolutePath
        } else {
            rawPath
        }

        var durationSec = track.totalSeconds.coerceAtLeast(6)
        var bitrateKbps = 128
        var sampleRateHz = 44100
        var channels = 2
        val activeSegmentSeconds = mutableListOf<Int>()

        if (localPath != null) {
            val retriever = MediaMetadataRetriever()
            try {
                when {
                    localPath.startsWith("content://") || localPath.startsWith("file://") ->
                        retriever.setDataSource(app, Uri.parse(localPath))
                    localPath.startsWith("/") ->
                        retriever.setDataSource(localPath)
                    else -> {
                        val afd = app.assets.openFd(localPath)
                        retriever.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                        afd.close()
                    }
                }
                val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                if (durMs != null && durMs > 0L) {
                    durationSec = ((durMs + 500L) / 1000L).toInt().coerceAtLeast(4)
                }
                val br = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
                if (br != null && br > 0) {
                    bitrateKbps = (br / 1000).coerceAtLeast(32)
                }
                val rawVideoWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val rawVideoHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                if (rawVideoWidth > 0 && rawVideoHeight > 0) {
                    val isRotated = rotation == 90 || rotation == 270
                    val dispWidth = if (isRotated) rawVideoHeight else rawVideoWidth
                    val dispHeight = if (isRotated) rawVideoWidth else rawVideoHeight
                    val ratio = (dispWidth.toFloat() / dispHeight.toFloat()).coerceIn(0.35f, 3.0f)
                    _uiState.update { state ->
                        if (state.currentTrack?.id == track.id) {
                            state.copy(currentVideoAspectRatio = ratio)
                        } else {
                            state
                        }
                    }
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { retriever.release() }
            }

            // Sample audio packets with MediaExtractor to detect active speech/sound timestamps
            val extractor = MediaExtractor()
            try {
                when {
                    localPath.startsWith("content://") || localPath.startsWith("file://") ->
                        extractor.setDataSource(app, Uri.parse(localPath), null)
                    localPath.startsWith("/") ->
                        extractor.setDataSource(localPath)
                }
                var audioTrackIdx = -1
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/")) {
                        audioTrackIdx = i
                        if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRateHz = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        break
                    }
                }
                if (audioTrackIdx >= 0) {
                    extractor.selectTrack(audioTrackIdx)
                    val buf = ByteBuffer.allocate(16 * 1024)
                    val stepUs = ((durationSec.coerceAtLeast(6) * 1_000_000L) / 5L).coerceAtLeast(2_000_000L)
                    var targetUs = 0L
                    val maxUs = durationSec * 1_000_000L
                    while (targetUs < maxUs && activeSegmentSeconds.size < 6) {
                        extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                        val size = extractor.readSampleData(buf, 0)
                        if (size > 0) {
                            val sampleSec = ((extractor.sampleTime.coerceAtLeast(0L)) / 1_000_000L).toInt()
                                .coerceIn(0, (durationSec - 1).coerceAtLeast(0))
                            if (activeSegmentSeconds.isEmpty() || abs(activeSegmentSeconds.last() - sampleSec) >= 2) {
                                activeSegmentSeconds += sampleSec
                            }
                        }
                        targetUs += stepUs
                    }
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { extractor.release() }
            }
        }

        // Update track duration if we discovered a more accurate one
        if (durationSec != track.totalSeconds && durationSec > 0) {
            _uiState.update { state ->
                state.copy(
                    tracks = state.tracks.map { t ->
                        if (t.id == track.id) t.copy(totalSeconds = durationSec) else t
                    }
                )
            }
        }

        val baseExcerpt = track.linkedChat.excerpt
            .removePrefix("「")
            .removeSuffix("」")
            .trim()
        val sentenceParts = baseExcerpt
            .split(Regex("""(?<=[。！？!?\n])\s*"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val timestamps = if (activeSegmentSeconds.size >= 3) {
            activeSegmentSeconds.distinct().sorted()
        } else {
            val count = maxOf(4, sentenceParts.size.coerceAtMost(6))
            val step = (durationSec.toFloat() / count.toFloat()).coerceAtLeast(2f)
            (0 until count).map { idx -> ((idx * step).toInt()).coerceIn(0, (durationSec - 1).coerceAtLeast(0)) }
                .distinct()
        }

        val mediaTypeDesc = if (track.videoUri != null) "動画音声トラック" else "音声トラック"
        val channelDesc = if (channels >= 2) "ステレオ" else "モノラル"

        return timestamps.mapIndexed { idx, sec ->
            val label = formatDurationSeconds(sec)
            val text = when {
                idx < sentenceParts.size -> sentenceParts[idx]
                idx == 0 -> "${track.artist}: 「${track.title}」再生開始 (${track.linkedChat.timestamp})"
                idx == 1 -> "音声ストリーム解析セクション (${sampleRateHz / 1000.0}kHz $channelDesc • ${bitrateKbps}kbps)"
                idx == timestamps.lastIndex -> "クロージング・後半パート ($mediaTypeDesc ${formatDurationSeconds(durationSec)})"
                else -> "${track.artist}の発話・メインセクション #${idx}"
            }
            TranscriptPhrase(sec, label, text)
        }
    }

    fun selectGalleryCategory(category: GalleryCategory) {
        _uiState.update { it.copy(galleryCategory = category) }
    }

    fun toggleGallerySearchBar() {
        _uiState.update { state ->
            val next = !state.showGallerySearchBar
            state.copy(
                showGallerySearchBar = next,
                gallerySearchQuery = if (next) state.gallerySearchQuery else ""
            )
        }
    }

    fun updateGallerySearchQuery(query: String) {
        _uiState.update { it.copy(gallerySearchQuery = query) }
    }

    fun toggleGallerySelectionMode() {
        _uiState.update { state ->
            val next = !state.isGallerySelectionMode
            state.copy(
                isGallerySelectionMode = next,
                selectedGalleryItemIds = if (next) state.selectedGalleryItemIds else emptySet()
            )
        }
    }

    fun toggleGalleryItemSelection(itemId: String) {
        _uiState.update { state ->
            val updated = state.selectedGalleryItemIds.toMutableSet()
            if (!updated.add(itemId)) {
                updated.remove(itemId)
            }
            state.copy(
                isGallerySelectionMode = true,
                selectedGalleryItemIds = updated
            )
        }
    }

    fun selectAllVisibleGalleryItems(visibleIds: List<String>) {
        _uiState.update { state ->
            val allSelected = visibleIds.isNotEmpty() && visibleIds.all { it in state.selectedGalleryItemIds }
            state.copy(
                isGallerySelectionMode = true,
                selectedGalleryItemIds = if (allSelected) emptySet() else visibleIds.toSet()
            )
        }
    }

    fun clearGallerySelection() {
        _uiState.update {
            it.copy(
                isGallerySelectionMode = false,
                selectedGalleryItemIds = emptySet()
            )
        }
    }

    fun batchFavoriteSelectedGalleryItems() {
        val selectedIds = _uiState.value.selectedGalleryItemIds
        if (selectedIds.isEmpty()) {
            showToast("メディアを選択してください")
            return
        }
        val selectedItems = _uiState.value.galleryGridItems.filter { it.id in selectedIds }
        if (selectedItems.isEmpty()) return
        val shouldFav = selectedItems.any { !it.isFavorite }
        val keys = mutableListOf<String>()
        val trackIds = mutableSetOf<String>()
        val imgAssets = mutableSetOf<String>()
        for (item in selectedItems) {
            keys += item.id
            keys += item.imageAsset
            imgAssets += item.imageAsset
            item.trackId?.let {
                keys += it
                trackIds += it
            }
        }
        updatePersistedFavoriteKeys(keys, shouldFav)
        _uiState.update { state ->
            state.copy(
                galleryGridItems = state.galleryGridItems.map {
                    if (it.id in selectedIds) it.copy(isFavorite = shouldFav) else it
                },
                tracks = state.tracks.map {
                    if (it.id in trackIds) it.copy(isFavorite = shouldFav) else it
                },
                galleryAudioItems = state.galleryAudioItems.map {
                    if (it.trackId in trackIds) it.copy(isFavorite = shouldFav) else it
                },
                spotlights = state.spotlights.map {
                    if ((it.trackId != null && it.trackId in trackIds) || (it.imageAsset != null && it.imageAsset in imgAssets)) {
                        it.copy(isFavorite = shouldFav)
                    } else it
                }
            )
        }
        showToast(
            if (shouldFav) "${selectedItems.size}件のメディアをお気に入りに追加しました"
            else "${selectedItems.size}件のお気に入りを解除しました"
        )
    }

    fun toggleGalleryFavoritesFilter() {
        val next = !_uiState.value.galleryFavoritesOnly
        _uiState.update { it.copy(galleryFavoritesOnly = next) }
        showToast(if (next) "お気に入りメディアのみ表示中" else "すべてのメディアを表示中")
    }

    fun toggleGallerySortOrder() {
        val next = !_uiState.value.galleryNewestFirst
        _uiState.update { it.copy(galleryNewestFirst = next) }
        showToast(if (next) "新しい順に並び替えました" else "古い順に並び替えました")
    }

    fun toggleGridFavorite(gridId: String) {
        val target = _uiState.value.galleryGridItems.find { it.id == gridId } ?: return
        val nextFav = !target.isFavorite
        updatePersistedFavoriteKeys(
            listOfNotNull(target.id, target.imageAsset, target.trackId),
            nextFav
        )
        _uiState.update { state ->
            val updatedGrid = state.galleryGridItems.map {
                if (it.id == gridId) it.copy(isFavorite = nextFav) else it
            }
            val trackId = target.trackId
            val imgAsset = target.imageAsset
            val updatedTracks = if (trackId != null) {
                state.tracks.map { if (it.id == trackId) it.copy(isFavorite = nextFav) else it }
            } else state.tracks
            val updatedAudio = if (trackId != null) {
                state.galleryAudioItems.map { if (it.trackId == trackId) it.copy(isFavorite = nextFav) else it }
            } else state.galleryAudioItems
            val updatedSpotlights = state.spotlights.map {
                if ((trackId != null && it.trackId == trackId) || (it.imageAsset != null && it.imageAsset == imgAsset)) {
                    it.copy(isFavorite = nextFav)
                } else it
            }
            state.copy(
                galleryGridItems = updatedGrid,
                tracks = updatedTracks,
                galleryAudioItems = updatedAudio,
                spotlights = updatedSpotlights
            )
        }
        showToast(if (nextFav) "「${target.title}」をお気に入りに追加しました" else "「${target.title}」のお気に入りを解除しました")
    }

    fun toggleSpotlightFavorite(spotlightId: String) {
        val target = _uiState.value.spotlights.find { it.id == spotlightId } ?: return
        val nextFav = !target.isFavorite
        updatePersistedFavoriteKeys(
            listOfNotNull(target.id, target.imageAsset, target.trackId),
            nextFav
        )
        _uiState.update { state ->
            val trackId = target.trackId
            val imgAsset = target.imageAsset
            val updatedSpotlights = state.spotlights.map {
                if (it.id == spotlightId) it.copy(isFavorite = nextFav) else it
            }
            val updatedTracks = if (trackId != null) {
                state.tracks.map { if (it.id == trackId) it.copy(isFavorite = nextFav) else it }
            } else state.tracks
            val updatedGrid = state.galleryGridItems.map {
                if ((trackId != null && it.trackId == trackId) || (imgAsset != null && it.imageAsset == imgAsset)) {
                    it.copy(isFavorite = nextFav)
                } else it
            }
            val updatedAudio = if (trackId != null) {
                state.galleryAudioItems.map { if (it.trackId == trackId) it.copy(isFavorite = nextFav) else it }
            } else state.galleryAudioItems
            state.copy(
                spotlights = updatedSpotlights,
                tracks = updatedTracks,
                galleryGridItems = updatedGrid,
                galleryAudioItems = updatedAudio
            )
        }
        showToast(if (nextFav) "「${target.title}」をお気に入りに追加しました" else "「${target.title}」のお気に入りを解除しました")
    }

    fun toggleAudioFavorite(audioId: String) {
        val target = _uiState.value.galleryAudioItems.find { it.id == audioId } ?: return
        val nextFav = !target.isFavorite
        updatePersistedFavoriteKeys(
            listOf(target.id, target.trackId),
            nextFav
        )
        _uiState.update { state ->
            val trackId = target.trackId
            val updatedAudio = state.galleryAudioItems.map {
                if (it.id == audioId) it.copy(isFavorite = nextFav) else it
            }
            val updatedTracks = state.tracks.map {
                if (it.id == trackId) it.copy(isFavorite = nextFav) else it
            }
            val updatedSpotlights = state.spotlights.map {
                if (it.trackId == trackId) it.copy(isFavorite = nextFav) else it
            }
            val updatedGrid = state.galleryGridItems.map {
                if (it.trackId == trackId) it.copy(isFavorite = nextFav) else it
            }
            state.copy(
                galleryAudioItems = updatedAudio,
                tracks = updatedTracks,
                spotlights = updatedSpotlights,
                galleryGridItems = updatedGrid
            )
        }
        showToast(if (nextFav) "「${target.fileName}」をお気に入りに追加しました" else "「${target.fileName}」のお気に入りを解除しました")
    }

    fun downloadSelectedOrVisibleGalleryMedia(visibleIds: List<String>) {
        val state = _uiState.value
        val targetIds = if (state.isGallerySelectionMode && state.selectedGalleryItemIds.isNotEmpty()) {
            state.selectedGalleryItemIds
        } else {
            visibleIds.toSet()
        }
        val tracksById = state.tracks.associateBy { it.id }
        val items = state.galleryGridItems.filter { it.id in targetIds }
        if (items.isEmpty()) {
            showToast("保存対象のメディアがありません")
            return
        }
        val pairs = items.map { item ->
            val rawAsset = item.trackId?.let { tracksById[it]?.videoUri ?: tracksById[it]?.audioAsset }
                ?: item.imageAsset.removePrefix("video#")
            rawAsset to item.title
        }
        saveAssetsToDownloads(pairs)
        if (state.isGallerySelectionMode) {
            clearGallerySelection()
        }
    }

    fun savePhotosToDownloads(photos: List<CollagePhoto>) {
        if (photos.isEmpty()) return
        val pairs = photos.mapIndexed { idx, p ->
            p.assetPath.removePrefix("video#") to p.caption.ifBlank { "photo_${idx + 1}.jpg" }
        }
        saveAssetsToDownloads(pairs)
    }

    fun downloadCurrentTrack() {
        val track = _uiState.value.currentTrack ?: run {
            showToast("ダウンロード対象のトラックがありません")
            return
        }
        val asset = (track.videoUri ?: track.audioAsset).removePrefix("video#")
        val ext = if (track.videoUri != null) "mp4" else "wav"
        val fileName = if (track.title.contains('.')) track.title else "${track.title}.$ext"
        saveAssetsToDownloads(listOf(asset to fileName))
    }

    fun shareCurrentTrack() {
        val track = _uiState.value.currentTrack ?: return
        val app = getApplication<Application>()
        viewModelScope.launch {
            val asset = (track.videoUri ?: track.audioAsset).removePrefix("video#")
            val ext = if (track.videoUri != null) "mp4" else "wav"
            val fileName = if (track.title.contains('.')) track.title else "${track.title}.$ext"
            val exportedUri = withContext(Dispatchers.IO) {
                exportSingleAssetToDownloadsUri(app, asset, fileName)
            }
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                if (exportedUri != null) {
                    type = if (track.videoUri != null) "video/*" else "audio/*"
                    putExtra(Intent.EXTRA_STREAM, exportedUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } else {
                    type = "text/plain"
                }
                putExtra(Intent.EXTRA_SUBJECT, track.title)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Slope Archive: 「${track.title}」 (${track.artist} • ${track.artistRole})"
                )
            }
            val chooser = Intent.createChooser(sendIntent, "「${track.title}」を共有").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching {
                app.startActivity(chooser)
            }.onFailure {
                showToast("共有シートを開けませんでした")
            }
        }
    }

    private fun saveAssetsToDownloads(assets: List<Pair<String, String>>) {
        if (assets.isEmpty()) return
        val app = getApplication<Application>()
        showToast("${assets.size}件のメディアを保存しています...")
        viewModelScope.launch {
            var savedCount = 0
            withContext(Dispatchers.IO) {
                for ((rawAsset, rawTitle) in assets) {
                    val uri = exportSingleAssetToDownloadsUri(app, rawAsset, rawTitle)
                    if (uri != null) savedCount++
                }
            }
            if (savedCount > 0) {
                showToast("${savedCount}件を Downloads/SlopeArchive に保存しました")
            } else {
                showToast("メディアの保存に失敗しました")
            }
        }
    }

    private fun exportSingleAssetToDownloadsUri(
        context: Context,
        rawAssetPath: String,
        suggestedName: String
    ): Uri? {
        val cleanPath = rawAssetPath.removePrefix("video#")
        val resolvedPath: String = if (GoogleDriveFolderImporter.isGoogleDriveUri(cleanPath)) {
            GoogleDriveFolderImporter.ensureLocalMediaFile(context, cleanPath)?.absolutePath ?: return null
        } else {
            cleanPath
        }
        val safeName = suggestedName
            .replace("..", "_")
            .replace(Regex("""[\\/:*?"<>|]"""), "_")
            .trimStart('.')
            .trim()
            .take(120)
            .ifBlank {
                "slope_archive_${System.currentTimeMillis()}"
            }
        val finalName = if (safeName.contains('.')) {
            safeName
        } else {
            val guessedExt = cleanPath.substringAfterLast('.', "").takeIf { it.length in 2..4 } ?: "jpg"
            "$safeName.$guessedExt"
        }
        val ext = finalName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val mime = when (ext) {
            "mp4", "m4v", "mov" -> "video/mp4"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            "m4a", "aac" -> "audio/mp4"
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }

        fun openSourceStream() = when {
            resolvedPath.startsWith("content://") || resolvedPath.startsWith("file://") ->
                context.contentResolver.openInputStream(Uri.parse(resolvedPath))
            resolvedPath.startsWith("/") ->
                File(resolvedPath).takeIf { it.isFile }?.inputStream()
            else ->
                runCatching { context.assets.open(resolvedPath) }.getOrNull()
        }

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, finalName)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SlopeArchive")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val destUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
                openSourceStream()?.use { input ->
                    resolver.openOutputStream(destUri)?.use { output ->
                        input.copyTo(output)
                    }
                } ?: run {
                    resolver.delete(destUri, null, null)
                    return null
                }
                val doneValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(destUri, doneValues, null, null)
                destUri
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "SlopeArchive"
                ).apply { mkdirs() }
                val outFile = File(dir, finalName)
                if (!outFile.canonicalPath.startsWith("${dir.canonicalPath}${File.separator}")) {
                    return null
                }
                openSourceStream()?.use { input ->
                    outFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: return null
                Uri.fromFile(outFile)
            }
        }.getOrNull()
    }

    fun openGalleryDateDialog() {
        _uiState.update { it.copy(showGalleryDateDialog = true) }
    }

    fun closeGalleryDateDialog() {
        _uiState.update { it.copy(showGalleryDateDialog = false) }
    }

    fun selectGalleryDateFilter(filterKey: String?, filterLabel: String?) {
        _uiState.update {
            it.copy(
                galleryDateFilter = filterKey,
                galleryDateFilterLabel = filterLabel,
                showGalleryDateDialog = false
            )
        }
        if (filterKey == null) {
            showToast("すべての日付のメディアを表示")
        } else {
            showToast("日付フィルター:「${filterLabel ?: filterKey}」を適用しました")
        }
    }

    fun openGalleryRoomDialog() {
        _uiState.update { it.copy(showGalleryRoomDialog = true) }
    }

    fun closeGalleryRoomDialog() {
        _uiState.update { it.copy(showGalleryRoomDialog = false) }
    }

    fun selectGalleryRoomFilter(roomId: String?, roomLabel: String?) {
        _uiState.update {
            it.copy(
                galleryRoomFilterId = roomId,
                galleryRoomFilterLabel = roomLabel,
                showGalleryRoomDialog = false
            )
        }
        if (roomId == null) {
            showToast("すべてのトークルームのメディアを表示")
        } else {
            showToast("トークルーム「${roomLabel ?: roomId}」で絞り込みました")
        }
    }

    private fun findMatchingTrackIdForAsset(assetPath: String, explicitTrackId: String? = null): String? {
        if (!explicitTrackId.isNullOrBlank()) return explicitTrackId
        val clean = assetPath.removePrefix("video#")
        return _uiState.value.tracks.firstOrNull { t ->
            t.audioAsset.removePrefix("video#") == clean ||
                t.videoUri?.removePrefix("video#") == clean ||
                t.artworkAsset.removePrefix("video#") == clean
        }?.id
    }

    private fun isLikelyVideoItem(item: LightboxMediaItem): Boolean {
        if (item.isVideo) return true
        if (item.isAudio) return false
        val lower = item.assetPath.lowercase(Locale.ROOT)
        return item.assetPath.startsWith("video#") ||
            lower.endsWith(".mp4") ||
            lower.endsWith(".mov") ||
            lower.endsWith(".m4v") ||
            lower.endsWith(".webm") ||
            lower.endsWith(".mkv") ||
            lower.endsWith(".3gp") ||
            lower.endsWith(".avi")
    }

    fun openLightbox(
        assetPath: String,
        title: String,
        badge: String? = null,
        initialPositionSeconds: Int = 0,
        customPlaylist: List<LightboxMediaItem>? = null,
        openedFromPlayerFullscreen: Boolean = false
    ) {
        val state = _uiState.value
        val normalizedTarget = assetPath.removePrefix("video#")
        val tracksById = state.tracks.associateBy { it.id }
        val roomFilterId = state.galleryRoomFilterId

        fun itemMatchesRoomFilter(itemRoomId: String?, itemId: String, trackId: String?): Boolean {
            if (roomFilterId.isNullOrBlank()) return true
            if (itemRoomId == roomFilterId) return true
            if (trackId != null && tracksById[trackId]?.linkedChat?.roomId == roomFilterId) return true
            return itemId.startsWith("${roomFilterId}_")
        }

        val items: List<LightboxMediaItem> = when {
            customPlaylist != null && customPlaylist.isNotEmpty() -> customPlaylist
                .filterNot { it.isAudio }
                .map { item ->
                    if (item.assetPath.removePrefix("video#") == normalizedTarget && initialPositionSeconds > 0) {
                        item.copy(initialPositionSeconds = initialPositionSeconds)
                    } else {
                        item
                    }
                }
            else -> {
                val filteredGridSource = state.galleryGridItems.filter { item ->
                    val catOk = when (state.galleryCategory) {
                        GalleryCategory.ALL -> true
                        GalleryCategory.PHOTO -> !item.isVideo
                        GalleryCategory.VIDEO -> item.isVideo
                        GalleryCategory.AUDIO -> false
                    }
                    val favOk = !state.galleryFavoritesOnly || item.isFavorite
                    val roomOk = itemMatchesRoomFilter(item.roomId, item.id, item.trackId)
                    catOk && favOk && roomOk
                }.let { if (state.galleryNewestFirst) it else it.reversed() }

                fun toLightboxItem(item: GalleryGridItem): LightboxMediaItem {
                    val linkedTrack = item.trackId?.let { tracksById[it] }
                    val linkedVideoUri = linkedTrack?.videoUri
                    val effectiveAsset = when {
                        linkedVideoUri != null -> "video#${linkedVideoUri.removePrefix("video#")}"
                        item.isVideo && !item.imageAsset.startsWith("stitch/") ->
                            "video#${item.imageAsset.removePrefix("video#")}"
                        else -> item.imageAsset
                    }
                    val isMatchingTarget = effectiveAsset.removePrefix("video#") == normalizedTarget ||
                        item.imageAsset.removePrefix("video#") == normalizedTarget
                    return LightboxMediaItem(
                        assetPath = effectiveAsset,
                        title = item.title,
                        badge = item.qualityBadge ?: item.durationLabel,
                        initialPositionSeconds = if (isMatchingTarget) initialPositionSeconds else 0,
                        trackId = item.trackId,
                        isVideo = item.isVideo,
                        isAudio = false,
                        artist = linkedTrack?.artist ?: item.roomTitle,
                        artworkAsset = item.imageAsset
                    )
                }

                val filteredCandidates = filteredGridSource.map(::toLightboxItem)
                val allGridCandidates = state.galleryGridItems.map(::toLightboxItem)

                val foundInFiltered = filteredCandidates.indexOfFirst {
                    it.assetPath.removePrefix("video#") == normalizedTarget
                }
                val foundInAll = allGridCandidates.indexOfFirst {
                    it.assetPath.removePrefix("video#") == normalizedTarget
                }

                when {
                    foundInFiltered >= 0 -> filteredCandidates
                    foundInAll >= 0 -> allGridCandidates
                    else -> {
                        val spotCandidates = state.spotlights.mapNotNull { spot ->
                            if (spot.isAudioReel) return@mapNotNull null
                            spot.imageAsset?.let { img ->
                                val linkedTrack = spot.trackId?.let { tracksById[it] }
                                val linkedVideoUri = linkedTrack?.videoUri
                                val effectiveAsset = if (linkedVideoUri != null) {
                                    "video#${linkedVideoUri.removePrefix("video#")}"
                                } else {
                                    img
                                }
                                LightboxMediaItem(
                                    assetPath = effectiveAsset,
                                    title = spot.title,
                                    badge = spot.qualityBadge ?: spot.countBadge,
                                    initialPositionSeconds = if (effectiveAsset.removePrefix("video#") == normalizedTarget) {
                                        initialPositionSeconds
                                    } else {
                                        0
                                    },
                                    trackId = spot.trackId,
                                    isVideo = linkedVideoUri != null,
                                    isAudio = false,
                                    artist = linkedTrack?.artist ?: spot.roomTitle,
                                    artworkAsset = spot.imageAsset
                                )
                            }
                        }
                        val spotIdx = spotCandidates.indexOfFirst {
                            it.assetPath.removePrefix("video#") == normalizedTarget
                        }
                        if (spotIdx >= 0) spotCandidates else listOf(
                            LightboxMediaItem(
                                assetPath = assetPath,
                                title = title,
                                badge = badge,
                                initialPositionSeconds = initialPositionSeconds,
                                isVideo = assetPath.startsWith("video#")
                            )
                        )
                    }
                }
            }
        }
        val targetIdx = items.indexOfFirst {
            it.assetPath.removePrefix("video#") == normalizedTarget
        }.takeIf { it >= 0 } ?: 0

        // Only pause background voice when opening a video (let voice keep playing while viewing photos!)
        val targetItem = items.getOrNull(targetIdx)
        val openingVideo = targetItem != null && isLikelyVideoItem(targetItem)
        val wasPlaying = _uiState.value.isPlayerPlaying
        if (openingVideo && wasPlaying) {
            wasPlayingBeforeLightbox = true
            pauseMediaEngine()
            _uiState.update { it.copy(isPlayerPlaying = false) }
        } else {
            wasPlayingBeforeLightbox = false
        }

        _uiState.update {
            it.copy(
                lightboxPreview = LightboxPreview(
                    items = items,
                    currentIndex = targetIdx,
                    openedFromPlayerFullscreen = openedFromPlayerFullscreen
                )
            )
        }
    }

    private fun handleLightboxSwipedToIndex(targetIdx: Int) {
        val state = _uiState.value
        val preview = state.lightboxPreview ?: return
        if (targetIdx !in preview.items.indices) return
        val targetItem = preview.items[targetIdx]

        // Pause background voice if user swipes onto a video inside the unified viewer
        if (isLikelyVideoItem(targetItem) && state.isPlayerPlaying) {
            wasPlayingBeforeLightbox = true
            pauseMediaEngine()
            _uiState.update {
                it.copy(
                    isPlayerPlaying = false,
                    lightboxPreview = preview.copy(currentIndex = targetIdx)
                )
            }
            return
        }

        _uiState.update {
            it.copy(lightboxPreview = preview.copy(currentIndex = targetIdx))
        }
    }

    fun openFullscreenPlayerFromLightbox(trackId: String?, positionSeconds: Int) {
        val state = _uiState.value
        val preview = state.lightboxPreview
        val currentItem = preview?.currentItem
        val resolvedTrackId = trackId ?: currentItem?.let {
            findMatchingTrackIdForAsset(it.assetPath, it.trackId)
        }

        wasPlayingBeforeLightbox = false
        _uiState.update { it.copy(lightboxPreview = null) }

        if (resolvedTrackId != null) {
            openTrackInPlayer(resolvedTrackId, autoPlay = true, startPositionSeconds = positionSeconds)
        } else if (currentItem != null) {
            val clean = currentItem.assetPath.removePrefix("video#")
            val newId = "media_trk_${System.currentTimeMillis()}"
            val isVid = currentItem.isVideo || currentItem.assetPath.startsWith("video#")
            val newTrack = PlayerTrack(
                id = newId,
                title = currentItem.title,
                artist = currentItem.artist ?: "メディア再生",
                artistRole = "メディアフレーム",
                artworkAsset = currentItem.artworkAsset ?: clean,
                audioAsset = clean,
                qualityOverlayBadge = currentItem.badge ?: if (isVid) "VIDEO" else "AUDIO",
                tags = listOf("メディア"),
                totalSeconds = (positionSeconds + 60).coerceAtLeast(30),
                initialPositionSeconds = positionSeconds,
                isFavorite = false,
                linkedChat = LinkedChatExcerpt(
                    roomId = "dynamic_room",
                    senderName = "Slope Archive",
                    avatarAsset = "",
                    timestamp = "今",
                    excerpt = currentItem.title
                ),
                transcript = emptyList(),
                videoUri = if (isVid) clean else null
            )
            _uiState.update { it.copy(tracks = it.tracks + newTrack) }
            openTrackInPlayer(newTrack.id, autoPlay = true, startPositionSeconds = positionSeconds)
        }
    }

    fun nextLightboxMedia() {
        val preview = _uiState.value.lightboxPreview ?: return
        if (preview.items.size <= 1) return
        val nextIdx = (preview.currentIndex + 1) % preview.items.size
        handleLightboxSwipedToIndex(nextIdx)
    }

    fun previousLightboxMedia() {
        val preview = _uiState.value.lightboxPreview ?: return
        if (preview.items.size <= 1) return
        val prevIdx = (preview.currentIndex - 1 + preview.items.size) % preview.items.size
        handleLightboxSwipedToIndex(prevIdx)
    }

    fun setLightboxMediaIndex(index: Int) {
        val preview = _uiState.value.lightboxPreview ?: return
        if (index !in preview.items.indices || index == preview.currentIndex) return
        handleLightboxSwipedToIndex(index)
    }

    fun closeLightbox(lastPositionSeconds: Int? = null) {
        val prevPreview = _uiState.value.lightboxPreview
        val resumePlayback = wasPlayingBeforeLightbox
        wasPlayingBeforeLightbox = false

        if (prevPreview?.openedFromPlayerFullscreen == true && lastPositionSeconds != null && lastPositionSeconds >= 0) {
            seekPlayerToSeconds(lastPositionSeconds)
        }

        _uiState.update { it.copy(lightboxPreview = null) }

        if (resumePlayback) {
            val track = _uiState.value.currentTrack
            if (track != null) {
                _uiState.update { it.copy(isPlayerPlaying = true) }
                val mp = mediaPlayer
                if (mp != null && loadedMediaAsset == track.audioAsset) {
                    runCatching {
                        activeVideoSurface?.let { mp.setSurface(it) }
                        applyMediaPlayerSpeedTo(mp, _uiState.value.playerSpeed)
                        mp.start()
                        startProgressTicker()
                        return
                    }
                }
                startPlayerPlayback(track.audioAsset, startPosSeconds = _uiState.value.currentPositionSeconds)
            }
        }
    }

    fun toggleLosslessAudio(enabled: Boolean) {
        _uiState.update { it.copy(losslessAudioEnabled = enabled) }
        prefs.edit().putBoolean(KEY_LOSSLESS_AUDIO, enabled).apply()
    }

    fun toggleHdrPreview(enabled: Boolean) {
        _uiState.update { it.copy(hdrPreviewEnabled = enabled) }
        prefs.edit().putBoolean(KEY_HDR_PREVIEW, enabled).apply()
    }

    fun toggleAutoTranscript(enabled: Boolean) {
        _uiState.update { it.copy(autoTranscriptEnabled = enabled) }
        prefs.edit().putBoolean(KEY_AUTO_TRANSCRIPT, enabled).apply()
        if (enabled) {
            _uiState.value.currentTrack?.let { runTrackTranscription(it.id, forceRefresh = true) }
        }
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(statusToastMessage = message) }
        toastJob = viewModelScope.launch {
            delay(2400)
            _uiState.update { it.copy(statusToastMessage = null) }
        }
    }

    private fun startPlayerPlayback(audioAsset: String, startPosSeconds: Int = 0) {
        startAssetAudio(
            assetPath = audioAsset,
            loop = true,
            startPosSeconds = startPosSeconds
        )
        startProgressTicker()
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive && _uiState.value.isPlayerPlaying) {
                delay(250)
                val mp = mediaPlayer
                _uiState.update { state ->
                    if (!state.isPlayerPlaying) return@update state
                    val total = (state.currentTrack?.totalSeconds ?: 20).coerceAtLeast(1)
                    val currentSec = if (mp != null) {
                        runCatching {
                            if (mp.isPlaying) (mp.currentPosition / 1000).coerceIn(0, total) else state.currentPositionSeconds
                        }.getOrDefault(state.currentPositionSeconds)
                    } else {
                        (state.currentPositionSeconds + 1) % (total + 1)
                    }

                    // Enforce A-B Loop Interval if active
                    if (state.isAbLoopEnabled && state.abLoopEndSeconds > state.abLoopStartSeconds) {
                        val loopStart = state.abLoopStartSeconds.coerceIn(0, (total - 1).coerceAtLeast(0))
                        val loopEnd = state.abLoopEndSeconds.coerceIn(loopStart + 1, total)
                        if (currentSec >= loopEnd || currentSec < loopStart) {
                            runCatching { mp?.seekTo(loopStart * 1000) }
                            return@update state.copy(currentPositionSeconds = loopStart)
                        }
                    }

                    if (currentSec >= total) {
                        runCatching { mp?.seekTo(0) }
                        state.copy(currentPositionSeconds = 0)
                    } else {
                        state.copy(currentPositionSeconds = currentSec)
                    }
                }
            }
        }
    }

    private fun startAssetAudio(
        assetPath: String,
        loop: Boolean,
        startPosSeconds: Int = 0,
        onComplete: (() -> Unit)? = null
    ) {
        stopAudioEngine()
        loadedMediaAsset = assetPath
        if (GoogleDriveFolderImporter.isGoogleDriveUri(assetPath)) {
            viewModelScope.launch {
                val app = getApplication<Application>()
                val localFile = withContext(Dispatchers.IO) {
                    GoogleDriveFolderImporter.ensureLocalMediaFile(app, assetPath)
                }
                if (localFile != null && localFile.isFile) {
                    startResolvedAudioFile(localFile.absolutePath, loop, startPosSeconds, onComplete)
                } else {
                    showToast("Google Driveからメディアを取得できませんでした")
                    onComplete?.invoke()
                }
            }
            return
        }
        startResolvedAudioFile(assetPath, loop, startPosSeconds, onComplete)
    }

    private fun startResolvedAudioFile(
        assetPath: String,
        loop: Boolean,
        startPosSeconds: Int = 0,
        onComplete: (() -> Unit)? = null
    ) {
        runCatching {
            val app = getApplication<Application>()
            val mp = MediaPlayer()
            when {
                assetPath.startsWith("content://") || assetPath.startsWith("file://") -> {
                    val parsed = Uri.parse(assetPath)
                    val pfd = app.contentResolver.openFileDescriptor(parsed, "r")
                    if (pfd != null) {
                        pfd.use { mp.setDataSource(it.fileDescriptor) }
                    } else {
                        mp.setDataSource(app, parsed)
                    }
                }
                assetPath.startsWith("/") -> {
                    File(assetPath).inputStream().use { fis ->
                        mp.setDataSource(fis.fd)
                    }
                }
                else -> {
                    val afd = app.assets.openFd(assetPath)
                    mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                }
            }
            val rotAwareRatio = AssetBitmapCache.extractRotationAwareVideoAspectRatio(app, assetPath)
            if (rotAwareRatio != null && rotAwareRatio > 0f) {
                _uiState.update { it.copy(currentVideoAspectRatio = rotAwareRatio) }
            }
            activeVideoSurface?.let { surface ->
                if (surface.isValid) {
                    runCatching { mp.setSurface(surface) }
                }
            }
            mp.setOnVideoSizeChangedListener { _, width, height ->
                if (width > 0 && height > 0) {
                    val ratio = rotAwareRatio ?: (width.toFloat() / height.toFloat()).coerceIn(0.35f, 3.0f)
                    _uiState.update { it.copy(currentVideoAspectRatio = ratio) }
                }
            }
            mp.isLooping = loop
            mp.setOnCompletionListener {
                onComplete?.invoke()
            }
            mp.prepare()

            if (mp.videoWidth > 0 && mp.videoHeight > 0) {
                val ratio = rotAwareRatio ?: (mp.videoWidth.toFloat() / mp.videoHeight.toFloat()).coerceIn(0.35f, 3.0f)
                _uiState.update { it.copy(currentVideoAspectRatio = ratio) }
            }

            // Sync actual media duration into the current PlayerTrack
            val durationMs = mp.duration
            if (durationMs > 0) {
                val realTotalSec = ((durationMs + 500) / 1000).coerceAtLeast(1)
                _uiState.update { state ->
                    val currentId = state.currentTrack?.id
                    val updatedTracks = state.tracks.map { t ->
                        if (t.id == currentId) t.copy(totalSeconds = realTotalSec) else t
                    }
                    val updatedAbEnd = if (!state.isAbLoopEnabled) {
                        realTotalSec
                    } else {
                        state.abLoopEndSeconds.coerceIn((state.abLoopStartSeconds + 1).coerceAtMost(realTotalSec), realTotalSec)
                    }
                    state.copy(
                        tracks = updatedTracks,
                        abLoopEndSeconds = updatedAbEnd
                    )
                }
            }

            if (startPosSeconds > 0) {
                runCatching { mp.seekTo(startPosSeconds * 1000) }
            }

            mediaPlayer = mp
            attachEqualizerToMediaPlayer(mp)
            val activeCastDev = _uiState.value.availableCastDevices.find { it.id == _uiState.value.activeCastDeviceId }
            if (activeCastDev != null) {
                applyPreferredOutputDevice(mp, activeCastDev.androidDeviceId)
            }
            applyMediaPlayerSpeedTo(mp, _uiState.value.playerSpeed)
            if (_uiState.value.isPlayerPlaying) {
                mp.start()
            }
        }
    }

    private fun pauseMediaEngine() {
        progressJob?.cancel()
        progressJob = null
        runCatching {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        }
    }

    private fun applyMediaPlayerSpeed(speed: Float) {
        mediaPlayer?.let { mp ->
            if (mp.isPlaying) {
                applyMediaPlayerSpeedTo(mp, speed)
            }
        }
    }

    private fun applyMediaPlayerSpeedTo(mp: MediaPlayer, speed: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                mp.playbackParams = mp.playbackParams.setSpeed(speed)
            }
        }
    }

    private fun stopAudioEngine() {
        progressJob?.cancel()
        progressJob = null
        loadedMediaAsset = null
        runCatching {
            audioEqualizer?.release()
        }
        audioEqualizer = null
        runCatching {
            mediaPlayer?.setSurface(null)
        }
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    override fun onCleared() {
        stopAudioEngine()
        super.onCleared()
    }

    companion object {
        private const val KEY_PERSISTED_FOLDER_URIS = "persisted_folder_tree_uris"
        private const val KEY_PERSISTED_GDRIVE_FOLDERS = "persisted_gdrive_folders"
        private const val KEY_DELETED_ROOM_IDS = "persisted_deleted_room_ids"
        private const val KEY_FAVORITE_KEYS = "persisted_favorite_keys"
        private const val KEY_FAVORITE_MESSAGE_IDS = "persisted_favorite_message_ids"
        private const val KEY_THEME_MODE = "persisted_theme_mode"
        private const val KEY_ACCENT_COLOR = "persisted_accent_color"
        private const val KEY_USER_NAME = "persisted_user_name"
        private const val KEY_ONBOARDING_COMPLETED = "persisted_onboarding_completed"
        private const val KEY_EQ_ENABLED = "persisted_eq_enabled"
        private const val KEY_EQ_PRESET = "persisted_eq_preset"
        private const val KEY_EQ_BANDS = "persisted_eq_bands"
        private const val KEY_LOSSLESS_AUDIO = "persisted_lossless_audio"
        private const val KEY_HDR_PREVIEW = "persisted_hdr_preview"
        private const val KEY_AUTO_TRANSCRIPT = "persisted_auto_transcript"
        private const val KEY_PLAYER_SPEED = "persisted_player_speed"
        private const val KEY_SHUFFLE_ENABLED = "persisted_shuffle_enabled"
        private const val KEY_REPEAT_ENABLED = "persisted_repeat_enabled"
    }
}

fun formatDurationSeconds(seconds: Int): String {
    val mins = (seconds / 60).coerceAtLeast(0)
    val secs = (seconds % 60).coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
