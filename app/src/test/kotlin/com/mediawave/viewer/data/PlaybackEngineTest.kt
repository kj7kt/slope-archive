package com.mediawave.viewer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PlaybackEngineTest {

    private val jst: TimeZone = TimeZone.getTimeZone("Asia/Tokyo")

    private fun epochMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(jst).apply {
            clear()
            set(year, month - 1, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun sampleText(
        id: String,
        dateLabel: String,
        timestamp: String,
        text: String,
        roomId: String = "room_a"
    ) = TimelineMessage.TextBubble(
        id = id,
        roomId = roomId,
        senderName = "佐々木美玲",
        senderInitials = "佐々",
        timestamp = timestamp,
        isOutgoing = false,
        text = text,
        dateLabel = dateLabel
    )

    private fun sampleVoice(
        id: String,
        dateLabel: String,
        timestamp: String,
        trackId: String = "trk_v1",
        roomId: String = "room_a"
    ) = TimelineMessage.VoiceWaveformBubble(
        id = id,
        roomId = roomId,
        senderName = "佐々木美玲",
        senderInitials = "佐々",
        timestamp = timestamp,
        isOutgoing = false,
        audioAsset = "content://voice/$id.mp4",
        elapsedLabel = "0:00",
        durationLabel = "0:28",
        durationSeconds = 28,
        initialProgress = 0f,
        waveformHeights = listOf(0.4f, 0.8f, 0.6f),
        transcript = "ボイス",
        trackId = trackId,
        dateLabel = dateLabel
    )

    @Test
    fun parsesJapaneseIsoAndSlashDatesWithTime() {
        val m1 = sampleText("1", "2023年4月5日", "08:15", "おはよう")
        val m2 = sampleText("2", "2024-11-28", "19:34", "こんばんは")
        val m3 = sampleText("3", "2025/01/02", "9:05", "あけおめ")

        assertEquals(ArchiveDateTime(2023, 4, 5, 8, 15), PlaybackEngine.parseMessageDateTime(m1))
        assertEquals(ArchiveDateTime(2024, 11, 28, 19, 34), PlaybackEngine.parseMessageDateTime(m2))
        assertEquals(ArchiveDateTime(2025, 1, 2, 9, 5), PlaybackEngine.parseMessageDateTime(m3))
    }

    @Test
    fun timeMachineAdvancesDayByDayFromStartArchiveDate() {
        val config = RoomPlaybackConfig(
            roomId = "room_a",
            enabled = true,
            mode = PlaybackMode.TIME_MACHINE,
            startArchiveDateIso = "2023-03-30",
            startedRealDateIso = "2026-11-28"
        )

        // Same day -> 2023-03-30
        val day0 = PlaybackEngine.computeVirtualNow(config, epochMillis(2026, 11, 28, 14, 20), jst)
        assertEquals(ArchiveDateTime(2023, 3, 30, 14, 20), day0)

        // +3 days crosses month boundary -> 2023-04-02
        val day3 = PlaybackEngine.computeVirtualNow(config, epochMillis(2026, 12, 1, 21, 5), jst)
        assertEquals(ArchiveDateTime(2023, 4, 2, 21, 5), day3)
    }

    @Test
    fun todayInHistoryMapsRealMonthDayToTargetYearAndClampsLeapDay() {
        val config = RoomPlaybackConfig(
            roomId = "room_a",
            enabled = true,
            mode = PlaybackMode.TODAY_IN_HISTORY,
            targetYear = 2023
        )

        val normal = PlaybackEngine.computeVirtualNow(config, epochMillis(2026, 11, 28, 19, 30), jst)
        assertEquals(ArchiveDateTime(2023, 11, 28, 19, 30), normal)

        // 2024-02-29 mapped to non-leap year 2023 -> clamped to 2023-02-28
        val leapClamped = PlaybackEngine.computeVirtualNow(config, epochMillis(2024, 2, 29, 10, 0), jst)
        assertEquals(ArchiveDateTime(2023, 2, 28, 10, 0), leapClamped)
    }

    @Test
    fun timeCapsuleHidesFutureMessagesAndCountsUnreadAfterLastSeen() {
        val msgs = listOf(
            sampleText("m1", "2023年4月1日", "08:00", "おはよう"),
            sampleText("m2", "2023年4月1日", "12:30", "お昼だよ"),
            sampleVoice("m3", "2023年4月1日", "14:20"),
            sampleText("m4", "2023年4月1日", "19:00", "夜ごはん")
        )
        val config = RoomPlaybackConfig(
            roomId = "room_a",
            enabled = true,
            mode = PlaybackMode.TIME_MACHINE,
            hideFutureMessages = true,
            startArchiveDateIso = "2023-04-01",
            startedRealDateIso = "2026-11-28",
            lastSeenVirtualKey = ArchiveDateTime(2023, 4, 1, 10, 0).toSortableKey()
        )

        val res = PlaybackEngine.filterMessagesForTimeCapsule(
            roomMessages = msgs,
            config = config,
            nowMillis = epochMillis(2026, 11, 28, 14, 20),
            timeZone = jst
        )

        assertEquals(listOf("m1", "m2", "m3"), res.visibleMessages.map { it.id })
        assertEquals(2, res.unreadCount) // m2 (12:30) and m3 (14:20)
        assertFalse(res.isArchiveCompleted)
        assertEquals(ArchiveDateTime(2023, 4, 1, 19, 0), res.nextMessageDateTime)
    }

    @Test
    fun computeUpcomingEventsSchedulesWithinHorizonPrioritizesVoiceAndReplacesUserName() {
        val msgs = listOf(
            sampleText("m_past", "2023年11月28日", "10:00", "朝の挨拶%%%"),
            sampleText("m_same_min_text", "2023年11月28日", "19:30", "電話するね%%%"),
            sampleVoice("m_same_min_voice", "2023年11月28日", "19:30", trackId = "trk_call"),
            sampleText("m_next_day", "2023年11月29日", "08:15", "おはよう％％％！"),
            sampleText("m_too_far", "2023年12月5日", "09:00", "来週のメッセージ")
        )
        val room = ChatRoom(
            id = "room_a",
            title = "佐々木美玲",
            timestamp = "2023/11/28",
            snippet = "",
            memberCount = 1,
            avatarStyle = RoomAvatarStyle.PHOTO_THUMB
        )
        val config = RoomPlaybackConfig(
            roomId = "room_a",
            enabled = true,
            mode = PlaybackMode.TODAY_IN_HISTORY,
            targetYear = 2023
        )

        val now = epochMillis(2026, 11, 28, 15, 0)
        val events = PlaybackEngine.computeUpcomingEvents(
            configs = mapOf("room_a" to config),
            allMessages = msgs,
            roomsById = mapOf("room_a" to room),
            userName = "たろう",
            nowMillis = now,
            horizonHours = 48,
            timeZone = jst
        )

        assertEquals(2, events.size)

        // First event: 19:30 today (coalesced with voice prioritized)
        val first = events[0]
        assertEquals(epochMillis(2026, 11, 28, 19, 30), first.triggerAtMillis)
        assertTrue(first.isVoice)
        assertEquals("trk_call", first.trackId)
        assertTrue(first.previewText.contains("ボイス着信"))

        // Second event: 08:15 tomorrow with %%% replaced
        val second = events[1]
        assertEquals(epochMillis(2026, 11, 29, 8, 15), second.triggerAtMillis)
        assertFalse(second.isVoice)
        assertEquals("おはようたろう！", second.previewText)
        assertNotNull(second.eventId)
    }
}
