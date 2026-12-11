package com.nimavaziri.noto.domain.time

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

enum class RecurrenceRule {
    NONE,
    DAILY,
    WEEKDAYS,
    WEEKLY,
    MONTHLY;

    companion object {
        fun fromStorage(value: String?): RecurrenceRule =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NONE
    }
}

/**
 * Explicit date, time-zone, and DST rules (Section 8):
 * 1. One-time reminders store an exact UTC instant (`reminderInstantUtcMillis`) plus original `timeZoneId`.
 *    When the device changes time zones, a one-time reminder's UTC instant does NOT silently shift.
 * 2. Recurring tasks preserve the user's intended local wall-clock (`localHour`, `localMinute`)
 *    in the current active `ZoneId`. During spring-forward DST gaps, `ZonedDateTime.of` advances
 *    cleanly across the gap; during `ACTION_TIMEZONE_CHANGED`, recurring alarms recompute for the
 *    intended local wall-clock time.
 */
object ReminderTimeCalculator {

    fun computeWallClockInstantUtcMillis(
        dueDateIso: String,
        localHour: Int,
        localMinute: Int,
        zoneId: ZoneId
    ): Long {
        val date = LocalDate.parse(dueDateIso)
        val time = LocalTime.of(localHour.coerceIn(0, 23), localMinute.coerceIn(0, 59))
        return ZonedDateTime.of(date, time, zoneId).toInstant().toEpochMilli()
    }

    fun nextDueDate(
        currentDueIso: String,
        rule: RecurrenceRule,
        today: LocalDate,
        useIranianWorkweek: Boolean = true
    ): LocalDate? {
        if (rule == RecurrenceRule.NONE) return null
        val parsed = runCatching { LocalDate.parse(currentDueIso) }.getOrElse { today }
        val anchor = if (parsed.isBefore(today)) today else parsed
        return when (rule) {
            RecurrenceRule.NONE -> null
            RecurrenceRule.DAILY -> anchor.plusDays(1)
            RecurrenceRule.WEEKLY -> anchor.plusWeeks(1)
            RecurrenceRule.WEEKDAYS -> {
                var candidate = anchor.plusDays(1)
                while (isWeekend(candidate.dayOfWeek, useIranianWorkweek)) {
                    candidate = candidate.plusDays(1)
                }
                candidate
            }
            RecurrenceRule.MONTHLY -> {
                if (useIranianWorkweek) {
                    // Advance one Jalali month while clamping day (e.g. 31 Shahrivar -> 30 Mehr, 30 Esfand -> 29 Esfand)
                    val j = JalaliCalendar.fromLocalDate(anchor)
                    val nextYear = if (j.month == 12) j.year + 1 else j.year
                    val nextMonth = if (j.month == 12) 1 else j.month + 1
                    val clampedDay = minOf(j.day, JalaliCalendar.daysInMonth(nextYear, nextMonth))
                    JalaliCalendar.toLocalDate(JalaliDate(nextYear, nextMonth, clampedDay))
                } else {
                    anchor.plusMonths(1)
                }
            }
        }
    }

    private fun isWeekend(dow: DayOfWeek, useIranianWorkweek: Boolean): Boolean =
        if (useIranianWorkweek) {
            // Iranian workweek: Saturday..Wednesday (Thursday & Friday off)
            dow == DayOfWeek.THURSDAY || dow == DayOfWeek.FRIDAY
        } else {
            dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY
        }

    /**
     * Recomputes the next alarm UTC millis after reboot or time-zone change:
     * - One-time reminder: returns the stored UTC instant unchanged if still in the future.
     * - Recurring reminder: recomputes from `dueDateIso` + `(localHour, localMinute)` in `currentZone`
     *   so recurring tasks always preserve wall-clock time.
     */
    fun resolveScheduledAlarmUtcMillis(
        storedReminderUtcMillis: Long?,
        dueDateIso: String?,
        localHour: Int?,
        localMinute: Int?,
        rule: RecurrenceRule,
        currentZone: ZoneId,
        nowUtcMillis: Long = Instant.now().toEpochMilli()
    ): Long? {
        if (storedReminderUtcMillis == null) return null
        if (rule == RecurrenceRule.NONE) {
            return storedReminderUtcMillis.takeIf { it > nowUtcMillis }
        }
        if (dueDateIso != null && localHour != null && localMinute != null) {
            var candidateDate = runCatching { LocalDate.parse(dueDateIso) }
                .getOrElse { Instant.ofEpochMilli(nowUtcMillis).atZone(currentZone).toLocalDate() }
            var candidateMillis = computeWallClockInstantUtcMillis(
                candidateDate.toString(),
                localHour,
                localMinute,
                currentZone
            )
            var guard = 0
            val today = Instant.ofEpochMilli(nowUtcMillis).atZone(currentZone).toLocalDate()
            while (candidateMillis <= nowUtcMillis && guard < 12) {
                candidateDate = nextDueDate(candidateDate.toString(), rule, today) ?: break
                candidateMillis = computeWallClockInstantUtcMillis(
                    candidateDate.toString(),
                    localHour,
                    localMinute,
                    currentZone
                )
                guard++
            }
            return candidateMillis.takeIf { it > nowUtcMillis }
        }
        return storedReminderUtcMillis.takeIf { it > nowUtcMillis }
    }
}
