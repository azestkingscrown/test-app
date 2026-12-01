package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class YearMonthKey(
    val year: Int,
    val month: Int, // 1..12
) {
    fun nextMonth(): YearMonthKey =
        if (month == 12) YearMonthKey(year + 1, 1) else YearMonthKey(year, month + 1)

    fun prevMonth(): YearMonthKey =
        if (month == 1) YearMonthKey(year - 1, 12) else YearMonthKey(year, month - 1)

    fun formattedKorean(): String = "${year}년 ${month}월"
}

data class CalendarDayCell(
    val dateKey: String, // yyyy-MM-dd
    val dayOfMonth: Int,
    val isCurrentMonth: Boolean,
    val isToday: Boolean,
    val isSunday: Boolean,
    val isSaturday: Boolean,
)

object DateUtils {
    private val dateKeyFormat get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val timeFormat get() = SimpleDateFormat("HH:mm", Locale.US)
    private val koreanDateFormat get() = SimpleDateFormat("M월 d일 (E)", Locale.KOREAN)
    private val koreanFullDateFormat get() = SimpleDateFormat("yyyy년 M월 d일 (E)", Locale.KOREAN)
    private val chatTimeFormat get() = SimpleDateFormat("a h:mm", Locale.KOREAN)
    private val syncTimeFormat get() = SimpleDateFormat("MM/dd HH:mm", Locale.US)
    private val icsFormat get() = SimpleDateFormat("yyyyMMdd'T'HHmmss", Locale.US)

    fun todayKey(): String = dateKeyFormat.format(Date())

    fun currentYearMonth(): YearMonthKey {
        val cal = Calendar.getInstance()
        return YearMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun millisToDateKey(millis: Long): String = dateKeyFormat.format(Date(millis))

    fun millisToTime(millis: Long): String = timeFormat.format(Date(millis))

    fun formatKoreanShortDate(dateKey: String): String {
        val date = parseDateKey(dateKey) ?: return dateKey
        return koreanDateFormat.format(date)
    }

    fun formatKoreanFullDate(dateKey: String): String {
        val date = parseDateKey(dateKey) ?: return dateKey
        return koreanFullDateFormat.format(date)
    }

    fun formatChatTime(millis: Long): String = chatTimeFormat.format(Date(millis))

    fun formatSyncTime(millis: Long): String = syncTimeFormat.format(Date(millis))

    fun formatIcsTimestamp(dateKey: String, timeStr: String): String {
        val millis = combineToMillis(dateKey, timeStr)
        return icsFormat.format(Date(millis))
    }

    fun parseDateKey(dateKey: String): Date? = runCatching {
        dateKeyFormat.parse(dateKey)
    }.getOrNull()

    fun combineToMillis(dateKey: String, timeStr: String): Long {
        val parts = dateKey.split("-")
        val timeParts = timeStr.split(":")
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR))
        cal.set(Calendar.MONTH, (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1)
        cal.set(Calendar.DAY_OF_MONTH, parts.getOrNull(2)?.toIntOrNull() ?: 1)
        cal.set(Calendar.HOUR_OF_DAY, timeParts.getOrNull(0)?.toIntOrNull() ?: 10)
        cal.set(Calendar.MINUTE, timeParts.getOrNull(1)?.toIntOrNull() ?: 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun buildMonthGrid(yearMonth: YearMonthKey): List<CalendarDayCell> {
        val today = todayKey()
        val firstDay = Calendar.getInstance().apply {
            set(Calendar.YEAR, yearMonth.year)
            set(Calendar.MONTH, yearMonth.month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val firstDayOfWeek = firstDay.get(Calendar.DAY_OF_WEEK) // 1 = Sun .. 7 = Sat
        val leadingEmpty = firstDayOfWeek - 1

        val startCal = (firstDay.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, -leadingEmpty)
        }

        val daysInMonth = firstDay.getActualMaximum(Calendar.DAY_OF_MONTH)
        val totalCells = if (leadingEmpty + daysInMonth > 35) 42 else 35

        return List(totalCells) { index ->
            val cellCal = (startCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, index)
            }
            val key = dateKeyFormat.format(cellCal.time)
            val dow = cellCal.get(Calendar.DAY_OF_WEEK)
            CalendarDayCell(
                dateKey = key,
                dayOfMonth = cellCal.get(Calendar.DAY_OF_MONTH),
                isCurrentMonth = (cellCal.get(Calendar.MONTH) + 1) == yearMonth.month,
                isToday = key == today,
                isSunday = dow == Calendar.SUNDAY,
                isSaturday = dow == Calendar.SATURDAY,
            )
        }
    }
}
