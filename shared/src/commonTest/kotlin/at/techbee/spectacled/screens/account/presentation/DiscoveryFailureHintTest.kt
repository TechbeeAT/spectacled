package at.techbee.spectacled.screens.account.presentation

import io.ktor.http.HttpStatusCode
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.account_error_not_caldav
import spectacled.shared.generated.resources.account_error_server_unreachable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DiscoveryFailureHintTest {

    @Test
    fun webPageInsteadOfCalDavGetsTheUrlHint() {
        listOf(
            HttpStatusCode.OK,
            HttpStatusCode.BadRequest,
            HttpStatusCode.NotFound,
            HttpStatusCode.MethodNotAllowed,
            HttpStatusCode.NotImplemented,
        ).forEach { status ->
            assertEquals(Res.string.account_error_not_caldav, status.toDiscoveryHint(), "for $status")
        }
    }

    @Test
    fun gatewayErrorsGetTheUnreachableHint() {
        assertEquals(Res.string.account_error_server_unreachable, HttpStatusCode.BadGateway.toDiscoveryHint())
        assertEquals(Res.string.account_error_server_unreachable, HttpStatusCode.GatewayTimeout.toDiscoveryHint())
    }

    @Test
    fun otherStatusesKeepTheTechnicalMessage() {
        // Forbidden and ServiceUnavailable also carry blocked-redirect and too-many-redirects failures.
        listOf(
            HttpStatusCode.Forbidden,
            HttpStatusCode.ServiceUnavailable,
            HttpStatusCode.InternalServerError,
            HttpStatusCode.MultiStatus,
        ).forEach { status ->
            assertNull(status.toDiscoveryHint(), "for $status")
        }
    }

    @Test
    fun detailShowsCodeAndDescription() {
        assertEquals("HTTP 405 Method Not Allowed", HttpStatusCode.MethodNotAllowed.toDetail())
    }
}
