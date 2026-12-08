package io.github.ammaralghifary.blueprint.actions

import io.github.ammaralghifary.blueprint.model.SduiAction
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

private val METHODS = setOf("GET", "POST", "PUT", "PATCH", "DELETE")

/**
 * `api_call`: asks the host to call [endpoint] on its own server. Blueprint sends nothing itself: the
 * [SduiApiExecutor] does, so base URL, credentials and headers stay in the app.
 *
 * [method] is `GET`, `POST`, `PUT`, `PATCH` or `DELETE`. [endpoint] is a path relative to the host's base
 * URL. Anything that could leave it is refused: a scheme, a leading `/`, `//`, a backslash, `..`, `@`, `#`,
 * whitespace or control characters, also percent-encoded dots, slashes and `%`. A payload that breaks these
 * rules decodes to an `UnknownAction`; constructing one in code throws [IllegalArgumentException].
 *
 * [toString] contains neither the endpoint nor the body.
 *
 * @author Ammar Al Ghifary
 */
@Serializable
public data class ApiCallAction(
    val method: String,
    val endpoint: String,
    /** Sent as it is; JSON types are kept. */
    val body: JsonObject? = null,
) : SduiAction {
    init {
        require(method in METHODS) { "Unsupported method" }
        require(isRelative(endpoint)) { "Endpoint is not a plain relative path" }
    }

    override fun toString(): String = "ApiCallAction"
}

private fun isRelative(endpoint: String): Boolean {
    if (endpoint.isEmpty() || endpoint.startsWith("/")) return false
    if (endpoint.any { it.isWhitespace() || it.isISOControl() || it == '\\' || it == '@' || it == '#' }) return false
    val lower = endpoint.lowercase()
    // %25 would let a second decoding produce any of the above.
    if ("%2f" in lower || "%5c" in lower || "%25" in lower) return false
    val dotted = lower.replace("%2e", ".")
    if (".." in dotted || "//" in dotted) return false
    // A colon in the first segment would read as a scheme.
    return ':' !in endpoint.substringBefore('/').substringBefore('?')
}

/**
 * Performs an [ApiCallAction] for the controller, after the [SduiActionHandler] returned
 * [ActionResult.NotHandled] for it.
 *
 * @author Ammar Al Ghifary
 */
public fun interface SduiApiExecutor {
    /** Sends the request. Return the response whatever its status; throw only when there is none. */
    public suspend fun execute(action: ApiCallAction): SduiApiResponse
}

/**
 * What the server answered. [toString] gives the status only.
 *
 * @author Ammar Al Ghifary
 */
public class SduiApiResponse(
    public val status: Int,
    public val headers: Map<String, List<String>> = emptyMap(),
    public val body: String = "",
) {
    /** The first value of the header [name], ignoring case, or null. */
    public fun header(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.firstOrNull()

    override fun toString(): String = "SduiApiResponse(status=$status)"
}
