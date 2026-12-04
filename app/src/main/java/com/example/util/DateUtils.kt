package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class CalendarDay(
    val year: Int,
    val month: Int, // 1..12
    val dayOfMonth: Int
) : Comparable<CalendarDay> {

    fun toDateKey(): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month, dayOfMonth)

    fun toCalendar(): Calendar = Calendar.getInstance().apply {
        clear()
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month - 1)
        set(Calendar.DAY_OF_MONTH, dayOfMonth)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    /** Returns 1 = Monday .. 7 = Sunday */
    fun dayOfWeekIso(): Int {
        return when (toCalendar().get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }

    fun plusDays(days: Int): CalendarDay {
        val cal = toCalendar()
        cal.add(Calendar.DAY_OF_MONTH, days)
        return fromCalendar(cal)
    }

    fun daysUntil(other: CalendarDay): Int {
        val diffMillis = other.toCalendar().timeInMillis - toCalendar().timeInMillis
        return Math.round(diffMillis / (24.0 * 60.0 * 60.0 * 1000.0)).toInt()
    }

    fun formatShort(): String {
        val fmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        return fmt.format(toCalendar().time)
    }

    fun formatFull(): String {
        val fmt = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault())
        return fmt.format(toCalendar().time)
    }

    override fun compareTo(other: CalendarDay): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return dayOfMonth.compareTo(other.dayOfMonth)
    }

    companion object {
        fun today(): CalendarDay = fromCalendar(Calendar.getInstance())

        fun fromCalendar(cal: Calendar): CalendarDay = CalendarDay(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        )

        fun fromDateKey(key: String): CalendarDay? {
            val parts = key.split("-")
            if (parts.size != 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            if (m !in 1..12 || d !in 1..31) return null
            return CalendarDay(y, m, d)
        }
    }
}

data class YearMonthKey(val year: Int, val month: Int) {
    fun plusMonths(delta: Int): YearMonthKey {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        return YearMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun lengthOfMonth(): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /** Offset 0 = Monday .. 6 = Sunday for the 1st day of the month */
    fun firstDayOffsetMonday(): Int {
        return CalendarDay(year, month, 1).dayOfWeekIso() - 1
    }

    fun formatTitle(): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    companion object {
        fun current(): YearMonthKey {
            val today = CalendarDay.today()
            return YearMonthKey(today.year, today.month)
        }
    }
}

data class ReminderTime(val hour: Int, val minute: Int) : Comparable<ReminderTime> {
    fun toTimeKey(): String = String.format(Locale.US, "%02d:%02d", hour, minute)

    fun toMinutesOfDay(): Int = hour * 60 + minute

    fun format12Hour(): String {
        val period = if (hour < 12) "AM" else "PM"
        val displayHour = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        return String.format(Locale.getDefault(), "%d:%02d %s", displayHour, minute, period)
    }

    fun periodBucket(): String = when (hour) {
        in 5..11 -> "Morning"
        in 12..16 -> "Afternoon"
        in 17..20 -> "Evening"
        else -> "Bedtime"
    }

    override fun compareTo(other: ReminderTime): Int {
        return toMinutesOfDay().compareTo(other.toMinutesOfDay())
    }

    companion object {
        fun fromTimeKey(key: String): ReminderTime? {
            val parts = key.split(":")
            if (parts.size != 2) return null
            val h = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            if (h !in 0..23 || m !in 0..59) return null
            return ReminderTime(h, m)
        }

        fun parseList(csv: String): List<ReminderTime> = csv.split(",")
            .mapNotNull { fromTimeKey(it.trim()) }
            .distinct()
            .sorted()
    }
}
