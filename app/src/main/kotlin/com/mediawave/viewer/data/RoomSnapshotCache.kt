package com.mediawave.viewer.data

import android.content.Context
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class CachedRoomSnapshot(
    val rooms: List<ImportedFolderRoom>,
    val fingerprints: Map<String, String>
)

object RoomSnapshotCache {

    private const val SNAPSHOT_FILE_NAME = "room_snapshot_v4.bin"
    private const val TEXT_CACHE_FILE_NAME = "text_content_cache_v1.bin"
    private const val FORMAT_VERSION = 4
    private const val TEXT_CACHE_FORMAT_VERSION = 3

    private val snapshotLock = Any()
    private val textLock = Any()

    @Volatile
    private var memoryTextCache: MutableMap<String, String>? = null

    @Volatile
    private var textCacheDirty: Boolean = false

    fun loadRooms(
        context: Context,
        deletedRoomIds: Set<String> = emptySet()
    ): CachedRoomSnapshot {
        val file = File(context.filesDir, SNAPSHOT_FILE_NAME)
        return loadRoomsFromFile(file, deletedRoomIds)
    }

    internal fun loadRoomsFromFile(
        file: File,
        deletedRoomIds: Set<String> = emptySet()
    ): CachedRoomSnapshot = synchronized(snapshotLock) {
        if (!file.exists() || !file.canRead() || file.length() == 0L) {
            return CachedRoomSnapshot(emptyList(), emptyMap())
        }
        return runCatching {
            DataInputStream(FileInputStream(file).buffered(32768)).use { inp ->
                val version = inp.readInt()
                if (version != FORMAT_VERSION) {
                    return CachedRoomSnapshot(emptyList(), emptyMap())
                }
                val fpCount = inp.readInt()
                val fingerprints = LinkedHashMap<String, String>(fpCount)
                repeat(fpCount) {
                    val key = inp.readUTF()
                    val value = inp.readUTF()
                    if (key !in deletedRoomIds) {
                        fingerprints[key] = value
                    }
                }
                val roomCount = inp.readInt()
                val rooms = ArrayList<ImportedFolderRoom>(roomCount)
                repeat(roomCount) {
                    val room = readImportedFolderRoom(inp)
                    if (room.room.id !in deletedRoomIds) {
                        rooms += room
                    }
                }
                CachedRoomSnapshot(rooms = rooms, fingerprints = fingerprints)
            }
        }.getOrDefault(CachedRoomSnapshot(emptyList(), emptyMap()))
    }

    fun saveRooms(
        context: Context,
        rooms: List<ImportedFolderRoom>,
        fingerprints: Map<String, String>
    ) {
        val file = File(context.filesDir, SNAPSHOT_FILE_NAME)
        saveRoomsToFile(file, rooms, fingerprints)
    }

    internal fun saveRoomsToFile(
        file: File,
        rooms: List<ImportedFolderRoom>,
        fingerprints: Map<String, String>
    ) {
        synchronized(snapshotLock) {
            runCatching {
                file.parentFile?.mkdirs()
                val tempFile = File(file.parentFile, "${file.name}.tmp")
                DataOutputStream(FileOutputStream(tempFile).buffered(32768)).use { out ->
                    out.writeInt(FORMAT_VERSION)
                    out.writeInt(fingerprints.size)
                    for ((k, v) in fingerprints) {
                        out.writeUTF(k)
                        out.writeUTF(v)
                    }
                    out.writeInt(rooms.size)
                    for (item in rooms) {
                        writeImportedFolderRoom(out, item)
                    }
                    out.flush()
                }
                if (!tempFile.renameTo(file)) {
                    tempFile.copyTo(file, overwrite = true)
                    tempFile.delete()
                }
            }
        }
    }

    fun upsertRooms(
        context: Context,
        updatedRooms: List<ImportedFolderRoom>,
        updatedFingerprints: Map<String, String> = emptyMap(),
        deletedRoomIds: Set<String> = emptySet()
    ) {
        synchronized(snapshotLock) {
            if (updatedRooms.isEmpty() && updatedFingerprints.isEmpty()) return
            val current = loadRooms(context, deletedRoomIds)
            val byId = LinkedHashMap<String, ImportedFolderRoom>()
            updatedRooms.forEach { if (it.room.id !in deletedRoomIds) byId[it.room.id] = it }
            current.rooms.forEach {
                if (it.room.id !in deletedRoomIds && it.room.id !in byId) {
                    byId[it.room.id] = it
                }
            }
            val mergedFingerprints = current.fingerprints.toMutableMap()
            mergedFingerprints.putAll(updatedFingerprints)
            deletedRoomIds.forEach { mergedFingerprints.remove(it) }
            saveRooms(context, byId.values.toList(), mergedFingerprints)
        }
    }

    fun removeRoomFromCache(context: Context, roomId: String) {
        synchronized(snapshotLock) {
            val current = loadRooms(context)
            val filteredRooms = current.rooms.filterNot { it.room.id == roomId }
            val filteredFingerprints = current.fingerprints.filterKeys { it != roomId }
            saveRooms(context, filteredRooms, filteredFingerprints)
        }
    }

    // ---- Persistent Text Cache ----

    fun buildTextCacheKey(idOrDocId: String, lastModified: Long, sizeBytes: Long): String =
        "$idOrDocId|$lastModified|$sizeBytes"

    private fun ensureTextCacheLoaded(context: Context): MutableMap<String, String> {
        memoryTextCache?.let { return it }
        synchronized(textLock) {
            memoryTextCache?.let { return it }
            val loaded = LinkedHashMap<String, String>()
            val file = File(context.filesDir, TEXT_CACHE_FILE_NAME)
            if (file.exists() && file.canRead() && file.length() > 0L) {
                runCatching {
                    DataInputStream(FileInputStream(file).buffered(16384)).use { inp ->
                        val ver = inp.readInt()
                        if (ver == TEXT_CACHE_FORMAT_VERSION || ver == FORMAT_VERSION) {
                            val count = inp.readInt()
                            repeat(count) {
                                val k = inp.readUTF()
                                val v = inp.readUTF()
                                loaded[k] = v
                            }
                        }
                    }
                }
            }
            memoryTextCache = loaded
            return loaded
        }
    }

    fun getCachedText(context: Context, key: String): String? {
        val map = ensureTextCacheLoaded(context)
        val value = synchronized(textLock) { map[key] }
        // Never treat poisoned empty cached Drive text as valid cache
        if (value != null && value.isEmpty() && key.startsWith("gdrive::")) return null
        return value
    }

    fun putCachedText(context: Context, key: String, value: String) {
        if (value.isEmpty() && key.startsWith("gdrive::")) return
        val map = ensureTextCacheLoaded(context)
        synchronized(textLock) {
            if (map[key] != value) {
                map[key] = value
                textCacheDirty = true
            }
        }
    }

    fun flushTextCache(context: Context) {
        synchronized(textLock) {
            if (!textCacheDirty) return
            val map = memoryTextCache ?: return
            runCatching {
                val file = File(context.filesDir, TEXT_CACHE_FILE_NAME)
                file.parentFile?.mkdirs()
                val tempFile = File(file.parentFile, "${file.name}.tmp")
                DataOutputStream(FileOutputStream(tempFile).buffered(16384)).use { out ->
                    out.writeInt(TEXT_CACHE_FORMAT_VERSION)
                    out.writeInt(map.size)
                    for ((k, v) in map) {
                        out.writeUTF(k)
                        out.writeUTF(v)
                    }
                    out.flush()
                }
                if (!tempFile.renameTo(file)) {
                    tempFile.copyTo(file, overwrite = true)
                    tempFile.delete()
                }
                textCacheDirty = false
            }
        }
    }

    fun clearTextCache(context: Context) {
        synchronized(textLock) {
            memoryTextCache?.clear()
            textCacheDirty = false
            runCatching {
                File(context.filesDir, TEXT_CACHE_FILE_NAME).delete()
            }
        }
    }

    // ---- Binary Serialization Helpers ----

    private fun writeImportedFolderRoom(out: DataOutputStream, item: ImportedFolderRoom) {
        writeChatRoom(out, item.room)

        out.writeInt(item.messages.size)
        for (msg in item.messages) {
            writeTimelineMessage(out, msg)
        }

        out.writeInt(item.tracks.size)
        for (track in item.tracks) {
            writePlayerTrack(out, track)
        }

        out.writeInt(item.spotlights.size)
        for (spot in item.spotlights) {
            writeSpotlightItem(out, spot)
        }

        out.writeInt(item.galleryItems.size)
        for (gal in item.galleryItems) {
            writeGalleryGridItem(out, gal)
        }

        out.writeInt(item.audioItems.size)
        for (aud in item.audioItems) {
            writeGalleryAudioItem(out, aud)
        }
    }

    private fun readImportedFolderRoom(inp: DataInputStream): ImportedFolderRoom {
        val room = readChatRoom(inp)

        val msgCount = inp.readInt()
        val messages = ArrayList<TimelineMessage>(msgCount)
        repeat(msgCount) {
            readTimelineMessage(inp)?.let { messages += it }
        }

        val trackCount = inp.readInt()
        val tracks = ArrayList<PlayerTrack>(trackCount)
        repeat(trackCount) {
            tracks += readPlayerTrack(inp)
        }

        val spotCount = inp.readInt()
        val spotlights = ArrayList<SpotlightItem>(spotCount)
        repeat(spotCount) {
            spotlights += readSpotlightItem(inp)
        }

        val galCount = inp.readInt()
        val galleryItems = ArrayList<GalleryGridItem>(galCount)
        repeat(galCount) {
            galleryItems += readGalleryGridItem(inp)
        }

        val audCount = inp.readInt()
        val audioItems = ArrayList<GalleryAudioItem>(audCount)
        repeat(audCount) {
            audioItems += readGalleryAudioItem(inp)
        }

        return ImportedFolderRoom(
            room = room,
            messages = messages,
            tracks = tracks,
            spotlights = spotlights,
            galleryItems = galleryItems,
            audioItems = audioItems
        )
    }

    private fun writeChatRoom(out: DataOutputStream, room: ChatRoom) {
        out.writeUTF(room.id)
        out.writeUTF(room.title)
        out.writeNullableUTF(room.tagLabel)
        out.writeNullableUTF(room.subtitleSuffix)
        out.writeUTF(room.timestamp)
        out.writeUTF(room.snippet)
        out.writeInt(room.memberCount)
        out.writeInt(room.unreadCount)
        out.writeBoolean(room.hasMedia)
        out.writeBoolean(room.hasVoice)
        out.writeUTF(room.avatarStyle.name)
        out.writeNullableUTF(room.primaryAvatarAsset)
        out.writeNullableUTF(room.secondaryAvatarAsset)
        out.writeInt(room.badges.size)
        for (b in room.badges) {
            out.writeUTF(b.text)
            out.writeUTF(b.style.name)
            out.writeUTF(b.iconType.name)
        }
        out.writeUTF(room.trailingStatus.name)
        out.writeBoolean(room.isDeviceFolder)
        out.writeNullableUTF(room.folderUri)
    }

    private fun readChatRoom(inp: DataInputStream): ChatRoom {
        val id = inp.readUTF()
        val title = inp.readUTF()
        val tagLabel = inp.readNullableUTF()
        val subtitleSuffix = inp.readNullableUTF()
        val timestamp = inp.readUTF()
        val snippet = inp.readUTF()
        val memberCount = inp.readInt()
        val unreadCount = inp.readInt()
        val hasMedia = inp.readBoolean()
        val hasVoice = inp.readBoolean()
        val avatarStyleName = inp.readUTF()
        val primaryAvatarAsset = inp.readNullableUTF()
        val secondaryAvatarAsset = inp.readNullableUTF()
        val badgeCount = inp.readInt()
        val badges = ArrayList<RoomBadge>(badgeCount)
        repeat(badgeCount) {
            val bText = inp.readUTF()
            val bStyle = runCatching { BadgeStyle.valueOf(inp.readUTF()) }.getOrDefault(BadgeStyle.SURFACE_HIGH)
            val bIcon = runCatching { BadgeIconType.valueOf(inp.readUTF()) }.getOrDefault(BadgeIconType.FOLDER)
            badges += RoomBadge(bText, bStyle, bIcon)
        }
        val trailingStatusName = inp.readUTF()
        val isDeviceFolder = inp.readBoolean()
        val folderUri = inp.readNullableUTF()

        return ChatRoom(
            id = id,
            title = title,
            tagLabel = tagLabel,
            subtitleSuffix = subtitleSuffix,
            timestamp = timestamp,
            snippet = snippet,
            memberCount = memberCount,
            unreadCount = unreadCount,
            hasMedia = hasMedia,
            hasVoice = hasVoice,
            avatarStyle = runCatching { RoomAvatarStyle.valueOf(avatarStyleName) }.getOrDefault(RoomAvatarStyle.PHOTO_THUMB),
            primaryAvatarAsset = primaryAvatarAsset,
            secondaryAvatarAsset = secondaryAvatarAsset,
            badges = badges,
            trailingStatus = runCatching { RoomTrailingStatus.valueOf(trailingStatusName) }.getOrDefault(RoomTrailingStatus.DONE_ALL),
            isDeviceFolder = isDeviceFolder,
            folderUri = folderUri
        )
    }

    private fun writeTimelineMessage(out: DataOutputStream, msg: TimelineMessage) {
        out.writeUTF(msg.id)
        out.writeUTF(msg.roomId)
        out.writeUTF(msg.senderName)
        out.writeUTF(msg.senderInitials)
        out.writeUTF(msg.timestamp)
        out.writeBoolean(msg.isOutgoing)
        out.writeNullableUTF(msg.dateLabel)
        out.writeNullableUTF(msg.senderAvatarAsset)

        when (msg) {
            is TimelineMessage.TextBubble -> {
                out.writeByte(1)
                out.writeUTF(msg.text)
            }
            is TimelineMessage.PhotoCollageBubble -> {
                out.writeByte(2)
                out.writeInt(msg.photos.size)
                for (p in msg.photos) {
                    out.writeUTF(p.assetPath)
                    out.writeUTF(p.badge)
                    out.writeUTF(p.caption)
                }
                out.writeUTF(msg.summaryLabel)
                out.writeUTF(msg.sizeLabel)
                out.writeNullableUTF(msg.captionText)
            }
            is TimelineMessage.VoiceWaveformBubble -> {
                out.writeByte(3)
                out.writeUTF(msg.audioAsset)
                out.writeUTF(msg.elapsedLabel)
                out.writeUTF(msg.durationLabel)
                out.writeInt(msg.durationSeconds)
                out.writeFloat(msg.initialProgress)
                out.writeFloatList(msg.waveformHeights)
                out.writeUTF(msg.transcript)
                out.writeNullableUTF(msg.trackId)
            }
            is TimelineMessage.VideoCardBubble -> {
                out.writeByte(4)
                out.writeUTF(msg.thumbnailAsset)
                out.writeUTF(msg.qualityBadge)
                out.writeUTF(msg.durationLabel)
                out.writeUTF(msg.fileName)
                out.writeUTF(msg.fileMeta)
                out.writeFloat(msg.progress)
                out.writeUTF(msg.trackId)
                out.writeNullableUTF(msg.videoUri)
                out.writeNullableUTF(msg.captionText)
            }
            is TimelineMessage.CompactVoiceNoteBubble -> {
                out.writeByte(5)
                out.writeUTF(msg.audioAsset)
                out.writeUTF(msg.durationLabel)
                out.writeFloatList(msg.waveformHeights)
            }
        }
    }

    private fun readTimelineMessage(inp: DataInputStream): TimelineMessage? {
        val id = inp.readUTF()
        val roomId = inp.readUTF()
        val senderName = inp.readUTF()
        val senderInitials = inp.readUTF()
        val timestamp = inp.readUTF()
        val isOutgoing = inp.readBoolean()
        val dateLabel = inp.readNullableUTF()
        val senderAvatarAsset = inp.readNullableUTF()

        return when (inp.readByte().toInt()) {
            1 -> TimelineMessage.TextBubble(
                id = id,
                roomId = roomId,
                senderName = senderName,
                senderInitials = senderInitials,
                timestamp = timestamp,
                isOutgoing = isOutgoing,
                text = inp.readUTF(),
                dateLabel = dateLabel,
                senderAvatarAsset = senderAvatarAsset
            )
            2 -> {
                val pCount = inp.readInt()
                val photos = ArrayList<CollagePhoto>(pCount)
                repeat(pCount) {
                    photos += CollagePhoto(
                        assetPath = inp.readUTF(),
                        badge = inp.readUTF(),
                        caption = inp.readUTF()
                    )
                }
                val summaryLabel = inp.readUTF()
                val sizeLabel = inp.readUTF()
                val captionText = inp.readNullableUTF()
                TimelineMessage.PhotoCollageBubble(
                    id = id,
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timestamp,
                    isOutgoing = isOutgoing,
                    photos = photos,
                    summaryLabel = summaryLabel,
                    sizeLabel = sizeLabel,
                    captionText = captionText,
                    dateLabel = dateLabel,
                    senderAvatarAsset = senderAvatarAsset
                )
            }
            3 -> {
                val audioAsset = inp.readUTF()
                val elapsedLabel = inp.readUTF()
                val durationLabel = inp.readUTF()
                val durationSeconds = inp.readInt()
                val initialProgress = inp.readFloat()
                val waveformHeights = inp.readFloatList()
                val transcript = inp.readUTF()
                val trackId = inp.readNullableUTF()
                TimelineMessage.VoiceWaveformBubble(
                    id = id,
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timestamp,
                    isOutgoing = isOutgoing,
                    audioAsset = audioAsset,
                    elapsedLabel = elapsedLabel,
                    durationLabel = durationLabel,
                    durationSeconds = durationSeconds,
                    initialProgress = initialProgress,
                    waveformHeights = waveformHeights,
                    transcript = transcript,
                    trackId = trackId,
                    dateLabel = dateLabel,
                    senderAvatarAsset = senderAvatarAsset
                )
            }
            4 -> {
                val thumbnailAsset = inp.readUTF()
                val qualityBadge = inp.readUTF()
                val durationLabel = inp.readUTF()
                val fileName = inp.readUTF()
                val fileMeta = inp.readUTF()
                val progress = inp.readFloat()
                val trackId = inp.readUTF()
                val videoUri = inp.readNullableUTF()
                val captionText = inp.readNullableUTF()
                TimelineMessage.VideoCardBubble(
                    id = id,
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timestamp,
                    isOutgoing = isOutgoing,
                    thumbnailAsset = thumbnailAsset,
                    qualityBadge = qualityBadge,
                    durationLabel = durationLabel,
                    fileName = fileName,
                    fileMeta = fileMeta,
                    progress = progress,
                    trackId = trackId,
                    videoUri = videoUri,
                    captionText = captionText,
                    dateLabel = dateLabel,
                    senderAvatarAsset = senderAvatarAsset
                )
            }
            5 -> {
                val audioAsset = inp.readUTF()
                val durationLabel = inp.readUTF()
                val waveformHeights = inp.readFloatList()
                TimelineMessage.CompactVoiceNoteBubble(
                    id = id,
                    roomId = roomId,
                    senderName = senderName,
                    senderInitials = senderInitials,
                    timestamp = timestamp,
                    isOutgoing = isOutgoing,
                    audioAsset = audioAsset,
                    durationLabel = durationLabel,
                    waveformHeights = waveformHeights,
                    dateLabel = dateLabel,
                    senderAvatarAsset = senderAvatarAsset
                )
            }
            else -> null
        }
    }

    private fun writePlayerTrack(out: DataOutputStream, track: PlayerTrack) {
        out.writeUTF(track.id)
        out.writeUTF(track.title)
        out.writeUTF(track.artist)
        out.writeUTF(track.artistRole)
        out.writeUTF(track.artworkAsset)
        out.writeUTF(track.audioAsset)
        out.writeUTF(track.qualityOverlayBadge)
        out.writeInt(track.tags.size)
        for (tag in track.tags) {
            out.writeUTF(tag)
        }
        out.writeInt(track.totalSeconds)
        out.writeInt(track.initialPositionSeconds)
        out.writeBoolean(track.isFavorite)
        out.writeUTF(track.linkedChat.roomId)
        out.writeUTF(track.linkedChat.senderName)
        out.writeUTF(track.linkedChat.avatarAsset)
        out.writeUTF(track.linkedChat.timestamp)
        out.writeUTF(track.linkedChat.excerpt)
        out.writeInt(track.transcript.size)
        for (p in track.transcript) {
            out.writeInt(p.timestampSeconds)
            out.writeUTF(p.timestampLabel)
            out.writeUTF(p.text)
        }
        out.writeNullableUTF(track.videoUri)
    }

    private fun readPlayerTrack(inp: DataInputStream): PlayerTrack {
        val id = inp.readUTF()
        val title = inp.readUTF()
        val artist = inp.readUTF()
        val artistRole = inp.readUTF()
        val artworkAsset = inp.readUTF()
        val audioAsset = inp.readUTF()
        val qualityOverlayBadge = inp.readUTF()
        val tagCount = inp.readInt()
        val tags = ArrayList<String>(tagCount)
        repeat(tagCount) {
            tags += inp.readUTF()
        }
        val totalSeconds = inp.readInt()
        val initialPositionSeconds = inp.readInt()
        val isFavorite = inp.readBoolean()
        val linkedChat = LinkedChatExcerpt(
            roomId = inp.readUTF(),
            senderName = inp.readUTF(),
            avatarAsset = inp.readUTF(),
            timestamp = inp.readUTF(),
            excerpt = inp.readUTF()
        )
        val trCount = inp.readInt()
        val transcript = ArrayList<TranscriptPhrase>(trCount)
        repeat(trCount) {
            transcript += TranscriptPhrase(
                timestampSeconds = inp.readInt(),
                timestampLabel = inp.readUTF(),
                text = inp.readUTF()
            )
        }
        val videoUri = inp.readNullableUTF()

        return PlayerTrack(
            id = id,
            title = title,
            artist = artist,
            artistRole = artistRole,
            artworkAsset = artworkAsset,
            audioAsset = audioAsset,
            qualityOverlayBadge = qualityOverlayBadge,
            tags = tags,
            totalSeconds = totalSeconds,
            initialPositionSeconds = initialPositionSeconds,
            isFavorite = isFavorite,
            linkedChat = linkedChat,
            transcript = transcript,
            videoUri = videoUri
        )
    }

    private fun writeSpotlightItem(out: DataOutputStream, spot: SpotlightItem) {
        out.writeUTF(spot.id)
        out.writeUTF(spot.title)
        out.writeUTF(spot.categoryLabel)
        out.writeUTF(spot.metaLabel)
        out.writeNullableUTF(spot.durationLabel)
        out.writeNullableUTF(spot.qualityBadge)
        out.writeNullableUTF(spot.countBadge)
        out.writeNullableUTF(spot.imageAsset)
        out.writeBoolean(spot.isAudioReel)
        out.writeBoolean(spot.isFavorite)
        out.writeNullableUTF(spot.trackId)
        out.writeNullableUTF(spot.dateLabel)
        out.writeNullableUTF(spot.roomId)
        out.writeNullableUTF(spot.roomTitle)
    }

    private fun readSpotlightItem(inp: DataInputStream): SpotlightItem = SpotlightItem(
        id = inp.readUTF(),
        title = inp.readUTF(),
        categoryLabel = inp.readUTF(),
        metaLabel = inp.readUTF(),
        durationLabel = inp.readNullableUTF(),
        qualityBadge = inp.readNullableUTF(),
        countBadge = inp.readNullableUTF(),
        imageAsset = inp.readNullableUTF(),
        isAudioReel = inp.readBoolean(),
        isFavorite = inp.readBoolean(),
        trackId = inp.readNullableUTF(),
        dateLabel = inp.readNullableUTF(),
        roomId = inp.readNullableUTF(),
        roomTitle = inp.readNullableUTF()
    )

    private fun writeGalleryGridItem(out: DataOutputStream, item: GalleryGridItem) {
        out.writeUTF(item.id)
        out.writeUTF(item.imageAsset)
        out.writeUTF(item.title)
        out.writeBoolean(item.isVideo)
        out.writeNullableUTF(item.durationLabel)
        out.writeNullableUTF(item.qualityBadge)
        out.writeBoolean(item.isFavorite)
        out.writeNullableUTF(item.trackId)
        out.writeNullableUTF(item.dateLabel)
        out.writeNullableUTF(item.roomId)
        out.writeNullableUTF(item.roomTitle)
    }

    private fun readGalleryGridItem(inp: DataInputStream): GalleryGridItem = GalleryGridItem(
        id = inp.readUTF(),
        imageAsset = inp.readUTF(),
        title = inp.readUTF(),
        isVideo = inp.readBoolean(),
        durationLabel = inp.readNullableUTF(),
        qualityBadge = inp.readNullableUTF(),
        isFavorite = inp.readBoolean(),
        trackId = inp.readNullableUTF(),
        dateLabel = inp.readNullableUTF(),
        roomId = inp.readNullableUTF(),
        roomTitle = inp.readNullableUTF()
    )

    private fun writeGalleryAudioItem(out: DataOutputStream, item: GalleryAudioItem) {
        out.writeUTF(item.id)
        out.writeUTF(item.fileName)
        out.writeNullableUTF(item.badgeLabel)
        out.writeUTF(item.durationLabel)
        out.writeNullableUTF(item.subMetaLabel)
        out.writeUTF(item.audioAsset)
        out.writeUTF(item.iconStyle.name)
        out.writeBoolean(item.isFavorite)
        out.writeNullableUTF(item.progressLabel)
        out.writeFloat(item.progressFraction)
        out.writeNullableUTF(item.transcriptPreview)
        out.writeFloatList(item.waveformHeights)
        out.writeInt(item.bookmarks.size)
        for (bm in item.bookmarks) {
            out.writeInt(bm.barIndex)
            out.writeUTF(bm.label)
            out.writeBoolean(bm.isTertiary)
        }
        out.writeUTF(item.trackId)
        out.writeNullableUTF(item.dateLabel)
        out.writeNullableUTF(item.roomId)
        out.writeNullableUTF(item.roomTitle)
    }

    private fun readGalleryAudioItem(inp: DataInputStream): GalleryAudioItem {
        val id = inp.readUTF()
        val fileName = inp.readUTF()
        val badgeLabel = inp.readNullableUTF()
        val durationLabel = inp.readUTF()
        val subMetaLabel = inp.readNullableUTF()
        val audioAsset = inp.readUTF()
        val iconStyleName = inp.readUTF()
        val isFavorite = inp.readBoolean()
        val progressLabel = inp.readNullableUTF()
        val progressFraction = inp.readFloat()
        val transcriptPreview = inp.readNullableUTF()
        val waveformHeights = inp.readFloatList()
        val bmCount = inp.readInt()
        val bookmarks = ArrayList<WaveformBookmark>(bmCount)
        repeat(bmCount) {
            bookmarks += WaveformBookmark(
                barIndex = inp.readInt(),
                label = inp.readUTF(),
                isTertiary = inp.readBoolean()
            )
        }
        val trackId = inp.readUTF()
        val dateLabel = inp.readNullableUTF()
        val roomId = inp.readNullableUTF()
        val roomTitle = inp.readNullableUTF()

        return GalleryAudioItem(
            id = id,
            fileName = fileName,
            badgeLabel = badgeLabel,
            durationLabel = durationLabel,
            subMetaLabel = subMetaLabel,
            audioAsset = audioAsset,
            iconStyle = runCatching { AudioCardIconStyle.valueOf(iconStyleName) }.getOrDefault(AudioCardIconStyle.MIC_SECONDARY),
            isFavorite = isFavorite,
            progressLabel = progressLabel,
            progressFraction = progressFraction,
            transcriptPreview = transcriptPreview,
            waveformHeights = waveformHeights,
            bookmarks = bookmarks,
            trackId = trackId,
            dateLabel = dateLabel,
            roomId = roomId,
            roomTitle = roomTitle
        )
    }

    private fun DataOutputStream.writeNullableUTF(value: String?) {
        if (value == null) {
            writeBoolean(false)
        } else {
            writeBoolean(true)
            writeUTF(value)
        }
    }

    private fun DataInputStream.readNullableUTF(): String? =
        if (readBoolean()) readUTF() else null

    private fun DataOutputStream.writeFloatList(list: List<Float>) {
        writeInt(list.size)
        for (v in list) {
            writeFloat(v)
        }
    }

    private fun DataInputStream.readFloatList(): List<Float> {
        val size = readInt()
        if (size <= 0) return emptyList()
        val list = ArrayList<Float>(size)
        repeat(size) {
            list += readFloat()
        }
        return list
    }
}
