package com.mediawave.viewer.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Imports .zip archive files picked via Android's standard Document Picker (ACTION_OPEN_DOCUMENT),
 * which natively supports both local storage and Google Drive without OAuth/API credentials.
 *
 * Includes strict Zip Slip path traversal protection and decompression size/entry limits.
 */
object ZipArchiveImporter {

    const val ZIP_DIR_URI_PREFIX = "zipdir://"
    private const val ARCHIVES_ROOT_DIR = "zip_archives"
    private const val MAX_EXTRACTED_BYTES = 2L * 1024L * 1024L * 1024L // 2 GB safety cap
    private const val MAX_ENTRY_COUNT = 50_000

    private val COLMSG_REGEX = Regex("""^(\d+)_(\d+)_(\d{14})\.([A-Za-z0-9]+)$""")
    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic")
    private val VIDEO_EXTENSIONS = setOf("mp4", "mov", "mkv", "webm", "m4v", "3gp")
    private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus")
    private val TEXT_EXTENSIONS = setOf("txt", "md", "log")
    private val SUPPORTED_EXTENSIONS = IMAGE_EXTENSIONS + VIDEO_EXTENSIONS + AUDIO_EXTENSIONS + TEXT_EXTENSIONS

    private data class LocalFileEntry(
        val file: File,
        val displayName: String,
        val extension: String,
        val stem: String,
        val lastModified: Long,
        val sizeBytes: Long
    )

    private data class LocalRoomCandidate(
        val folder: File,
        val folderName: String,
        val parentTag: String?,
        val files: List<LocalFileEntry>
    )

    fun isZipDirUri(uri: String?): Boolean =
        uri != null && uri.startsWith(ZIP_DIR_URI_PREFIX)

    fun extractDirPathFromUri(uri: String): String? =
        if (isZipDirUri(uri)) uri.removePrefix(ZIP_DIR_URI_PREFIX).takeIf { it.isNotBlank() } else null

    fun isOwnedExtractedDir(context: Context, dirPath: String?): Boolean {
        if (dirPath.isNullOrBlank()) return false
        return runCatching {
            val archivesRoot = File(context.applicationContext.filesDir, ARCHIVES_ROOT_DIR)
            val rootCanonical = archivesRoot.canonicalPath
            val targetCanonical = File(dirPath).canonicalPath
            targetCanonical.startsWith("$rootCanonical${File.separator}")
        }.getOrDefault(false)
    }

    fun deleteExtractedDirectoryIfOwned(context: Context, zipDirUri: String) {
        val dirPath = extractDirPathFromUri(zipDirUri) ?: return
        runCatching {
            if (isOwnedExtractedDir(context, dirPath)) {
                val target = File(dirPath)
                if (target.exists()) target.deleteRecursively()
            }
        }
    }

    suspend fun importZipUri(
        context: Context,
        zipUri: Uri,
        onProgress: ((String) -> Unit)? = null
    ): List<ImportedFolderRoom> = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, zipUri)
        val archiveStem = displayName.substringBeforeLast('.').trim().ifEmpty { "ZIPアーカイブ" }
        val safeFolderKey = "zip_${abs(displayName.hashCode())}_${System.currentTimeMillis()}"

        val archivesRoot = File(context.applicationContext.filesDir, ARCHIVES_ROOT_DIR).apply { mkdirs() }
        // Clean up any orphaned .tmp extraction directories left by previous interrupted imports
        archivesRoot.listFiles()?.forEach { child ->
            if (child.isDirectory && child.name.endsWith(".tmp")) {
                runCatching { child.deleteRecursively() }
            }
        }
        val tempDir = File(archivesRoot, "${safeFolderKey}.tmp").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val finalDir = File(archivesRoot, safeFolderKey)

        onProgress?.invoke("「$displayName」を展開しています...")
        val extractedOk = runCatching {
            context.contentResolver.openInputStream(zipUri)?.use { rawStream ->
                extractZipSafely(
                    inputStream = rawStream,
                    destDir = tempDir,
                    onEntryExtracted = { count ->
                        if (count % 100 == 0) {
                            onProgress?.invoke("「$displayName」を展開中... (${count}ファイル)")
                        }
                    }
                )
            } ?: false
        }.getOrDefault(false)

        if (!extractedOk) {
            runCatching { tempDir.deleteRecursively() }
            return@withContext emptyList()
        }

        if (!tempDir.renameTo(finalDir)) {
            runCatching {
                tempDir.copyRecursively(finalDir, overwrite = true)
                tempDir.deleteRecursively()
            }
        }

        onProgress?.invoke("展開したアーカイブを整理しています...")
        val rooms = scanExtractedDirectory(
            extractRoot = finalDir,
            archiveDisplayStem = archiveStem
        )
        if (rooms.isEmpty()) {
            runCatching { finalDir.deleteRecursively() }
        }
        rooms
    }

    /**
     * Safely extracts [inputStream] into [destDir] with Zip Slip canonical path checks,
     * macOS metadata filtering, and total byte/entry caps.
     */
    internal fun extractZipSafely(
        inputStream: InputStream,
        destDir: File,
        maxTotalBytes: Long = MAX_EXTRACTED_BYTES,
        maxEntries: Int = MAX_ENTRY_COUNT,
        onEntryExtracted: ((Int) -> Unit)? = null
    ): Boolean {
        destDir.mkdirs()
        val destCanonical = destDir.canonicalPath
        var totalBytes = 0L
        var entryCount = 0
        val buffer = ByteArray(32 * 1024)

        ZipInputStream(BufferedInputStream(inputStream)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val rawName = entry.name ?: continue
                if (rawName.contains('\u0000')) {
                    zis.closeEntry()
                    continue
                }
                val normalized = rawName.replace('\\', '/').trimStart('/')
                val segments = normalized.split('/')
                if (normalized.isEmpty() ||
                    segments.any { it == ".." } ||
                    normalized.startsWith("__MACOSX/") ||
                    normalized.contains("/__MACOSX/") ||
                    normalized.endsWith("/.DS_Store") ||
                    normalized == ".DS_Store" ||
                    normalized.substringAfterLast('/').startsWith("._")
                ) {
                    zis.closeEntry()
                    continue
                }

                entryCount++
                if (entryCount > maxEntries) {
                    zis.closeEntry()
                    return false
                }

                val outFile = File(destDir, normalized)
                val outCanonical = outFile.canonicalPath
                // Strict Zip Slip boundary verification (file entries must be strictly inside destDir)
                val isInsideBoundary = if (entry.isDirectory) {
                    outCanonical == destCanonical || outCanonical.startsWith("$destCanonical${File.separator}")
                } else {
                    outCanonical.startsWith("$destCanonical${File.separator}")
                }
                if (!isInsideBoundary) {
                    zis.closeEntry()
                    continue
                }

                if (entry.isDirectory) {
                    outFile.mkdirs()
                } else {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { fos ->
                        while (true) {
                            val read = zis.read(buffer)
                            if (read <= 0) break
                            totalBytes += read
                            if (totalBytes > maxTotalBytes) {
                                return false
                            }
                            fos.write(buffer, 0, read)
                        }
                    }
                    if (entry.time > 0L) {
                        runCatching { outFile.setLastModified(entry.time) }
                    }
                    onEntryExtracted?.invoke(entryCount)
                }
                zis.closeEntry()
            }
        }
        return entryCount > 0
    }

    fun scanExtractedDirectory(
        extractRoot: File,
        archiveDisplayStem: String? = null
    ): List<ImportedFolderRoom> {
        if (!extractRoot.isDirectory) return emptyList()
        val zipDirUri = "$ZIP_DIR_URI_PREFIX${extractRoot.absolutePath}"
        val fallbackName = archiveDisplayStem?.takeIf { it.isNotBlank() } ?: extractRoot.name

        val candidates = mutableListOf<LocalRoomCandidate>()
        collectRoomCandidates(
            dir = extractRoot,
            displayNameOverride = fallbackName,
            parentTag = null,
            depth = 0,
            maxDepth = 3,
            out = candidates
        )

        return candidates.mapNotNull { candidate ->
            buildRoomFromCandidate(candidate, zipDirUri)
        }
    }

    private fun collectRoomCandidates(
        dir: File,
        displayNameOverride: String?,
        parentTag: String?,
        depth: Int,
        maxDepth: Int,
        out: MutableList<LocalRoomCandidate>
    ) {
        val children = dir.listFiles()?.filter { !it.name.startsWith(".") } ?: return
        val supportedFiles = children
            .filter { it.isFile }
            .mapNotNull { f ->
                val ext = f.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                if (ext !in SUPPORTED_EXTENSIONS) return@mapNotNull null
                LocalFileEntry(
                    file = f,
                    displayName = f.name,
                    extension = ext,
                    stem = f.name.substringBeforeLast('.'),
                    lastModified = f.lastModified(),
                    sizeBytes = f.length()
                )
            }

        val subDirs = children
            .filter { it.isDirectory && it.name != "__MACOSX" }
            .sortedBy { it.name.lowercase(Locale.ROOT) }

        if (supportedFiles.isNotEmpty()) {
            out += LocalRoomCandidate(
                folder = dir,
                folderName = displayNameOverride ?: dir.name,
                parentTag = parentTag,
                files = supportedFiles
            )
        }

        if (depth < maxDepth && subDirs.isNotEmpty()) {
            val nextParentTag = when {
                depth == 0 && subDirs.size == 1 && supportedFiles.isEmpty() -> null
                else -> displayNameOverride ?: dir.name
            }
            for (sub in subDirs) {
                collectRoomCandidates(
                    dir = sub,
                    displayNameOverride = null,
                    parentTag = nextParentTag,
                    depth = depth + 1,
                    maxDepth = maxDepth,
                    out = out
                )
            }
        }
    }

    private fun buildRoomFromCandidate(
        candidate: LocalRoomCandidate,
        zipDirUri: String
    ): ImportedFolderRoom? {
        val roomId = "zip_${abs(zipDirUri.hashCode())}_${abs(candidate.folder.absolutePath.hashCode())}"
        val senderName = candidate.folderName.ifBlank { "ZIPアーカイブ" }
        val senderInitials = senderName.take(2).ifEmpty { "ZA" }

        val imageFiles = candidate.files.filter { it.extension in IMAGE_EXTENSIONS }
        val firstAvatarUri = imageFiles.lastOrNull()?.file?.absolutePath
        val secondAvatarUri = if (imageFiles.size >= 2) imageFiles[imageFiles.size - 2].file.absolutePath else null

        val messages = mutableListOf<TimelineMessage>()
        val tracks = mutableListOf<PlayerTrack>()
        val galleryItems = mutableListOf<GalleryGridItem>()
        val audioItems = mutableListOf<GalleryAudioItem>()

        var photoCount = 0
        var videoCount = 0
        var audioCount = 0
        var textCount = 0
        var latestSnippet = "アーカイブを読み込みました"
        var latestRoomTimestamp = "ZIP"

        data class ColmsgParsed(
            val msgId: String,
            val typeCode: Int,
            val timestampStr: String,
            val entry: LocalFileEntry
        )

        val colmsgItems = mutableListOf<ColmsgParsed>()
        val generalItems = mutableListOf<LocalFileEntry>()

        for (entry in candidate.files) {
            val match = COLMSG_REGEX.matchEntire(entry.displayName)
            if (match != null) {
                colmsgItems += ColmsgParsed(
                    msgId = match.groupValues[1],
                    typeCode = match.groupValues[2].toIntOrNull() ?: 0,
                    timestampStr = match.groupValues[3],
                    entry = entry
                )
            } else {
                generalItems += entry
            }
        }

        // 1. colmsg grouped items (chronological by UTC timestampStr)
        val colmsgGrouped = colmsgItems
            .groupBy { it.msgId }
            .entries
            .sortedWith(
                compareBy<Map.Entry<String, List<ColmsgParsed>>> {
                    it.value.minOfOrNull { item -> item.timestampStr } ?: ""
                }.thenBy { it.key.toLongOrNull() ?: Long.MAX_VALUE }
            )

        for ((msgId, group) in colmsgGrouped) {
            val primaryTs = group.minOfOrNull { it.timestampStr } ?: ""
            val dateLabel = ArchiveTimestampFormatter.formatDateLabel(primaryTs)
            val timeLabel = ArchiveTimestampFormatter.formatTimeLabel(primaryTs)
            latestRoomTimestamp = ArchiveTimestampFormatter.formatRoomDate(primaryTs)

            val txtItem = group.firstOrNull { it.entry.extension in TEXT_EXTENSIONS }
            val textContent = txtItem?.let { readLocalText(it.entry.file) }.orEmpty()

            val photoEntries = group.filter { it.entry.extension in IMAGE_EXTENSIONS && it.typeCode != 3 }
            val audioEntries = group.filter {
                it.typeCode == 3 || it.entry.extension in AUDIO_EXTENSIONS
            }
            val videoEntries = group.filter {
                it.typeCode != 3 && it.entry.extension in VIDEO_EXTENSIONS
            }

            var itemEmitted = false

            if (photoEntries.isNotEmpty()) {
                itemEmitted = true
                photoCount += photoEntries.size
                val photos = photoEntries.map { pItem ->
                    CollagePhoto(
                        assetPath = pItem.entry.file.absolutePath,
                        badge = pItem.entry.extension.uppercase(Locale.ROOT),
                        caption = textContent.ifEmpty { "$senderName ($dateLabel $timeLabel)" }
                    )
                }
                val totalBytes = photoEntries.sumOf { it.entry.sizeBytes }
                val summary = if (photos.size == 1) "写真 1枚 ($dateLabel)" else "写真 ${photos.size}枚 ($dateLabel)"
                messages += TimelineMessage.PhotoCollageBubble(
                    id = "${roomId}_msg_${msgId}_photo",
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timeLabel,
                    isOutgoing = false,
                    photos = photos,
                    summaryLabel = summary,
                    sizeLabel = "• ${formatFileSize(totalBytes)}",
                    captionText = textContent.takeIf { it.isNotEmpty() },
                    dateLabel = dateLabel,
                    senderAvatarAsset = firstAvatarUri
                )
                latestSnippet = textContent.ifEmpty { "📷 $summary" }

                photoEntries.forEachIndexed { pIdx, pItem ->
                    galleryItems += GalleryGridItem(
                        id = "${roomId}_gal_${msgId}_$pIdx",
                        imageAsset = pItem.entry.file.absolutePath,
                        title = textContent.ifEmpty { "$senderName ($dateLabel)" },
                        isVideo = false,
                        qualityBadge = pItem.entry.extension.uppercase(Locale.ROOT),
                        dateLabel = dateLabel,
                        roomId = roomId,
                        roomTitle = senderName
                    )
                }
            }

            videoEntries.forEachIndexed { vIdx, vItem ->
                itemEmitted = true
                videoCount++
                val filePath = vItem.entry.file.absolutePath
                val thumbAsset = "video#$filePath"
                val trackId = "${roomId}_track_${msgId}_v$vIdx"
                val title = textContent.ifEmpty { "$senderName 動画 ($dateLabel $timeLabel)" }
                tracks += PlayerTrack(
                    id = trackId,
                    title = title,
                    artist = senderName,
                    artistRole = candidate.parentTag ?: "アーカイブ",
                    artworkAsset = thumbAsset,
                    audioAsset = filePath,
                    videoUri = filePath,
                    qualityOverlayBadge = vItem.entry.extension.uppercase(Locale.ROOT),
                    tags = listOf(vItem.entry.extension.uppercase(Locale.ROOT), senderName),
                    totalSeconds = 30,
                    initialPositionSeconds = 0,
                    linkedChat = LinkedChatExcerpt(
                        roomId = roomId,
                        senderName = senderName,
                        avatarAsset = firstAvatarUri ?: "",
                        timestamp = "$dateLabel $timeLabel",
                        excerpt = textContent.ifEmpty { title }
                    ),
                    transcript = emptyList()
                )
                messages += TimelineMessage.VideoCardBubble(
                    id = "${roomId}_msg_${msgId}_v$vIdx",
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timeLabel,
                    isOutgoing = false,
                    thumbnailAsset = thumbAsset,
                    qualityBadge = vItem.entry.extension.uppercase(Locale.ROOT),
                    durationLabel = "VIDEO",
                    fileName = vItem.entry.displayName,
                    fileMeta = "${formatFileSize(vItem.entry.sizeBytes)} • $dateLabel",
                    progress = 0f,
                    trackId = trackId,
                    videoUri = filePath,
                    captionText = textContent.takeIf { it.isNotEmpty() },
                    dateLabel = dateLabel,
                    senderAvatarAsset = firstAvatarUri
                )
                latestSnippet = textContent.ifEmpty { "🎬 動画メッセージ ($dateLabel)" }
                galleryItems += GalleryGridItem(
                    id = "${roomId}_gal_${msgId}_v$vIdx",
                    imageAsset = thumbAsset,
                    title = title,
                    isVideo = true,
                    durationLabel = vItem.entry.extension.uppercase(Locale.ROOT),
                    qualityBadge = "HD",
                    trackId = trackId,
                    dateLabel = dateLabel,
                    roomId = roomId,
                    roomTitle = senderName
                )
            }

            audioEntries.forEachIndexed { aIdx, aItem ->
                itemEmitted = true
                audioCount++
                val filePath = aItem.entry.file.absolutePath
                val trackId = "${roomId}_track_${msgId}_a$aIdx"
                val title = textContent.ifEmpty { "$senderName ボイスメッセージ ($dateLabel $timeLabel)" }
                val waveform = deterministicWaveform(msgId.hashCode() + aIdx)
                tracks += PlayerTrack(
                    id = trackId,
                    title = title,
                    artist = senderName,
                    artistRole = candidate.parentTag ?: "アーカイブ",
                    artworkAsset = firstAvatarUri ?: "",
                    audioAsset = filePath,
                    videoUri = null,
                    qualityOverlayBadge = "VOICE",
                    tags = listOf("VOICE", senderName),
                    totalSeconds = 30,
                    initialPositionSeconds = 0,
                    linkedChat = LinkedChatExcerpt(
                        roomId = roomId,
                        senderName = senderName,
                        avatarAsset = firstAvatarUri ?: "",
                        timestamp = "$dateLabel $timeLabel",
                        excerpt = textContent.ifEmpty { "「ボイスメッセージ ($dateLabel $timeLabel)」" }
                    ),
                    transcript = emptyList()
                )
                messages += TimelineMessage.VoiceWaveformBubble(
                    id = "${roomId}_msg_${msgId}_a$aIdx",
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timeLabel,
                    isOutgoing = false,
                    audioAsset = filePath,
                    elapsedLabel = "0:00",
                    durationLabel = "VOICE",
                    durationSeconds = 30,
                    initialProgress = 0f,
                    waveformHeights = waveform,
                    transcript = textContent.ifEmpty { "「${senderName}からのボイスメッセージ（$dateLabel $timeLabel）」" },
                    trackId = trackId,
                    dateLabel = dateLabel,
                    senderAvatarAsset = firstAvatarUri
                )
                latestSnippet = textContent.ifEmpty { "📞 ボイスメッセージ ($dateLabel)" }
                audioItems += GalleryAudioItem(
                    id = "${roomId}_aud_${msgId}_$aIdx",
                    fileName = textContent.ifEmpty { "$senderName ボイス ($dateLabel)" },
                    badgeLabel = "VOICE",
                    durationLabel = "VOICE",
                    subMetaLabel = "$senderName • $dateLabel",
                    audioAsset = filePath,
                    iconStyle = AudioCardIconStyle.MIC_SECONDARY,
                    waveformHeights = waveform,
                    trackId = trackId,
                    dateLabel = dateLabel,
                    roomId = roomId,
                    roomTitle = senderName
                )
            }

            if (!itemEmitted && textContent.isNotEmpty()) {
                textCount++
                messages += TimelineMessage.TextBubble(
                    id = "${roomId}_msg_$msgId",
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

        // 2. General (non-colmsg) files grouped by stem
        val generalGrouped = generalItems
            .groupBy { it.stem }
            .entries
            .sortedWith(
                compareBy<Map.Entry<String, List<LocalFileEntry>>> { entry ->
                    entry.value.minOfOrNull { it.lastModified } ?: 0L
                }.thenBy { it.key }
            )

        val dateFormat = SimpleDateFormat("yyyy年M月d日", Locale.JAPAN)
        val timeFormat = SimpleDateFormat("HH:mm", Locale.JAPAN)
        val roomDateFormat = SimpleDateFormat("yyyy/MM/dd", Locale.JAPAN)

        for ((stem, entries) in generalGrouped) {
            val txtEntry = entries.firstOrNull { it.extension in TEXT_EXTENSIONS }
            val caption = txtEntry?.let { readLocalText(it.file) }.orEmpty()
            val photoEntries = entries.filter { it.extension in IMAGE_EXTENSIONS }
            val videoEntries = entries.filter { it.extension in VIDEO_EXTENSIONS }
            val audioEntries = entries.filter { it.extension in AUDIO_EXTENSIONS }
            val primary = entries.firstOrNull { it.extension !in TEXT_EXTENSIONS } ?: entries.first()
            val dateObj = Date(primary.lastModified.takeIf { it > 0L } ?: System.currentTimeMillis())
            val dateLabel = dateFormat.format(dateObj)
            val timeLabel = timeFormat.format(dateObj)
            latestRoomTimestamp = roomDateFormat.format(dateObj)

            var genEmitted = false
            if (photoEntries.isNotEmpty()) {
                genEmitted = true
                photoCount += photoEntries.size
                val photos = photoEntries.map {
                    CollagePhoto(it.file.absolutePath, it.extension.uppercase(Locale.ROOT), caption.ifEmpty { it.displayName })
                }
                messages += TimelineMessage.PhotoCollageBubble(
                    id = "${roomId}_gen_${stem.hashCode()}_photo",
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timeLabel,
                    isOutgoing = false,
                    photos = photos,
                    summaryLabel = if (photos.size == 1) primary.displayName else "${photos.size}枚の写真",
                    sizeLabel = "• ${formatFileSize(photoEntries.sumOf { it.sizeBytes })}",
                    captionText = caption.takeIf { it.isNotEmpty() },
                    dateLabel = dateLabel,
                    senderAvatarAsset = firstAvatarUri
                )
                photoEntries.forEachIndexed { idx, p ->
                    galleryItems += GalleryGridItem(
                        id = "${roomId}_gengal_${stem.hashCode()}_$idx",
                        imageAsset = p.file.absolutePath,
                        title = caption.ifEmpty { p.displayName },
                        isVideo = false,
                        qualityBadge = p.extension.uppercase(Locale.ROOT),
                        dateLabel = dateLabel,
                        roomId = roomId,
                        roomTitle = senderName
                    )
                }
            }
            videoEntries.forEachIndexed { idx, v ->
                genEmitted = true
                videoCount++
                val path = v.file.absolutePath
                val thumb = "video#$path"
                val trackId = "${roomId}_gentrack_${stem.hashCode()}_v$idx"
                tracks += PlayerTrack(
                    id = trackId,
                    title = caption.ifEmpty { v.displayName },
                    artist = senderName,
                    artistRole = candidate.parentTag ?: "アーカイブ",
                    artworkAsset = thumb,
                    audioAsset = path,
                    videoUri = path,
                    qualityOverlayBadge = v.extension.uppercase(Locale.ROOT),
                    tags = listOf(v.extension.uppercase(Locale.ROOT)),
                    totalSeconds = 30,
                    initialPositionSeconds = 0,
                    linkedChat = LinkedChatExcerpt(roomId, senderName, firstAvatarUri ?: "", "$dateLabel $timeLabel", caption.ifEmpty { v.displayName }),
                    transcript = emptyList()
                )
                messages += TimelineMessage.VideoCardBubble(
                    id = "${roomId}_gen_${stem.hashCode()}_v$idx",
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timeLabel,
                    isOutgoing = false,
                    thumbnailAsset = thumb,
                    qualityBadge = v.extension.uppercase(Locale.ROOT),
                    durationLabel = "VIDEO",
                    fileName = v.displayName,
                    fileMeta = "${formatFileSize(v.sizeBytes)} • $dateLabel",
                    progress = 0f,
                    trackId = trackId,
                    videoUri = path,
                    captionText = caption.takeIf { it.isNotEmpty() },
                    dateLabel = dateLabel,
                    senderAvatarAsset = firstAvatarUri
                )
                galleryItems += GalleryGridItem(
                    id = "${roomId}_gengal_${stem.hashCode()}_v$idx",
                    imageAsset = thumb,
                    title = caption.ifEmpty { v.displayName },
                    isVideo = true,
                    durationLabel = v.extension.uppercase(Locale.ROOT),
                    qualityBadge = "HD",
                    trackId = trackId,
                    dateLabel = dateLabel,
                    roomId = roomId,
                    roomTitle = senderName
                )
            }
            audioEntries.forEachIndexed { idx, a ->
                genEmitted = true
                audioCount++
                val path = a.file.absolutePath
                val trackId = "${roomId}_gentrack_${stem.hashCode()}_a$idx"
                val waveform = deterministicWaveform(stem.hashCode() + idx)
                tracks += PlayerTrack(
                    id = trackId,
                    title = caption.ifEmpty { a.displayName },
                    artist = senderName,
                    artistRole = candidate.parentTag ?: "アーカイブ",
                    artworkAsset = firstAvatarUri ?: "",
                    audioAsset = path,
                    videoUri = null,
                    qualityOverlayBadge = "VOICE",
                    tags = listOf("VOICE"),
                    totalSeconds = 30,
                    initialPositionSeconds = 0,
                    linkedChat = LinkedChatExcerpt(roomId, senderName, firstAvatarUri ?: "", "$dateLabel $timeLabel", caption.ifEmpty { a.displayName }),
                    transcript = emptyList()
                )
                messages += TimelineMessage.VoiceWaveformBubble(
                    id = "${roomId}_gen_${stem.hashCode()}_a$idx",
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timeLabel,
                    isOutgoing = false,
                    audioAsset = path,
                    elapsedLabel = "0:00",
                    durationLabel = "VOICE",
                    durationSeconds = 30,
                    initialProgress = 0f,
                    waveformHeights = waveform,
                    transcript = caption.ifEmpty { a.displayName },
                    trackId = trackId,
                    dateLabel = dateLabel,
                    senderAvatarAsset = firstAvatarUri
                )
                audioItems += GalleryAudioItem(
                    id = "${roomId}_genaud_${stem.hashCode()}_$idx",
                    fileName = caption.ifEmpty { a.displayName },
                    badgeLabel = a.extension.uppercase(Locale.ROOT),
                    durationLabel = "VOICE",
                    subMetaLabel = "$senderName • $dateLabel",
                    audioAsset = path,
                    iconStyle = AudioCardIconStyle.MIC_SECONDARY,
                    waveformHeights = waveform,
                    trackId = trackId,
                    dateLabel = dateLabel,
                    roomId = roomId,
                    roomTitle = senderName
                )
            }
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

        if (messages.isEmpty()) return null

        val badges = buildList {
            if (photoCount > 0) add(RoomBadge("写真 ${photoCount}枚", BadgeStyle.PRIMARY_CONTAINER, BadgeIconType.IMAGE))
            if (videoCount > 0) add(RoomBadge("動画 ${videoCount}本", BadgeStyle.SURFACE_HIGH, BadgeIconType.VIDEOCAM))
            if (audioCount > 0) add(RoomBadge("音声 ${audioCount}件", BadgeStyle.SECONDARY_CONTAINER, BadgeIconType.MIC))
            if (isEmpty() && textCount > 0) add(RoomBadge("メッセージ ${textCount}件", BadgeStyle.SURFACE_HIGH, BadgeIconType.FOLDER))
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
            tagLabel = candidate.parentTag ?: "ZIPアーカイブ",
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
            folderUri = zipDirUri
        )

        return ImportedFolderRoom(
            room = room,
            messages = messages,
            tracks = tracks,
            spotlights = emptyList(),
            galleryItems = galleryItems,
            audioItems = audioItems
        )
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "archive.zip" } ?: "archive.zip"
    }

    private fun readLocalText(file: File): String {
        if (!file.isFile || file.length() > 2 * 1024 * 1024) return ""
        return runCatching {
            file.readText(StandardCharsets.UTF_8).trim()
        }.getOrDefault("")
    }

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
}
