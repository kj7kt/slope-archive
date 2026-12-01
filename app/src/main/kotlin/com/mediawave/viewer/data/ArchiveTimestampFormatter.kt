package com.mediawave.viewer.data

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/**
 * Converts 14-digit UTC archive filename timestamps (YYYYMMDDHHMMSS) into the user's local
 * timezone (e.g. Asia/Tokyo = UTC+9), handling day, month, and year rollovers accurately.
 */
object ArchiveTimestampFormatter {

    private val UTC_TZ: TimeZone = TimeZone.getTimeZone("UTC")

    fun parseUtcTimestampToLocalCalendar(
        ts: String,
        targetTimeZone: TimeZone = TimeZone.getDefault()
    ): Calendar? {
        if (ts.length < 12) return null
        val year = ts.substring(0, 4).toIntOrNull() ?: return null
        val month = ts.substring(4, 6).toIntOrNull() ?: return null
        val day = ts.substring(6, 8).toIntOrNull() ?: return null
        val hour = ts.substring(8, 10).toIntOrNull() ?: return null
        val minute = ts.substring(10, 12).toIntOrNull() ?: return null
        val second = if (ts.length >= 14) ts.substring(12, 14).toIntOrNull() ?: 0 else 0
        if (month !in 1..12 || day !in 1..31 || hour !in 0..23 || minute !in 0..59 || second !in 0..59) {
            return null
        }

        val utcCal = GregorianCalendar(UTC_TZ).apply {
            clear()
            set(year, month - 1, day, hour, minute, second)
        }
        return GregorianCalendar(targetTimeZone).apply {
            timeInMillis = utcCal.timeInMillis
        }
    }

    fun formatDateLabel(
        ts: String,
        targetTimeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val local = parseUtcTimestampToLocalCalendar(ts, targetTimeZone)
        if (local != null) {
            val y = local.get(Calendar.YEAR)
            val m = local.get(Calendar.MONTH) + 1
            val d = local.get(Calendar.DAY_OF_MONTH)
            return "${y}年${m}月${d}日"
        }
        if (ts.length < 8) return ts
        val year = ts.substring(0, 4)
        val month = ts.substring(4, 6).trimStart('0').ifEmpty { "1" }
        val day = ts.substring(6, 8).trimStart('0').ifEmpty { "1" }
        return "${year}年${month}月${day}日"
    }

    fun formatTimeLabel(
        ts: String,
        targetTimeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val local = parseUtcTimestampToLocalCalendar(ts, targetTimeZone)
        if (local != null) {
            val h = local.get(Calendar.HOUR_OF_DAY)
            val m = local.get(Calendar.MINUTE)
            return String.format(Locale.US, "%02d:%02d", h, m)
        }
        if (ts.length < 12) return ""
        return "${ts.substring(8, 10)}:${ts.substring(10, 12)}"
    }

    fun formatRoomDate(
        ts: String,
        targetTimeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val local = parseUtcTimestampToLocalCalendar(ts, targetTimeZone)
        if (local != null) {
            val y = local.get(Calendar.YEAR)
            val m = local.get(Calendar.MONTH) + 1
            val d = local.get(Calendar.DAY_OF_MONTH)
            return String.format(Locale.US, "%04d/%02d/%02d", y, m, d)
        }
        if (ts.length < 8) return ts
        return "${ts.substring(0, 4)}/${ts.substring(4, 6)}/${ts.substring(6, 8)}"
    }
}
