package at.techbee.spectacled.screens.details.presentation.components

import at.techbee.spectacled.screens.core.data.ics.IcsDateTime
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TaskDateBoundsTest {

    private fun day(d: Int) = LocalDate(2026, 12, d).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
    private fun dateOnly(d: Int) = IcsDateTime(LocalDate(2026, 12, d).atStartOfDayIn(TimeZone.UTC), true)
    private fun withTime(d: Int) = IcsDateTime(LocalDateTime(2026, 12, d, 10, 0).toInstant(TimeZone.UTC), false)

    @Test
    fun dateOnly_sameDayIsBlocked() {
        assertFalse(isSelectableDueDay(day(16), dateOnly(16)))
        assertFalse(isSelectableStartDay(day(16), dateOnly(16)))
        assertTrue(isSelectableDueDay(day(17), dateOnly(16)))
        assertTrue(isSelectableStartDay(day(15), dateOnly(16)))
    }

    @Test
    fun withTime_sameDayIsAllowed() {
        assertTrue(isSelectableDueDay(day(16), withTime(16)))
        assertTrue(isSelectableStartDay(day(16), withTime(16)))
    }

    @Test
    fun withTime_otherSideStillBlocked() {
        assertFalse(isSelectableDueDay(day(15), withTime(16)))
        assertFalse(isSelectableStartDay(day(17), withTime(16)))
    }

    @Test
    fun noOtherDate_everythingAllowed() {
        assertTrue(isSelectableDueDay(day(1), null))
        assertTrue(isSelectableStartDay(day(31), null))
    }
}
