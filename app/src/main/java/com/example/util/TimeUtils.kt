package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object TimeUtils {
    val MSK_ZONE: TimeZone = TimeZone.getTimeZone("Europe/Moscow")
    private val UTC_ZONE: TimeZone = TimeZone.getTimeZone("UTC")
    private val RU_LOCALE: Locale = Locale.forLanguageTag("ru-RU")

    private val TIMESTAMP_REGEX = Regex(
        """^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2})(?::(\d{2})(?:\.(\d+))?)?(Z|[+-]\d{2}(?::?\d{2})?)?$"""
    )

    fun nowUtcIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = UTC_ZONE
        return sdf.format(Date())
    }

    fun nowMskTimeShort(): String {
        val sdf = SimpleDateFormat("HH:mm", RU_LOCALE)
        sdf.timeZone = MSK_ZONE
        return sdf.format(Date())
    }

    fun todayMskDate(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = MSK_ZONE
        return sdf.format(Date())
    }

    fun currentMskMonth(): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        sdf.timeZone = MSK_ZONE
        return sdf.format(Date())
    }

    fun yesterdayMskDate(): String {
        val cal = java.util.Calendar.getInstance(MSK_ZONE, Locale.US)
        cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = MSK_ZONE
        return sdf.format(cal.time)
    }

    fun isDateTodayOrYesterdayMsk(dateStr: String): Boolean {
        val clean = dateStr.trim()
        if (clean.isBlank()) return false
        return clean == todayMskDate() || clean == yesterdayMskDate()
    }

    fun formatCountdownMmSs(totalSecondsRemaining: Int): String {
        val safe = totalSecondsRemaining.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    fun formatEpochMsk(
        epochMs: Long,
        pattern: String = "dd.MM.yyyy 'в' HH:mm"
    ): String {
        val sdf = SimpleDateFormat(pattern, RU_LOCALE)
        sdf.timeZone = MSK_ZONE
        return sdf.format(Date(epochMs))
    }

    fun parseMskDateTimeToEpochMs(
        rawDateTime: String,
        pattern: String = "dd.MM.yyyy HH:mm"
    ): Long? {
        val clean = rawDateTime.trim()
        if (clean.isBlank()) return null
        return try {
            val sdf = SimpleDateFormat(pattern, RU_LOCALE)
            sdf.isLenient = false
            sdf.timeZone = MSK_ZONE
            sdf.parse(clean)?.time
        } catch (_: Exception) {
            null
        }
    }

    fun parseTimestampToEpochMs(rawTimestamp: String): Long? {
        val clean = rawTimestamp.trim()
        if (clean.isBlank()) return null

        val match = TIMESTAMP_REGEX.find(clean) ?: return null
        val year = match.groupValues[1]
        val month = match.groupValues[2]
        val day = match.groupValues[3]
        val hour = match.groupValues[4]
        val minute = match.groupValues[5]
        val second = match.groupValues[6].ifBlank { "00" }
        val millis = match.groupValues[7].take(3).padEnd(3, '0')
        val tzRaw = match.groupValues[8]

        val zone = when {
            tzRaw.isBlank() || tzRaw.equals("Z", ignoreCase = true) -> UTC_ZONE
            else -> {
                val normalizedOffset = normalizeOffset(tzRaw)
                TimeZone.getTimeZone("GMT$normalizedOffset")
            }
        }

        val canonical = "$year-$month-$day $hour:$minute:$second.$millis"
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
            sdf.isLenient = false
            sdf.timeZone = zone
            sdf.parse(canonical)?.time
        } catch (_: Exception) {
            null
        }
    }

    private fun normalizeOffset(tzRaw: String): String {
        val sign = tzRaw.first()
        val digits = tzRaw.drop(1).filter { it.isDigit() }
        return when (digits.length) {
            2 -> "$sign$digits:00"
            4 -> "$sign${digits.substring(0, 2)}:${digits.substring(2, 4)}"
            else -> "+00:00"
        }
    }

    fun formatServerTimestampMsk(
        rawTimestamp: String,
        includeSeconds: Boolean = false
    ): String {
        val clean = rawTimestamp.trim()
        if (clean.isBlank()) return "—"

        val epochMs = parseTimestampToEpochMs(clean)
        if (epochMs != null) {
            val pattern = if (includeSeconds) "dd.MM.yyyy HH:mm:ss" else "dd.MM.yyyy HH:mm"
            return formatEpochMsk(epochMs, pattern)
        }
        return clean.take(16)
    }

    fun formatDurationRu(totalSeconds: Long): String {
        val safeSec = totalSeconds.coerceAtLeast(0L)
        if (safeSec < 60L) {
            return "$safeSec сек."
        }
        val totalMinutes = safeSec / 60L
        val remSec = safeSec % 60L
        if (totalMinutes < 60L) {
            return if (remSec > 0L) "$totalMinutes мин. $remSec сек." else "$totalMinutes мин."
        }
        val hours = totalMinutes / 60L
        val remMin = totalMinutes % 60L
        return if (remMin > 0L) "$hours ч. $remMin мин." else "$hours ч."
    }
}
