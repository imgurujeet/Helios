package ai.achaialabs.helios.personalai.ui

import ai.achaialabs.helios.personalai.model.ContextSource
import ai.achaialabs.helios.personalai.model.SourceDocument
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** iOS: source connections are not available yet; users add context manually. */
@Composable
actual fun rememberContextSourceConnector(
    onStarted: (ContextSource) -> Unit,
    onImported: (ContextSource, List<SourceDocument>) -> Unit,
    onFailed: (ContextSource, String) -> Unit
): ContextSourceConnector = remember {
    object : ContextSourceConnector {
        override val supported: Set<ContextSource> = emptySet()
        override fun connect(source: ContextSource) = onFailed(source, "Not available on this device yet")
    }
}
