package at.techbee.spectacled.screens.core.domain

import at.techbee.spectacled.screens.core.data.ics.IcsDateTime
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.daysUntil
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
    deviceTimeZone: TimeZone = TimeZoneContext.System.currentTimeZone()
): Pair<IcsDateTime?, IcsDateTime?> {

    if (dtStart == null || due == null)
        return dtStart to due

    val start = dtStart.resolvedInstant(deviceTimeZone)
    val end = due.resolvedInstant(deviceTimeZone)
    if (start < end)
        return dtStart to due

    val previousLength = if (previousDtStart != null && previousDue != null)
        PreviousLength(
            time = previousDue.resolvedInstant(deviceTimeZone) - previousDtStart.resolvedInstant(deviceTimeZone),
            // in calendar days, so a day without an hour (DST) still counts as a whole day
            days = previousDtStart.toLocalDateTime().date.daysUntil(previousDue.toLocalDateTime().date)
        )
    else
        PreviousLength(Duration.ZERO, 0)

    return when (edited) {
        EditedTaskDate.START -> dtStart to due.movedTo(dtStart, previousLength, forward = true, deviceTimeZone)
        EditedTaskDate.DUE -> dtStart.movedTo(due, previousLength, forward = false, deviceTimeZone) to due
    }
}

/**
 * The due a task gets by default when one is added to a task that already starts at [dtStart]:
 * one hour later, or the next day for a date-only start, in the start's format and timezone.
 */
fun defaultDueAfter(dtStart: IcsDateTime): IcsDateTime =
    if (dtStart.isDateOnly)
        IcsDateTime(dtStart.toLocalDateTime().date.plus(DatePeriod(days = 1)).atStartOfDayIn(TimeZone.UTC), isDateOnly = true)
    else
        dtStart.copy(instant = dtStart.instant + 1.hours)   // also right for floating values (wall-clock stored as UTC)

/** A task's length before the edit, as a span of time and in calendar days. */
private data class PreviousLength(val time: Duration, val days: Int)

/**
 * This value moved by [length] after ([forward]) or before [anchor], keeping its own format and
 * timezone. It moves at least one hour, or one whole day for date-only values.
 */
private fun IcsDateTime.movedTo(anchor: IcsDateTime, length: PreviousLength, forward: Boolean, deviceTimeZone: TimeZone): IcsDateTime {

    if (isDateOnly) {
        val days = length.days.coerceAtLeast(1)
        val anchorDate = anchor.toLocalDateTime().date
        val newDate = if (forward) anchorDate.plus(DatePeriod(days = days)) else anchorDate.minus(DatePeriod(days = days))
        return IcsDateTime(newDate.atStartOfDayIn(TimeZone.UTC), isDateOnly = true)
    }

    val step = if (length.time > Duration.ZERO) length.time else 1.hours
    val anchorInstant = anchor.resolvedInstant(deviceTimeZone)
    val target: Instant = if (forward) anchorInstant + step else anchorInstant - step

    return if (timeZone != null)
        copy(instant = target)
    else   // floating: store the wall-clock time of the device as UTC, like the parser does
        copy(instant = target.toLocalDateTime(deviceTimeZone).toInstant(TimeZone.UTC))
}
