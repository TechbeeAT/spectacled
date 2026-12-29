package at.techbee.spectacled.screens.core.domain

import at.techbee.spectacled.screens.core.data.ics.IcsDateTime
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TaskDateOrderTest {

    private val device = TimeZoneContext.System.get("Europe/Vienna")
    private val vienna = TimeZoneContext.System.get("Europe/Vienna")

    private fun date(d: Int) = IcsDateTime(LocalDate(2026, 12, d).atStartOfDayIn(TimeZone.UTC), true)
    private fun floating(d: Int, h: Int, m: Int = 0) =
        IcsDateTime(LocalDateTime(2026, 12, d, h, m).toInstant(TimeZone.UTC), false)
    private fun zoned(d: Int, h: Int, zone: TimeZone = vienna) =
        IcsDateTime(LocalDateTime(2026, 12, d, h, 0).toInstant(zone), false, zone)

    private fun fix(
        start: IcsDateTime?, due: IcsDateTime?, edited: EditedTaskDate,
        previousStart: IcsDateTime? = null, previousDue: IcsDateTime? = null
    ) = keepStartBeforeDue(start, due, edited, previousStart, previousDue, device)

    @Test
    fun validOrder_isUnchanged() {
        assertEquals(floating(16, 10) to floating(16, 15), fix(floating(16, 10), floating(16, 15), EditedTaskDate.START))
        assertEquals(date(16) to date(17), fix(date(16), date(17), EditedTaskDate.DUE))
    }

    @Test
    fun missingDate_isUnchanged() {
        assertEquals(floating(16, 10) to null, fix(floating(16, 10), null, EditedTaskDate.START))
        val (start, due) = fix(null, floating(16, 10), EditedTaskDate.DUE)
        assertNull(start)
        assertEquals(floating(16, 10), due)
    }

    @Test
    fun startMovedPastDue_dueFollowsKeepingLength() {
        // 10:00-12:00, the start is moved to 13:00 -> due 15:00
        val result = fix(floating(16, 13), floating(16, 12), EditedTaskDate.START, floating(16, 10), floating(16, 12))
        assertEquals(floating(16, 13) to floating(16, 15), result)
    }

    @Test
    fun dueMovedBeforeStart_startFollowsKeepingLength() {
        // 10:00-12:00, the due is moved to 09:00 -> start 07:00
        val result = fix(floating(16, 10), floating(16, 9), EditedTaskDate.DUE, floating(16, 10), floating(16, 12))
        assertEquals(floating(16, 7) to floating(16, 9), result)
    }

    @Test
    fun noPreviousLength_movesOneHour() {
        // the due was just added on the start's day, at midnight
        val result = fix(floating(16, 10), floating(16, 0), EditedTaskDate.DUE, floating(16, 10), null)
        assertEquals(floating(15, 23) to floating(16, 0), result)

        val equal = fix(floating(16, 10), floating(16, 10), EditedTaskDate.START)
        assertEquals(floating(16, 10) to floating(16, 11), equal)
    }

    @Test
    fun timeRemovedFromDue_onSameDay_startMovesToDayBefore() {
        // 16th 10:00-15:00, the time of the due is removed: both become the 16th (date-only)
        val result = fix(date(16), date(16), EditedTaskDate.DUE, floating(16, 10), floating(16, 15))
        assertEquals(date(15) to date(16), result)
    }

    @Test
    fun timeRemovedFromStart_onSameDay_dueMovesToDayAfter() {
        val result = fix(date(16), date(16), EditedTaskDate.START, floating(16, 10), floating(16, 15))
        assertEquals(date(16) to date(17), result)
    }

    @Test
    fun dateOnly_keepsWholeDaysOfPreviousLength() {
        // 16th-19th (3 days), the start is moved to the 20th -> due on the 23rd
        val result = fix(date(20), date(19), EditedTaskDate.START, date(16), date(19))
        assertEquals(date(20) to date(23), result)
    }

    @Test
    fun zonedDue_keepsItsZone() {
        // start floating 10:00 (device = Vienna), due 09:00 in Vienna -> due moves to 11:00 Vienna
        val result = fix(floating(16, 10), zoned(16, 9), EditedTaskDate.START)
        assertEquals(floating(16, 10) to zoned(16, 11), result)
    }

    @Test
    fun differentZones_areComparedAsPointsInTime() {
        // 10:00 in New York is 16:00 in Vienna, so a 12:00 Vienna due is before it
        val newYork = TimeZoneContext.System.get("America/New_York")
        val result = fix(zoned(16, 10, newYork), zoned(16, 12), EditedTaskDate.START)
        assertEquals(zoned(16, 10, newYork) to zoned(16, 17), result)
    }

    @Test
    fun dateOnly_overDstChange_keepsWholeDays() {
        // 27th-30th March (3 days) over the Vienna spring-forward night (29th), the start is moved
        // to the 31st -> due on 3rd April, not on the 2nd
        fun march(d: Int, month: Int = 3) = IcsDateTime(LocalDate(2026, month, d).atStartOfDayIn(TimeZone.UTC), true)
        val result = fix(march(31), march(30), EditedTaskDate.START, march(27), march(30))
        assertEquals(march(31) to march(3, month = 4), result)
    }

    @Test
    fun defaultDueAfter_isOneHourOrOneDayLater() {
        assertEquals(floating(16, 11), defaultDueAfter(floating(16, 10)))
        assertEquals(floating(17, 0, 30), defaultDueAfter(floating(16, 23, 30)))
        assertEquals(zoned(16, 11), defaultDueAfter(zoned(16, 10)))
        assertEquals(date(17), defaultDueAfter(date(16)))
    }

    @Test
    fun defaultDueAfter_doesNotMoveTheStart() {
        val start = floating(16, 10)
        val due = defaultDueAfter(start)
        assertEquals(start to due, fix(start, due, EditedTaskDate.DUE, start, null))
    }
}
