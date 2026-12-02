package com.mediawave.viewer.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediawave.viewer.data.ChatRoom
import com.mediawave.viewer.data.CollagePhoto
import com.mediawave.viewer.data.PlaybackEngine
import com.mediawave.viewer.data.TimelineFilter
import com.mediawave.viewer.data.TimelineMessage
import com.mediawave.viewer.ui.LightboxMediaItem
import com.mediawave.viewer.ui.MediaWaveUiState
import com.mediawave.viewer.ui.formatDurationSeconds
import com.mediawave.viewer.ui.components.AssetImage
import com.mediawave.viewer.ui.components.DriveLazyText
import com.mediawave.viewer.ui.components.WaveformBars
import com.mediawave.viewer.ui.components.formatArchiveUserNameText
import com.mediawave.viewer.data.GoogleDriveFolderImporter
import com.mediawave.viewer.ui.theme.SlopeTheme
import kotlinx.coroutines.launch

@Composable
fun TimelineScreen(
    room: ChatRoom,
    state: MediaWaveUiState,
    onBack: () -> Unit,
    onOpenGallery: () -> Unit,
    onSelectFilter: (TimelineFilter) -> Unit,
    onToggleMessageFavorite: (String) -> Unit = {},
    onDraftChange: (String) -> Unit = {},
    onSendMessage: () -> Unit = {},
    onQuickAttachment: (String) -> Unit = {},
    onAttachPickedMedia: (List<Uri>) -> Unit = {},
    onToggleVoicePlay: (String, String) -> Unit,
    onSeekVoiceFraction: (Float) -> Unit = {},
    onCycleVoiceSpeed: () -> Unit,
    onOpenTrackInPlayer: (String) -> Unit,
    onOpenPhotoLightbox: (String, String, String?, List<LightboxMediaItem>?) -> Unit,
    onSavePhotos: (List<CollagePhoto>) -> Unit = {},
    onSavePhotosToast: () -> Unit = {},
    onToggleSearchBar: () -> Unit = {},
    onUpdateSearchQuery: (String) -> Unit = {},
    onRescanFolders: () -> Unit = {},
    onRemoveRoom: () -> Unit = {},
    onOpenPlaybackSettings: () -> Unit = {},
    onTogglePeekFullArchive: () -> Unit = {},
    showBackButton: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = SlopeTheme.colors
    var showMoreMenu by remember { mutableStateOf(false) }
    var showMonthJumpDialog by remember { mutableStateOf(false) }

    val rawRoomMessages = remember(state.messages, room.id) {
        state.messages.filter { it.roomId == room.id }
    }
    val playbackConfig = state.playbackConfigs[room.id]
    val isPlaybackEnabled = playbackConfig?.enabled == true
    val isPeekingFullArchive = room.id in state.playbackPeekFullArchiveRoomIds
    val timeCapsuleResult = remember(rawRoomMessages, playbackConfig, state.playbackNowMillis) {
        if (playbackConfig != null && playbackConfig.enabled) {
            PlaybackEngine.filterMessagesForTimeCapsule(
                roomMessages = rawRoomMessages,
                config = playbackConfig,
                nowMillis = state.playbackNowMillis
            )
        } else {
            null
        }
    }
    val isTimeCapsuleActive = isPlaybackEnabled &&
        playbackConfig?.hideFutureMessages == true &&
        !isPeekingFullArchive
    val allRoomMessages = remember(rawRoomMessages, timeCapsuleResult, isTimeCapsuleActive) {
        if (isTimeCapsuleActive && timeCapsuleResult != null) {
            timeCapsuleResult.visibleMessages
        } else {
            rawRoomMessages
        }
    }
    val searchQuery = state.timelineSearchQuery.trim()
    val roomMessages = remember(
        allRoomMessages,
        state.selectedTimelineFilter,
        state.favoriteMessageIds,
        state.userName,
        searchQuery
    ) {
        allRoomMessages.filter { msg ->
            val filterOk = when (state.selectedTimelineFilter) {
                TimelineFilter.ALL -> true
                TimelineFilter.PHOTO -> msg is TimelineMessage.PhotoCollageBubble
                TimelineFilter.VIDEO -> msg is TimelineMessage.VideoCardBubble
                TimelineFilter.AUDIO -> msg is TimelineMessage.VoiceWaveformBubble ||
                    msg is TimelineMessage.CompactVoiceNoteBubble
                TimelineFilter.FAVORITES -> msg.id in state.favoriteMessageIds
            }
            val queryOk = if (searchQuery.isEmpty()) {
                true
            } else {
                fun resolveForSearch(raw: String?): String {
                    if (raw.isNullOrBlank()) return ""
                    val fid = GoogleDriveFolderImporter.extractDriveTextFileId(raw)
                    val text = if (fid != null) {
                        GoogleDriveFolderImporter.getCachedDriveTextInMemory(fid).orEmpty()
                    } else {
                        raw
                    }
                    return formatArchiveUserNameText(text, state.userName)
                }
                msg.senderName.contains(searchQuery, ignoreCase = true) ||
                    when (msg) {
                        is TimelineMessage.TextBubble ->
                            resolveForSearch(msg.text).contains(searchQuery, ignoreCase = true)
                        is TimelineMessage.PhotoCollageBubble ->
                            resolveForSearch(msg.captionText).contains(searchQuery, ignoreCase = true) ||
                                msg.photos.any { resolveForSearch(it.caption).contains(searchQuery, ignoreCase = true) }
                        is TimelineMessage.VideoCardBubble ->
                            msg.fileName.contains(searchQuery, ignoreCase = true) ||
                                resolveForSearch(msg.captionText).contains(searchQuery, ignoreCase = true)
                        is TimelineMessage.VoiceWaveformBubble ->
                            msg.transcript.contains(searchQuery, ignoreCase = true)
                        is TimelineMessage.CompactVoiceNoteBubble ->
                            msg.audioAsset.contains(searchQuery, ignoreCase = true)
                    }
            }
            filterOk && queryOk
        }
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val hasCustomDates = remember(roomMessages) { roomMessages.any { it.dateLabel != null } }
    val monthAnchors = remember(roomMessages) { buildMonthTimelineAnchors(roomMessages) }

    // While Playback is active, always jump to the latest message when opening the room
    // (and smoothly follow newly arrived messages if the user is already near the bottom).
    var hasAutoScrolledToLatest by remember(room.id, isPlaybackEnabled, isPeekingFullArchive) {
        mutableStateOf(false)
    }
    var prevPlaybackMessageCount by remember(room.id, isPlaybackEnabled, isPeekingFullArchive) {
        mutableIntStateOf(0)
    }
    LaunchedEffect(room.id, isPlaybackEnabled, isPeekingFullArchive, roomMessages.size) {
        if (isPlaybackEnabled && !isPeekingFullArchive && roomMessages.isNotEmpty()) {
            if (!hasAutoScrolledToLatest) {
                listState.scrollToItem(roomMessages.lastIndex)
                hasAutoScrolledToLatest = true
            } else if (roomMessages.size > prevPlaybackMessageCount) {
                val lastVisibleIdx = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                if (lastVisibleIdx >= (prevPlaybackMessageCount - 2).coerceAtLeast(0)) {
                    listState.animateScrollToItem(roomMessages.lastIndex)
                }
            }
            prevPlaybackMessageCount = roomMessages.size
        } else {
            prevPlaybackMessageCount = roomMessages.size
        }
    }

    val roomMediaPlaylist = remember(roomMessages) {
        buildList {
            roomMessages.forEach { msg ->
                when (msg) {
                    is TimelineMessage.PhotoCollageBubble -> {
                        msg.photos.forEach { p ->
                            add(
                                LightboxMediaItem(
                                    assetPath = p.assetPath,
                                    title = p.caption.ifEmpty { msg.senderName },
                                    badge = p.badge
                                )
                            )
                        }
                    }
                    is TimelineMessage.VideoCardBubble -> {
                        val vUri = msg.videoUri?.let { "video#${it.removePrefix("video#")}" }
                            ?: msg.thumbnailAsset
                        add(
                            LightboxMediaItem(
                                assetPath = vUri,
                                title = msg.captionText?.takeIf { it.isNotBlank() } ?: msg.fileName,
                                badge = msg.qualityBadge,
                                trackId = msg.trackId,
                                isVideo = true,
                                isAudio = false,
                                artist = msg.senderName,
                                artworkAsset = msg.thumbnailAsset
                            )
                        )
                    }
                    else -> Unit
                }
            }
        }
    }

    val activeMonthIndex by remember(listState, monthAnchors, roomMessages.size) {
        derivedStateOf {
            if (monthAnchors.isEmpty()) {
                0
            } else {
                val currentMsgIdx = listState.firstVisibleItemIndex
                    .coerceIn(0, (roomMessages.size - 1).coerceAtLeast(0))
                monthAnchors.indexOfLast { it.firstMessageIndex <= currentMsgIdx }.coerceAtLeast(0)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surfaceCanvas)
    ) {
        // Clean Top App Bar: Member Avatar + Name + Group/Count | Search, Calendar, More
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceCard)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(60.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ArrowBackIosNew,
                                contentDescription = "戻る",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    if (!room.primaryAvatarAsset.isNullOrBlank() && !room.primaryAvatarAsset.startsWith("stitch/")) {
                        AssetImage(
                            assetPath = room.primaryAvatarAsset,
                            contentDescription = room.title,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .border(1.dp, colors.outlineVariant, CircleShape),
                            maxDim = 128
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colors.accentPrimaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = room.title.take(2),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.onPrimaryContainer
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = room.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${room.tagLabel ?: "アーカイブ"} • ${allRoomMessages.size}件",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenPlaybackSettings,
                        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = "プレイバック設定",
                            tint = if (isPlaybackEnabled) colors.accentPrimaryDeep else colors.textSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleSearchBar,
                        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "ルーム内検索",
                            tint = if (state.showTimelineSearchBar) colors.accentPrimaryDeep else colors.textSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    if (monthAnchors.isNotEmpty()) {
                        IconButton(
                            onClick = { showMonthJumpDialog = true },
                            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = "年月ジャンプ",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "メニュー",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            modifier = Modifier.background(colors.surfaceCard)
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isPlaybackEnabled) "プレイバック設定（稼働中）" else "プレイバック設定",
                                        color = colors.textPrimary
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.History, contentDescription = null, tint = colors.accentPrimaryDeep)
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenPlaybackSettings()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("フォルダーを再スキャン", color = colors.textPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = colors.accentPrimaryDeep)
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onRescanFolders()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("メディアギャラリーを開く", color = colors.textPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Filled.PermMedia, contentDescription = null, tint = colors.textSecondary)
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenGallery()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("このルームを削除", color = colors.semanticError) },
                                leadingIcon = {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = colors.semanticError)
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onRemoveRoom()
                                }
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.outlineVariant.copy(alpha = 0.7f))
            )
        }

        // Active Playback Status & Time Capsule Toggle Banner
        if (isPlaybackEnabled && playbackConfig != null && timeCapsuleResult != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.accentPrimaryContainer.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = colors.accentPrimaryDeep,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                timeCapsuleResult.isArchiveCompleted -> "プレイバック完了 • 最後まで再生しました"
                                isPeekingFullArchive -> "全アーカイブを一時表示中（${timeCapsuleResult.virtualNow.date.toJapaneseLabel()}）"
                                else -> "プレイバック中 • ${timeCapsuleResult.virtualNow.toJapaneseDateTimeLabel()}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isTimeCapsuleActive && timeCapsuleResult.nextMessageDateTime != null) {
                            Text(
                                text = "次のメッセージ予定: ${timeCapsuleResult.nextMessageDateTime.toJapaneseDateTimeLabel()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (playbackConfig.hideFutureMessages) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.surfaceCard)
                                .border(1.dp, colors.outlineVariant, CircleShape)
                                .clickable(onClick = onTogglePeekFullArchive)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isPeekingFullArchive) "タイムカプセルへ" else "全件を見る",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accentPrimaryDeep
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.accentPrimary)
                            .clickable(onClick = onOpenPlaybackSettings)
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "設定",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onPrimary
                        )
                    }
                }
            }
        }

        // Expandable Room Search Bar
        AnimatedVisibility(visible = state.showTimelineSearchBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceCard)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceLow)
                    .border(1.dp, colors.outlineVariant.copy(alpha = 0.6f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = colors.accentPrimaryDeep,
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (state.timelineSearchQuery.isEmpty()) {
                        Text(
                            text = "メッセージ本文・ファイル名で検索...",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                    }
                    BasicTextField(
                        value = state.timelineSearchQuery,
                        onValueChange = onUpdateSearchQuery,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.accentPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.Escape) {
                                    if (state.timelineSearchQuery.isNotEmpty()) {
                                        onUpdateSearchQuery("")
                                    } else {
                                        onToggleSearchBar()
                                    }
                                    true
                                } else false
                            }
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "検索を閉じる",
                    tint = colors.textSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable {
                            if (state.timelineSearchQuery.isNotEmpty()) {
                                onUpdateSearchQuery("")
                            } else {
                                onToggleSearchBar()
                            }
                        }
                )
            }
        }

        // Dedicated Single-Line Horizontal Filter Strip (Mobile & Tablet consistent)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceCanvas)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TimelineFilter.entries.forEach { filter ->
                val selected = state.selectedTimelineFilter == filter
                val isFav = filter == TimelineFilter.FAVORITES
                val bg = when {
                    selected && isFav -> colors.accentFavoriteContainer
                    selected -> colors.accentPrimaryContainer
                    else -> colors.surfaceCard
                }
                val fg = when {
                    selected && isFav -> colors.accentFavorite
                    selected -> colors.onPrimaryContainer
                    else -> colors.textSecondary
                }
                val icon = when (filter) {
                    TimelineFilter.ALL -> null
                    TimelineFilter.PHOTO -> Icons.Filled.PhotoCamera
                    TimelineFilter.VIDEO -> Icons.Filled.Movie
                    TimelineFilter.AUDIO -> Icons.Filled.Mic
                    TimelineFilter.FAVORITES -> if (selected) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(bg)
                        .then(
                            if (!selected) Modifier.border(1.dp, colors.outlineVariant, CircleShape) else Modifier
                        )
                        .clickable { onSelectFilter(filter) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = 13.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isFav) colors.accentFavorite else fg,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1
                    )
                }
            }
        }

        // Strictly Read-Only Archive Stream + Right-Edge Month Scrubber (NO Chat Composer!)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (roomMessages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (state.selectedTimelineFilter) {
                            TimelineFilter.FAVORITES -> "お気に入りに登録されたメッセージはまだありません。\n各メッセージのハートをタップして保存できます。"
                            else -> "条件に一致するメッセージがありません。"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            } else {
                val miniPlayerBottomPad = if (state.isPlayerVisible && !state.isPlayerExpanded) 86.dp else 20.dp
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 700.dp)
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = if (monthAnchors.size > 1) 44.dp else 16.dp,
                            top = 6.dp,
                            bottom = miniPlayerBottomPad
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(roomMessages.size, key = { roomMessages[it].id }) { index ->
                            val message = roomMessages[index]
                            val prev = roomMessages.getOrNull(index - 1)
                            val showDateChip = hasCustomDates &&
                                message.dateLabel != null &&
                                message.dateLabel != prev?.dateLabel
                            val showAvatar = prev == null || showDateChip || prev.timestamp != message.timestamp
                            val isFavorite = message.id in state.favoriteMessageIds

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.Start
                            ) {
                                if (showDateChip && message.dateLabel != null) {
                                    TimelineDateChip(dateText = message.dateLabel!!)
                                    Spacer(modifier = Modifier.height(6.dp))
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (showAvatar) {
                                        val avatar = message.senderAvatarAsset ?: room.primaryAvatarAsset
                                        if (!avatar.isNullOrBlank() && !avatar.startsWith("stitch/")) {
                                            AssetImage(
                                                assetPath = avatar,
                                                contentDescription = message.senderName,
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .border(1.dp, colors.outlineVariant, CircleShape),
                                                maxDim = 128
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.accentPrimaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = message.senderInitials,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.onPrimaryContainer
                                                )
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.width(34.dp))
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val activeTrack = state.currentTrack
                                        val isCurrentVoiceMsg = state.isPlayerVisible && activeTrack != null && when (message) {
                                            is TimelineMessage.VoiceWaveformBubble ->
                                                state.inlinePlayingMessageId == message.id ||
                                                    (message.trackId != null && activeTrack.id == message.trackId) ||
                                                    activeTrack.audioAsset == message.audioAsset
                                            is TimelineMessage.CompactVoiceNoteBubble ->
                                                state.inlinePlayingMessageId == message.id ||
                                                    activeTrack.audioAsset == message.audioAsset
                                            else -> false
                                        }
                                        val liveVoiceProgress = if (isCurrentVoiceMsg && activeTrack != null) {
                                            (state.currentPositionSeconds.toFloat() / activeTrack.totalSeconds.coerceAtLeast(1))
                                                .coerceIn(0f, 1f)
                                        } else {
                                            0f
                                        }
                                        TimelineArchiveBubble(
                                            message = message,
                                            isFavorite = isFavorite,
                                            roomMediaPlaylist = roomMediaPlaylist,
                                            isCurrentVoice = isCurrentVoiceMsg,
                                            isPlayingInline = isCurrentVoiceMsg && state.isPlayerPlaying,
                                            liveVoiceProgress = liveVoiceProgress,
                                            liveVoicePositionSeconds = if (isCurrentVoiceMsg) state.currentPositionSeconds else 0,
                                            inlineSpeed = state.inlinePlaybackSpeed,
                                            onToggleFavorite = { onToggleMessageFavorite(message.id) },
                                            onToggleVoicePlay = { asset -> onToggleVoicePlay(message.id, asset) },
                                            onSeekVoiceFraction = onSeekVoiceFraction,
                                            onCycleVoiceSpeed = onCycleVoiceSpeed,
                                            onOpenTrackInPlayer = onOpenTrackInPlayer,
                                            onOpenPhotoLightbox = onOpenPhotoLightbox,
                                            onSavePhotos = onSavePhotos
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (monthAnchors.size > 1) {
                MonthTimelineScrubber(
                    anchors = monthAnchors,
                    activeIndex = activeMonthIndex,
                    onScrubToMonth = { anchor ->
                        val targetIdx = anchor.firstMessageIndex.coerceIn(0, (roomMessages.size - 1).coerceAtLeast(0))
                        coroutineScope.launch {
                            listState.scrollToItem(targetIdx)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 3.dp, top = 12.dp, bottom = 12.dp)
                )
            }
        }
    }

    if (showMonthJumpDialog && monthAnchors.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showMonthJumpDialog = false },
            containerColor = colors.surfaceCard,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = {
                Text(
                    text = "年月ジャンプ",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(monthAnchors, key = { it.key }) { anchor ->
                        val isCurrent = monthAnchors.getOrNull(activeMonthIndex)?.key == anchor.key
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCurrent) colors.accentPrimaryContainer else colors.surfaceLow)
                                .clickable {
                                    showMonthJumpDialog = false
                                    coroutineScope.launch {
                                        listState.scrollToItem(anchor.firstMessageIndex.coerceAtLeast(0))
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = anchor.fullLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isCurrent) colors.onPrimaryContainer else colors.textPrimary
                            )
                            Icon(
                                imageVector = Icons.Filled.CalendarToday,
                                contentDescription = null,
                                tint = if (isCurrent) colors.accentPrimaryDeep else colors.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMonthJumpDialog = false }) {
                    Text("閉じる", color = colors.accentPrimaryDeep)
                }
            }
        )
    }
}

@Composable
private fun TimelineDateChip(dateText: String) {
    val colors = SlopeTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.surfaceHigh)
                .padding(horizontal = 14.dp, vertical = 5.dp)
        ) {
            Text(
                text = dateText,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun TimelineArchiveBubble(
    message: TimelineMessage,
    isFavorite: Boolean,
    roomMediaPlaylist: List<LightboxMediaItem>,
    isCurrentVoice: Boolean,
    isPlayingInline: Boolean,
    liveVoiceProgress: Float,
    liveVoicePositionSeconds: Int,
    inlineSpeed: String,
    onToggleFavorite: () -> Unit,
    onToggleVoicePlay: (String) -> Unit,
    onSeekVoiceFraction: (Float) -> Unit,
    onCycleVoiceSpeed: () -> Unit,
    onOpenTrackInPlayer: (String) -> Unit,
    onOpenPhotoLightbox: (String, String, String?, List<LightboxMediaItem>?) -> Unit,
    onSavePhotos: (List<CollagePhoto>) -> Unit
) {
    val colors = SlopeTheme.colors
    val bubbleShape = RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)

    when (message) {
        is TimelineMessage.TextBubble -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .clip(bubbleShape)
                    .background(colors.surfaceCard)
                    .border(1.dp, colors.outlineVariant, bubbleShape)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DriveLazyText(
                    rawText = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary
                )
                BubbleMetaFooter(
                    timestamp = message.timestamp,
                    isFavorite = isFavorite,
                    onToggleFavorite = onToggleFavorite
                )
            }
        }

        is TimelineMessage.PhotoCollageBubble -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceCard)
                    .border(1.dp, colors.outlineVariant, RoundedCornerShape(16.dp))
            ) {
                val photos = message.photos
                val playlist = roomMediaPlaylist.ifEmpty {
                    photos.map { p ->
                        LightboxMediaItem(
                            assetPath = p.assetPath,
                            title = p.caption.ifEmpty { message.senderName },
                            badge = p.badge
                        )
                    }
                }

                if (photos.size == 1) {
                    val photo = photos.first()
                    AssetImage(
                        assetPath = photo.assetPath,
                        contentDescription = photo.caption,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.25f)
                            .clickable {
                                onOpenPhotoLightbox(photo.assetPath, photo.caption, photo.badge, playlist)
                            },
                        contentScale = ContentScale.Crop
                    )
                } else {
                    val rows = photos.take(4).chunked(2)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        rows.forEachIndexed { rIdx, rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                rowItems.forEachIndexed { cIdx, photo ->
                                    val extra = if (photos.size > 4 && rIdx == 1 && cIdx == 1) photos.size - 3 else null
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clickable {
                                                onOpenPhotoLightbox(photo.assetPath, photo.caption, photo.badge, playlist)
                                            }
                                    ) {
                                        AssetImage(
                                            assetPath = photo.assetPath,
                                            contentDescription = photo.caption,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                        if (extra != null && extra > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color(0x990F172A)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "+$extra",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                                if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!message.captionText.isNullOrBlank()) {
                        DriveLazyText(
                            rawText = message.captionText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textPrimary,
                            hideIfEmpty = true
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onSavePhotos(message.photos) }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "保存",
                                tint = colors.accentPrimaryDeep,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "保存",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accentPrimaryDeep
                            )
                        }

                        BubbleMetaFooter(
                            timestamp = message.timestamp,
                            isFavorite = isFavorite,
                            onToggleFavorite = onToggleFavorite,
                            fillWidth = false
                        )
                    }
                }
            }
        }

        is TimelineMessage.VoiceWaveformBubble -> {
            val activeBorderColor = if (isCurrentVoice) colors.accentVoice else colors.outlineVariant
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .clip(bubbleShape)
                    .background(colors.surfaceCard)
                    .border(if (isCurrentVoice) 1.5.dp else 1.dp, activeBorderColor, bubbleShape)
                    .clickable {
                        val tid = message.trackId
                        if (tid != null) {
                            onOpenTrackInPlayer(tid)
                        } else {
                            onToggleVoicePlay(message.audioAsset)
                        }
                    }
                    .pointerHoverIcon(PointerIcon.Hand)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Official Message-App Style Incoming Voice Call Card
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Circular Call / Play-Pause Button (starts inline + Active Call Mini-Bar)
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                if (isPlayingInline) colors.accentVoice else colors.accentVoiceContainer
                            )
                            .clickable { onToggleVoicePlay(message.audioAsset) }
                            .pointerHoverIcon(PointerIcon.Hand),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when {
                                isPlayingInline -> Icons.Filled.Pause
                                isCurrentVoice -> Icons.Filled.PlayArrow
                                else -> Icons.Filled.Call
                            },
                            contentDescription = if (isPlayingInline) "一時停止" else "ボイス再生",
                            tint = if (isPlayingInline) Color.White else colors.accentVoice,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isPlayingInline) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(colors.accentVoice)
                                    )
                                }
                                Text(
                                    text = when {
                                        isPlayingInline -> "通話中 • ${formatDurationSeconds(liveVoicePositionSeconds)}"
                                        isCurrentVoice -> "一時停止 • ${formatDurationSeconds(liveVoicePositionSeconds)}"
                                        else -> "ボイス着信"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isCurrentVoice) colors.accentVoice else colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Text(
                                text = message.durationLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = colors.textMuted
                            )
                        }

                        // Interactive Live Progress Bar (tappable/draggable when active)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp)
                                .then(
                                    if (isCurrentVoice) {
                                        Modifier
                                            .pointerInput(message.id) {
                                                detectTapGestures { offset ->
                                                    onSeekVoiceFraction((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                                                }
                                            }
                                            .pointerInput(message.id) {
                                                detectHorizontalDragGestures { change, _ ->
                                                    change.consume()
                                                    onSeekVoiceFraction((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                                                }
                                            }
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceHigh)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(if (isCurrentVoice) liveVoiceProgress else 0f)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(colors.accentVoice)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.surfaceLow)
                            .border(1.dp, colors.outlineVariant.copy(alpha = 0.6f), CircleShape)
                            .clickable(onClick = onCycleVoiceSpeed)
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = inlineSpeed,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (message.trackId != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "通話画面で聴く",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = colors.accentPrimaryDeep
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.accentPrimaryDeep,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    BubbleMetaFooter(
                        timestamp = message.timestamp,
                        isFavorite = isFavorite,
                        onToggleFavorite = onToggleFavorite,
                        fillWidth = false
                    )
                }
            }
        }

        is TimelineMessage.VideoCardBubble -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceCard)
                    .border(1.dp, colors.outlineVariant, RoundedCornerShape(16.dp))
                    .clickable {
                        val vUri = message.videoUri?.let { "video#${it.removePrefix("video#")}" }
                            ?: message.thumbnailAsset
                        onOpenPhotoLightbox(
                            vUri,
                            message.captionText?.takeIf { it.isNotBlank() } ?: message.fileName,
                            message.qualityBadge,
                            roomMediaPlaylist
                        )
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(Color(0xFF0F1419))
                ) {
                    AssetImage(
                        assetPath = message.thumbnailAsset,
                        contentDescription = message.fileName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0x660F172A))
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .align(Alignment.Center)
                            .clip(CircleShape)
                            .background(Color(0xCCFFFFFF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "動画を再生",
                            tint = Color(0xFF0F172A),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .clip(CircleShape)
                            .background(Color(0xB30F172A))
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = message.durationLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = Color.White
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!message.captionText.isNullOrBlank()) {
                        DriveLazyText(
                            rawText = message.captionText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textPrimary,
                            hideIfEmpty = true
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Movie,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "タップして全画面再生",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                        }

                        BubbleMetaFooter(
                            timestamp = message.timestamp,
                            isFavorite = isFavorite,
                            onToggleFavorite = onToggleFavorite,
                            fillWidth = false
                        )
                    }
                }
            }
        }

        is TimelineMessage.CompactVoiceNoteBubble -> {
            Row(
                modifier = Modifier
                    .clip(bubbleShape)
                    .background(colors.surfaceCard)
                    .border(1.dp, colors.outlineVariant, bubbleShape)
                    .clickable { onToggleVoicePlay(message.audioAsset) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.accentVoiceContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlayingInline) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = "再生",
                        tint = colors.accentVoice,
                        modifier = Modifier.size(18.dp)
                    )
                }
                WaveformBars(
                    heights = message.waveformHeights,
                    progress = if (isPlayingInline) 0.7f else 0.0f,
                    playedColor = colors.accentVoice,
                    unplayedColor = colors.outlineVariant,
                    barWidth = 2.5.dp,
                    barGap = 2.dp,
                    maxHeight = 18.dp
                )
                Text(
                    text = message.durationLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun BubbleMetaFooter(
    timestamp: String,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    fillWidth: Boolean = true
) {
    val colors = SlopeTheme.colors
    Row(
        modifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier,
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = timestamp,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = colors.textMuted
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = "お気に入り",
            tint = if (isFavorite) colors.accentFavorite else colors.textMuted,
            modifier = Modifier
                .size(17.dp)
                .clickable(onClick = onToggleFavorite)
                .pointerHoverIcon(PointerIcon.Hand)
        )
    }
}

internal data class MonthTimelineAnchor(
    val key: String,
    val fullLabel: String,
    val shortLabel: String,
    val firstMessageIndex: Int
)

internal val YEAR_MONTH_REGEX = Regex("""(\d{4})年\s*(\d{1,2})月""")
internal val MONTH_ONLY_REGEX = Regex("""(\d{1,2})月""")

private fun buildMonthTimelineAnchors(messages: List<TimelineMessage>): List<MonthTimelineAnchor> {
    if (messages.isEmpty()) return emptyList()
    val rawAnchors = mutableListOf<Triple<String, String, Int>>()
    val seenKeys = mutableSetOf<String>()

    messages.forEachIndexed { index, msg ->
        val dateText = msg.dateLabel
        if (!dateText.isNullOrBlank()) {
            val ymMatch = YEAR_MONTH_REGEX.find(dateText)
            if (ymMatch != null) {
                val year = ymMatch.groupValues[1]
                val month = ymMatch.groupValues[2]
                val key = "$year-${month.padStart(2, '0')}"
                if (seenKeys.add(key)) rawAnchors.add(Triple(year, month, index))
            } else {
                val mMatch = MONTH_ONLY_REGEX.find(dateText)
                if (mMatch != null) {
                    val month = mMatch.groupValues[1]
                    val key = "0000-${month.padStart(2, '0')}"
                    if (seenKeys.add(key)) rawAnchors.add(Triple("", month, index))
                } else if (seenKeys.add(dateText)) {
                    rawAnchors.add(Triple("", dateText.take(4), index))
                }
            }
        }
    }

    if (rawAnchors.isEmpty()) return emptyList()

    val distinctYears = rawAnchors.map { it.first }.filter { it.isNotEmpty() }.distinct()
    val hasMultipleYears = distinctYears.size > 1
    var prevYear = ""

    return rawAnchors.map { (year, month, msgIdx) ->
        val isDigits = month.all { it.isDigit() }
        val fullLabel = when {
            year.isNotEmpty() && isDigits -> "${year}年${month}月"
            isDigits -> "${month}月"
            else -> month
        }
        val shortLabel = when {
            year.isNotEmpty() && isDigits && (hasMultipleYears && year != prevYear) -> {
                prevYear = year
                "'${year.takeLast(2)}/${month}"
            }
            isDigits -> {
                if (year.isNotEmpty()) prevYear = year
                "${month}月"
            }
            else -> month
        }
        MonthTimelineAnchor(
            key = "$year-$month-$msgIdx",
            fullLabel = fullLabel,
            shortLabel = shortLabel,
            firstMessageIndex = msgIdx
        )
    }
}

@Composable
internal fun MonthTimelineScrubber(
    anchors: List<MonthTimelineAnchor>,
    activeIndex: Int,
    onScrubToMonth: (MonthTimelineAnchor) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SlopeTheme.colors
    var railHeightPx by remember { mutableFloatStateOf(1f) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubbedIndex by remember { mutableIntStateOf(-1) }

    val highlightedIndex = if (isScrubbing && scrubbedIndex in anchors.indices) {
        scrubbedIndex
    } else {
        activeIndex.coerceIn(0, (anchors.size - 1).coerceAtLeast(0))
    }

    fun selectAtY(y: Float) {
        if (anchors.isEmpty() || railHeightPx <= 0f) return
        val fraction = (y / railHeightPx).coerceIn(0f, 0.9999f)
        val idx = (fraction * anchors.size).toInt().coerceIn(0, anchors.lastIndex)
        if (idx != scrubbedIndex) {
            scrubbedIndex = idx
            onScrubToMonth(anchors[idx])
        }
    }

    val maxVisibleTicks = 12
    val displayIndices = remember(anchors.size) {
        if (anchors.size <= maxVisibleTicks) {
            anchors.indices.toList()
        } else {
            (0 until maxVisibleTicks).map { step ->
                ((step.toFloat() / (maxVisibleTicks - 1)) * anchors.lastIndex).toInt()
            }.distinct()
        }
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AnimatedVisibility(
            visible = isScrubbing && highlightedIndex in anchors.indices,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val currentAnchor = anchors.getOrNull(highlightedIndex)
            if (currentAnchor != null) {
                Surface(
                    shape = CircleShape,
                    color = colors.surfaceCard,
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier
                            .border(1.dp, colors.outlineVariant, CircleShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarToday,
                            contentDescription = null,
                            tint = colors.accentPrimaryDeep,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = currentAnchor.fullLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accentPrimaryDeep
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .width(36.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surfaceCard.copy(alpha = if (isScrubbing) 0.96f else 0.85f))
                .border(1.dp, colors.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                .onGloballyPositioned { coords ->
                    railHeightPx = coords.size.height.toFloat().coerceAtLeast(1f)
                }
                .pointerInput(anchors) {
                    detectTapGestures(
                        onPress = { offset ->
                            isScrubbing = true
                            scrubbedIndex = -1
                            selectAtY(offset.y)
                            tryAwaitRelease()
                            isScrubbing = false
                        }
                    )
                }
                .pointerInput(anchors) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            isScrubbing = true
                            scrubbedIndex = -1
                            selectAtY(offset.y)
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            selectAtY(change.position.y)
                        },
                        onDragEnd = { isScrubbing = false },
                        onDragCancel = { isScrubbing = false }
                    )
                }
                .padding(vertical = 8.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            displayIndices.forEach { anchorIdx ->
                val anchor = anchors[anchorIdx]
                val isSelected = anchorIdx == highlightedIndex
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) colors.accentPrimaryContainer else Color.Transparent)
                        .padding(vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = anchor.shortLabel,
                        fontSize = 9.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) colors.onPrimaryContainer else colors.textMuted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
