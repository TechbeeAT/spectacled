package at.techbee.spectacled.screens.core.data

import at.techbee.spectacled.SpectacledVariant
import eu.anifantakis.lib.ksafe.KSafe
import eu.anifantakis.lib.ksafe.KSafeWriteMode
import io.ktor.http.Url

actual class PlatformCredentialStore(
    variant: SpectacledVariant
) : CredentialStore {

    // The namespace keeps the apps apart: without it Journals, Notes and Tasks share one file
    // and one key in the user's home, see ksafeConfig()
    private val ksafe = KSafe(CREDENTIALS_FILE_NAME, config = ksafeConfig(variant))

    actual override suspend fun save(credentials: Credentials) {
        ksafe.put(credentials.server.toString(), credentials, KSafeWriteMode.Encrypted())
    }

    actual override suspend fun load(server: Url): Credentials? = ksafe.get(server.toString(), null)

    actual override suspend fun clear(server: Url) {
        ksafe.delete(server.toString())
    }
}
