package ai.achaialabs.helios.personalai.ui

import androidx.compose.runtime.Composable

/**
 * Returns a function that opens the system file picker for an offline model
 * file and reports the picked file (a content URI on Android).
 */
@Composable
expect fun rememberModelFilePicker(onPicked: (String) -> Unit): () -> Unit
