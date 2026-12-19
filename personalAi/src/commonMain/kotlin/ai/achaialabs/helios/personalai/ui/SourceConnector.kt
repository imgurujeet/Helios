package ai.achaialabs.helios.personalai.ui

import ai.achaialabs.helios.personalai.model.ContextSource
import ai.achaialabs.helios.personalai.model.SourceDocument
import androidx.compose.runtime.Composable

/**
 * Interactive connection to a context source. Each call shows the system's own
 * consent / picker UI, so Helios only ever sees what the user explicitly allows:
 * Google's account consent screen, or the document / photo picker.
 */
interface ContextSourceConnector {
    val supported: Set<ContextSource>
    fun connect(source: ContextSource)
}

@Composable
expect fun rememberContextSourceConnector(
    onStarted: (ContextSource) -> Unit,
    onImported: (ContextSource, List<SourceDocument>) -> Unit,
    onFailed: (ContextSource, String) -> Unit
): ContextSourceConnector
