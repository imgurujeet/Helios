package ai.achaialabs.helios.personalai.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

private object NoSpeaker : Speaker {
    override val available = false
    override val speakingId: Long? = null
    override fun speak(id: Long, text: String) {}
    override fun stop() {}
}

@Composable
actual fun rememberSpeaker(): Speaker = remember { NoSpeaker }

@Composable
actual fun rememberVoiceInput(onText: (String) -> Unit): (() -> Unit)? = null
