package ai.achaialabs.helios.personalai.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

private class AndroidSpeaker(context: Context) : Speaker {
    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    private var pending: Pair<Long, String>? = null
    private var lastUtterance: String? = null
    override val available = true
    override var speakingId: Long? by mutableStateOf(null)
        private set

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        main.post {
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts.language = Locale.getDefault()
                tts.setSpeechRate(1.0f)
                pending?.let { (id, text) -> speak(id, text) }
            } else if (pending != null) {
                speakingId = null
            }
            pending = null
        }
    }.apply {
        setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                if (utteranceId == lastUtterance) main.post { speakingId = null }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                main.post { speakingId = null }
            }
        })
    }

    override fun speak(id: Long, text: String) {
        speakingId = id
        if (!ready) {
            pending = id to text
            return
        }
        tts.stop()
        // TTS has an input limit; read long prompts in sentence-sized pieces.
        val chunks = chunk(text.replace(Regex("[*#_`]"), ""), TextToSpeech.getMaxSpeechInputLength() - 100)
        chunks.forEachIndexed { i, piece ->
            val utterance = "helios-$id-$i"
            if (i == chunks.lastIndex) lastUtterance = utterance
            tts.speak(piece, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, utterance)
        }
    }

    override fun stop() {
        pending = null
        if (ready) tts.stop()
        speakingId = null
    }

    fun release() {
        runCatching { tts.stop(); tts.shutdown() }
    }

    private fun chunk(text: String, max: Int): List<String> {
        if (text.length <= max) return listOf(text)
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        text.split(Regex("(?<=[.!?\\n])\\s+")).forEach { sentence ->
            if (sb.length + sentence.length + 1 > max && sb.isNotEmpty()) {
                out += sb.toString(); sb.clear()
            }
            sb.append(sentence.take(max)).append(' ')
        }
        if (sb.isNotBlank()) out += sb.toString()
        return out
    }
}

@Composable
actual fun rememberSpeaker(): Speaker {
    val context = LocalContext.current
    val speaker = remember { AndroidSpeaker(context) }
    DisposableEffect(speaker) { onDispose { speaker.release() } }
    return speaker
}

@Composable
actual fun rememberVoiceInput(onText: (String) -> Unit): (() -> Unit)? {
    val context = LocalContext.current
    val callback = rememberUpdatedState(onText)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                ?.takeIf { it.isNotBlank() }?.let { callback.value(it) }
        }
    }
    return {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Tell Helios what to create")
        }
        try {
            launcher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Voice typing isn't available on this phone", Toast.LENGTH_SHORT).show()
        }
    }
}
