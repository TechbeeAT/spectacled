package at.techbee.spectacled.screens.account.presentation

import io.ktor.http.HttpStatusCode
import org.jetbrains.compose.resources.StringResource
import spectacled.shared.generated.resources.Res
import spectacled.shared.generated.resources.account_error_not_caldav
import spectacled.shared.generated.resources.account_error_server_unreachable

/**
 * A plain-language hint for an HTTP status that ended account discovery, or null where the
 * technical message from the data layer is more useful (e.g. a blocked redirect).
 *
 * Discovery sends PROPFIND, which a CalDAV server answers with 207 Multi-Status. A plain 200, or a
 * server that rejects the method (400, 405, 501), means the address is an ordinary web page rather
 * than a CalDAV endpoint - by far the most common cause is a mistyped or incomplete URL.
 */
internal fun discoveryFailureHint(status: HttpStatusCode): StringResource? = when (status) {
    HttpStatusCode.OK,
    HttpStatusCode.BadRequest,
    HttpStatusCode.NotFound,
    HttpStatusCode.MethodNotAllowed,
    HttpStatusCode.NotImplemented -> Res.string.account_error_not_caldav
    // Gateway errors come from a proxy (ours or a reverse proxy) that couldn't reach the server.
    HttpStatusCode.BadGateway,
    HttpStatusCode.GatewayTimeout -> Res.string.account_error_server_unreachable
    else -> null
}

/** The status in a short, readable form for the detail line under a hint. */
internal fun HttpStatusCode.toDetail(): String = "HTTP $value $description"
