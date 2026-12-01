package com.mediawave.viewer.data

enum class PlaybackMode(val label: String, val shortLabel: String) {
    TIME_MACHINE("タイムマシン（開始日指定）", "タイムマシン"),
    TODAY_IN_HISTORY("あの頃の今日（同月日）", "あの頃の今日")
}

data class ArchiveDate(
    val year: Int,
    val month: Int,
    val day: Int
) : Comparable<ArchiveDate> {
    override fun compareTo(other: ArchiveDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    fun toIsoString(): String =
        "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"

    fun toJapaneseLabel(): String = "${year}年${month}月${day}日"

    companion object {
        fun parseIso(iso: String?): ArchiveDate? {
            if (iso.isNullOrBlank()) return null
            val parts = iso.trim().split("-")
            if (parts.size != 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            if (m !in 1..12 || d !in 1..31) return null
            return ArchiveDate(y, m, d)
        }
    }
}

data class ArchiveDateTime(
    val year: Int,
    val month: Int,
    val day: Int,
    val hour: Int,
    val minute: Int
) : Comparable<ArchiveDateTime> {
    val date: ArchiveDate
        get() = ArchiveDate(year, month, day)

    override fun compareTo(other: ArchiveDateTime): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        if (day != other.day) return day.compareTo(other.day)
        if (hour != other.hour) return hour.compareTo(other.hour)
        return minute.compareTo(other.minute)
    }

    /**
     * Monotonic comparable integer key suitable for persistence (YYYYMMDDHHMM).
     */
    fun toSortableKey(): Long {
        return year.toLong() * 100_000_000L +
            month.toLong() * 1_000_000L +
            day.toLong() * 10_000L +
            hour.toLong() * 100L +
            minute.toLong()
    }

    fun toTimeLabel(): String =
        "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

    fun toJapaneseDateTimeLabel(): String =
        "${year}年${month}月${day}日 ${toTimeLabel()}"
}

data class RoomPlaybackConfig(
    val roomId: String,
    val enabled: Boolean = false,
    val mode: PlaybackMode = PlaybackMode.TIME_MACHINE,
    val hideFutureMessages: Boolean = true,
    val startArchiveDateIso: String = "",
    val startedRealDateIso: String = "",
    val targetYear: Int = 2023,
    val lastSeenVirtualKey: Long = 0L
)

data class ScheduledPlaybackEvent(
    val eventId: String,
    val roomId: String,
    val roomTitle: String,
    val messageId: String,
    val trackId: String? = null,
    val isVoice: Boolean = false,
    val previewText: String = "",
    val avatarAsset: String? = null,
    val triggerAtMillis: Long = 0L,
    val originalTimeLabel: String = "",
    val isTestEvent: Boolean = false
)

data class TimeCapsuleResult(
    val visibleMessages: List<TimelineMessage>,
    val virtualNow: ArchiveDateTime,
    val unreadCount: Int,
    val isArchiveCompleted: Boolean,
    val latestVisibleMessage: TimelineMessage?,
    val nextMessageDateTime: ArchiveDateTime?
)
