package com.mediawave.viewer.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

class ArchiveTimestampFormatterTest {

    private val jst: TimeZone = TimeZone.getTimeZone("Asia/Tokyo")

    @Test
    fun convertsDaytimeUtcToJstPlusNineHours() {
        val ts = "20230430113234"
        assertEquals("2023年4月30日", ArchiveTimestampFormatter.formatDateLabel(ts, jst))
        assertEquals("20:32", ArchiveTimestampFormatter.formatTimeLabel(ts, jst))
        assertEquals("2023/04/30", ArchiveTimestampFormatter.formatRoomDate(ts, jst))
    }

    @Test
    fun handlesMidnightMonthRolloverInJst() {
        val ts = "20230430160500"
        assertEquals("2023年5月1日", ArchiveTimestampFormatter.formatDateLabel(ts, jst))
        assertEquals("01:05", ArchiveTimestampFormatter.formatTimeLabel(ts, jst))
        assertEquals("2023/05/01", ArchiveTimestampFormatter.formatRoomDate(ts, jst))
    }

    @Test
    fun handlesNewYearRolloverInJst() {
        val ts = "20231231150000"
        assertEquals("2024年1月1日", ArchiveTimestampFormatter.formatDateLabel(ts, jst))
        assertEquals("00:00", ArchiveTimestampFormatter.formatTimeLabel(ts, jst))
        assertEquals("2024/01/01", ArchiveTimestampFormatter.formatRoomDate(ts, jst))
    }

    @Test
    fun handlesLeapYearFeb29RolloverInJst() {
        val ts = "20240228163000"
        assertEquals("2024年2月29日", ArchiveTimestampFormatter.formatDateLabel(ts, jst))
        assertEquals("01:30", ArchiveTimestampFormatter.formatTimeLabel(ts, jst))
        assertEquals("2024/02/29", ArchiveTimestampFormatter.formatRoomDate(ts, jst))
    }
}
