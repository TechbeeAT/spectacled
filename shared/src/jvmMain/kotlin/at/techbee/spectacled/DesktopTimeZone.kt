package at.techbee.spectacled

import java.time.DateTimeException
import java.time.ZoneId
import java.util.TimeZone

/**
 * Replaces a default time zone with a legacy short id ("EST", "PST", ...) by its java.time
 * equivalent. Since 0.9, kotlinx-datetime's `TimeZone.currentSystemDefault()` passes the raw id to
 * [ZoneId.of], which throws for these ids. Changing the JVM default also covers libraries that read
 * the system zone themselves, like the Material 3 date picker. Call once, first thing in `main`.
 */
fun normalizeDefaultTimeZone() {
    val default = TimeZone.getDefault()
    try {
        ZoneId.of(default.id)
    } catch (_: DateTimeException) {
        TimeZone.setDefault(TimeZone.getTimeZone(default.toZoneId()))
    }
}
