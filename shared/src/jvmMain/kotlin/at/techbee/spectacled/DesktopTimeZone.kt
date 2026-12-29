package at.techbee.spectacled

import java.time.DateTimeException
import java.time.ZoneId
import java.util.TimeZone

/**
 * Replaces a default time zone with a legacy short id ("EST", "PST", ...) by its java.time
 * equivalent. Since 0.9, kotlinx-datetime's `TimeZoneContext.System.currentTimeZone()` passes the raw id to
 * [ZoneId.of], which throws for these ids. Changing the JVM default also covers libraries that read
 * the system zone themselves, like the Material 3 date picker. Call once, first thing in `main`.
 *
 * Workaround for kotlinx-datetime 0.9.1; 0.8.0 handled these ids. A future version might fix this,
 * then this function and its calls can be removed. To check after an upgrade, see
 * `DesktopTimeZoneTest`.
 */
fun normalizeDefaultTimeZone() {
    val default = TimeZone.getDefault()
    try {
        ZoneId.of(default.id)
    } catch (_: DateTimeException) {
        TimeZone.setDefault(TimeZone.getTimeZone(default.toZoneId()))
    }
}
