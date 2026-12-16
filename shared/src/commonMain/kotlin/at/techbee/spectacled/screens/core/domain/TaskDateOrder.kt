package at.techbee.spectacled.screens.core.domain

import at.techbee.spectacled.screens.core.data.ics.IcsDateTime
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** Which of a task's two dates the user just changed. */
enum class EditedTaskDate { START, DUE }

/**
 * RFC 5545 requires the DUE of a VTODO to be later than its DTSTART, and servers may reject a
 * task that breaks this. After the user changed one of the two dates, this returns the pair
 * (dtStart, due) with that rule restored.
 *
 * The date the user just [edited] is kept as entered. If it ended up at or past the other date,
 * the other date is moved so that the task keeps its previous length
 * ([previousDtStart] → [previousDue]). If the previous length is unknown or not positive, it moves
 * one hour for dates with a time and one day for date-only values (a date-only task can't be
 * shorter than a day). Both dates are expected to already share the same format (both date-only
 * or both with a time).
 */
fun keepStartBeforeDue(
    dtStart: IcsDateTime?,
    due: IcsDateTime?,
    edited: EditedTaskDate,
    previousDtStart: IcsDateTime?,
    previousDue: IcsDateTime?,
    deviceTimeZone: TimeZone = TimeZone.currentSystemDefault()
): Pair<IcsDateTime?, IcsDateTime?> {

    if (dtStart == null || due == null)
        return dtStart to due

    val start = dtStart.resolvedInstant(deviceTimeZone)
    val end = due.resolvedInstant(deviceTimeZone)
    if (start < end)
        return dtStart to due

    val previousLength = if (previousDtStart != null && previousDue != null)
        previousDue.resolvedInstant(deviceTimeZone) - previousDtStart.resolvedInstant(deviceTimeZone)
    else
        Duration.ZERO

    return when (edited) {
        EditedTaskDate.START -> dtStart to due.movedTo(dtStart, previousLength, forward = true, deviceTimeZone)
        EditedTaskDate.DUE -> dtStart.movedTo(due, previousLength, forward = false, deviceTimeZone) to due
    }
}

/**
 * This value moved [length] after ([forward]) or before [anchor], keeping its own format and
 * timezone. It moves at least one hour, or one whole day for date-only values.
 */
private fun IcsDateTime.movedTo(anchor: IcsDateTime, length: Duration, forward: Boolean, deviceTimeZone: TimeZone): IcsDateTime {

    if (isDateOnly) {
        val days = length.inWholeDays.coerceAtLeast(1).toInt()
        val anchorDate = anchor.toLocalDateTime().date
        val newDate = if (forward) anchorDate.plus(DatePeriod(days = days)) else anchorDate.minus(DatePeriod(days = days))
        return IcsDateTime(newDate.atStartOfDayIn(TimeZone.UTC), isDateOnly = true)
    }

    val step = if (length > Duration.ZERO) length else 1.hours
    val anchorInstant = anchor.resolvedInstant(deviceTimeZone)
    val target: Instant = if (forward) anchorInstant + step else anchorInstant - step

    return if (timeZone != null)
        copy(instant = target)
    else   // floating: store the wall-clock time of the device as UTC, like the parser does
        copy(instant = target.toLocalDateTime(deviceTimeZone).toInstant(TimeZone.UTC))
}
