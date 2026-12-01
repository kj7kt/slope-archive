package com.mediawave.viewer.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomSnapshotCacheTest {

    @Test
    fun serializeAndDeserialize_preservesAllRoomDataAndFiltersDeleted() {
        val sampleRoom1 = ImportedFolderRoom(
            room = ChatRoom(
                id = "folder_101",
                title = "テストルーム1",
                tagLabel = "デバイス",
                subtitleSuffix = "(テスト)",
                timestamp = "11/11",
                snippet = "最新メッセージの抜粋",
                memberCount = 2,
                unreadCount = 5,
                hasMedia = true,
                hasVoice = true,
                avatarStyle = RoomAvatarStyle.COMPOSITE_DUAL,
                primaryAvatarAsset = "content://test/avatar1",
                secondaryAvatarAsset = "content://test/avatar2",
                badges = listOf(
                    RoomBadge("写真 2枚", BadgeStyle.PRIMARY_CONTAINER, BadgeIconType.IMAGE),
                    RoomBadge("音声 1件", BadgeStyle.SECONDARY_CONTAINER, BadgeIconType.MIC)
                ),
                trailingStatus = RoomTrailingStatus.UNREAD_COUNT,
                isDeviceFolder = true,
                folderUri = "content://tree/test1"
            ),
            messages = listOf(
                TimelineMessage.TextBubble(
                    id = "m1",
                    roomId = "folder_101",
                    senderName = "送信者A",
                    senderInitials = "送A",
                    timestamp = "12:00",
                    isOutgoing = false,
                    text = "こんにちは！\n改行付きテキスト",
                    dateLabel = "2026年11月11日",
                    senderAvatarAsset = "content://test/avatar1"
                ),
                TimelineMessage.PhotoCollageBubble(
                    id = "m2",
                    roomId = "folder_101",
                    senderName = "送信者A",
                    senderInitials = "送A",
                    timestamp = "12:01",
                    isOutgoing = false,
                    photos = listOf(
                        CollagePhoto("content://test/p1.jpg", "JPG", "キャプション1"),
                        CollagePhoto("content://test/p2.png", "PNG", "キャプション2")
                    ),
                    summaryLabel = "2枚の写真",
                    sizeLabel = "• 1.2 MB",
                    captionText = "コラージュ本文",
                    dateLabel = "2026年11月11日",
                    senderAvatarAsset = "content://test/avatar1"
                ),
                TimelineMessage.VoiceWaveformBubble(
                    id = "m3",
                    roomId = "folder_101",
                    senderName = "送信者A",
                    senderInitials = "送A",
                    timestamp = "12:02",
                    isOutgoing = false,
                    audioAsset = "content://test/a1.m4a",
                    elapsedLabel = "00:00",
                    durationLabel = "M4A",
                    durationSeconds = 24,
                    initialProgress = 0.25f,
                    waveformHeights = listOf(0.2f, 0.8f, 0.5f),
                    transcript = "音声トランスクリプト",
                    trackId = "t1",
                    dateLabel = "2026年11月11日",
                    senderAvatarAsset = "content://test/avatar1"
                ),
                TimelineMessage.VideoCardBubble(
                    id = "m4",
                    roomId = "folder_101",
                    senderName = "送信者A",
                    senderInitials = "送A",
                    timestamp = "12:03",
                    isOutgoing = true,
                    thumbnailAsset = "video#content://test/v1.mp4",
                    qualityBadge = "MP4",
                    durationLabel = "00:30",
                    fileName = "v1.mp4",
                    fileMeta = "4.5 MB • MP4",
                    progress = 0.5f,
                    trackId = "t2",
                    videoUri = "content://test/v1.mp4",
                    captionText = "動画キャプション",
                    dateLabel = "2026年11月11日",
                    senderAvatarAsset = null
                )
            ),
            tracks = listOf(
                PlayerTrack(
                    id = "t1",
                    title = "トラック1",
                    artist = "送信者A",
                    artistRole = "Voice Memo",
                    artworkAsset = "content://test/avatar1",
                    audioAsset = "content://test/a1.m4a",
                    qualityOverlayBadge = "M4A",
                    tags = listOf("M4A", "送信者A"),
                    totalSeconds = 24,
                    initialPositionSeconds = 0,
                    isFavorite = true,
                    linkedChat = LinkedChatExcerpt(
                        roomId = "folder_101",
                        senderName = "送信者A",
                        avatarAsset = "content://test/avatar1",
                        timestamp = "2026年11月11日 12:02",
                        excerpt = "抜粋テキスト"
                    ),
                    transcript = listOf(
                        TranscriptPhrase(0, "00:00", "フレーズ1"),
                        TranscriptPhrase(12, "00:12", "フレーズ2")
                    ),
                    videoUri = null
                )
            ),
            spotlights = listOf(
                SpotlightItem(
                    id = "s1",
                    title = "スポットライト1",
                    categoryLabel = "テストルーム1",
                    metaLabel = "11/11",
                    durationLabel = null,
                    qualityBadge = "JPG",
                    countBadge = "Photo",
                    imageAsset = "content://test/p1.jpg",
                    isAudioReel = false,
                    isFavorite = false,
                    trackId = null,
                    dateLabel = "2026年11月11日",
                    roomId = "folder_101",
                    roomTitle = "テストルーム1"
                )
            ),
            galleryItems = listOf(
                GalleryGridItem(
                    id = "g1",
                    imageAsset = "content://test/p1.jpg",
                    title = "ギャラリー1",
                    isVideo = false,
                    durationLabel = null,
                    qualityBadge = "JPG",
                    isFavorite = true,
                    trackId = null,
                    dateLabel = "2026年11月11日",
                    roomId = "folder_101",
                    roomTitle = "テストルーム1"
                )
            ),
            audioItems = listOf(
                GalleryAudioItem(
                    id = "a1",
                    fileName = "a1.m4a",
                    badgeLabel = "M4A",
                    durationLabel = "00:24",
                    subMetaLabel = "送信者A",
                    audioAsset = "content://test/a1.m4a",
                    iconStyle = AudioCardIconStyle.MIC_SECONDARY,
                    isFavorite = false,
                    waveformHeights = listOf(0.2f, 0.8f, 0.5f),
                    bookmarks = listOf(WaveformBookmark(1, "BM1", true)),
                    trackId = "t1",
                    dateLabel = "2026年11月11日",
                    roomId = "folder_101",
                    roomTitle = "テストルーム1"
                )
            )
        )

        val deletedRoom = sampleRoom1.copy(
            room = sampleRoom1.room.copy(id = "gdrive_999", title = "削除済みルーム")
        )

        val tempFile = File.createTempFile("room_snapshot_test", ".json")
        try {
            val fingerprints = mapOf(
                "folder_101" to "4:1700000000:1024:999",
                "gdrive_999" to "2:1700000000:512:888"
            )
            RoomSnapshotCache.saveRoomsToFile(
                file = tempFile,
                rooms = listOf(sampleRoom1, deletedRoom),
                fingerprints = fingerprints
            )

            // 1. Load without deleted filter
            val fullLoaded = RoomSnapshotCache.loadRoomsFromFile(tempFile)
            assertEquals(2, fullLoaded.rooms.size)
            assertEquals(sampleRoom1, fullLoaded.rooms.first())
            assertEquals("4:1700000000:1024:999", fullLoaded.fingerprints["folder_101"])

            // 2. Load with deletedRoomIds filter
            val filteredLoaded = RoomSnapshotCache.loadRoomsFromFile(
                file = tempFile,
                deletedRoomIds = setOf("gdrive_999")
            )
            assertEquals(1, filteredLoaded.rooms.size)
            assertEquals("folder_101", filteredLoaded.rooms.first().room.id)
            assertTrue("gdrive_999" !in filteredLoaded.fingerprints)
        } finally {
            tempFile.delete()
        }
    }
}
