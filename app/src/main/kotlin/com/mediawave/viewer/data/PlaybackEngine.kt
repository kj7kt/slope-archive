package com.mediawave.viewer.data

import com.mediawave.viewer.ui.components.formatArchiveUserNameText
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

/**
 * Pure Kotlin date/time calculation engine for Archive Playback.
 * Uses Calendar/GregorianCalendar so it runs identically on Android API 24+ and JVM unit tests.
 */
object PlaybackEngine {

    private val JP_DATE_REGEX = Regex("""(\d{4})年\s*(\d{1,2})月\s*(\d{1,2})日""")
    private val ISO_OR_SLASH_DATE_REGEX = Regex("""(\d{4})[-/](\d{1,2})[-/](\d{1,2})""")
    private val TIME_REGEX = Regex("""(\d{1,2}):(\d{2})""")

    fun parseMessageDate(dateLabel: String?): ArchiveDate? {
        if (dateLabel.isNullOrBlank()) return null
        JP_DATE_REGEX.find(dateLabel)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return null
            val mo = m.groupValues[2].toIntOrNull() ?: return null
            val d = m.groupValues[3].toIntOrNull() ?: return null
            if (mo in 1..12 && d in 1..31) return ArchiveDate(y, mo, d)
        }
        ISO_OR_SLASH_DATE_REGEX.find(dateLabel)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return null
            val mo = m.groupValues[2].toIntOrNull() ?: return null
            val d = m.groupValues[3].toIntOrNull() ?: return null
            if (mo in 1..12 && d in 1..31) return ArchiveDate(y, mo, d)
        }
        return null
    }

    fun parseMessageDateTime(message: TimelineMessage): ArchiveDateTime? {
        val date = parseMessageDate(message.dateLabel) ?: return null
        val timeMatch = TIME_REGEX.find(message.timestamp)
        val hour = timeMatch?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 23) ?: 0
        val minute = timeMatch?.groupValues?.get(2)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        return ArchiveDateTime(
            year = date.year,
            month = date.month,
            day = date.day,
            hour = hour,
            minute = minute
        )
    }

    fun currentRealDate(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): ArchiveDate {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        return ArchiveDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun currentRealDateTime(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): ArchiveDateTime {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        return ArchiveDateTime(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
            hour = cal.get(Calendar.HOUR_OF_DAY),
            minute = cal.get(Calendar.MINUTE)
        )
    }

    fun daysBetween(from: ArchiveDate, to: ArchiveDate): Int {
        val utc = TimeZone.getTimeZone("UTC")
        val c1 = GregorianCalendar(utc).apply {
            clear()
            set(from.year, from.month - 1, from.day, 12, 0, 0)
        }
        val c2 = GregorianCalendar(utc).apply {
            clear()
            set(to.year, to.month - 1, to.day, 12, 0, 0)
        }
        val diffMs = c2.timeInMillis - c1.timeInMillis
        return (diffMs / 86_400_000L).toInt()
    }

    fun addDays(date: ArchiveDate, deltaDays: Int): ArchiveDate {
        val utc = TimeZone.getTimeZone("UTC")
        val cal = GregorianCalendar(utc).apply {
            clear()
            set(date.year, date.month - 1, date.day, 12, 0, 0)
            add(Calendar.DAY_OF_YEAR, deltaDays)
        }
        return ArchiveDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    private fun clampDayOfMonth(year: Int, month: Int, day: Int): Int {
        val cal = GregorianCalendar(year, month - 1, 1)
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return day.coerceIn(1, maxDay)
    }

    /**
     * Computes the virtual archive date & time corresponding to [nowMillis] for [config].
     */
    fun computeVirtualNow(
        config: RoomPlaybackConfig,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): ArchiveDateTime {
        val realNow = currentRealDateTime(nowMillis, timeZone)
        return when (config.mode) {
            PlaybackMode.TIME_MACHINE -> {
                val startArchive = ArchiveDate.parseIso(config.startArchiveDateIso) ?: realNow.date
                val startedReal = ArchiveDate.parseIso(config.startedRealDateIso) ?: realNow.date
                val elapsedDays = daysBetween(startedReal, realNow.date).coerceAtLeast(0)
                val virtualDate = addDays(startArchive, elapsedDays)
                ArchiveDateTime(
                    year = virtualDate.year,
                    month = virtualDate.month,
                    day = virtualDate.day,
                    hour = realNow.hour,
                    minute = realNow.minute
                )
            }

            PlaybackMode.TODAY_IN_HISTORY -> {
                val safeYear = config.targetYear.coerceIn(1990, 2100)
                val clampedDay = clampDayOfMonth(safeYear, realNow.month, realNow.day)
                ArchiveDateTime(
                    year = safeYear,
                    month = realNow.month,
                    day = clampedDay,
                    hour = realNow.hour,
                    minute = realNow.minute
                )
            }
        }
    }

    /**
     * Filters room messages up to virtualNow for Time Capsule mode, and computes unread count
     * and completion status.
     */
    fun filterMessagesForTimeCapsule(
        roomMessages: List<TimelineMessage>,
        config: RoomPlaybackConfig,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): TimeCapsuleResult {
        val virtualNow = computeVirtualNow(config, nowMillis, timeZone)
        val virtualNowKey = virtualNow.toSortableKey()

        val visible = ArrayList<TimelineMessage>(roomMessages.size)
        var unreadCount = 0
        var latestDateTime: ArchiveDateTime? = null
        var nextFutureDateTime: ArchiveDateTime? = null

        for (msg in roomMessages) {
            val dt = parseMessageDateTime(msg)
            if (dt == null) {
                visible += msg
                continue
            }
            if (latestDateTime == null || dt > latestDateTime) {
                latestDateTime = dt
            }
            val key = dt.toSortableKey()
            if (key <= virtualNowKey) {
                visible += msg
                if (config.lastSeenVirtualKey in 1L until key) {
                    unreadCount++
                }
            } else {
                if (nextFutureDateTime == null || dt < nextFutureDateTime) {
                    nextFutureDateTime = dt
                }
            }
        }

        val isCompleted = config.mode == PlaybackMode.TIME_MACHINE &&
            latestDateTime != null &&
            virtualNowKey > latestDateTime.toSortableKey()

        return TimeCapsuleResult(
            visibleMessages = visible,
            virtualNow = virtualNow,
            unreadCount = unreadCount,
            isArchiveCompleted = isCompleted,
            latestVisibleMessage = visible.lastOrNull(),
            nextMessageDateTime = nextFutureDateTime
        )
    }

    /**
     * Extracts all distinct sorted archive dates present in [roomMessages].
     */
    fun extractAvailableDates(roomMessages: List<TimelineMessage>): List<ArchiveDate> {
        val set = LinkedHashSet<ArchiveDate>()
        for (msg in roomMessages) {
            parseMessageDate(msg.dateLabel)?.let { set += it }
        }
        return set.sorted()
    }

    /**
     * Extracts all distinct years (newest first) present in [roomMessages].
     */
    fun extractAvailableYears(roomMessages: List<TimelineMessage>): List<Int> {
        return extractAvailableDates(roomMessages)
            .map { it.year }
            .distinct()
            .sortedDescending()
    }

    /**
     * Counts how many text/media and voice messages exist on [targetDate] in [roomMessages].
     */
    fun countMessagesOnDate(
        roomMessages: List<TimelineMessage>,
        targetDate: ArchiveDate
    ): Pair<Int, Int> {
        var total = 0
        var voice = 0
        for (msg in roomMessages) {
            val d = parseMessageDate(msg.dateLabel) ?: continue
            if (d == targetDate) {
                total++
                if (msg is TimelineMessage.VoiceWaveformBubble || msg is TimelineMessage.CompactVoiceNoteBubble) {
                    voice++
                }
            }
        }
        return total to voice
    }

    /**
     * Computes all upcoming playback delivery events across enabled rooms within [horizonHours]
     * strictly after [nowMillis]. Multiple messages in the same room at the exact same minute are
     * coalesced into one notification event (prioritizing voice calls over text/photos).
     */
    fun computeUpcomingEvents(
        configs: Map<String, RoomPlaybackConfig>,
        allMessages: List<TimelineMessage>,
        roomsById: Map<String, ChatRoom>,
        userName: String,
        resolveDriveText: (String) -> String? = { null },
        nowMillis: Long = System.currentTimeMillis(),
        horizonHours: Int = 48,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<ScheduledPlaybackEvent> {
        val enabledConfigs = configs.values.filter { it.enabled }
        if (enabledConfigs.isEmpty()) return emptyList()

        val horizonEndMillis = nowMillis + horizonHours * 3_600_000L
        val messagesByRoom = allMessages.groupBy { it.roomId }
        val realToday = currentRealDate(nowMillis, timeZone)
        val dayOffsets = 0..((horizonHours / 24) + 1)

        val rawEvents = mutableListOf<ScheduledPlaybackEvent>()

        for (config in enabledConfigs) {
            val room = roomsById[config.roomId]
            val roomTitle = room?.title ?: config.roomId
            val roomMessages = messagesByRoom[config.roomId].orEmpty()
            if (roomMessages.isEmpty()) continue

            // Index messages by their ArchiveDate for O(1) lookup across the horizon days
            val byArchiveDate = HashMap<ArchiveDate, MutableList<Pair<TimelineMessage, ArchiveDateTime>>>()
            for (msg in roomMessages) {
                val dt = parseMessageDateTime(msg) ?: continue
                byArchiveDate.getOrPut(dt.date) { mutableListOf() }.add(msg to dt)
            }

            for (dayOffset in dayOffsets) {
                val realDate = addDays(realToday, dayOffset)
                val targetArchiveDate = when (config.mode) {
                    PlaybackMode.TIME_MACHINE -> {
                        val startArchive = ArchiveDate.parseIso(config.startArchiveDateIso) ?: realToday
                        val startedReal = ArchiveDate.parseIso(config.startedRealDateIso) ?: realToday
                        val elapsed = daysBetween(startedReal, realDate)
                        if (elapsed < 0) continue
                        addDays(startArchive, elapsed)
                    }

                    PlaybackMode.TODAY_IN_HISTORY -> {
                        val safeYear = config.targetYear.coerceIn(1990, 2100)
                        val clampedDay = clampDayOfMonth(safeYear, realDate.month, realDate.day)
                        ArchiveDate(safeYear, realDate.month, clampedDay)
                    }
                }

                val dayMessages = byArchiveDate[targetArchiveDate] ?: continue
                // Group by (hour, minute) so multiple messages at the exact same minute coalesce nicely
                val byMinute = dayMessages.groupBy { (_, dt) -> dt.hour * 60 + dt.minute }

                for ((minuteOfDay, group) in byMinute) {
                    val hour = minuteOfDay / 60
                    val minute = minuteOfDay % 60
                    val triggerCal = Calendar.getInstance(timeZone).apply {
                        clear()
                        set(realDate.year, realDate.month - 1, realDate.day, hour, minute, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    val triggerMillis = triggerCal.timeInMillis
                    if (triggerMillis <= nowMillis || triggerMillis > horizonEndMillis) continue

                    // Prioritize voice message if one exists in this minute burst
                    val chosenPair = group.firstOrNull { (m, _) ->
                        m is TimelineMessage.VoiceWaveformBubble || m is TimelineMessage.CompactVoiceNoteBubble
                    } ?: group.last()
                    val (msg, dt) = chosenPair

                    val isVoice = msg is TimelineMessage.VoiceWaveformBubble ||
                        msg is TimelineMessage.CompactVoiceNoteBubble
                    val trackId = when (msg) {
                        is TimelineMessage.VoiceWaveformBubble -> msg.trackId
                        is TimelineMessage.VideoCardBubble -> msg.trackId
                        else -> null
                    }
                    val previewText = buildNotificationPreview(
                        message = msg,
                        extraCount = (group.size - 1).coerceAtLeast(0),
                        userName = userName,
                        resolveDriveText = resolveDriveText
                    )

                    rawEvents += ScheduledPlaybackEvent(
                        eventId = "${config.roomId}_${msg.id}_$triggerMillis",
                        roomId = config.roomId,
                        roomTitle = roomTitle,
                        messageId = msg.id,
                        trackId = trackId,
                        isVoice = isVoice,
                        previewText = previewText,
                        avatarAsset = msg.senderAvatarAsset ?: room?.primaryAvatarAsset,
                        triggerAtMillis = triggerMillis,
                        originalTimeLabel = dt.toJapaneseDateTimeLabel(),
                        isTestEvent = false
                    )
                }
            }
        }

        return rawEvents.sortedBy { it.triggerAtMillis }
    }

    fun buildNotificationPreview(
        message: TimelineMessage,
        extraCount: Int = 0,
        userName: String,
        resolveDriveText: (String) -> String? = { null }
    ): String {
        fun cleanText(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val resolved = if (raw.startsWith("gdrive://text/")) {
                resolveDriveText(raw)
            } else {
                raw
            }
            if (resolved.isNullOrBlank()) return null
            return formatArchiveUserNameText(resolved, userName)
                .replace('\n', ' ')
                .trim()
                .take(120)
        }

        val base = when (message) {
            is TimelineMessage.TextBubble ->
                cleanText(message.text) ?: "新しいメッセージが届きました"
            is TimelineMessage.PhotoCollageBubble -> {
                val cap = cleanText(message.captionText)
                if (!cap.isNullOrBlank()) "📷 $cap"
                else if (message.photos.size > 1) "📷 写真 ${message.photos.size}枚が届きました"
                else "📷 写真が届きました"
            }
            is TimelineMessage.VideoCardBubble -> {
                val cap = cleanText(message.captionText)
                if (!cap.isNullOrBlank()) "🎬 $cap" else "🎬 動画メッセージが届きました"
            }
            is TimelineMessage.VoiceWaveformBubble ->
                "📞 ボイス着信 (${message.durationLabel})"
            is TimelineMessage.CompactVoiceNoteBubble ->
                "📞 ボイス着信 (${message.durationLabel})"
        }

        return if (extraCount > 0 && message !is TimelineMessage.VoiceWaveformBubble) {
            "$base（ほか${extraCount}件）"
        } else {
            base
        }
    }

    fun buildDefaultConfig(
        roomId: String,
        roomMessages: List<TimelineMessage>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): RoomPlaybackConfig {
        val dates = extractAvailableDates(roomMessages)
        val years = extractAvailableYears(roomMessages)
        val today = currentRealDate(nowMillis, timeZone)
        val defaultStart = dates.firstOrNull() ?: today
        val defaultYear = years.firstOrNull() ?: today.year
        return RoomPlaybackConfig(
            roomId = roomId,
            enabled = false,
            mode = PlaybackMode.TIME_MACHINE,
            hideFutureMessages = true,
            startArchiveDateIso = defaultStart.toIsoString(),
            startedRealDateIso = today.toIsoString(),
            targetYear = defaultYear,
            lastSeenVirtualKey = 0L
        )
    }
}
