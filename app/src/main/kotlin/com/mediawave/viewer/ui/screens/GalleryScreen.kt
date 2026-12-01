package com.mediawave.viewer.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediawave.viewer.data.ChatRoom
import com.mediawave.viewer.data.GalleryAudioItem
import com.mediawave.viewer.data.GalleryCategory
import com.mediawave.viewer.data.GalleryGridItem
import com.mediawave.viewer.data.PlayerTrack
import com.mediawave.viewer.ui.MediaWaveUiState
import com.mediawave.viewer.ui.components.AssetImage
import com.mediawave.viewer.ui.components.LocalArchiveUserName
import com.mediawave.viewer.ui.components.WaveformBars
import com.mediawave.viewer.ui.components.formatArchiveUserNameText
import com.mediawave.viewer.ui.theme.SlopeTheme

@Composable
fun GalleryScreen(
    state: MediaWaveUiState,
    onSelectCategory: (GalleryCategory) -> Unit,
    onToggleSortOrder: () -> Unit,
    onToggleFavoritesFilter: () -> Unit,
    onToggleSpotlightFavorite: (String) -> Unit = {},
    onToggleAudioFavorite: (String) -> Unit,
    onToggleGridFavorite: (String) -> Unit = {},
    onOpenDateFilterDialog: () -> Unit = {},
    onCloseDateFilterDialog: () -> Unit = {},
    onSelectDateFilter: (String?, String?) -> Unit = { _, _ -> },
    onOpenRoomFilterDialog: () -> Unit = {},
    onCloseRoomFilterDialog: () -> Unit = {},
    onSelectRoomFilter: (String?, String?) -> Unit = { _, _ -> },
    onToggleSearchBar: () -> Unit = {},
    onUpdateSearchQuery: (String) -> Unit = {},
    onToggleSelectionMode: () -> Unit = {},
    onToggleItemSelection: (String) -> Unit = {},
    onSelectAllVisibleItems: (List<String>) -> Unit = {},
    onClearSelection: () -> Unit = {},
    onBatchFavoriteSelected: () -> Unit = {},
    onDownloadSelectedOrVisible: (List<String>) -> Unit = {},
    onOpenAddMediaDialog: () -> Unit = {},
    onOpenTrackInPlayer: (String) -> Unit,
    onOpenLightbox: (String, String, String?) -> Unit,
    onShowToast: (String) -> Unit = {},
    isDualPane: Boolean = false,
    selectedItemId: String? = null,
    selectedAudioItemId: String? = null,
    onSelectItem: ((GalleryGridItem) -> Unit)? = null,
    onSelectAudioItem: ((GalleryAudioItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = SlopeTheme.colors
    val searchQuery = state.gallerySearchQuery.trim()
    val tracksById = remember(state.tracks) { state.tracks.associateBy { it.id } }

    val visibleGridItems = remember(
        state.galleryGridItems,
        state.galleryCategory,
        state.galleryFavoritesOnly,
        state.galleryNewestFirst,
        state.galleryDateFilter,
        state.galleryRoomFilterId,
        state.galleryRoomFilterLabel,
        tracksById,
        searchQuery
    ) {
        val filtered = state.galleryGridItems.filter { item ->
            val catOk = when (state.galleryCategory) {
                GalleryCategory.ALL -> true
                GalleryCategory.PHOTO -> !item.isVideo
                GalleryCategory.VIDEO -> item.isVideo
                GalleryCategory.AUDIO -> false
            }
            val favOk = !state.galleryFavoritesOnly || item.isFavorite
            val dateOk = matchesGalleryDateFilter(item.dateLabel, null, item.title, state.galleryDateFilter)
            val roomOk = matchesGalleryRoomFilter(
                itemRoomId = item.roomId,
                itemRoomTitle = item.roomTitle,
                itemId = item.id,
                trackId = item.trackId,
                filterRoomId = state.galleryRoomFilterId,
                filterRoomLabel = state.galleryRoomFilterLabel,
                tracksById = tracksById
            )
            val queryOk = searchQuery.isEmpty() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                (item.roomTitle?.contains(searchQuery, ignoreCase = true) == true)
            catOk && favOk && dateOk && roomOk && queryOk
        }
        val indexed = filtered.mapIndexed { idx, item ->
            Triple(item, parseSortableDateKey(item.dateLabel, null, item.title), idx)
        }
        if (state.galleryNewestFirst) {
            indexed.sortedWith(
                compareByDescending<Triple<GalleryGridItem, String, Int>> { it.second }
                    .thenByDescending { it.third }
            ).map { it.first }
        } else {
            indexed.sortedWith(
                compareBy<Triple<GalleryGridItem, String, Int>> { it.second.ifEmpty { "9999-99-99" } }
                    .thenBy { it.third }
            ).map { it.first }
        }
    }

    val visibleAudioItems = remember(
        state.galleryAudioItems,
        state.galleryCategory,
        state.galleryFavoritesOnly,
        state.galleryNewestFirst,
        state.galleryDateFilter,
        state.galleryRoomFilterId,
        state.galleryRoomFilterLabel,
        tracksById,
        searchQuery
    ) {
        val filtered = state.galleryAudioItems.filter { item ->
            val catOk = state.galleryCategory == GalleryCategory.ALL ||
                state.galleryCategory == GalleryCategory.AUDIO
            val favOk = !state.galleryFavoritesOnly || item.isFavorite
            val dateOk = matchesGalleryDateFilter(item.dateLabel, item.subMetaLabel, item.fileName, state.galleryDateFilter)
            val roomOk = matchesGalleryRoomFilter(
                itemRoomId = item.roomId,
                itemRoomTitle = item.roomTitle,
                itemId = item.id,
                trackId = item.trackId,
                filterRoomId = state.galleryRoomFilterId,
                filterRoomLabel = state.galleryRoomFilterLabel,
                tracksById = tracksById
            )
            val queryOk = searchQuery.isEmpty() ||
                item.fileName.contains(searchQuery, ignoreCase = true) ||
                (item.roomTitle?.contains(searchQuery, ignoreCase = true) == true)
            catOk && favOk && dateOk && roomOk && queryOk
        }
        val indexed = filtered.mapIndexed { idx, item ->
            Triple(item, parseSortableDateKey(item.dateLabel, item.subMetaLabel, item.fileName), idx)
        }
        if (state.galleryNewestFirst) {
            indexed.sortedWith(
                compareByDescending<Triple<GalleryAudioItem, String, Int>> { it.second }
                    .thenByDescending { it.third }
            ).map { it.first }
        } else {
            indexed.sortedWith(
                compareBy<Triple<GalleryAudioItem, String, Int>> { it.second.ifEmpty { "9999-99-99" } }
                    .thenBy { it.third }
            ).map { it.first }
        }
    }

    val columns = if (isDualPane) 4 else 3
    val groupedByMonth = remember(visibleGridItems, columns, state.galleryNewestFirst) {
        val map = LinkedHashMap<String, Pair<String, MutableList<GalleryGridItem>>>()
        visibleGridItems.forEach { item ->
            val ymKey = extractYearMonthKey(item.dateLabel, null, item.title) ?: ""
            val header = formatMonthHeaderFromKey(ymKey) ?: extractMonthHeader(item.dateLabel) ?: "アーカイブ"
            val entry = map.getOrPut(ymKey.ifEmpty { "ZZZ_$header" }) { header to mutableListOf() }
            entry.second.add(item)
        }
        val sortedEntries = if (state.galleryNewestFirst) {
            map.entries.sortedWith(
                compareBy<Map.Entry<String, Pair<String, MutableList<GalleryGridItem>>>> { it.key.startsWith("ZZZ_") }
                    .thenByDescending { it.key }
            )
        } else {
            map.entries.sortedWith(
                compareBy<Map.Entry<String, Pair<String, MutableList<GalleryGridItem>>>> { it.key.startsWith("ZZZ_") }
                    .thenBy { it.key }
            )
        }
        sortedEntries.map { (_, pair) ->
            val (month, items) = pair
            Triple(month, items.size, items.chunked(columns))
        }
    }

    val availableMonthOptions = remember(
        state.galleryGridItems,
        state.galleryAudioItems,
        state.galleryRoomFilterId,
        state.galleryRoomFilterLabel,
        tracksById
    ) {
        val set = LinkedHashMap<String, String>()
        state.galleryGridItems.forEach { item ->
            if (matchesGalleryRoomFilter(
                    itemRoomId = item.roomId,
                    itemRoomTitle = item.roomTitle,
                    itemId = item.id,
                    trackId = item.trackId,
                    filterRoomId = state.galleryRoomFilterId,
                    filterRoomLabel = state.galleryRoomFilterLabel,
                    tracksById = tracksById
                )
            ) {
                val ymKey = extractYearMonthKey(item.dateLabel, null, item.title)
                if (ymKey != null) {
                    formatMonthHeaderFromKey(ymKey)?.let { label -> set[ymKey] = label }
                }
            }
        }
        state.galleryAudioItems.forEach { item ->
            if (matchesGalleryRoomFilter(
                    itemRoomId = item.roomId,
                    itemRoomTitle = item.roomTitle,
                    itemId = item.id,
                    trackId = item.trackId,
                    filterRoomId = state.galleryRoomFilterId,
                    filterRoomLabel = state.galleryRoomFilterLabel,
                    tracksById = tracksById
                )
            ) {
                val ymKey = extractYearMonthKey(item.dateLabel, item.subMetaLabel, item.fileName)
                if (ymKey != null) {
                    formatMonthHeaderFromKey(ymKey)?.let { label -> set[ymKey] = label }
                }
            }
        }
        set.entries.sortedByDescending { it.key }.map { it.key to it.value }
    }

    val visibleMediaCount = visibleGridItems.size + visibleAudioItems.size
    val totalMediaCount = state.galleryGridItems.size + state.galleryAudioItems.size
    val listState = rememberLazyListState()

    LaunchedEffect(
        state.galleryDateFilter,
        state.galleryRoomFilterId,
        state.galleryCategory,
        state.galleryNewestFirst
    ) {
        listState.scrollToItem(0)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surfaceCanvas)
    ) {
        // Clean Top App Bar: "メディア 9,498件" | Search | 選択
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "メディア",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = if (visibleMediaCount != totalMediaCount) {
                        "${visibleMediaCount}件 / 全${totalMediaCount}件"
                    } else {
                        "${totalMediaCount}件"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onToggleSearchBar,
                    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "検索",
                        tint = if (state.showGallerySearchBar) colors.accentPrimaryDeep else colors.textSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (state.isGallerySelectionMode) colors.accentPrimary else colors.surfaceLow)
                        .clickable(onClick = onToggleSelectionMode)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = 13.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (state.isGallerySelectionMode) "完了" else "選択",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (state.isGallerySelectionMode) colors.onPrimary else colors.textPrimary
                    )
                }
            }
        }

        // Expandable Search Bar
        AnimatedVisibility(visible = state.showGallerySearchBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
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
                    tint = colors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (state.gallerySearchQuery.isEmpty()) {
                        Text(
                            text = "キャプション・メンバー名で検索...",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                    }
                    BasicTextField(
                        value = state.gallerySearchQuery,
                        onValueChange = onUpdateSearchQuery,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.accentPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (state.gallerySearchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "クリア",
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onUpdateSearchQuery("") }
                    )
                }
            }
        }

        // Segmented Category Control ("すべて" | "写真" | "動画" | "ボイス")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(CircleShape)
                .background(colors.surfaceLow)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            GalleryCategory.entries.forEach { cat ->
                val selected = state.galleryCategory == cat
                val shortLabel = when (cat) {
                    GalleryCategory.ALL -> "すべて"
                    GalleryCategory.PHOTO -> "写真"
                    GalleryCategory.VIDEO -> "動画"
                    GalleryCategory.AUDIO -> "ボイス"
                }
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
                                if (colors.isDark) colors.accentPrimary.copy(alpha = 0.5f) else colors.outlineVariant,
                                CircleShape
                            ) else Modifier
                        )
                        .clickable { onSelectCategory(cat) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) colors.accentPrimaryDeep else colors.textSecondary
                    )
                }
            }
        }

        // Compact Filter Chips Row ("メンバー ▾" | "年月 ▾" | "♡ お気に入り" | "⇅ 新しい順")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GalleryFilterPill(
                label = state.galleryRoomFilterLabel?.let { "メンバー: $it" } ?: "メンバー: すべて",
                active = state.galleryRoomFilterId != null,
                trailingIcon = Icons.Filled.KeyboardArrowDown,
                onClick = onOpenRoomFilterDialog
            )
            GalleryFilterPill(
                label = state.galleryDateFilterLabel ?: "年月",
                active = state.galleryDateFilter != null,
                trailingIcon = Icons.Filled.KeyboardArrowDown,
                onClick = onOpenDateFilterDialog
            )
            GalleryFilterPill(
                label = "お気に入り",
                active = state.galleryFavoritesOnly,
                leadingIcon = if (state.galleryFavoritesOnly) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                isFavorite = true,
                onClick = onToggleFavoritesFilter
            )
            GalleryFilterPill(
                label = if (state.galleryNewestFirst) "新しい順" else "古い順",
                active = false,
                leadingIcon = Icons.Filled.SwapVert,
                onClick = onToggleSortOrder
            )
        }

        // Multi-Select Batch Action Bar
        AnimatedVisibility(visible = state.isGallerySelectionMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.accentPrimaryContainer.copy(alpha = 0.65f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${state.selectedGalleryItemIds.size}件選択中",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onPrimaryContainer
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            onSelectAllVisibleItems(visibleGridItems.map { it.id })
                        }
                    ) {
                        Text("全選択", color = colors.accentPrimaryDeep)
                    }
                    TextButton(onClick = onBatchFavoriteSelected) {
                        Text("お気に入り", color = colors.accentFavorite)
                    }
                    TextButton(
                        onClick = {
                            val targets = visibleGridItems
                                .filter { it.id in state.selectedGalleryItemIds }
                                .map { it.imageAsset }
                            onDownloadSelectedOrVisible(targets)
                        }
                    ) {
                        Text("保存", color = colors.accentPrimaryDeep)
                    }
                }
            }
        }

        // Main Content: Month-Grouped Grid + Voice Memos
        if (visibleGridItems.isEmpty() && visibleAudioItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoLibrary,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "表示できるメディアがありません",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "トークタブからフォルダーを読み込むか、絞り込み条件を変更してみてください。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (state.galleryCategory != GalleryCategory.AUDIO) {
                    groupedByMonth.forEachIndexed { sectionIdx, (monthLabel, count, rows) ->
                        item(key = "month_header_${sectionIdx}_$monthLabel") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = if (sectionIdx == 0) 4.dp else 14.dp, bottom = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = monthLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "${count}件",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted
                                )
                            }
                        }

                        items(
                            count = rows.size,
                            key = { rIdx -> "grid_${sectionIdx}_${rIdx}_${rows[rIdx].first().id}" }
                        ) { rIdx ->
                            val rowItems = rows[rIdx]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                rowItems.forEach { item ->
                                    val isSelectedForPane = isDualPane && item.id == selectedItemId
                                    val isChecked = item.id in state.selectedGalleryItemIds
                                    GalleryPhotoVideoTile(
                                        item = item,
                                        isSelectionMode = state.isGallerySelectionMode,
                                        isChecked = isChecked,
                                        isActivePane = isSelectedForPane,
                                        onClick = {
                                            when {
                                                state.isGallerySelectionMode -> onToggleItemSelection(item.id)
                                                isDualPane && onSelectItem != null -> onSelectItem(item)
                                                else -> onOpenLightbox(item.imageAsset, item.title, item.qualityBadge)
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(columns - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // Voice Section (either preview of recent 4 in ALL mode, or full list in AUDIO mode)
                if (visibleAudioItems.isNotEmpty()) {
                    val audioToDisplay = if (state.galleryCategory == GalleryCategory.ALL) {
                        visibleAudioItems.take(4)
                    } else {
                        visibleAudioItems
                    }
                    item(key = "voice_section_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    tint = colors.accentVoice,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = if (state.galleryCategory == GalleryCategory.ALL) "最近のボイス" else "ボイス一覧 (${visibleAudioItems.size}件)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                            }
                            if (state.galleryCategory == GalleryCategory.ALL && visibleAudioItems.size > 4) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { onSelectCategory(GalleryCategory.AUDIO) }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "すべて見る",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.accentPrimaryDeep
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = colors.accentPrimaryDeep,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    items(audioToDisplay, key = { it.id }) { audio ->
                        val isSelectedAudioPane = isDualPane && audio.id == selectedAudioItemId
                        GalleryVoiceCard(
                            audio = audio,
                            isActivePane = isSelectedAudioPane,
                            onCardClick = {
                                if (isDualPane && onSelectAudioItem != null) {
                                    if (isSelectedAudioPane) {
                                        onOpenTrackInPlayer(audio.trackId)
                                    } else {
                                        onSelectAudioItem(audio)
                                    }
                                } else {
                                    onOpenTrackInPlayer(audio.trackId)
                                }
                            },
                            onDirectPlayClick = {
                                if (isDualPane) {
                                    onSelectAudioItem?.invoke(audio)
                                }
                                onOpenTrackInPlayer(audio.trackId)
                            },
                            onToggleFavorite = { onToggleAudioFavorite(audio.id) }
                        )
                    }
                }
            }
        }
    }

    // Room Filter Dialog
    if (state.showGalleryRoomDialog) {
        AlertDialog(
            onDismissRequest = onCloseRoomFilterDialog,
            containerColor = colors.surfaceCard,
            titleContentColor = colors.textPrimary,
            title = { Text("メンバーで絞り込む", style = MaterialTheme.typography.titleMedium) },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        FilterOptionRow(
                            label = "すべてのメンバー",
                            selected = state.galleryRoomFilterId == null,
                            onClick = { onSelectRoomFilter(null, null) }
                        )
                    }
                    items(state.rooms, key = { it.id }) { room: ChatRoom ->
                        FilterOptionRow(
                            label = room.title,
                            selected = state.galleryRoomFilterId == room.id,
                            onClick = { onSelectRoomFilter(room.id, room.title) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onCloseRoomFilterDialog) {
                    Text("閉じる", color = colors.accentPrimaryDeep)
                }
            }
        )
    }

    // Date Filter Dialog
    if (state.showGalleryDateDialog) {
        AlertDialog(
            onDismissRequest = onCloseDateFilterDialog,
            containerColor = colors.surfaceCard,
            titleContentColor = colors.textPrimary,
            title = { Text("年月で絞り込む", style = MaterialTheme.typography.titleMedium) },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        FilterOptionRow(
                            label = "すべての期間",
                            selected = state.galleryDateFilter == null,
                            onClick = { onSelectDateFilter(null, null) }
                        )
                    }
                    items(availableMonthOptions, key = { it.first }) { (key, label) ->
                        FilterOptionRow(
                            label = label,
                            selected = state.galleryDateFilter == key,
                            onClick = { onSelectDateFilter(key, label) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onCloseDateFilterDialog) {
                    Text("閉じる", color = colors.accentPrimaryDeep)
                }
            }
        )
    }
}

@Composable
private fun FilterOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = SlopeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.accentPrimaryContainer else colors.surfaceLow)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.onPrimaryContainer else colors.textPrimary
        )
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = colors.accentPrimaryDeep,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun GalleryFilterPill(
    label: String,
    active: Boolean,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    isFavorite: Boolean = false,
    onClick: () -> Unit
) {
    val colors = SlopeTheme.colors
    val bg = when {
        active && isFavorite -> colors.accentFavoriteContainer
        active -> colors.accentPrimaryContainer
        else -> colors.surfaceCard
    }
    val fg = when {
        active && isFavorite -> colors.accentFavorite
        active -> colors.onPrimaryContainer
        else -> colors.textSecondary
    }
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .then(
                if (!active) Modifier.border(1.dp, colors.outlineVariant, CircleShape) else Modifier
            )
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (isFavorite) colors.accentFavorite else fg,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1
        )
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun GalleryPhotoVideoTile(
    item: GalleryGridItem,
    isSelectionMode: Boolean,
    isChecked: Boolean,
    isActivePane: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SlopeTheme.colors
    val tileShape = RoundedCornerShape(8.dp)

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(tileShape)
            .background(colors.surfaceLow)
            .then(
                if (isActivePane || isChecked) {
                    Modifier.border(2.5.dp, colors.accentPrimary, tileShape)
                } else Modifier
            )
            .clickable(onClick = onClick)
            .pointerHoverIcon(PointerIcon.Hand)
    ) {
        AssetImage(
            assetPath = item.imageAsset,
            contentDescription = item.title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            maxDim = 360
        )

        if (item.isVideo) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(CircleShape)
                    .background(Color(0xB30F172A))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = item.durationLabel ?: "VIDEO",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = Color.White
                )
            }
        }

        if (item.isFavorite && !isSelectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xE6FFFFFF)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = "お気に入り",
                    tint = colors.accentFavorite,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (isChecked) colors.accentPrimary else Color(0x880F172A))
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isChecked) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "選択済み",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GalleryVoiceCard(
    audio: GalleryAudioItem,
    isActivePane: Boolean = false,
    onCardClick: () -> Unit,
    onDirectPlayClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val colors = SlopeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isActivePane) colors.accentPrimaryContainer.copy(alpha = 0.25f) else colors.surfaceCard)
            .border(
                width = if (isActivePane) 2.dp else 1.dp,
                color = if (isActivePane) colors.accentPrimary else colors.outlineVariant,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onCardClick)
            .pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.accentVoiceContainer)
                .clickable(onClick = onDirectPlayClick)
                .pointerHoverIcon(PointerIcon.Hand),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Call,
                contentDescription = "ボイス再生",
                tint = colors.accentVoice,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = audio.fileName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!audio.subMetaLabel.isNullOrBlank()) {
                Text(
                    text = audio.subMetaLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (audio.waveformHeights.isNotEmpty()) {
                WaveformBars(
                    heights = audio.waveformHeights.take(16),
                    progress = 0.35f,
                    playedColor = colors.accentVoice,
                    unplayedColor = colors.outlineVariant,
                    barWidth = 2.5.dp,
                    barGap = 2.dp,
                    maxHeight = 14.dp
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (audio.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = "お気に入り",
                tint = if (audio.isFavorite) colors.accentFavorite else colors.textMuted,
                modifier = Modifier
                    .size(18.dp)
                    .clickable(onClick = onToggleFavorite)
            )
            Text(
                text = audio.durationLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = colors.textMuted
            )
        }
    }
}

@Composable
fun GalleryDetailPane(
    selectedItem: GalleryGridItem?,
    selectedAudioItem: GalleryAudioItem?,
    onToggleFavorite: (String) -> Unit,
    onOpenLightbox: (asset: String, title: String, badge: String?) -> Unit,
    onOpenPlayer: (trackId: String?) -> Unit,
    onSaveMedia: (List<String>) -> Unit,
    onOpenRoom: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = SlopeTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surfaceCard)
            .statusBarsPadding()
            .padding(20.dp)
    ) {
        if (selectedItem == null && selectedAudioItem == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(colors.accentPrimaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = null,
                            tint = colors.accentPrimaryDeep,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = "メディアを選択してください",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "左側のグリッドから写真・動画・ボイスを選ぶと、ここにプレビューと詳細が表示されます。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 320.dp)
                    )
                }
            }
        } else if (selectedItem != null) {
            // Top Detail Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "詳細",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val openTargetAsset = if (selectedItem.isVideo) {
                        "video#${selectedItem.imageAsset.removePrefix("video#")}"
                    } else {
                        selectedItem.imageAsset
                    }
                    IconButton(
                        onClick = {
                            onOpenLightbox(openTargetAsset, selectedItem.title, selectedItem.qualityBadge)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInFull,
                            contentDescription = "全画面表示",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = { onToggleFavorite(selectedItem.id) }) {
                        Icon(
                            imageVector = if (selectedItem.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "お気に入り",
                            tint = if (selectedItem.isFavorite) colors.accentFavorite else colors.textSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(onClick = { onSaveMedia(listOf(selectedItem.imageAsset)) }) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "保存",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 420.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (selectedItem.isVideo) Color(0xFF0B0F14) else colors.surfaceLow)
                        .clickable {
                            val asset = if (selectedItem.isVideo) {
                                "video#${selectedItem.imageAsset.removePrefix("video#")}"
                            } else {
                                selectedItem.imageAsset
                            }
                            onOpenLightbox(asset, selectedItem.title, selectedItem.qualityBadge)
                        }
                        .pointerHoverIcon(PointerIcon.Hand),
                    contentAlignment = Alignment.Center
                ) {
                    AssetImage(
                        assetPath = selectedItem.imageAsset,
                        contentDescription = selectedItem.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = if (selectedItem.isVideo) ContentScale.Fit else ContentScale.Crop
                    )

                    if (selectedItem.isVideo) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(Color(0xD90F172A))
                                .border(1.5.dp, Color(0x55FFFFFF), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "動画を全画面で再生",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        selectedItem.durationLabel?.let { dur ->
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(12.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xCC0F172A))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = dur,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!selectedItem.roomTitle.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Forum,
                                contentDescription = null,
                                tint = colors.accentPrimaryDeep,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = selectedItem.roomTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary
                            )
                            if (!selectedItem.dateLabel.isNullOrBlank()) {
                                Text(
                                    text = "• ${selectedItem.dateLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }

                    Text(
                        text = formatArchiveUserNameText(selectedItem.title, LocalArchiveUserName.current),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textPrimary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        selectedItem.qualityBadge?.let { badge ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.surfaceLow)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(text = badge, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            }
                        }
                        selectedItem.dateLabel?.let { dl ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.surfaceLow)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(text = dl, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            }
                        }
                    }
                }
            }

            if (selectedItem.roomId != null && onOpenRoom != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(colors.accentPrimaryContainer)
                        .clickable { onOpenRoom(selectedItem.roomId) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "元のトーク位置で開く",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else if (selectedAudioItem != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.accentVoiceContainer)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "ボイスメッセージ",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onVoiceContainer
                        )
                    }
                    IconButton(onClick = { onToggleFavorite(selectedAudioItem.id) }) {
                        Icon(
                            imageVector = if (selectedAudioItem.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "お気に入り",
                            tint = if (selectedAudioItem.isFavorite) colors.accentFavorite else colors.textSecondary
                        )
                    }
                }

                // Clean Call-Style Voice Preview Card (plays via unified ViewModel Call Engine)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF131D28))
                        .border(1.dp, Color(0xFF26384B), RoundedCornerShape(22.dp))
                        .clickable { onOpenPlayer(selectedAudioItem.trackId) }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(74.dp)
                            .clip(CircleShape)
                            .background(Color(0x262DD4BF))
                            .border(1.5.dp, Color(0x802DD4BF), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = null,
                            tint = Color(0xFF2DD4BF),
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = selectedAudioItem.roomTitle ?: "ボイス着信",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF8FAFC),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = selectedAudioItem.durationLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                            color = Color(0xFF2DD4BF)
                        )
                    }

                    if (selectedAudioItem.waveformHeights.isNotEmpty()) {
                        WaveformBars(
                            heights = selectedAudioItem.waveformHeights.take(24),
                            progress = 0.4f,
                            playedColor = Color(0xFF2DD4BF),
                            unplayedColor = Color(0xFF334155),
                            barWidth = 3.dp,
                            barGap = 3.dp,
                            maxHeight = 24.dp
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = selectedAudioItem.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    selectedAudioItem.subMetaLabel?.let { meta ->
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }

                Button(
                    onClick = { onOpenPlayer(selectedAudioItem.trackId) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentPrimary,
                        contentColor = colors.onPrimary
                    ),
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("通話画面で再生する")
                }
            }
        }
    }
}

private val FULL_JP_DATE_REGEX = Regex("""(\d{4})年\s*(\d{1,2})月\s*(\d{1,2})日""")
private val ISO_OR_SLASH_DATE_REGEX = Regex("""(\d{4})[-/](\d{1,2})(?:[-/](\d{1,2}))?""")

private fun extractYearMonthKey(
    dateLabel: String?,
    metaLabel: String?,
    title: String?
): String? {
    val candidates = listOfNotNull(dateLabel, metaLabel, title)
    for (text in candidates) {
        if (text.isBlank()) continue
        YEAR_MONTH_REGEX.find(text)?.let { m ->
            return "${m.groupValues[1]}-${m.groupValues[2].padStart(2, '0')}"
        }
        ISO_OR_SLASH_DATE_REGEX.find(text)?.let { m ->
            val monthNum = m.groupValues[2].toIntOrNull()
            if (monthNum != null && monthNum in 1..12) {
                return "${m.groupValues[1]}-${m.groupValues[2].padStart(2, '0')}"
            }
        }
    }
    return null
}

private fun formatMonthHeaderFromKey(ymKey: String): String? {
    if (ymKey.length < 7 || !ymKey.contains('-')) return null
    val parts = ymKey.split('-')
    val year = parts.getOrNull(0) ?: return null
    val month = parts.getOrNull(1)?.toIntOrNull() ?: return null
    return "${year}年${month}月"
}

private fun parseSortableDateKey(
    dateLabel: String?,
    metaLabel: String?,
    title: String?
): String {
    val candidates = listOfNotNull(dateLabel, metaLabel, title)
    for (text in candidates) {
        if (text.isBlank()) continue
        FULL_JP_DATE_REGEX.find(text)?.let { m ->
            return "${m.groupValues[1]}-${m.groupValues[2].padStart(2, '0')}-${m.groupValues[3].padStart(2, '0')}"
        }
        ISO_OR_SLASH_DATE_REGEX.find(text)?.let { m ->
            val monthNum = m.groupValues[2].toIntOrNull()
            if (monthNum != null && monthNum in 1..12) {
                val day = m.groupValues[3].takeIf { it.isNotEmpty() }?.padStart(2, '0') ?: "00"
                return "${m.groupValues[1]}-${m.groupValues[2].padStart(2, '0')}-$day"
            }
        }
        YEAR_MONTH_REGEX.find(text)?.let { m ->
            return "${m.groupValues[1]}-${m.groupValues[2].padStart(2, '0')}-00"
        }
    }
    return ""
}

private fun extractMonthHeader(dateLabel: String?): String? {
    if (dateLabel.isNullOrBlank()) return null
    extractYearMonthKey(dateLabel, null, null)?.let { key ->
        formatMonthHeaderFromKey(key)?.let { return it }
    }
    val m = MONTH_ONLY_REGEX.find(dateLabel)
    if (m != null) return "${m.groupValues[1]}月"
    return null
}

private fun matchesGalleryDateFilter(
    dateLabel: String?,
    metaLabel: String?,
    title: String?,
    filterKey: String?
): Boolean {
    if (filterKey.isNullOrBlank()) return true
    val candidateKey = extractYearMonthKey(dateLabel, metaLabel, title)
    if (candidateKey != null) {
        return candidateKey == filterKey
    }
    val combined = listOfNotNull(dateLabel, metaLabel, title).joinToString(" ")
    return combined.contains(filterKey, ignoreCase = true)
}

private fun matchesGalleryRoomFilter(
    itemRoomId: String?,
    itemRoomTitle: String?,
    itemId: String,
    trackId: String?,
    filterRoomId: String?,
    filterRoomLabel: String?,
    tracksById: Map<String, PlayerTrack>
): Boolean {
    if (filterRoomId.isNullOrBlank()) return true
    if (itemRoomId == filterRoomId) return true
    if (itemId.startsWith("${filterRoomId}_")) return true
    val trackRoomId = trackId?.let { tracksById[it]?.linkedChat?.roomId }
    if (trackRoomId == filterRoomId) return true
    if (!filterRoomLabel.isNullOrBlank() && itemRoomTitle == filterRoomLabel) return true
    return false
}
