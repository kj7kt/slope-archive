package com.mediawave.viewer.data

enum class BottomTab(val label: String) {
    ROOMS("トーク"),
    GALLERY("メディア"),
    SETTINGS("設定")
}

enum class RoomFilter(val label: String) {
    ALL("すべて"),
    MEDIA("メディア付き"),
    VOICE("ボイスメモ"),
    UNREAD("未読")
}

enum class TimelineFilter(val label: String) {
    ALL("すべて"),
    PHOTO("写真"),
    VIDEO("動画"),
    AUDIO("ボイス"),
    FAVORITES("お気に入り")
}

enum class GalleryCategory(val label: String) {
    ALL("すべて"),
    PHOTO("写真"),
    VIDEO("動画"),
    AUDIO("音声・ボイス")
}

enum class RoomAvatarStyle {
    COMPOSITE_DUAL,
    SOUND_WAVE,
    PHOTO_THUMB,
    CLOUD_LOCK,
    PODCAST_CAPSULE
}

enum class RoomTrailingStatus {
    UNREAD_COUNT,
    DONE_ALL,
    CHECK,
    BOOKMARK,
    PLAY_CIRCLE
}

data class RoomBadge(
    val text: String,
    val style: BadgeStyle,
    val iconType: BadgeIconType
)

enum class BadgeStyle {
    PRIMARY_CONTAINER,
    SECONDARY_CONTAINER,
    SURFACE_HIGH,
    SURFACE_HIGHEST,
    TERTIARY_SUBTLE,
    SECONDARY_TEXT_ONLY,
    MUTED_TEXT_ONLY
}

enum class BadgeIconType {
    VIDEOCAM,
    IMAGE,
    MIC,
    GRAPHIC_EQ,
    RAW,
    CLOUD_DONE,
    MUSIC_NOTE,
    FOLDER,
    NONE
}

data class ChatRoom(
    val id: String,
    val title: String,
    val tagLabel: String? = null,
    val subtitleSuffix: String? = null,
    val timestamp: String,
    val snippet: String,
    val memberCount: Int,
    val unreadCount: Int = 0,
    val hasMedia: Boolean = true,
    val hasVoice: Boolean = false,
    val avatarStyle: RoomAvatarStyle,
    val primaryAvatarAsset: String? = null,
    val secondaryAvatarAsset: String? = null,
    val badges: List<RoomBadge> = emptyList(),
    val trailingStatus: RoomTrailingStatus = RoomTrailingStatus.DONE_ALL,
    val isDeviceFolder: Boolean = false,
    val folderUri: String? = null
)

sealed interface TimelineMessage {
    val id: String
    val roomId: String
    val senderName: String
    val senderInitials: String
    val timestamp: String
    val isOutgoing: Boolean
    val dateLabel: String?
    val senderAvatarAsset: String?

    data class TextBubble(
        override val id: String,
        override val roomId: String,
        override val senderName: String,
        override val senderInitials: String,
        override val timestamp: String,
        override val isOutgoing: Boolean,
        val text: String,
        override val dateLabel: String? = null,
        override val senderAvatarAsset: String? = null
    ) : TimelineMessage

    data class PhotoCollageBubble(
        override val id: String,
        override val roomId: String,
        override val senderName: String,
        override val senderInitials: String,
        override val timestamp: String,
        override val isOutgoing: Boolean,
        val photos: List<CollagePhoto>,
        val summaryLabel: String,
        val sizeLabel: String,
        val captionText: String? = null,
        override val dateLabel: String? = null,
        override val senderAvatarAsset: String? = null
    ) : TimelineMessage

    data class VoiceWaveformBubble(
        override val id: String,
        override val roomId: String,
        override val senderName: String,
        override val senderInitials: String,
        override val timestamp: String,
        override val isOutgoing: Boolean,
        val audioAsset: String,
        val elapsedLabel: String,
        val durationLabel: String,
        val durationSeconds: Int,
        val initialProgress: Float,
        val waveformHeights: List<Float>,
        val transcript: String,
        val trackId: String? = null,
        override val dateLabel: String? = null,
        override val senderAvatarAsset: String? = null
    ) : TimelineMessage

    data class VideoCardBubble(
        override val id: String,
        override val roomId: String,
        override val senderName: String,
        override val senderInitials: String,
        override val timestamp: String,
        override val isOutgoing: Boolean,
        val thumbnailAsset: String,
        val qualityBadge: String,
        val durationLabel: String,
        val fileName: String,
        val fileMeta: String,
        val progress: Float,
        val trackId: String,
        val videoUri: String? = null,
        val captionText: String? = null,
        override val dateLabel: String? = null,
        override val senderAvatarAsset: String? = null
    ) : TimelineMessage

    data class CompactVoiceNoteBubble(
        override val id: String,
        override val roomId: String,
        override val senderName: String,
        override val senderInitials: String,
        override val timestamp: String,
        override val isOutgoing: Boolean,
        val audioAsset: String,
        val durationLabel: String,
        val waveformHeights: List<Float>,
        override val dateLabel: String? = null,
        override val senderAvatarAsset: String? = null
    ) : TimelineMessage
}

data class CollagePhoto(
    val assetPath: String,
    val badge: String,
    val caption: String
)

data class TranscriptPhrase(
    val timestampSeconds: Int,
    val timestampLabel: String,
    val text: String
)

data class LinkedChatExcerpt(
    val roomId: String,
    val senderName: String,
    val avatarAsset: String,
    val timestamp: String,
    val excerpt: String
)

data class PlayerTrack(
    val id: String,
    val title: String,
    val artist: String,
    val artistRole: String,
    val artworkAsset: String,
    val audioAsset: String,
    val qualityOverlayBadge: String,
    val tags: List<String>,
    val totalSeconds: Int,
    val initialPositionSeconds: Int,
    val isFavorite: Boolean = false,
    val linkedChat: LinkedChatExcerpt,
    val transcript: List<TranscriptPhrase>,
    val videoUri: String? = null
)

data class SpotlightItem(
    val id: String,
    val title: String,
    val categoryLabel: String,
    val metaLabel: String,
    val durationLabel: String? = null,
    val qualityBadge: String? = null,
    val countBadge: String? = null,
    val imageAsset: String? = null,
    val isAudioReel: Boolean = false,
    val isFavorite: Boolean = false,
    val trackId: String? = null,
    val dateLabel: String? = null,
    val roomId: String? = null,
    val roomTitle: String? = null
)

data class GalleryGridItem(
    val id: String,
    val imageAsset: String,
    val title: String,
    val isVideo: Boolean,
    val durationLabel: String? = null,
    val qualityBadge: String? = null,
    val isFavorite: Boolean = false,
    val trackId: String? = null,
    val dateLabel: String? = null,
    val roomId: String? = null,
    val roomTitle: String? = null
)

data class WaveformBookmark(
    val barIndex: Int,
    val label: String,
    val isTertiary: Boolean
)

data class GalleryAudioItem(
    val id: String,
    val fileName: String,
    val badgeLabel: String? = null,
    val durationLabel: String,
    val subMetaLabel: String? = null,
    val audioAsset: String,
    val iconStyle: AudioCardIconStyle,
    val isFavorite: Boolean = false,
    val progressLabel: String? = null,
    val progressFraction: Float = 0.42f,
    val transcriptPreview: String? = null,
    val waveformHeights: List<Float> = emptyList(),
    val bookmarks: List<WaveformBookmark> = emptyList(),
    val trackId: String,
    val dateLabel: String? = null,
    val roomId: String? = null,
    val roomTitle: String? = null
)

enum class AudioCardIconStyle {
    MUSIC_PRIMARY,
    MIC_SECONDARY,
    VOICE_SURFACE
}
