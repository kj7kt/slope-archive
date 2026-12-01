package com.mediawave.viewer.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediawave.viewer.BuildConfig
import com.mediawave.viewer.data.AppIconChoice
import com.mediawave.viewer.data.AppIconStyle
import com.mediawave.viewer.data.PlaybackEngine
import com.mediawave.viewer.data.ZipArchiveImporter
import com.mediawave.viewer.ui.MediaWaveUiState
import com.mediawave.viewer.ui.components.formatArchiveUserNameText
import com.mediawave.viewer.ui.theme.AppAccentColor
import com.mediawave.viewer.ui.theme.AppThemeMode
import com.mediawave.viewer.ui.theme.SlopeTheme

@Composable
fun SettingsScreen(
    state: MediaWaveUiState,
    onUpdateUserName: (String) -> Unit = {},
    onReopenOnboarding: () -> Unit = {},
    onOpenPlaybackSettings: (String) -> Unit = {},
    onSelectThemeMode: (AppThemeMode) -> Unit = {},
    onSelectAccentColor: (AppAccentColor) -> Unit = {},
    onSelectAppIcon: (AppIconChoice) -> Unit = {},
    onOpenAddFolder: () -> Unit = {},
    onOpenGoogleDriveBrowser: () -> Unit = {},
    onToggleLossless: (Boolean) -> Unit = {},
    onToggleHdr: (Boolean) -> Unit = {},
    onToggleTranscript: (Boolean) -> Unit = {},
    onClearCache: () -> Unit = {},
    onRescanFolders: () -> Unit = {},
    onRemoveRoom: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = SlopeTheme.colors
    var userNameDraft by remember(state.userName) { mutableStateOf(state.userName) }
    val hasUnsavedName = userNameDraft.trim() != state.userName.trim()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surfaceCanvas)
    ) {
        // Clean Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(58.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "設定",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.outlineVariant.copy(alpha = 0.7f))
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Section 0: プロフィール（ユーザー名・%%% 置換）
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "プロフィール",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surfaceCard)
                            .border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentPrimaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = colors.accentPrimaryDeep,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "表示名",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = formatArchiveUserNameText(
                                        "例: 「おはよう！%%%、今日も頑張ろうね」",
                                        userNameDraft
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceLow)
                                    .border(1.dp, colors.outlineVariant, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 13.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (userNameDraft.isEmpty()) {
                                        Text(
                                            text = "未設定（「あなた」で表示）",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textMuted
                                        )
                                    }
                                    BasicTextField(
                                        value = userNameDraft,
                                        onValueChange = { if (it.length <= 24) userNameDraft = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = colors.textPrimary
                                        ),
                                        cursorBrush = SolidColor(colors.accentPrimary),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(
                                            onDone = { onUpdateUserName(userNameDraft) }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (userNameDraft.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "クリア",
                                        tint = colors.textMuted,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable {
                                                userNameDraft = ""
                                                onUpdateUserName("")
                                            }
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (hasUnsavedName) colors.accentPrimary else colors.accentPrimaryContainer
                                    )
                                    .clickable { onUpdateUserName(userNameDraft) }
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "保存",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasUnsavedName) colors.onPrimary else colors.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Section 1: 外観 (Appearance)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "外観",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surfaceCard)
                            .border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        // Theme Mode 3-way Segmented Control
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "テーマ",
                                style = MaterialTheme.typography.titleSmall,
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
                                AppThemeMode.entries.forEach { mode ->
                                    val selected = state.themeMode == mode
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
                                            .clickable { onSelectThemeMode(mode) }
                                            .pointerHoverIcon(PointerIcon.Hand)
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) colors.accentPrimaryDeep else colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }

                        // Accent Color Swatches (6 colors)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "アクセントカラー",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "お好みのテーマカラーに変更（現在: ${state.accentColor.label}）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppAccentColor.entries.forEach { accent ->
                                    val isSelected = state.accentColor == accent
                                    val swatchColor = Color(accent.swatchHex)
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .then(
                                                if (isSelected) {
                                                    Modifier.border(2.dp, swatchColor, CircleShape)
                                                } else Modifier
                                            )
                                            .clickable { onSelectAccentColor(accent) }
                                            .pointerHoverIcon(PointerIcon.Hand),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = accent.label,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))

                        // Dynamic App Icon Selector (Default Dawn Trio + Style 1 Pastel + Style 3 Clean)
                        var selectedIconStyleTab by remember(state.activeAppIcon) {
                            mutableStateOf(
                                when (state.activeAppIcon.style) {
                                    AppIconStyle.CLEAN -> AppIconStyle.CLEAN
                                    else -> AppIconStyle.PASTEL
                                }
                            )
                        }
                        val activeIconLabel = if (state.activeAppIcon.style == AppIconStyle.DEFAULT) {
                            "デフォルト"
                        } else {
                            "${state.activeAppIcon.style.label}・${state.activeAppIcon.label}"
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "アプリアイコン",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "ホーム画面のアイコンを変更（現在: $activeIconLabel）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }

                            // Default Icon Card
                            val isDefaultSelected = state.activeAppIcon == AppIconChoice.DAWN_TRIO
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isDefaultSelected) colors.accentPrimaryContainer.copy(alpha = 0.55f)
                                        else colors.surfaceLow
                                    )
                                    .border(
                                        width = if (isDefaultSelected) 1.5.dp else 1.dp,
                                        color = if (isDefaultSelected) colors.accentPrimary else colors.outlineVariant,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSelectAppIcon(AppIconChoice.DAWN_TRIO) }
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AppIconMiniPreview(
                                    choice = AppIconChoice.DAWN_TRIO,
                                    isSelected = isDefaultSelected,
                                    sizeDp = 44
                                )
                                Text(
                                    text = "デフォルト",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isDefaultSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "選択中",
                                        tint = colors.accentPrimaryDeep,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Pastel / White Segmented Switcher
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(colors.surfaceLow)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(AppIconStyle.PASTEL, AppIconStyle.CLEAN).forEach { tab ->
                                    val tabSelected = selectedIconStyleTab == tab
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(CircleShape)
                                            .background(
                                                if (tabSelected) {
                                                    if (colors.isDark) colors.accentPrimaryContainer else colors.surfaceCard
                                                } else Color.Transparent
                                            )
                                            .then(
                                                if (tabSelected) Modifier.border(
                                                    1.dp,
                                                    if (colors.isDark) colors.accentPrimary.copy(alpha = 0.6f) else colors.outlineVariant,
                                                    CircleShape
                                                ) else Modifier
                                            )
                                            .clickable { selectedIconStyleTab = tab }
                                            .pointerHoverIcon(PointerIcon.Hand)
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (tabSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (tabSelected) colors.accentPrimaryDeep else colors.textSecondary
                                        )
                                    }
                                }
                            }

                            // 6-Color Icon Grid Row for Selected Style
                            val styleChoices = remember(selectedIconStyleTab) {
                                AppIconChoice.byStyle(selectedIconStyleTab)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                styleChoices.forEach { choice ->
                                    val isSelected = state.activeAppIcon == choice
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onSelectAppIcon(choice) }
                                            .pointerHoverIcon(PointerIcon.Hand)
                                            .padding(horizontal = 2.dp, vertical = 4.dp)
                                    ) {
                                        AppIconMiniPreview(
                                            choice = choice,
                                            isSelected = isSelected,
                                            sizeDp = 44
                                        )
                                        Text(
                                            text = choice.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) colors.accentPrimaryDeep else colors.textSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "※ 変更後、ホーム画面に戻るとアイコンが切り替わります",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                        }
                    }
                }
            }

            // Section 1.5: メッセージ・プレイバック管理
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "プレイバック（当時の時刻に再配達）",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surfaceCard)
                            .border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val activePlaybackCount = state.playbackConfigs.values.count { it.enabled }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "メンバー別プレイバック",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (activePlaybackCount > 0) colors.accentPrimaryContainer else colors.surfaceLow
                                    )
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = if (activePlaybackCount > 0) "${activePlaybackCount}名 稼働中" else "すべてOFF",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (activePlaybackCount > 0) colors.onPrimaryContainer else colors.textMuted
                                )
                            }
                        }

                        if (state.rooms.isEmpty()) {
                            Text(
                                text = "フォルダーを連携すると、メンバーごとにタイムマシン再生やボイス着信プレイバックを設定できます。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        } else {
                            state.rooms.forEachIndexed { idx, room ->
                                if (idx > 0) {
                                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                                }
                                val cfg = state.playbackConfigs[room.id]
                                val isOn = cfg?.enabled == true
                                val statusText = if (isOn && cfg != null) {
                                    val vNow = PlaybackEngine.computeVirtualNow(cfg, state.playbackNowMillis)
                                    "${cfg.mode.shortLabel} • ${vNow.date.toJapaneseLabel()}"
                                } else {
                                    "OFF（タップして設定）"
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onOpenPlaybackSettings(room.id) }
                                        .pointerHoverIcon(PointerIcon.Hand)
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isOn) colors.accentPrimaryContainer else colors.surfaceLow
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.History,
                                            contentDescription = null,
                                            tint = if (isOn) colors.accentPrimaryDeep else colors.textMuted,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = room.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = statusText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isOn) colors.accentPrimaryDeep else colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = colors.textMuted,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: 連携フォルダー管理
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "連携フォルダー管理",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surfaceCard)
                            .border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "連携ルーム (${state.rooms.size}件)",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary
                            )
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.accentPrimaryContainer)
                                    .clickable(onClick = onOpenAddFolder)
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .padding(horizontal = 11.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "追加",
                                    tint = colors.accentPrimaryDeep,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "追加",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onPrimaryContainer
                                )
                            }
                        }

                        if (state.rooms.isEmpty()) {
                            Text(
                                text = if (BuildConfig.ENABLE_DIRECT_DRIVE) {
                                    "連携済みのアーカイブはありません。「+ 追加」から端末フォルダー・ZIPアーカイブ・Google Drive を選択できます。"
                                } else {
                                    "連携済みのアーカイブはありません。「+ 追加」から端末フォルダーまたは ZIPアーカイブ（Drive対応）を選択できます。"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        } else {
                            state.rooms.forEachIndexed { idx, room ->
                                if (idx > 0) {
                                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                                }
                                val isDrive = room.id.startsWith("gdrive_") ||
                                    room.folderUri?.startsWith("gdrive://") == true
                                val isZip = ZipArchiveImporter.isZipDirUri(room.folderUri)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(colors.accentPrimaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = when {
                                                isDrive -> Icons.Filled.Cloud
                                                isZip -> Icons.Filled.FolderZip
                                                else -> Icons.Filled.FolderOpen
                                            },
                                            contentDescription = null,
                                            tint = colors.accentPrimaryDeep,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = room.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                room.tagLabel,
                                                when {
                                                    isDrive -> "Google Drive"
                                                    isZip -> "ZIPアーカイブ"
                                                    else -> "端末ストレージ"
                                                }
                                            ).joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onRemoveRoom(room.id) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "${room.title} を削除",
                                            tint = colors.semanticError,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (BuildConfig.ENABLE_DIRECT_DRIVE) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceLow)
                                    .clickable(onClick = onOpenGoogleDriveBrowser)
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Cloud,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Google Drive 直接連携（開発者用）",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = state.googleDriveAccountLabel
                                                ?: "GoogleアカウントまたはOAuthトークンで直接参照",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceLow)
                                .clickable(onClick = onRescanFolders)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(vertical = 11.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "すべて再スキャン",
                                tint = colors.accentPrimaryDeep,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "すべて再スキャン",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.accentPrimaryDeep
                            )
                        }
                    }
                }
            }

            // Section 3: ストレージ・キャッシュ
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ストレージ・キャッシュ",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surfaceCard)
                            .border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "サムネイル・キャッシュ",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = state.cacheSizeLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "${state.rooms.size}ルーム • ${state.galleryGridItems.size + state.galleryAudioItems.size}件のメディア",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.surfaceLow)
                                .border(1.dp, colors.outlineVariant, CircleShape)
                                .clickable(onClick = onClearCache)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .padding(horizontal = 13.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "キャッシュを削除",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "削除",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Section 4: 初期設定ウィザード & アプリ情報
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surfaceCard)
                            .border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp))
                            .clickable(onClick = onReopenOnboarding)
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentPrimaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.accentPrimaryDeep,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "初期設定ウィザードをもう一度開く",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "ユーザー名・カラー・フォルダー連携を順番に設定",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surfaceCard)
                            .border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Inventory2,
                            contentDescription = null,
                            tint = colors.accentPrimaryDeep,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (BuildConfig.ENABLE_DIRECT_DRIVE) {
                                "Slope Archive • v${BuildConfig.VERSION_NAME} (Developer)"
                            } else {
                                "Slope Archive • v${BuildConfig.VERSION_NAME}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIconMiniPreview(
    choice: AppIconChoice,
    isSelected: Boolean,
    sizeDp: Int
) {
    val colors = SlopeTheme.colors
    val shape = RoundedCornerShape((sizeDp * 0.27f).dp)
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(shape)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) colors.accentPrimary else colors.outlineVariant.copy(alpha = 0.7f),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = choice.backgroundRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Image(
            painter = painterResource(id = choice.foregroundRes),
            contentDescription = choice.label,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}
