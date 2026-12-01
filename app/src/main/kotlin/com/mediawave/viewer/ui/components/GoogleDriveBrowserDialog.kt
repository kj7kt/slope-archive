package com.mediawave.viewer.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mediawave.viewer.BuildConfig
import com.mediawave.viewer.data.GoogleDriveFolderImporter
import com.mediawave.viewer.data.GoogleDriveFolderItem
import com.mediawave.viewer.ui.MediaWaveUiState
import com.mediawave.viewer.ui.theme.MwOnPrimary
import com.mediawave.viewer.ui.theme.MwOnPrimaryContainer
import com.mediawave.viewer.ui.theme.MwOnSecondary
import com.mediawave.viewer.ui.theme.MwOnSecondaryContainer
import com.mediawave.viewer.ui.theme.MwOnSurface
import com.mediawave.viewer.ui.theme.MwOnSurfaceVariant
import com.mediawave.viewer.ui.theme.MwOutline
import com.mediawave.viewer.ui.theme.MwPrimary
import com.mediawave.viewer.ui.theme.MwPrimaryContainer
import com.mediawave.viewer.ui.theme.MwSecondary
import com.mediawave.viewer.ui.theme.MwSecondaryContainer
import com.mediawave.viewer.ui.theme.MwSurface
import com.mediawave.viewer.ui.theme.MwSurfaceContainer
import com.mediawave.viewer.ui.theme.MwSurfaceContainerHigh
import com.mediawave.viewer.ui.theme.MwSurfaceContainerHighest
import com.mediawave.viewer.ui.theme.MwSurfaceContainerLow
import com.mediawave.viewer.ui.theme.MwTertiary

@Composable
fun FolderSourceSelectionDialog(
    accountLabel: String?,
    onSelectLocalDeviceFolder: () -> Unit,
    onSelectZipArchive: () -> Unit = {},
    onSelectGoogleDriveFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MwSurfaceContainerHigh,
            shadowElevation = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "アーカイブの読み込み元を選択",
                            style = MaterialTheme.typography.titleMedium,
                            color = MwOnSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (BuildConfig.ENABLE_DIRECT_DRIVE) {
                                "端末フォルダー・ZIPアーカイブ・Google Driveから選択"
                            } else {
                                "端末フォルダーまたはZIPアーカイブ（端末 / Google Drive）を選択"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MwOnSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "閉じる",
                            tint = MwOnSurfaceVariant
                        )
                    }
                }

                // Option 1: Local Device Folder (SAF)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MwSurfaceContainerLow)
                        .border(1.dp, MwOutline.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                        .clickable { onSelectLocalDeviceFolder() }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MwPrimaryContainer.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Storage,
                            contentDescription = null,
                            tint = MwPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "端末内のフォルダー（推奨）",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MwOnSurface
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "内部ストレージ・SDカードのフォルダーを選択",
                            style = MaterialTheme.typography.bodySmall,
                            color = MwOnSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = MwOutline
                    )
                }

                // Option 2: ZIP Archive via Standard Android Document Picker (Local + Google Drive)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MwSurfaceContainerLow)
                        .border(1.dp, MwPrimary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                        .clickable { onSelectZipArchive() }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MwPrimary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderZip,
                            contentDescription = null,
                            tint = MwPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "ZIPアーカイブを読み込む",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MwOnSurface
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MwPrimaryContainer)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Drive対応",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MwOnPrimaryContainer
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "端末やGoogle Driveの .zip ファイルを選択",
                            style = MaterialTheme.typography.bodySmall,
                            color = MwOnSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = MwPrimary
                    )
                }

                // Option 3: Direct Google Drive Folder Browser (Developer flavor only)
                if (BuildConfig.ENABLE_DIRECT_DRIVE) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MwSurfaceContainerLow,
                                        MwSecondaryContainer.copy(alpha = 0.22f)
                                    )
                                )
                            )
                            .border(1.dp, MwSecondary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                            .clickable { onSelectGoogleDriveFolder() }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MwSecondary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudSync,
                                contentDescription = null,
                                tint = MwSecondary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Google Drive 直接連携",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MwOnSurface
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(MwSecondaryContainer)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (accountLabel != null) "接続済" else "開発者用",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MwOnSecondaryContainer
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = accountLabel?.let { "接続中: $it" }
                                    ?: "GoogleアカウントまたはOAuthトークンでフォルダーを直接参照",
                                style = MaterialTheme.typography.bodySmall,
                                color = MwOnSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = MwSecondary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("キャンセル", color = MwOnSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun GoogleDriveBrowserDialog(
    state: MediaWaveUiState,
    onRequestDeviceAccountSignIn: () -> Unit,
    onSaveManualCredentials: (accessToken: String, apiKey: String) -> Unit,
    onSignOut: () -> Unit,
    onSelectRootTab: (String) -> Unit,
    onNavigateIntoFolder: (GoogleDriveFolderItem) -> Unit,
    onNavigateToBreadcrumb: (Int) -> Unit,
    onNavigateUp: () -> Unit,
    onSearchOrOpenInput: (String) -> Unit,
    onImportFolder: (folderId: String, folderName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showTokenConfig by remember { mutableStateOf(false) }
    var tokenInput by remember(state.showGoogleDriveBrowser) {
        mutableStateOf(GoogleDriveFolderImporter.getSavedAccessToken(context))
    }
    var apiKeyInput by remember(state.showGoogleDriveBrowser) {
        mutableStateOf(GoogleDriveFolderImporter.getSavedApiKey(context))
    }
    var searchOrUrlInput by remember { mutableStateOf("") }

    val currentCrumb = state.googleDriveBreadcrumbs.lastOrNull()
    val currentFolderId = currentCrumb?.id ?: GoogleDriveFolderImporter.ROOT_FOLDER_ID
    val currentFolderName = currentCrumb?.name ?: "マイドライブ"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(26.dp),
            color = MwSurface,
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MwSurfaceContainerLow)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MwSecondary.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Cloud,
                                    contentDescription = null,
                                    tint = MwSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Google Drive フォルダー選択",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MwOnSurface
                                )
                                Text(
                                    text = state.googleDriveAccountLabel
                                        ?: "未ログイン • Googleアカウントで認証してください",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (state.googleDriveAccountLabel != null) MwSecondary else MwOutline,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "閉じる",
                                tint = MwOnSurfaceVariant
                            )
                        }
                    }

                    // Auth Action Chips Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MwPrimary)
                                .clickable { onRequestDeviceAccountSignIn() }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = null,
                                tint = MwOnPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (state.googleDriveAccountLabel != null) "アカウント切替" else "Googleアカウントでログイン",
                                style = MaterialTheme.typography.labelMedium,
                                color = MwOnPrimary
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (showTokenConfig) MwPrimaryContainer else MwSurfaceContainerHigh
                                )
                                .clickable { showTokenConfig = !showTokenConfig }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Key,
                                contentDescription = null,
                                tint = if (showTokenConfig) MwOnPrimaryContainer else MwOnSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "OAuthトークン設定",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (showTokenConfig) MwOnPrimaryContainer else MwOnSurfaceVariant
                            )
                        }

                        if (state.googleDriveAccountLabel != null) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MwSurfaceContainerHigh)
                                    .clickable { onSignOut() }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "ログアウト",
                                    tint = MwOnSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "解除",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MwOnSurfaceVariant
                                )
                            }
                        }
                    }

                    // Expandable Manual OAuth Token / API Key Panel
                    AnimatedVisibility(visible = showTokenConfig) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MwSurfaceContainer)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "OAuth 2.0 アクセストークン (drive.readonly) または APIキー",
                                style = MaterialTheme.typography.labelSmall,
                                color = MwPrimary
                            )
                            OutlinedTextField(
                                value = tokenInput,
                                onValueChange = { tokenInput = it },
                                singleLine = true,
                                label = { Text("OAuth 2.0 Bearer アクセストークン") },
                                placeholder = { Text("ya29.a0...") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = apiKeyInput,
                                onValueChange = { apiKeyInput = it },
                                singleLine = true,
                                label = { Text("Google Drive APIキー (任意・公開フォルダー用)") },
                                placeholder = { Text("AIzaSy...") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { showTokenConfig = false }) {
                                    Text("閉じる", color = MwOnSurfaceVariant)
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(MwSecondary)
                                        .clickable {
                                            showTokenConfig = false
                                            onSaveManualCredentials(tokenInput, apiKeyInput)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "保存して接続",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MwOnSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Root Tabs (マイドライブ | 共有アイテム) + Refresh
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val isMyDrive = state.googleDriveSourceTab == GoogleDriveFolderImporter.ROOT_FOLDER_ID
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isMyDrive) MwSecondaryContainer else MwSurfaceContainerHigh)
                                    .clickable { onSelectRootTab(GoogleDriveFolderImporter.ROOT_FOLDER_ID) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = if (isMyDrive) MwOnSecondaryContainer else MwOnSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "マイドライブ",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isMyDrive) MwOnSecondaryContainer else MwOnSurfaceVariant
                                )
                            }

                            val isShared = state.googleDriveSourceTab == GoogleDriveFolderImporter.SHARED_WITH_ME_ID
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isShared) MwSecondaryContainer else MwSurfaceContainerHigh)
                                    .clickable { onSelectRootTab(GoogleDriveFolderImporter.SHARED_WITH_ME_ID) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FolderShared,
                                    contentDescription = null,
                                    tint = if (isShared) MwOnSecondaryContainer else MwOnSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "共有アイテム",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isShared) MwOnSecondaryContainer else MwOnSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = { onSearchOrOpenInput(searchOrUrlInput) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "再読み込み",
                                tint = MwOnSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Search / Folder URL or ID Input Pill
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(MwSurfaceContainerHigh)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = MwOutline,
                            modifier = Modifier.size(18.dp)
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchOrUrlInput.isEmpty()) {
                                Text(
                                    text = "フォルダー名検索 または 共有URL / IDを入力",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MwOutline,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchOrUrlInput,
                                onValueChange = { searchOrUrlInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(color = MwOnSurface),
                                cursorBrush = SolidColor(MwPrimary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchOrUrlInput.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "クリア",
                                tint = MwOnSurfaceVariant,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable {
                                        searchOrUrlInput = ""
                                        onSearchOrOpenInput("")
                                    }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MwPrimaryContainer)
                                .clickable { onSearchOrOpenInput(searchOrUrlInput) }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "移動",
                                style = MaterialTheme.typography.labelSmall,
                                color = MwOnPrimaryContainer
                            )
                        }
                    }
                }

                // Breadcrumbs Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MwSurfaceContainer)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (state.googleDriveBreadcrumbs.size > 1) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(MwSurfaceContainerHigh)
                                .clickable { onNavigateUp() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "上の階層へ",
                                tint = MwOnSurface,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        state.googleDriveBreadcrumbs.forEachIndexed { index, crumb ->
                            val isLast = index == state.googleDriveBreadcrumbs.lastIndex
                            Text(
                                text = crumb.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                                color = if (isLast) MwPrimary else MwOnSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onNavigateToBreadcrumb(index) }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                            if (!isLast) {
                                Icon(
                                    imageVector = Icons.Filled.ChevronRight,
                                    contentDescription = null,
                                    tint = MwOutline,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                // Main Content Area (Folder List / Loading / Error)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when {
                        state.isGoogleDriveLoading || state.isGoogleDriveImporting -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(color = MwPrimary)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (state.isGoogleDriveImporting) {
                                        state.googleDriveImportProgress ?: "Google Driveのフォルダーとメディア情報を読み込んでいます..."
                                    } else {
                                        "Google Driveのフォルダー階層を取得中..."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MwOnSurfaceVariant
                                )
                            }
                        }

                        state.googleDriveErrorMessage != null -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudSync,
                                    contentDescription = null,
                                    tint = MwTertiary,
                                    modifier = Modifier.size(42.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = state.googleDriveErrorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MwOnSurface
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(MwPrimary)
                                            .clickable { onRequestDeviceAccountSignIn() }
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AccountCircle,
                                            contentDescription = null,
                                            tint = MwOnPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Googleログイン",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MwOnPrimary
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(MwSurfaceContainerHigh)
                                            .clickable { showTokenConfig = true }
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Key,
                                            contentDescription = null,
                                            tint = MwOnSurface,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "トークン入力",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MwOnSurface
                                        )
                                    }
                                }
                            }
                        }

                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Current folder summary banner
                                item(key = "current_folder_summary") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MwSurfaceContainerLow)
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.FolderOpen,
                                                contentDescription = null,
                                                tint = MwSecondary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "現在地: $currentFolderName",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MwOnSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "サブフォルダー ${state.googleDriveSubFolders.size}件 • 対応メディア/テキスト ${state.googleDriveSupportedMediaCount}件",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MwOnSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }

                                if (state.googleDriveSubFolders.isEmpty()) {
                                    item(key = "empty_subfolders") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 36.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Folder,
                                                    contentDescription = null,
                                                    tint = MwOutline,
                                                    modifier = Modifier.size(34.dp)
                                                )
                                                Text(
                                                    text = if (state.googleDriveSupportedMediaCount > 0) {
                                                        "このフォルダーには${state.googleDriveSupportedMediaCount}件のメディア/テキストが含まれています"
                                                    } else {
                                                        "サブフォルダーがありません"
                                                    },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MwOnSurfaceVariant
                                                )
                                                if (state.googleDriveSupportedMediaCount > 0) {
                                                    Text(
                                                        text = "下の「このフォルダーを読み込む」をタップするとタイムラインに表示されます",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MwSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    items(state.googleDriveSubFolders, key = { it.id }) { folder ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MwSurfaceContainerHigh)
                                                .clickable { onNavigateIntoFolder(folder) }
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(MwPrimaryContainer.copy(alpha = 0.22f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (folder.isShared) Icons.Filled.FolderShared else Icons.Filled.Folder,
                                                    contentDescription = null,
                                                    tint = MwPrimary,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = folder.name,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MwOnSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (folder.modifiedLabel != null) {
                                                    Text(
                                                        text = "更新: ${folder.modifiedLabel}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MwOutline
                                                    )
                                                }
                                            }

                                            // Quick Import button for this subfolder
                                            Row(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(MwSurfaceContainerHighest)
                                                    .clickable { onImportFolder(folder.id, folder.name) }
                                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.CloudDownload,
                                                    contentDescription = "このフォルダーを読み込む",
                                                    tint = MwSecondary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "読込",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MwSecondary
                                                )
                                            }

                                            Icon(
                                                imageVector = Icons.Filled.ChevronRight,
                                                contentDescription = "開く",
                                                tint = MwOutline,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Footer Action Bar
                Surface(
                    color = MwSurfaceContainerLow,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("キャンセル", color = MwOnSurfaceVariant)
                        }

                        val canImport = !state.isGoogleDriveLoading &&
                            !state.isGoogleDriveImporting &&
                            state.googleDriveAccountLabel != null
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (canImport) MwPrimary else MwSurfaceContainerHigh
                                )
                                .clickable(enabled = canImport) {
                                    onImportFolder(currentFolderId, currentFolderName)
                                }
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudDownload,
                                contentDescription = null,
                                tint = if (canImport) MwOnPrimary else MwOutline,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "「$currentFolderName」を読み込む",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (canImport) MwOnPrimary else MwOutline,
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
