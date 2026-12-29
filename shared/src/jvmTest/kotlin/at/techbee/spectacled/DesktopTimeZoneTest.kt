package at.techbee.spectacled

import kotlinx.datetime.UtcOffset
import kotlinx.datetime.offsetIn
import java.util.TimeZone
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.datetime.TimeZone as KotlinTimeZone

class DesktopTimeZoneTest {

    private val originalDefault = TimeZone.getDefault()
    private val winter = Instant.parse("2026-01-15T12:00:00Z")

    @AfterTest
    fun restoreDefault() = TimeZone.setDefault(originalDefault)

    @Test
    fun legacyShortIdsResolveToAUsableSystemZone() {
        mapOf("EST" to -5, "MST" to -7, "HST" to -10, "PST" to -8, "CST" to -6).forEach { (id, hours) ->
            TimeZone.setDefault(TimeZone.getTimeZone(id))
            normalizeDefaultTimeZone()
            assertEquals(UtcOffset(hours = hours), winter.offsetIn(KotlinTimeZone.currentSystemDefault()), id)
        }
    }

    @Test
    fun regularZonesAreKept() {
        listOf("Europe/Vienna", "Etc/UTC", "GMT", "GMT-08:00").forEach { id ->
            TimeZone.setDefault(TimeZone.getTimeZone(id))
            normalizeDefaultTimeZone()
            assertEquals(id, TimeZone.getDefault().id)
        }
    }
}
