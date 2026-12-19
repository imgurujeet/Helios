package ai.achaialabs.helios.personalai.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState

@Composable
actual fun rememberModelFilePicker(onPicked: (String) -> Unit): () -> Unit {
    val callback = rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { callback.value(it.toString()) }
    }
    // .litertlm has no registered MIME type, so allow any file; the model checks the name.
    return { launcher.launch(arrayOf("*/*")) }
}
