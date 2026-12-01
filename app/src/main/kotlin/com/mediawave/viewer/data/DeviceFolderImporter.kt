package com.mediawave.viewer.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class ImportedFolderRoom(
    val room: ChatRoom,
    val messages: List<TimelineMessage>,
    val tracks: List<PlayerTrack>,
    val spotlights: List<SpotlightItem>,
    val galleryItems: List<GalleryGridItem>,
    val audioItems: List<GalleryAudioItem>
)

object DeviceFolderImporter {

    private val COLMSG_REGEX = Regex("""^(\d+)_(\d+)_(\d{14})\.([A-Za-z0-9]+)$""")

    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic")
    private val VIDEO_EXTENSIONS = setOf("mp4", "mov", "mkv", "webm", "m4v", "3gp", "avi", "flv", "ts", "wmv")
    private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus", "wma", "m4b")
    private val TEXT_EXTENSIONS = setOf("txt", "md", "log", "json", "csv")

    private val SUPPORTED_EXTENSIONS =
        IMAGE_EXTENSIONS + VIDEO_EXTENSIONS + AUDIO_EXTENSIONS + TEXT_EXTENSIONS

    private data class DocEntry(
        val docId: String,
        val displayName: String,
        val mimeType: String,
        val lastModified: Long,
        val sizeBytes: Long
    ) {
        val isDirectory: Boolean
            get() = mimeType == DocumentsContract.Document.MIME_TYPE_DIR

        val extension: String
            get() = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)

        val stem: String
            get() = displayName.substringBeforeLast('.')
    }

    private data class FolderCandidate(
        val docId: String,
        val folderName: String,
        val parentTag: String?,
        val files: List<DocEntry>
    )

    fun computeRoomId(treeUri: Uri, docId: String): String =
        "folder_${abs((treeUri.toString() + "::" + docId).hashCode())}"

    private fun computeCandidateFingerprint(candidate: FolderCandidate): String {
        val count = candidate.files.size
        val maxMod = candidate.files.maxOfOrNull { it.lastModified } ?: 0L
        val totalSize = candidate.files.sumOf { it.sizeBytes }
        val namesHash = candidate.files.fold(17) { acc, f ->
            31 * acc + f.displayName.hashCode()
        }
        return "$count:$maxMod:$totalSize:$namesHash"
    }

    suspend fun importFromTreeUri(
        context: Context,
        treeUri: Uri,
        deletedRoomIds: Set<String> = emptySet(),
        cachedRoomsById: Map<String, ImportedFolderRoom> = emptyMap(),
        cachedFingerprints: Map<String, String> = emptyMap(),
        onRoomReady: (suspend (ImportedFolderRoom, String, Boolean) -> Unit)? = null
    ): List<ImportedFolderRoom> {
        val resolver = context.contentResolver
        runCatching {
            resolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return emptyList()
        val rootName = queryDisplayName(resolver, treeUri, rootDocId)
            ?: extractFolderNameFromDocId(rootDocId)

        val candidates = mutableListOf<FolderCandidate>()
        collectFolderCandidates(
            resolver = resolver,
            treeUri = treeUri,
            docId = rootDocId,
            folderName = rootName,
            parentTag = null,
            depth = 0,
            maxDepth = 2,
            out = candidates
        )

        val textSemaphore = Semaphore(8)
        val result = mutableListOf<ImportedFolderRoom>()
        for (candidate in candidates) {
            val roomId = computeRoomId(treeUri, candidate.docId)
            if (roomId in deletedRoomIds) continue

            val fingerprint = computeCandidateFingerprint(candidate)
            val cachedRoom = cachedRoomsById[roomId]
            val cachedFp = cachedFingerprints[roomId]
            if (cachedRoom != null && cachedFp == fingerprint) {
                result += cachedRoom
                onRoomReady?.invoke(cachedRoom, fingerprint, false)
                continue
            }

            val built = buildRoomFromFolder(
                context = context,
                resolver = resolver,
                treeUri = treeUri,
                candidate = candidate,
                textSemaphore = textSemaphore
            )
            if (built != null) {
                result += built
                onRoomReady?.invoke(built, fingerprint, true)
            }
        }
        RoomSnapshotCache.flushTextCache(context)
        return result
    }

    private fun collectFolderCandidates(
        resolver: ContentResolver,
        treeUri: Uri,
        docId: String,
        folderName: String,
        parentTag: String?,
        depth: Int,
        maxDepth: Int,
        out: MutableList<FolderCandidate>
    ) {
        val children = queryChildDocuments(resolver, treeUri, docId)
        val supportedFiles = children.filter { !it.isDirectory && it.extension in SUPPORTED_EXTENSIONS }
        val subDirs = children
            .filter { it.isDirectory && !it.displayName.startsWith(".") }
            .sortedBy { it.displayName }

        if (supportedFiles.isNotEmpty()) {
            out += FolderCandidate(
                docId = docId,
                folderName = folderName,
                parentTag = parentTag ?: "デバイス",
                files = supportedFiles
            )
        }

        if (depth < maxDepth && subDirs.isNotEmpty()) {
            val nextTag = if (depth == 0) folderName else parentTag ?: folderName
            for (subDir in subDirs) {
                collectFolderCandidates(
                    resolver = resolver,
                    treeUri = treeUri,
                    docId = subDir.docId,
                    folderName = subDir.displayName,
                    parentTag = nextTag,
                    depth = depth + 1,
                    maxDepth = maxDepth,
                    out = out
                )
            }
        }
    }

    private suspend fun buildRoomFromFolder(
        context: Context,
        resolver: ContentResolver,
        treeUri: Uri,
        candidate: FolderCandidate,
        textSemaphore: Semaphore
    ): ImportedFolderRoom? = coroutineScope {
        if (candidate.files.isEmpty()) return@coroutineScope null

        val roomId = computeRoomId(treeUri, candidate.docId)
        val senderName = candidate.folderName
        val senderInitials = senderName.take(2).ifEmpty { "FD" }

        // Pre-fetch all text files using persistent cache + bounded parallel I/O
        val textEntries = candidate.files.filter { it.extension in TEXT_EXTENSIONS }
        val textMap: Map<String, String> = textEntries.map { txtEntry ->
            val cacheKey = RoomSnapshotCache.buildTextCacheKey(
                idOrDocId = "${treeUri}::${txtEntry.docId}",
                lastModified = txtEntry.lastModified,
                sizeBytes = txtEntry.sizeBytes
            )
            val cached = RoomSnapshotCache.getCachedText(context, cacheKey)
            if (cached != null) {
                async { txtEntry.docId to cached }
            } else {
                async(Dispatchers.IO) {
                    textSemaphore.withPermit {
                        val content = readTextFast(resolver, treeUri, txtEntry.docId).trim()
                        RoomSnapshotCache.putCachedText(context, cacheKey, content)
                        txtEntry.docId to content
                    }
                }
            }
        }.awaitAll().toMap()

        // Separate colmsg-formatted files vs general files
        data class ColmsgParsed(
            val msgId: String,
            val typeCode: Int,
            val timestampStr: String,
            val entry: DocEntry
        )

        val colmsgItems = mutableListOf<ColmsgParsed>()
        val generalItems = mutableListOf<DocEntry>()

        for (file in candidate.files) {
            val match = COLMSG_REGEX.matchEntire(file.displayName)
            if (match != null) {
                colmsgItems += ColmsgParsed(
                    msgId = match.groupValues[1],
                    typeCode = match.groupValues[2].toIntOrNull() ?: 0,
                    timestampStr = match.groupValues[3],
                    entry = file
                )
            } else {
                generalItems += file
            }
        }

        // Find avatar photo(s) from the folder if any exist
        val allImageEntries = candidate.files.filter { it.extension in IMAGE_EXTENSIONS }
        val firstAvatarUri = allImageEntries.lastOrNull()?.let {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, it.docId).toString()
        }
        val secondAvatarUri = if (allImageEntries.size >= 2) {
            allImageEntries[allImageEntries.size - 2].let {
                DocumentsContract.buildDocumentUriUsingTree(treeUri, it.docId).toString()
            }
        } else {
            null
        }

        val messages = mutableListOf<TimelineMessage>()
        val tracks = mutableListOf<PlayerTrack>()
        val galleryItems = mutableListOf<GalleryGridItem>()
        val audioItems = mutableListOf<GalleryAudioItem>()

        var photoCount = 0
        var videoCount = 0
        var audioCount = 0
        var textCount = 0
        var latestSnippet = "フォルダーを読み込みました"
        var latestRoomTimestamp = "今日"

        // 1. Process colmsg grouped items (sorted chronologically by timestampStr, then msgId)
        val colmsgGrouped = colmsgItems
            .groupBy { "${it.timestampStr}_${it.msgId.padStart(10, '0')}_${it.typeCode}" }
            .toSortedMap()

        for ((_, group) in colmsgGrouped) {
            val sample = group.first()
            val msgId = sample.msgId
            val typeCode = sample.typeCode
            val ts = sample.timestampStr

            val dateLabel = formatColmsgDateLabel(ts)
            val timeLabel = formatColmsgTimeLabel(ts)
            latestRoomTimestamp = formatColmsgRoomDate(ts)

            val txtEntry = group.firstOrNull { it.entry.extension in TEXT_EXTENSIONS }?.entry
            val mediaEntries = group.filter { it.entry.extension !in TEXT_EXTENSIONS }.map { it.entry }
            val textContent = txtEntry?.let { textMap[it.docId] }.orEmpty()

            val photoEntries = mediaEntries.filter {
                typeCode == 1 || (typeCode != 2 && typeCode != 3 && it.extension in IMAGE_EXTENSIONS)
            }
            val videoEntries = mediaEntries.filter {
                typeCode == 2 || (typeCode != 1 && typeCode != 3 && it.extension in VIDEO_EXTENSIONS)
            }
            val audioEntries = mediaEntries.filter {
                typeCode == 3 || (typeCode != 1 && typeCode != 2 && it.extension in AUDIO_EXTENSIONS)
            }

            var itemEmitted = false

            // Process photos (group multiple photos of same message into single collage)
            if (photoEntries.isNotEmpty()) {
                itemEmitted = true
                photoCount += photoEntries.size
                val photos = photoEntries.map { pEntry ->
                    val photoUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, pEntry.docId).toString()
                    CollagePhoto(
                        assetPath = photoUri,
                        badge = pEntry.extension.uppercase(Locale.ROOT),
                        caption = textContent.ifEmpty { "$senderName ($dateLabel $timeLabel)" }
                    )
                }
                val totalBytes = photoEntries.sumOf { it.sizeBytes }
                val sizeStr = "• ${formatFileSize(totalBytes)}"
                val summary = if (photos.size == 1) "1枚の写真" else "${photos.size}枚の写真"
                messages += TimelineMessage.PhotoCollageBubble(
                    id = "${roomId}_msg_${msgId}_${ts}_photo",
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timeLabel,
                    isOutgoing = false,
                    photos = photos,
                    summaryLabel = summary,
                    sizeLabel = sizeStr,
                    captionText = textContent.takeIf { it.isNotEmpty() },
                    dateLabel = dateLabel,
                    senderAvatarAsset = firstAvatarUri
                )
                latestSnippet = textContent.ifEmpty { if (photos.size == 1) "📷 写真を共有しました" else "📷 ${photos.size}枚の写真を共有しました" }

                photoEntries.forEachIndexed { pIdx, pEntry ->
                    val photoUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, pEntry.docId).toString()
                    galleryItems += GalleryGridItem(
                        id = "${roomId}_gal_${msgId}_${pIdx}",
                        imageAsset = photoUri,
                        title = textContent.ifEmpty { "$senderName ($dateLabel)" },
                        isVideo = false,
                        qualityBadge = pEntry.extension.uppercase(Locale.ROOT),
                        dateLabel = dateLabel
                    )
                }
            }

            // Process videos
            videoEntries.forEachIndexed { vIdx, vEntry ->
                itemEmitted = true
                videoCount++
                val videoUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, vEntry.docId).toString()
                val thumbAsset = "video#$videoUri"
                val trackId = "${roomId}_track_${msgId}_$vIdx"
                val title = textContent.ifEmpty { "${senderName} 動画 ($dateLabel $timeLabel)" }
                val sizeStr = formatFileSize(vEntry.sizeBytes)

                val track = PlayerTrack(
                    id = trackId,
                    title = title,
                    artist = senderName,
                    artistRole = candidate.parentTag ?: "Device Folder",
                    artworkAsset = thumbAsset,
                    audioAsset = videoUri,
                    videoUri = videoUri,
                    qualityOverlayBadge = vEntry.extension.uppercase(Locale.ROOT),
                    tags = listOf(vEntry.extension.uppercase(Locale.ROOT), senderName),
                    totalSeconds = 20,
                    initialPositionSeconds = 0,
                    linkedChat = LinkedChatExcerpt(
                        roomId = roomId,
                        senderName = senderName,
                        avatarAsset = firstAvatarUri ?: "",
                        timestamp = "$dateLabel $timeLabel",
                        excerpt = textContent.ifEmpty { "「${vEntry.displayName}（動画メッセージ）」" }
                    ),
                    transcript = buildStructuredTranscript(
                        rawText = textContent,
                        senderName = senderName,
                        mediaLabel = vEntry.displayName,
                        dateTimeLabel = "$dateLabel $timeLabel",
                        totalSeconds = 20
                    )
                )
                tracks += track

                messages += TimelineMessage.VideoCardBubble(
                    id = "${roomId}_msg_${msgId}_${ts}_v$vIdx",
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timeLabel,
                    isOutgoing = false,
                    thumbnailAsset = thumbAsset,
                    qualityBadge = vEntry.extension.uppercase(Locale.ROOT),
                    durationLabel = "VIDEO",
                    fileName = vEntry.displayName,
                    fileMeta = "$sizeStr • ${vEntry.extension.uppercase(Locale.ROOT)}",
                    progress = 0.0f,
                    trackId = trackId,
                    videoUri = videoUri,
                    captionText = textContent.takeIf { it.isNotEmpty() },
                    dateLabel = dateLabel,
                    senderAvatarAsset = firstAvatarUri
                )
                latestSnippet = textContent.ifEmpty { "🎬 動画メッセージを共有しました" }

                galleryItems += GalleryGridItem(
                    id = "${roomId}_gal_${msgId}_v$vIdx",
                    imageAsset = thumbAsset,
                    title = title,
                    isVideo = true,
                    durationLabel = vEntry.extension.uppercase(Locale.ROOT),
                    qualityBadge = "HD",
                    trackId = trackId,
                    dateLabel = dateLabel
                )
            }

            // Process audio
            audioEntries.forEachIndexed { aIdx, aEntry ->
                itemEmitted = true
                audioCount++
                val audioUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, aEntry.docId).toString()
                val trackId = "${roomId}_track_${msgId}_$aIdx"
                val title = textContent.ifEmpty { "${senderName} ボイスメッセージ ($dateLabel $timeLabel)" }
                val waveform = deterministicWaveform((msgId + "_$aIdx").hashCode())

                val voiceBadgeLabel = if (typeCode == 3) "VOICE" else aEntry.extension.uppercase(Locale.ROOT)
                val track = PlayerTrack(
                    id = trackId,
                    title = title,
                    artist = senderName,
                    artistRole = candidate.parentTag ?: "ボイスメッセージ",
                    artworkAsset = firstAvatarUri ?: "",
                    audioAsset = audioUri,
                    qualityOverlayBadge = voiceBadgeLabel,
                    tags = listOf(voiceBadgeLabel, senderName),
                    totalSeconds = 18,
                    initialPositionSeconds = 0,
                    linkedChat = LinkedChatExcerpt(
                        roomId = roomId,
                        senderName = senderName,
                        avatarAsset = firstAvatarUri ?: "",
                        timestamp = "$dateLabel $timeLabel",
                        excerpt = textContent.ifEmpty { "「ボイスメッセージ ($dateLabel $timeLabel)」" }
                    ),
                    transcript = buildStructuredTranscript(
                        rawText = textContent,
                        senderName = senderName,
                        mediaLabel = aEntry.displayName,
                        dateTimeLabel = "$dateLabel $timeLabel",
                        totalSeconds = 18
                    )
                )
                tracks += track

                messages += TimelineMessage.VoiceWaveformBubble(
                    id = "${roomId}_msg_${msgId}_${ts}_a$aIdx",
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timeLabel,
                    isOutgoing = false,
                    audioAsset = audioUri,
                    elapsedLabel = "00:00",
                    durationLabel = voiceBadgeLabel,
                    durationSeconds = 18,
                    initialProgress = 0.0f,
                    waveformHeights = waveform,
                    transcript = textContent.ifEmpty { "「${senderName}からのボイスメッセージ（$dateLabel $timeLabel）」" },
                    trackId = trackId,
                    dateLabel = dateLabel,
                    senderAvatarAsset = firstAvatarUri
                )
                latestSnippet = textContent.ifEmpty { "🎙️ ボイスメッセージ" }

                audioItems += GalleryAudioItem(
                    id = "${roomId}_aud_${msgId}_$aIdx",
                    fileName = textContent.ifEmpty { "${senderName} ボイス ($dateLabel)" },
                    badgeLabel = voiceBadgeLabel,
                    durationLabel = "VOICE",
                    subMetaLabel = "$senderName • $dateLabel",
                    audioAsset = audioUri,
                    iconStyle = AudioCardIconStyle.MIC_SECONDARY,
                    waveformHeights = waveform,
                    trackId = trackId,
                    dateLabel = dateLabel,
                    roomId = roomId,
                    roomTitle = senderName
                )
            }

            // Fallback for text-only messages
            if (!itemEmitted && textContent.isNotEmpty()) {
                textCount++
                messages += TimelineMessage.TextBubble(
                    id = "${roomId}_msg_${msgId}_${ts}",
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timeLabel,
                    isOutgoing = false,
                    text = textContent,
                    dateLabel = dateLabel,
                    senderAvatarAsset = firstAvatarUri
                )
                latestSnippet = textContent.replace('\n', ' ')
            }
        }

        // 2. Process general files (grouped by stem, sorted by lastModified ascending)
        val generalGrouped = generalItems
            .groupBy { it.stem }
            .entries
            .sortedWith(
                compareBy<Map.Entry<String, List<DocEntry>>> { entry ->
                    entry.value.minOfOrNull { it.lastModified } ?: 0L
                }.thenBy { it.key }
            )

        val dateFormat = SimpleDateFormat("yyyy年M月d日", Locale.JAPAN)
        val timeFormat = SimpleDateFormat("HH:mm", Locale.JAPAN)
        val roomDateFormat = SimpleDateFormat("MM/dd", Locale.JAPAN)

        for ((stem, entries) in generalGrouped) {
            val txtEntry = entries.firstOrNull { it.extension in TEXT_EXTENSIONS }
            val caption = txtEntry?.let { textMap[it.docId] }.orEmpty()

            val photoEntries = entries.filter { it.extension in IMAGE_EXTENSIONS }
            val videoEntries = entries.filter { it.extension in VIDEO_EXTENSIONS }
            val audioEntries = entries.filter { it.extension in AUDIO_EXTENSIONS }

            val primaryEntry = entries.firstOrNull { it.extension !in TEXT_EXTENSIONS } ?: entries.first()
            val timestampMs = primaryEntry.lastModified.takeIf { it > 0L } ?: System.currentTimeMillis()
            val dateObj = Date(timestampMs)
            val dateLabel = dateFormat.format(dateObj)
            val timeLabel = timeFormat.format(dateObj)
            latestRoomTimestamp = roomDateFormat.format(dateObj)

            var genEmitted = false

            // Photos in general group
            if (photoEntries.isNotEmpty()) {
                genEmitted = true
                photoCount += photoEntries.size
                val photos = photoEntries.map { pEntry ->
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, pEntry.docId).toString()
                    CollagePhoto(
                        assetPath = docUri,
                        badge = pEntry.extension.uppercase(Locale.ROOT),
                        caption = caption.ifEmpty { pEntry.displayName }
                    )
                }
                val totalBytes = photoEntries.sumOf { it.sizeBytes }
                val summary = if (photos.size == 1) photoEntries.first().displayName else "${photos.size}枚の写真"
                messages += TimelineMessage.PhotoCollageBubble(
                    id = "${roomId}_gen_${stem.hashCode()}_photo",
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timeLabel,
                    isOutgoing = false,
                    photos = photos,
                    summaryLabel = summary,
                    sizeLabel = "• ${formatFileSize(totalBytes)}",
                    captionText = caption.takeIf { it.isNotEmpty() },
                    dateLabel = dateLabel,
                    senderAvatarAsset = firstAvatarUri
                )
                latestSnippet = caption.ifEmpty { "📷 $summary" }

                photoEntries.forEachIndexed { pIdx, pEntry ->
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, pEntry.docId).toString()
                    galleryItems += GalleryGridItem(
                        id = "${roomId}_gengal_${stem.hashCode()}_$pIdx",
                        imageAsset = docUri,
                        title = pEntry.displayName,
                        isVideo = false,
                        qualityBadge = pEntry.extension.uppercase(Locale.ROOT),
                        dateLabel = dateLabel
                    )
                }
            }

            // Videos in general group
            videoEntries.forEachIndexed { vIdx, vEntry ->
                genEmitted = true
                videoCount++
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, vEntry.docId).toString()
                val thumbAsset = "video#$docUri"
                val trackId = "${roomId}_gentrack_${stem.hashCode()}_$vIdx"
                val track = PlayerTrack(
                    id = trackId,
                    title = caption.ifEmpty { vEntry.displayName },
                    artist = senderName,
                    artistRole = candidate.parentTag ?: "Device Folder",
                    artworkAsset = thumbAsset,
                    audioAsset = docUri,
                    videoUri = docUri,
                    qualityOverlayBadge = vEntry.extension.uppercase(Locale.ROOT),
                    tags = listOf(vEntry.extension.uppercase(Locale.ROOT), senderName),
                    totalSeconds = 30,
                    initialPositionSeconds = 0,
                    linkedChat = LinkedChatExcerpt(
                        roomId = roomId,
                        senderName = senderName,
                        avatarAsset = firstAvatarUri ?: "",
                        timestamp = "$dateLabel $timeLabel",
                        excerpt = caption.ifEmpty { vEntry.displayName }
                    ),
                    transcript = buildStructuredTranscript(
                        rawText = caption,
                        senderName = senderName,
                        mediaLabel = vEntry.displayName,
                        dateTimeLabel = "$dateLabel $timeLabel",
                        totalSeconds = 30
                    )
                )
                tracks += track

                messages += TimelineMessage.VideoCardBubble(
                    id = "${roomId}_gen_${stem.hashCode()}_v$vIdx",
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timeLabel,
                    isOutgoing = false,
                    thumbnailAsset = thumbAsset,
                    qualityBadge = vEntry.extension.uppercase(Locale.ROOT),
                    durationLabel = "VIDEO",
                    fileName = vEntry.displayName,
                    fileMeta = formatFileSize(vEntry.sizeBytes),
                    progress = 0f,
                    trackId = trackId,
                    videoUri = docUri,
                    captionText = caption.takeIf { it.isNotEmpty() },
                    dateLabel = dateLabel,
                    senderAvatarAsset = firstAvatarUri
                )
                latestSnippet = caption.ifEmpty { "🎬 ${vEntry.displayName}" }

                galleryItems += GalleryGridItem(
                    id = "${roomId}_gengal_${stem.hashCode()}_v$vIdx",
                    imageAsset = thumbAsset,
                    title = caption.ifEmpty { vEntry.displayName },
                    isVideo = true,
                    durationLabel = vEntry.extension.uppercase(Locale.ROOT),
                    qualityBadge = "HD",
                    trackId = trackId,
                    dateLabel = dateLabel
                )
            }

            // Audio in general group
            audioEntries.forEachIndexed { aIdx, aEntry ->
                genEmitted = true
                audioCount++
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, aEntry.docId).toString()
                val trackId = "${roomId}_gentrack_${stem.hashCode()}_$aIdx"
                val waveform = deterministicWaveform((stem + "_$aIdx").hashCode())
                val track = PlayerTrack(
                    id = trackId,
                    title = caption.ifEmpty { aEntry.displayName },
                    artist = senderName,
                    artistRole = candidate.parentTag ?: "Audio File",
                    artworkAsset = firstAvatarUri ?: "",
                    audioAsset = docUri,
                    qualityOverlayBadge = aEntry.extension.uppercase(Locale.ROOT),
                    tags = listOf(aEntry.extension.uppercase(Locale.ROOT), senderName),
                    totalSeconds = 30,
                    initialPositionSeconds = 0,
                    linkedChat = LinkedChatExcerpt(
                        roomId = roomId,
                        senderName = senderName,
                        avatarAsset = firstAvatarUri ?: "",
                        timestamp = "$dateLabel $timeLabel",
                        excerpt = caption.ifEmpty { aEntry.displayName }
                    ),
                    transcript = buildStructuredTranscript(
                        rawText = caption,
                        senderName = senderName,
                        mediaLabel = aEntry.displayName,
                        dateTimeLabel = "$dateLabel $timeLabel",
                        totalSeconds = 30
                    )
                )
                tracks += track

                messages += TimelineMessage.VoiceWaveformBubble(
                    id = "${roomId}_gen_${stem.hashCode()}_a$aIdx",
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timeLabel,
                    isOutgoing = false,
                    audioAsset = docUri,
                    elapsedLabel = "00:00",
                    durationLabel = aEntry.extension.uppercase(Locale.ROOT),
                    durationSeconds = 30,
                    initialProgress = 0f,
                    waveformHeights = waveform,
                    transcript = caption.ifEmpty { aEntry.displayName },
                    trackId = trackId,
                    dateLabel = dateLabel,
                    senderAvatarAsset = firstAvatarUri
                )
                latestSnippet = caption.ifEmpty { "🎵 ${aEntry.displayName}" }

                audioItems += GalleryAudioItem(
                    id = "${roomId}_aud_${stem.hashCode()}_$aIdx",
                    fileName = aEntry.displayName,
                    badgeLabel = aEntry.extension.uppercase(Locale.ROOT),
                    durationLabel = "AUDIO",
                    subMetaLabel = "$senderName • $dateLabel",
                    audioAsset = docUri,
                    iconStyle = AudioCardIconStyle.MUSIC_PRIMARY,
                    waveformHeights = waveform,
                    trackId = trackId,
                    dateLabel = dateLabel
                )
            }

            // Text only in general group
            if (!genEmitted && caption.isNotEmpty()) {
                textCount++
                messages += TimelineMessage.TextBubble(
                    id = "${roomId}_gen_${stem.hashCode()}",
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timeLabel,
                    isOutgoing = false,
                    text = caption,
                    dateLabel = dateLabel,
                    senderAvatarAsset = firstAvatarUri
                )
                latestSnippet = caption.replace('\n', ' ')
            }
        }

        if (messages.isEmpty()) return@coroutineScope null

        val badges = buildList {
            if (photoCount > 0) {
                add(RoomBadge("写真 ${photoCount}枚", BadgeStyle.PRIMARY_CONTAINER, BadgeIconType.IMAGE))
            }
            if (videoCount > 0) {
                add(RoomBadge("動画 ${videoCount}本", BadgeStyle.SURFACE_HIGH, BadgeIconType.VIDEOCAM))
            }
            if (audioCount > 0) {
                add(RoomBadge("音声 ${audioCount}件", BadgeStyle.SECONDARY_CONTAINER, BadgeIconType.MIC))
            }
            if (isEmpty() && textCount > 0) {
                add(RoomBadge("メッセージ ${textCount}件", BadgeStyle.SURFACE_HIGH, BadgeIconType.FOLDER))
            }
        }

        val avatarStyle = when {
            firstAvatarUri != null && secondAvatarUri != null -> RoomAvatarStyle.COMPOSITE_DUAL
            firstAvatarUri != null -> RoomAvatarStyle.PHOTO_THUMB
            audioCount > 0 -> RoomAvatarStyle.SOUND_WAVE
            else -> RoomAvatarStyle.CLOUD_LOCK
        }

        val room = ChatRoom(
            id = roomId,
            title = senderName,
            tagLabel = candidate.parentTag ?: "アーカイブ",
            timestamp = latestRoomTimestamp,
            snippet = latestSnippet,
            memberCount = 1,
            unreadCount = 0,
            hasMedia = (photoCount + videoCount) > 0,
            hasVoice = audioCount > 0,
            avatarStyle = avatarStyle,
            primaryAvatarAsset = firstAvatarUri,
            secondaryAvatarAsset = secondAvatarUri,
            badges = badges,
            trailingStatus = RoomTrailingStatus.DONE_ALL,
            isDeviceFolder = true,
            folderUri = treeUri.toString()
        )

        val spotlights = buildList {
            galleryItems.takeLast(2).reversed().forEachIndexed { idx, item ->
                add(
                    SpotlightItem(
                        id = "${roomId}_spot_${idx}_${item.id}",
                        title = item.title,
                        categoryLabel = senderName,
                        metaLabel = latestRoomTimestamp,
                        durationLabel = if (item.isVideo) "VIDEO" else null,
                        qualityBadge = item.qualityBadge,
                        countBadge = if (!item.isVideo) "Photo" else null,
                        imageAsset = item.imageAsset,
                        isAudioReel = false,
                        trackId = item.trackId
                    )
                )
            }
            audioItems.lastOrNull()?.let { aud ->
                add(
                    SpotlightItem(
                        id = "${roomId}_spotaud_${aud.id}",
                        title = aud.fileName,
                        categoryLabel = senderName,
                        metaLabel = aud.durationLabel,
                        isAudioReel = true,
                        trackId = aud.trackId
                    )
                )
            }
        }

        ImportedFolderRoom(
            room = room,
            messages = messages,
            tracks = tracks,
            spotlights = spotlights,
            galleryItems = galleryItems,
            audioItems = audioItems
        )
    }

    private fun queryChildDocuments(
        resolver: ContentResolver,
        treeUri: Uri,
        parentDocId: String
    ): List<DocEntry> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE
        )
        val result = mutableListOf<DocEntry>()
        runCatching {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else ""
                    val lastMod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    if (!docId.isNullOrEmpty() && !name.isNullOrEmpty()) {
                        result += DocEntry(
                            docId = docId,
                            displayName = name,
                            mimeType = mime.orEmpty(),
                            lastModified = lastMod,
                            sizeBytes = size
                        )
                    }
                }
            }
        }
        return result
    }

    private fun queryDisplayName(
        resolver: ContentResolver,
        treeUri: Uri,
        docId: String
    ): String? {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        return runCatching {
            resolver.query(docUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private fun extractFolderNameFromDocId(docId: String): String {
        val afterColon = docId.substringAfterLast(':', docId)
        return afterColon.trimEnd('/').substringAfterLast('/').ifEmpty { "デバイスフォルダー" }
    }

    private fun readTextFast(
        resolver: ContentResolver,
        treeUri: Uri,
        docId: String
    ): String {
        // Fast path if mapped to primary external storage and readable directly
        if (docId.startsWith("primary:")) {
            val relPath = docId.removePrefix("primary:")
            val directFile = File("/storage/emulated/0", relPath)
            if (directFile.isFile && directFile.canRead()) {
                runCatching {
                    val maxBytes = 16384
                    val buffer = ByteArray(maxBytes)
                    val read = directFile.inputStream().use { it.read(buffer) }
                    return if (read > 0) String(buffer, 0, read, StandardCharsets.UTF_8) else ""
                }
            }
        }
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        return runCatching {
            resolver.openInputStream(docUri)?.use { stream ->
                val maxBytes = 16384
                val buffer = ByteArray(maxBytes)
                val read = stream.read(buffer)
                if (read > 0) String(buffer, 0, read, StandardCharsets.UTF_8) else ""
            }.orEmpty()
        }.getOrDefault("")
    }

    private fun formatColmsgDateLabel(ts: String): String =
        ArchiveTimestampFormatter.formatDateLabel(ts)

    private fun formatColmsgTimeLabel(ts: String): String =
        ArchiveTimestampFormatter.formatTimeLabel(ts)

    private fun formatColmsgRoomDate(ts: String): String =
        ArchiveTimestampFormatter.formatRoomDate(ts)

    private fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "120 KB"
        val kb = bytes / 1024.0
        return if (kb < 1024.0) {
            String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
        } else {
            String.format(Locale.US, "%.1f MB", kb / 1024.0)
        }
    }

    private fun deterministicWaveform(seed: Int): List<Float> {
        val base = listOf(0.28f, 0.52f, 0.85f, 0.96f, 0.64f, 0.40f, 0.78f, 0.90f, 0.55f, 0.35f, 0.72f, 0.60f, 0.44f, 0.30f)
        val shift = abs(seed) % base.size
        return base.indices.map { i -> base[(i + shift) % base.size] }
    }

    private val TIMESTAMP_LINE_REGEX = Regex("""^\[?(\d{1,2}):(\d{2})]?\s*(.+)$""")

    fun buildStructuredTranscript(
        rawText: String,
        senderName: String,
        mediaLabel: String,
        dateTimeLabel: String,
        totalSeconds: Int
    ): List<TranscriptPhrase> {
        val safeTotal = totalSeconds.coerceAtLeast(6)
        val trimmed = rawText.trim()
        if (trimmed.isNotEmpty()) {
            val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
            // Check if lines have explicit mm:ss timestamps
            val explicitPhrases = lines.mapNotNull { line ->
                val match = TIMESTAMP_LINE_REGEX.matchEntire(line)
                if (match != null) {
                    val mins = match.groupValues[1].toIntOrNull() ?: 0
                    val secs = match.groupValues[2].toIntOrNull() ?: 0
                    val totalSec = mins * 60 + secs
                    val label = String.format(Locale.US, "%02d:%02d", mins, secs)
                    TranscriptPhrase(totalSec, label, match.groupValues[3])
                } else {
                    null
                }
            }
            if (explicitPhrases.isNotEmpty()) {
                return explicitPhrases.sortedBy { it.timestampSeconds }
            }

            // Otherwise split into natural sentences / clauses and distribute across totalSeconds
            val segments = trimmed
                .split(Regex("""(?<=[。！？!?\n])\s*"""))
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            if (segments.size >= 2) {
                val step = (safeTotal.toFloat() / segments.size.toFloat()).coerceAtLeast(2f)
                return segments.mapIndexed { idx, seg ->
                    val sec = ((idx * step).toInt()).coerceIn(0, safeTotal - 1)
                    val label = String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60)
                    TranscriptPhrase(sec, label, seg)
                }
            } else {
                val midSec = (safeTotal / 2).coerceAtLeast(3)
                val midLabel = String.format(Locale.US, "%02d:%02d", midSec / 60, midSec % 60)
                return listOf(
                    TranscriptPhrase(0, "00:00", trimmed),
                    TranscriptPhrase(midSec, midLabel, "（${senderName} • $mediaLabel 音声トラック再生区間）")
                )
            }
        }

        val sec1 = (safeTotal / 3).coerceAtLeast(2)
        val sec2 = ((safeTotal * 2) / 3).coerceAtLeast(sec1 + 2)
        val label1 = String.format(Locale.US, "%02d:%02d", sec1 / 60, sec1 % 60)
        val label2 = String.format(Locale.US, "%02d:%02d", sec2 / 60, sec2 % 60)
        return listOf(
            TranscriptPhrase(0, "00:00", "${senderName}のメディア再生開始 ($dateTimeLabel)"),
            TranscriptPhrase(sec1, label1, "メイン音声セクション ($mediaLabel)"),
            TranscriptPhrase(sec2, label2, "後半パート・エンディング区間")
        )
    }
}
