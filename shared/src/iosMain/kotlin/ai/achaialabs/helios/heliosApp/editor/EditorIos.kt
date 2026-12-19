package ai.achaialabs.helios.heliosApp.editor

import ai.achaialabs.helios.heliosApp.domain.model.PickedVideo
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

// iOS: AI video editing isn't wired up yet. The scheduler reports unsupported,
// so the "Create with this style" button stays hidden there.

@Composable
actual fun rememberVideoPicker(onPicked: (PickedVideo?) -> Unit): () -> Unit = { onPicked(null) }

@Composable
actual fun EditVideoPlayer(url: String, token: String?, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) { Text("Open this video on Android to watch it") }
}

actual val editorPlatformModule: org.koin.core.module.Module = org.koin.dsl.module {
    single<EditJobScheduler> { UnsupportedEditJobScheduler }
    single<EditMediaActions> {
        object : EditMediaActions {
            override suspend fun saveToGallery(job: ai.achaialabs.helios.heliosApp.domain.model.EditJob) = "Not available on this device yet"
            override suspend fun share(job: ai.achaialabs.helios.heliosApp.domain.model.EditJob) = Unit
        }
    }
}
