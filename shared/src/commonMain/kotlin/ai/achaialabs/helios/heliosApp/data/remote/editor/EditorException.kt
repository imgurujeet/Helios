package ai.achaialabs.helios.heliosApp.data.remote.editor

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * An error from the AI Video Editor API (or a local check that mirrors one).
 * [message] is already user-safe; [userMessage] adds the app's wording per code.
 */
class EditorException(
    val status: Int,
    val code: String,
    override val message: String,
    val details: JsonObject? = null,
    val retryAfterSeconds: Long? = null
) : Exception(message) {

    private fun detail(key: String): String? =
        details?.get(key)?.jsonPrimitive?.contentOrNull

    /** Text to show the user, following the API contract's table. */
    val userMessage: String
        get() = when (code) {
            "forbidden" -> "Create an account to edit videos"
            "not_found" -> "AI editing isn't available for this video anymore"
            "payload_too_large" -> detail("max_mb")?.let { "Video is larger than $it MB" } ?: message
            "unsupported_media_type" -> "That file isn't a supported video"
            "validation_failed" -> detail("max_seconds")?.let { "Video must be $it s or shorter" } ?: message
            "rate_limited" -> when (detail("reason")) {
                "active_limit" -> "You already have a video being edited"
                else -> message
            }
            "service_unavailable" -> "Editor is busy, try again in a few minutes"
            SIGN_IN -> "Sign in to edit videos"
            NETWORK -> "Couldn't reach the editor. Check your connection and try again."
            else -> message
        }

    val isRetryableLater: Boolean get() = status == 429 || status == 503 || code == NETWORK

    companion object {
        const val SIGN_IN = "sign_in_required"
        const val NETWORK = "network_error"
        const val LOCAL = "local_check"

        fun signInRequired() = EditorException(401, SIGN_IN, "Sign in to edit videos")
        fun network(cause: Throwable? = null) =
            EditorException(0, NETWORK, "Couldn't reach the editor").also { if (cause != null) it.initCause(cause) }
        fun local(message: String) = EditorException(0, LOCAL, message)
    }
}
