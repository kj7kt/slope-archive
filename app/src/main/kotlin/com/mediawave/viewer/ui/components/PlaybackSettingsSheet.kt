package com.mediawave.viewer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mediawave.viewer.BuildConfig
import com.mediawave.viewer.data.ArchiveDate
import com.mediawave.viewer.data.ChatRoom
import com.mediawave.viewer.data.PlaybackEngine
import com.mediawave.viewer.data.PlaybackMode
import com.mediawave.viewer.data.RoomPlaybackConfig
import com.mediawave.viewer.data.TimelineMessage
import com.mediawave.viewer.ui.theme.SlopeTheme

@Composable
fun PlaybackSettingsDialog(
    room: ChatRoom,
    roomMessages: List<TimelineMessage>,
    existingConfig: RoomPlaybackConfig?,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onSave: (RoomPlaybackConfig) -> Unit,
    onTestNotification5s: () -> Unit,
    onTestIncomingCallNow: () -> Unit,
    onTestIncomingCall5s: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SlopeTheme.colors
    val availableDates = remember(roomMessages) { PlaybackEngine.extractAvailableDates(roomMessages) }
    val availableYears = remember(roomMessages) { PlaybackEngine.extractAvailableYears(roomMessages) }
    val defaultConfig = remember(room.id, roomMessages) {
        PlaybackEngine.buildDefaultConfig(room.id, roomMessages)
    }
    val initial = existingConfig ?: defaultConfig

    var enabled by remember(room.id, existingConfig) { mutableStateOf(initial.enabled) }
    var mode by remember(room.id, existingConfig) { mutableStateOf(initial.mode) }
    var hideFuture by remember(room.id, existingConfig) { mutableStateOf(initial.hideFutureMessages) }
    var startDateIso by remember(room.id, existingConfig) {
        mutableStateOf(
            initial.startArchiveDateIso.ifBlank { defaultConfig.startArchiveDateIso }
        )
    }
    var targetYear by remember(room.id, existingConfig) {
        mutableIntStateOf(
            if (availableYears.isEmpty() || initial.targetYear in availableYears) {
                initial.targetYear
            } else {
                availableYears.first()
            }
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }

    val realToday = remember { PlaybackEngine.currentRealDate() }
    val startChanged = startDateIso != initial.startArchiveDateIso || mode != initial.mode || !initial.enabled
    val effectiveStartedRealIso = if (startChanged || initial.startedRealDateIso.isBlank()) {
        realToday.toIsoString()
    } else {
        initial.startedRealDateIso
    }

    val draftConfig = RoomPlaybackConfig(
        roomId = room.id,
        enabled = enabled,
        mode = mode,
        hideFutureMessages = hideFuture,
        startArchiveDateIso = startDateIso,
        startedRealDateIso = effectiveStartedRealIso,
        targetYear = targetYear,
        lastSeenVirtualKey = if (startChanged) 0L else initial.lastSeenVirtualKey
    )
    val previewVirtualNow = remember(draftConfig) {
        PlaybackEngine.computeVirtualNow(draftConfig)
    }
    val (todayMsgCount, todayVoiceCount) = remember(roomMessages, previewVirtualNow.date) {
        PlaybackEngine.countMessagesOnDate(roomMessages, previewVirtualNow.date)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(colors.surfaceCard)
                .border(1.dp, colors.outlineVariant, RoundedCornerShape(26.dp))
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (!room.primaryAvatarAsset.isNullOrBlank() && !room.primaryAvatarAsset.startsWith("stitch/")) {
                        AssetImage(
                            assetPath = room.primaryAvatarAsset,
                            contentDescription = room.title,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .border(1.dp, colors.outlineVariant, CircleShape),
                            maxDim = 128
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.accentPrimaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = colors.accentPrimaryDeep,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${room.title} のプレイバック",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "当時の時刻に合わせてメッセージ・着信を再現",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "閉じる",
                        tint = colors.textSecondary
                    )
                }
            }

            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Notification Permission Notice (Android 13+)
                if (!hasNotificationPermission) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.accentPrimaryContainer.copy(alpha = 0.65f))
                            .clickable(onClick = onRequestNotificationPermission)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = colors.accentPrimaryDeep,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "バックグラウンド通知を受け取るには通知権限の許可が必要です（タップして許可）",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Master ON/OFF Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceLow)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "プレイバックを有効にする",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (enabled) "当時の時刻にメッセージ・着信が届きます" else "通常のアーカイブ一覧として閲覧",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { next ->
                            enabled = next
                            if (next && !hasNotificationPermission) {
                                onRequestNotificationPermission()
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onPrimary,
                            checkedTrackColor = colors.accentPrimary
                        )
                    )
                }

                // Mode Selector (Time Machine vs Today in History)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "再現モード",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(colors.surfaceLow)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PlaybackMode.entries.forEach { option ->
                            val selected = mode == option
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) {
                                            if (colors.isDark) colors.accentPrimaryContainer else colors.surfaceCard
                                        } else Color.Transparent
                                    )
                                    .then(
                                        if (selected) Modifier.border(
                                            1.dp,
                                            if (colors.isDark) colors.accentPrimary.copy(alpha = 0.6f) else colors.outlineVariant,
                                            CircleShape
                                        ) else Modifier
                                    )
                                    .clickable { mode = option }
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = option.shortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) colors.accentPrimaryDeep else colors.textSecondary
                                )
                            }
                        }
                    }
                }

                // Mode-Specific Config
                if (mode == PlaybackMode.TIME_MACHINE) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "開始するアーカイブ日付",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        val selectedDateObj = ArchiveDate.parseIso(startDateIso)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surfaceLow)
                                .border(1.dp, colors.outlineVariant, RoundedCornerShape(14.dp))
                                .clickable { showDatePicker = !showDatePicker }
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarToday,
                                    contentDescription = null,
                                    tint = colors.accentPrimaryDeep,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = selectedDateObj?.toJapaneseLabel() ?: "日付を選択",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                            }
                            Text(
                                text = if (showDatePicker) "閉じる" else "変更",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentPrimaryDeep
                            )
                        }

                        if (showDatePicker && availableDates.isNotEmpty()) {
                            val datesByYear = remember(availableDates) {
                                availableDates.groupBy { it.year }
                            }
                            val yearsAsc = remember(datesByYear) { datesByYear.keys.sorted() }
                            var pickerYear by remember(selectedDateObj) {
                                mutableIntStateOf(selectedDateObj?.year ?: yearsAsc.first())
                            }
                            val datesInYear = datesByYear[pickerYear].orEmpty()

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceLow)
                                    .border(1.dp, colors.outlineVariant, RoundedCornerShape(14.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    yearsAsc.forEach { y ->
                                        val active = y == pickerYear
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(
                                                    if (active) colors.accentPrimaryContainer else colors.surfaceCard
                                                )
                                                .clickable { pickerYear = y }
                                                .padding(horizontal = 11.dp, vertical = 5.dp)
                                        ) {
                                            Text(
                                                text = "${y}年",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                color = if (active) colors.onPrimaryContainer else colors.textSecondary
                                            )
                                        }
                                    }
                                }

                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 170.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    items(datesInYear, key = { it.toIsoString() }) { d ->
                                        val isPicked = d.toIsoString() == startDateIso
                                        val (cnt, vCnt) = PlaybackEngine.countMessagesOnDate(roomMessages, d)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (isPicked) colors.accentPrimaryContainer else colors.surfaceCard
                                                )
                                                .clickable {
                                                    startDateIso = d.toIsoString()
                                                    showDatePicker = false
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = d.toJapaneseLabel(),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (isPicked) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isPicked) colors.onPrimaryContainer else colors.textPrimary
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = if (vCnt > 0) "${cnt}件 (📞$vCnt)" else "${cnt}件",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = FontFamily.Monospace
                                                    ),
                                                    color = colors.textMuted
                                                )
                                                if (isPicked) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Check,
                                                        contentDescription = null,
                                                        tint = colors.accentPrimaryDeep,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Today in History: Target Year Chips
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "再現する年（同月日: ${realToday.month}月${realToday.day}日）",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        val yearOptions = availableYears.ifEmpty { listOf(targetYear) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            yearOptions.forEach { y ->
                                val selected = targetYear == y
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) colors.accentPrimaryContainer else colors.surfaceLow
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) colors.accentPrimary else colors.outlineVariant,
                                            CircleShape
                                        )
                                        .clickable { targetYear = y }
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "${y}年",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) colors.onPrimaryContainer else colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Preview Summary Pill
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.accentPrimaryContainer.copy(alpha = 0.45f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "現在の再現日時: ${previewVirtualNow.toJapaneseDateTimeLabel()}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onPrimaryContainer
                    )
                    Text(
                        text = if (todayMsgCount > 0) {
                            "この日のアーカイブ: ${todayMsgCount}件（うちボイス着信 ${todayVoiceCount}件）"
                        } else {
                            "この日のアーカイブメッセージは 0件です（翌日以降にメッセージがある日に届きます）"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }

                // Time Capsule Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceLow)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "タイムカプセル表示（未来を隠す）",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "再現時刻より未来のメッセージを隠し、時刻に新着追加します",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                    Switch(
                        checked = hideFuture,
                        onCheckedChange = { hideFuture = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onPrimary,
                            checkedTrackColor = colors.accentPrimary
                        )
                    )
                }

                // Test Delivery Section (Developer flavor only)
                if (BuildConfig.ENABLE_DIRECT_DRIVE) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.surfaceLow)
                            .border(1.dp, colors.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "動作確認テスト",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlaybackTestPill(
                                icon = Icons.Filled.NotificationsActive,
                                label = "テスト通知 (5秒後)",
                                onClick = {
                                    if (!hasNotificationPermission) {
                                        onRequestNotificationPermission()
                                    }
                                    onTestNotification5s()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            PlaybackTestPill(
                                icon = Icons.Filled.Call,
                                label = "今すぐテスト着信",
                                accentTint = colors.accentVoice,
                                onClick = onTestIncomingCallNow,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        PlaybackTestPill(
                            icon = Icons.Filled.Call,
                            label = "5秒後にボイス着信テスト（バックグラウンド通知確認）",
                            accentTint = colors.accentVoice,
                            onClick = {
                                if (!hasNotificationPermission) {
                                    onRequestNotificationPermission()
                                }
                                onTestIncomingCall5s()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.6f))

            // Footer Save Button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.surfaceLow)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "キャンセル",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary
                    )
                }
                Button(
                    onClick = { onSave(draftConfig) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentPrimary,
                        contentColor = colors.onPrimary
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Text(
                        text = if (enabled) "プレイバック設定を保存" else "OFFにして保存",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybackTestPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    accentTint: Color? = null,
    modifier: Modifier = Modifier
) {
    val colors = SlopeTheme.colors
    val tint = accentTint ?: colors.accentPrimaryDeep
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceCard)
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
