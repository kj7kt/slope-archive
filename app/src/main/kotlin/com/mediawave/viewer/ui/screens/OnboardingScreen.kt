package com.mediawave.viewer.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediawave.viewer.BuildConfig
import com.mediawave.viewer.ui.MediaWaveUiState
import com.mediawave.viewer.ui.components.formatArchiveUserNameText
import com.mediawave.viewer.ui.theme.AppAccentColor
import com.mediawave.viewer.ui.theme.AppThemeMode
import com.mediawave.viewer.ui.theme.SlopeTheme

@Composable
fun OnboardingScreen(
    state: MediaWaveUiState,
    isExpanded: Boolean,
    onUpdateUserName: (String) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectAccentColor: (AppAccentColor) -> Unit,
    onPickDeviceFolder: () -> Unit,
    onPickZipArchive: () -> Unit = {},
    onOpenGoogleDriveBrowser: () -> Unit,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SlopeTheme.colors
    var currentStep by remember { mutableIntStateOf(0) } // 0: Name, 1: Appearance, 2: Folder
    var nameDraft by remember(state.userName) { mutableStateOf(state.userName) }
    val previewName = nameDraft.trim().ifEmpty { "あなた" }

    val totalSteps = 3

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surfaceCanvas)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = {}
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = if (isExpanded) 28.dp else 0.dp, vertical = if (isExpanded) 20.dp else 0.dp),
        contentAlignment = Alignment.Center
    ) {
        val cardModifier = if (isExpanded) {
            Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(colors.surfaceCard)
                .border(1.dp, colors.outlineVariant, RoundedCornerShape(28.dp))
                .padding(horizontal = 28.dp, vertical = 24.dp)
        } else {
            Modifier
                .fillMaxSize()
                .background(colors.surfaceCanvas)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        }

        Column(
            modifier = cardModifier,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Stepper Bar
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (currentStep > 0) {
                        IconButton(
                            onClick = { currentStep-- },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "戻る",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(36.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Inventory2,
                            contentDescription = null,
                            tint = colors.accentPrimaryDeep,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Slope Archive • ${currentStep + 1} / $totalSteps",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary
                        )
                    }

                    Spacer(modifier = Modifier.size(36.dp))
                }

                // 3-Segment Step Progress Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(totalSteps) { idx ->
                        val active = idx <= currentStep
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) colors.accentPrimary else colors.surfaceHigh
                                )
                        )
                    }
                }
            }

            // Step Content Body
            Box(
                modifier = Modifier
                    .weight(1f, fill = !isExpanded)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 20.dp)
            ) {
                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        if (targetState > initialState) {
                            (slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(200)) { -it / 3 } + fadeOut(tween(180)))
                        } else {
                            (slideInHorizontally(tween(240)) { -it / 3 } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(200)) { it / 3 } + fadeOut(tween(180)))
                        }
                    },
                    label = "onboarding_step"
                ) { step ->
                    when (step) {
                        0 -> OnboardingStepUserName(
                            nameDraft = nameDraft,
                            previewName = previewName,
                            onNameChange = { nameDraft = it },
                            onDoneIme = {
                                onUpdateUserName(nameDraft)
                                currentStep = 1
                            }
                        )

                        1 -> OnboardingStepAppearance(
                            previewName = previewName,
                            themeMode = state.themeMode,
                            accentColor = state.accentColor,
                            onSelectThemeMode = onSelectThemeMode,
                            onSelectAccentColor = onSelectAccentColor
                        )

                        else -> OnboardingStepFolderLink(
                            linkedRoomCount = state.rooms.size,
                            googleDriveAccountLabel = state.googleDriveAccountLabel,
                            onPickDeviceFolder = {
                                onUpdateUserName(nameDraft)
                                onComplete()
                                onPickDeviceFolder()
                            },
                            onPickZipArchive = {
                                onUpdateUserName(nameDraft)
                                onComplete()
                                onPickZipArchive()
                            },
                            onOpenGoogleDriveBrowser = {
                                onUpdateUserName(nameDraft)
                                onComplete()
                                onOpenGoogleDriveBrowser()
                            }
                        )
                    }
                }
            }

            // Bottom Action Bar
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (currentStep) {
                    0 -> {
                        Button(
                            onClick = {
                                onUpdateUserName(nameDraft)
                                currentStep = 1
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentPrimary,
                                contentColor = colors.onPrimary
                            ),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Text(
                                text = "次へ",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        TextButton(
                            onClick = {
                                nameDraft = ""
                                onUpdateUserName("")
                                currentStep = 1
                            }
                        ) {
                            Text(
                                text = "スキップ（「あなた」で表示）",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }

                    1 -> {
                        Button(
                            onClick = { currentStep = 2 },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentPrimary,
                                contentColor = colors.onPrimary
                            ),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Text(
                                text = "次へ",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    else -> {
                        Button(
                            onClick = {
                                onUpdateUserName(nameDraft)
                                onComplete()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentPrimary,
                                contentColor = colors.onPrimary
                            ),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Text(
                                text = if (state.rooms.isNotEmpty()) "このまま始める" else "あとで追加して始める",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingStepUserName(
    nameDraft: String,
    previewName: String,
    onNameChange: (String) -> Unit,
    onDoneIme: () -> Unit
) {
    val colors = SlopeTheme.colors
    val sampleRaw = "おはよう！%%%、今日もいい一日にしようね✨"
    val sampleFormatted = remember(sampleRaw, previewName) {
        formatArchiveUserNameText(sampleRaw, previewName)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.accentPrimaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = null,
                tint = colors.accentPrimaryDeep,
                modifier = Modifier.size(32.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "あなたの呼び名を設定",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "メッセージ内で呼ばれるあなたの名前を設定します。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
        }

        // Real-time Bubble Preview Card
        OnboardingLiveBubblePreview(
            messageText = sampleFormatted,
            badgeText = "表示名: $previewName"
        )

        // Username Input Field
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "ユーザー名（ニックネーム）",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceLow)
                    .border(1.5.dp, colors.accentPrimary.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (nameDraft.isEmpty()) {
                        Text(
                            text = "例: たろう（未入力なら「あなた」）",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textMuted
                        )
                    }
                    BasicTextField(
                        value = nameDraft,
                        onValueChange = { if (it.length <= 24) onNameChange(it) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(colors.accentPrimary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { onDoneIme() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (nameDraft.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "クリア",
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onNameChange("") }
                    )
                }
            }
            Text(
                text = "※ 設定画面からいつでも変更できます。",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
        }
    }
}

@Composable
private fun OnboardingStepAppearance(
    previewName: String,
    themeMode: AppThemeMode,
    accentColor: AppAccentColor,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectAccentColor: (AppAccentColor) -> Unit
) {
    val colors = SlopeTheme.colors

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.accentPrimaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Palette,
                contentDescription = null,
                tint = colors.accentPrimaryDeep,
                modifier = Modifier.size(30.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "テーマとカラーを選ぶ",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "お好みのカラーやテーマに合わせてアプリの雰囲気をカスタマイズできます。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
        }

        // Live Personalized Preview reflecting Theme & Accent Color immediately
        OnboardingLiveBubblePreview(
            messageText = "${previewName}、「${accentColor.label}」テーマ素敵だね！",
            badgeText = "${themeMode.label} • ${accentColor.label}"
        )

        // Theme Mode 3-way Selector
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "外観テーマ",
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
                AppThemeMode.entries.forEach { mode ->
                    val selected = themeMode == mode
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
                            .padding(vertical = 9.dp),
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

        // Accent Color Grid (2 rows of 3 with names)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "アクセントカラー（現在: ${accentColor.label}）",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            val rows = AppAccentColor.entries.chunked(3)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowColors ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowColors.forEach { option ->
                            val isSelected = accentColor == option
                            val swatch = Color(option.swatchHex)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSelected) colors.accentPrimaryContainer else colors.surfaceLow
                                    )
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) swatch else colors.outlineVariant,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSelectAccentColor(option) }
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(swatch),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = option.label,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) colors.onPrimaryContainer else colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingStepFolderLink(
    linkedRoomCount: Int,
    googleDriveAccountLabel: String?,
    onPickDeviceFolder: () -> Unit,
    onPickZipArchive: () -> Unit,
    onOpenGoogleDriveBrowser: () -> Unit
) {
    val colors = SlopeTheme.colors

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.accentPrimaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (linkedRoomCount > 0) Icons.Filled.CheckCircle else Icons.Filled.FolderOpen,
                contentDescription = null,
                tint = colors.accentPrimaryDeep,
                modifier = Modifier.size(32.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (linkedRoomCount > 0) "準備が整いました！" else "アーカイブを追加しよう",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (linkedRoomCount > 0) {
                    "すでに ${linkedRoomCount} 件のアーカイブが連携済みです。さらに追加するか、このまま始められます。"
                } else {
                    "端末に保存したアーカイブフォルダー、または端末・Google Drive上の .zip ファイルを選んで読み込みます。"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
        }

        if (linkedRoomCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.accentPrimaryContainer.copy(alpha = 0.65f))
                    .border(1.dp, colors.accentPrimary.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = colors.accentPrimaryDeep,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "連携済みルーム: ${linkedRoomCount} 件",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onPrimaryContainer
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OnboardingSourceCard(
                icon = Icons.Filled.FolderOpen,
                title = "端末フォルダーから追加（おすすめ）",
                subtitle = "内部ストレージ・SDカードのフォルダーを選択",
                onClick = onPickDeviceFolder
            )
            OnboardingSourceCard(
                icon = Icons.Filled.FolderZip,
                title = "ZIPアーカイブを追加（端末 / Drive）",
                subtitle = "端末やGoogle Driveの .zip ファイルを選択",
                onClick = onPickZipArchive
            )
            if (BuildConfig.ENABLE_DIRECT_DRIVE) {
                OnboardingSourceCard(
                    icon = Icons.Filled.Cloud,
                    title = "Google Drive 直接連携（開発者用）",
                    subtitle = googleDriveAccountLabel?.let { "接続済み: $it" }
                        ?: "GoogleアカウントまたはOAuthトークンでクラウドを直接参照",
                    onClick = onOpenGoogleDriveBrowser
                )
            }
        }
    }
}

@Composable
private fun OnboardingSourceCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = SlopeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceLow)
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.accentPrimaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accentPrimaryDeep,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun OnboardingLiveBubblePreview(
    messageText: String,
    badgeText: String
) {
    val colors = SlopeTheme.colors
    val bubbleShape = RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceLow,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "プレビュー",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textMuted
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.accentPrimaryContainer)
                        .padding(horizontal = 9.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onPrimaryContainer
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.accentPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "M",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onPrimary
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(bubbleShape)
                        .background(colors.surfaceCard)
                        .border(1.dp, colors.outlineVariant, bubbleShape)
                        .padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = messageText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "08:30",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = colors.textMuted,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }
}
