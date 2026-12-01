package com.mediawave.viewer.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediawave.viewer.BuildConfig
import com.mediawave.viewer.data.BadgeIconType
import com.mediawave.viewer.data.ChatRoom
import com.mediawave.viewer.data.GoogleDriveFolderImporter
import com.mediawave.viewer.data.PlaybackEngine
import com.mediawave.viewer.data.RoomFilter
import com.mediawave.viewer.data.TimelineMessage
import com.mediawave.viewer.ui.MediaWaveUiState
import com.mediawave.viewer.ui.components.AssetImage
import com.mediawave.viewer.ui.components.LocalArchiveUserName
import com.mediawave.viewer.ui.components.formatArchiveUserNameText
import com.mediawave.viewer.ui.theme.SlopeTheme

@Composable
fun RoomsScreen(
    state: MediaWaveUiState,
    selectedRoomId: String? = null,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (RoomFilter) -> Unit = {},
    onSelectTagFilter: (String?) -> Unit = {},
    onOpenRoom: (String) -> Unit,
    onCreateRoom: (String) -> Unit = {},
    onSelectDeviceFolder: () -> Unit,
    onSelectZipArchive: () -> Unit = {},
    onSelectGoogleDriveFolder: () -> Unit = {},
    onQuickShareClick: () -> Unit = {},
    onQuickVoiceClick: () -> Unit = {},
    onShowNotificationToast: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = SlopeTheme.colors

    val availableGroupTags = remember(state.rooms) {
        state.rooms
            .mapNotNull { it.tagLabel?.trim()?.takeIf { t -> t.isNotEmpty() } }
            .distinct()
    }

    val filteredRooms = remember(state.rooms, state.roomSearchQuery, state.selectedRoomTagFilter) {
        val query = state.roomSearchQuery.trim().lowercase()
        val activeTag = state.selectedRoomTagFilter
        state.rooms.filter { room ->
            val matchesTag = activeTag == null || room.tagLabel == activeTag
            val matchesQuery = query.isEmpty() ||
                room.title.lowercase().contains(query) ||
                formatArchiveUserNameText(room.snippet, state.userName).lowercase().contains(query) ||
                (room.tagLabel?.lowercase()?.contains(query) == true)
            matchesTag && matchesQuery
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surfaceCanvas)
    ) {
        // Clean Top App Bar (Slope Archive + Add Folder Pill)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "Slope Archive",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = if (state.rooms.isEmpty()) "メッセージアーカイブ" else "メッセージアーカイブ • ${state.rooms.size}ルーム",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.accentPrimaryContainer)
                    .clickable(onClick = onSelectDeviceFolder)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "フォルダ追加",
                    tint = colors.accentPrimaryDeep,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "フォルダ追加",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onPrimaryContainer
                )
            }
        }

        // Search Bar & Group Tag Chips Deck
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceLow)
                    .border(1.dp, colors.outlineVariant.copy(alpha = 0.6f), CircleShape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (state.roomSearchQuery.isEmpty()) {
                        Text(
                            text = "メンバー・メッセージを検索",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                    }
                    BasicTextField(
                        value = state.roomSearchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.accentPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (state.roomSearchQuery.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceHigh)
                            .clickable { onSearchChange("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "クリア",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            if (availableGroupTags.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GroupFilterChip(
                        label = "すべて",
                        selected = state.selectedRoomTagFilter == null,
                        onClick = { onSelectTagFilter(null) }
                    )
                    availableGroupTags.forEach { tag ->
                        GroupFilterChip(
                            label = tag,
                            selected = state.selectedRoomTagFilter == tag,
                            onClick = { onSelectTagFilter(if (state.selectedRoomTagFilter == tag) null else tag) }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Room List / Empty / Loading
        when {
            state.isRoomsLoading && filteredRooms.isEmpty() -> {
                RoomsLoadingAnimatedView(modifier = Modifier.fillMaxSize())
            }

            filteredRooms.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(colors.accentPrimaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = null,
                                tint = colors.accentPrimaryDeep,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Text(
                            text = if (state.rooms.isEmpty()) "アーカイブがまだありません" else "一致するメンバーが見つかりません",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (state.rooms.isEmpty()) {
                                "端末に保存したアーカイブフォルダーを選択すると、ルームごとに整理して閲覧できます。"
                            } else {
                                "検索キーワードやグループ絞り込みを変更してみてください。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        if (state.rooms.isEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.accentPrimary)
                                    .clickable(onClick = onSelectDeviceFolder)
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .padding(horizontal = 20.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FolderOpen,
                                    contentDescription = null,
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "フォルダーを選択",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onPrimary
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.surfaceCard)
                                    .border(1.dp, colors.outlineVariant, CircleShape)
                                    .clickable(onClick = onSelectZipArchive)
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FolderZip,
                                    contentDescription = null,
                                    tint = colors.accentPrimaryDeep,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "ZIPアーカイブを読み込む（Drive対応）",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentPrimaryDeep
                                )
                            }
                            if (BuildConfig.ENABLE_DIRECT_DRIVE) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.surfaceCard)
                                        .border(1.dp, colors.outlineVariant, CircleShape)
                                        .clickable(onClick = onSelectGoogleDriveFolder)
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .padding(horizontal = 18.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudSync,
                                        contentDescription = null,
                                        tint = colors.accentPrimaryDeep,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Google Drive 直接連携（開発者用）",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.accentPrimaryDeep
                                    )
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.isRoomsLoading) {
                        item(key = "rooms_loading_banner") {
                            RoomsLoadingBanner(statusText = state.googleDriveImportProgress)
                        }
                    }
                    items(filteredRooms, key = { it.id }) { room ->
                        val pbConfig = state.playbackConfigs[room.id]
                        val pbEnabled = pbConfig?.enabled == true
                        val pbResult = remember(room.id, pbConfig, state.messages, state.playbackNowMillis) {
                            if (pbConfig != null && pbConfig.enabled) {
                                val roomMsgs = state.messages.filter { it.roomId == room.id }
                                PlaybackEngine.filterMessagesForTimeCapsule(
                                    roomMessages = roomMsgs,
                                    config = pbConfig,
                                    nowMillis = state.playbackNowMillis
                                )
                            } else null
                        }
                        val effectiveRoom = if (pbEnabled && pbConfig != null && pbConfig.hideFutureMessages && pbResult != null) {
                            val latestMsg = pbResult.latestVisibleMessage
                            val pbSnippet = if (latestMsg != null) {
                                PlaybackEngine.buildNotificationPreview(
                                    message = latestMsg,
                                    userName = state.userName,
                                    resolveDriveText = { raw ->
                                        val fid = GoogleDriveFolderImporter.extractDriveTextFileId(raw)
                                        if (fid != null) GoogleDriveFolderImporter.getCachedDriveTextInMemory(fid) else null
                                    }
                                )
                            } else {
                                "まだメッセージは届いていません（${pbResult.virtualNow.date.toJapaneseLabel()}）"
                            }
                            val pbTime = latestMsg?.timestamp ?: pbResult.virtualNow.date.toJapaneseLabel()
                            room.copy(
                                snippet = pbSnippet,
                                timestamp = pbTime,
                                unreadCount = pbResult.unreadCount
                            )
                        } else if (pbEnabled && pbResult != null) {
                            room.copy(unreadCount = pbResult.unreadCount)
                        } else {
                            room
                        }
                        SlopeRoomCard(
                            room = effectiveRoom,
                            isSelected = room.id == selectedRoomId,
                            isPlaybackActive = pbEnabled,
                            onClick = { onOpenRoom(room.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = SlopeTheme.colors
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) colors.accentPrimary else colors.surfaceCard)
            .then(
                if (!selected) Modifier.border(1.dp, colors.outlineVariant, CircleShape) else Modifier
            )
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) colors.onPrimary else colors.textSecondary
        )
    }
}

@Composable
private fun SlopeRoomCard(
    room: ChatRoom,
    isSelected: Boolean,
    isPlaybackActive: Boolean = false,
    onClick: () -> Unit
) {
    val colors = SlopeTheme.colors
    val cardShape = RoundedCornerShape(16.dp)
    val bgColor = if (isSelected) colors.accentPrimaryContainer.copy(alpha = 0.7f) else colors.surfaceCard
    val borderColor = if (isSelected) colors.accentPrimary else colors.outlineVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(bgColor)
            .border(if (isSelected) 1.5.dp else 1.dp, borderColor, cardShape)
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Clean 52dp Circular Avatar
        if (!room.primaryAvatarAsset.isNullOrBlank() && !room.primaryAvatarAsset.startsWith("stitch/")) {
            AssetImage(
                assetPath = room.primaryAvatarAsset,
                contentDescription = room.title,
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .border(1.dp, colors.outlineVariant.copy(alpha = 0.6f), CircleShape),
                maxDim = 160
            )
        } else {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(colors.accentPrimaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = room.title.take(2),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onPrimaryContainer
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Row 1: Name + Group Tag + Latest Date
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = room.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isSelected) colors.onPrimaryContainer else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPlaybackActive) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.accentPrimaryContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = colors.accentPrimaryDeep,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "プレイバック",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onPrimaryContainer,
                                maxLines = 1
                            )
                        }
                    } else if (!room.tagLabel.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isSelected) colors.surfaceCard.copy(alpha = 0.7f) else colors.surfaceLow
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = room.tagLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) colors.onPrimaryContainer else colors.textSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = room.timestamp,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.SansSerif),
                    color = colors.textMuted
                )
            }

            // Row 2: 1-line Snippet + Playback Unread Badge (only when playback has new arrivals)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = formatArchiveUserNameText(room.snippet, LocalArchiveUserName.current),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isPlaybackActive && room.unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.accentPrimary)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (room.unreadCount > 99) "99+" else room.unreadCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onPrimary
                        )
                    }
                }
            }

            // Row 3: Minimal Inline Media Counts (No unread badges)
            if (room.badges.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    room.badges.take(3).forEach { badge ->
                        val isVoice = badge.iconType == BadgeIconType.MIC || badge.iconType == BadgeIconType.GRAPHIC_EQ
                        val icon = when (badge.iconType) {
                            BadgeIconType.IMAGE -> Icons.Filled.Image
                            BadgeIconType.VIDEOCAM -> Icons.Filled.Videocam
                            BadgeIconType.MIC, BadgeIconType.GRAPHIC_EQ -> Icons.Filled.Mic
                            else -> null
                        }
                        val tint = if (isVoice) colors.accentVoice else colors.textMuted
                        val compactCount = badge.text
                            .replace("写真 ", "")
                            .replace("動画 ", "")
                            .replace("音声 ", "")
                            .replace("枚", "")
                            .replace("本", "")
                            .replace("件", "")
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (icon != null) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = compactCount,
                                style = MaterialTheme.typography.labelSmall,
                                color = tint
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomsLoadingBanner(statusText: String? = null) {
    val colors = SlopeTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "rooms_banner_loading")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "banner_pulse"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.accentPrimaryContainer.copy(alpha = 0.55f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.height(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            listOf(7.dp, 14.dp, 10.dp, 16.dp, 8.dp).forEachIndexed { idx, baseH ->
                val factor = if (idx % 2 == 0) pulse else (1.35f - pulse)
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height((baseH.value * factor).coerceIn(4f, 16f).dp)
                        .clip(CircleShape)
                        .background(if (idx % 2 == 0) colors.accentPrimary else colors.accentVoice)
                )
            }
        }
        Text(
            text = statusText ?: "アーカイブを同期しています...",
            style = MaterialTheme.typography.labelMedium,
            color = colors.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RoomsLoadingAnimatedView(modifier: Modifier = Modifier) {
    val colors = SlopeTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "rooms_loading_anim")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(620), RepeatMode.Reverse),
        label = "wave_phase"
    )

    Box(
        modifier = modifier.padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surfaceCard)
                .border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp))
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(colors.accentPrimaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudSync,
                    contentDescription = "読み込み中",
                    tint = colors.accentPrimaryDeep,
                    modifier = Modifier.size(28.dp)
                )
            }
            Row(
                modifier = Modifier.height(22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(0.45f, 0.85f, 0.55f, 1.0f, 0.65f, 0.90f, 0.50f).forEachIndexed { idx, base ->
                    val factor = if (idx % 2 == 0) wavePhase else (1.3f - wavePhase)
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height((22f * (base * factor).coerceIn(0.25f, 1f)).dp)
                            .clip(CircleShape)
                            .background(if (idx % 2 == 0) colors.accentPrimary else colors.accentVoice)
                    )
                }
            }
            Text(
                text = "アーカイブを読み込み中...",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            Text(
                text = "アーカイブファイルをルームごとに整理しています",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
