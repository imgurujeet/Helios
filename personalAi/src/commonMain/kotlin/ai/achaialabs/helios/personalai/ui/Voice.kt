package ai.achaialabs.helios.personalai.ui

import androidx.compose.runtime.Composable

/** Reads text aloud with the phone's own text-to-speech (fully on-device). */
interface Speaker {
    /** False where speech isn't supported; the UI then hides the speak buttons. */
    val available: Boolean
    /** Id of the message being read right now, or null. */
    val speakingId: Long?
    fun speak(id: Long, text: String)
    fun stop()
}

/** A [Speaker] tied to the composition; released when it leaves. */
@Composable
expect fun rememberSpeaker(): Speaker

/**
 * Returns a function that starts voice typing and delivers what the user said,
 * or null when voice input isn't available on this device.
 */
@Composable
expect fun rememberVoiceInput(onText: (String) -> Unit): (() -> Unit)?
