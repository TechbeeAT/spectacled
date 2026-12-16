package at.techbee.spectacled.screens.details.presentation.components

import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.SelectableDates
import at.techbee.spectacled.screens.core.data.ics.IcsDateTime

/**
 * Whether the DatePicker day [utcTimeMillis] (midnight UTC, as the DatePicker reports it) may
 * become the start day of a task that is due at [due].
 *
 * A date-only start must lie before a date-only due (RFC 5545 treats the due day as exclusive),
 * but once the dates carry a time, start and due may share the same day.
 */
fun isSelectableStartDay(utcTimeMillis: Long, due: IcsDateTime?): Boolean {
    if (due == null) return true
    val dueDay = due.toDatePickerMillis()
    return utcTimeMillis < dueDay || (!due.isDateOnly && utcTimeMillis == dueDay)
}

/**
 * Whether the DatePicker day [utcTimeMillis] may become the due day of a task that starts at
 * [dtStart]. See [isSelectableStartDay]: the same day is only allowed when a time is set.
 */
fun isSelectableDueDay(utcTimeMillis: Long, dtStart: IcsDateTime?): Boolean {
    if (dtStart == null) return true
    val startDay = dtStart.toDatePickerMillis()
    return utcTimeMillis > startDay || (!dtStart.isDateOnly && utcTimeMillis == startDay)
}

fun startSelectableDates(due: IcsDateTime?): SelectableDates =
    if (due == null) DatePickerDefaults.AllDates
    else object : SelectableDates {
        override fun isSelectableDate(utcTimeMillis: Long) = isSelectableStartDay(utcTimeMillis, due)
    }

fun dueSelectableDates(dtStart: IcsDateTime?): SelectableDates =
    if (dtStart == null) DatePickerDefaults.AllDates
    else object : SelectableDates {
        override fun isSelectableDate(utcTimeMillis: Long) = isSelectableDueDay(utcTimeMillis, dtStart)
    }
