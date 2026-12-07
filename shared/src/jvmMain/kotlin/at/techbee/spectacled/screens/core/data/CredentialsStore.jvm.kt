package at.techbee.spectacled.screens.core.data

import at.techbee.spectacled.SpectacledVariant
import eu.anifantakis.lib.ksafe.KSafe
import eu.anifantakis.lib.ksafe.KSafeConfig
import eu.anifantakis.lib.ksafe.KSafeWriteMode
import io.ktor.http.Url

actual class PlatformCredentialStore(
    variant: SpectacledVariant
) : CredentialStore {

    // Own namespace per app, see PlatformUserAppPreferencesStore
    private val ksafe = KSafe(CREDENTIALS_FILE_NAME, config = KSafeConfig(appNamespace = variant.appId))

    // The store all three apps shared before they had a namespace. KSafe leaves it and its key
    // in place, so credentials saved by an older version can still be read from here. Opened
    // only when needed, so it isn't created for users who never had an older version.
    private val legacyKsafe by lazy { KSafe(CREDENTIALS_FILE_NAME) }

    actual override suspend fun save(credentials: Credentials) {
        ksafe.put(credentials.server.toString(), credentials, KSafeWriteMode.Encrypted())
    }

    actual override suspend fun load(server: Url): Credentials? {
        ksafe.get<Credentials?>(server.toString(), null)?.let { return it }
        // A removed account must not come back from the old store
        if (ksafe.get(removedKey(server), false)) return null
        // Not moved over yet: take it from the old store and keep it in the new one
        val legacy = runCatching { legacyKsafe.get<Credentials?>(server.toString(), null) }.getOrNull()
            ?: return null
        save(legacy)
        return legacy
    }

    actual override suspend fun clear(server: Url) {
        ksafe.delete(server.toString())
        ksafe.put(removedKey(server), true, KSafeWriteMode.Plain)
    }

    private fun removedKey(server: Url) = "removed:$server"
}
