package ai.achaialabs.helios.personalai.ui

import androidx.compose.runtime.Composable

/** No offline model runtime on iOS yet, so there is nothing to import. */
@Composable
actual fun rememberModelFilePicker(onPicked: (String) -> Unit): () -> Unit = {}
