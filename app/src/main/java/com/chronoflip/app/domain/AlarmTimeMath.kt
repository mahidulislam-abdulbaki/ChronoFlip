package com.chronoflip.app.domain

import java.util.Calendar
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException

/** Calendar weekday bit mask uses Calendar.SUNDAY..SATURDAY (bits 1..7). */
object AlarmTimeMath {
    fun atDate(dateIso: String, hour: Int, minute: Int, timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()): Long {
        require(hour in 0..23) { "hour must be 0..23" }
        require(minute in 0..59) { "minute must be 0..59" }
        val date = try { LocalDate.parse(dateIso) } catch (e: DateTimeParseException) {
            throw IllegalArgumentException("date must be ISO-8601 yyyy-MM-dd", e)
        }
        return date.atTime(hour, minute).atZone(timeZone.toZoneId()).toInstant().toEpochMilli()
    }

    fun nextOccurrence(hour: Int, minute: Int, repeatDaysMask: Int, nowEpochMs: Long, timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()): Long {
        require(hour in 0..23) { "hour must be 0..23" }
        require(minute in 0..59) { "minute must be 0..59" }
        val candidate = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowEpochMs
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (repeatDaysMask == 0) {
            if (candidate.timeInMillis <= nowEpochMs) candidate.add(Calendar.DAY_OF_YEAR, 1)
            return candidate.timeInMillis
        }
        repeat(8) {
            val dayBit = 1 shl candidate.get(Calendar.DAY_OF_WEEK)
            if (candidate.timeInMillis > nowEpochMs && (repeatDaysMask and dayBit) != 0) return candidate.timeInMillis
            candidate.add(Calendar.DAY_OF_YEAR, 1)
        }
        error("No repeat day selected")
    }
}
