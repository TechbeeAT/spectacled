package at.techbee.spectacled.screens.core.data

import at.techbee.spectacled.SpectacledVariant
import eu.anifantakis.lib.ksafe.KSafeConfig

/**
 * KSafe on the JVM keeps every store in one directory per OS user (~/.eu_anifantakis_ksafe) with
 * its keys in one OS vault namespace, shared by every KSafe app of that user. Without a namespace
 * Journals, Notes and Tasks open the same files: an app running next to another one writes back
 * its stale copy over the other's changes (losing saved credentials), and on Windows a file held
 * open by one app can make the other's writes fail.
 * With a namespace each app gets its own subdirectory and keys. KSafe copies a store it finds in
 * the shared directory into the namespace once and recovers its key from the shared namespace, so
 * data saved by earlier versions stays readable. Data files and the old key are left in place.
 */
internal fun ksafeConfig(variant: SpectacledVariant) = KSafeConfig(appNamespace = variant.appId)
