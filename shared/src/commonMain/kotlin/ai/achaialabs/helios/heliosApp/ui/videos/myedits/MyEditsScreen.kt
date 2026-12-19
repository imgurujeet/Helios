package ai.achaialabs.helios.heliosApp.ui.videos.myedits

import ai.achaialabs.helios.heliosApp.domain.model.EditJob
import ai.achaialabs.helios.heliosApp.domain.model.EditJobStatus
import ai.achaialabs.helios.heliosApp.editor.EditVideoPlayer
import ai.achaialabs.helios.heliosApp.ui.videos.create.formatMb
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt
import kotlin.time.Clock

private val Amber = Color(0xFFF59E0B)
private val Coral = Color(0xFFFF6B6B)
private val Violet = Color(0xFF8B5CF6)
private val Green = Color(0xFF22C55E)

/** The user's AI video edits: progress, watch, save, share, retry, delete. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyEditsScreen(
    onBack: () -> Unit,
    onBrowseVideos: () -> Unit,
    viewModel: MyEditsViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var confirmDelete by remember { mutableStateOf<EditJob?>(null) }

    DisposableEffect(Unit) {
        viewModel.start()
        onDispose { viewModel.stop() }
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My edits", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) { Icon(Icons.Rounded.Refresh, "Refresh") }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading && state.jobs.isEmpty() ->
                    CircularProgressIndicator(Modifier.align(Alignment.Center), color = Amber)

                state.jobs.isEmpty() -> EmptyEdits(
                    error = state.error,
                    onRetry = { viewModel.refresh() },
                    onBrowse = onBrowseVideos,
                    modifier = Modifier.align(Alignment.Center)
                )

                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    state.usage?.let { u ->
                        item(key = "usage") {
                            Text(
                                "${u.remainingToday} of ${u.maxJobsPerDay} edits left today · kept ${u.retentionDays} days",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(state.jobs, key = { it.id }) { job ->
                        EditCard(
                            job = job,
                            busy = job.id in state.busyIds,
                            onPlay = { viewModel.play(job) },
                            onSave = { viewModel.save(job) },
                            onShare = { viewModel.share(job) },
                            onRetry = { viewModel.retry(job) },
                            onCancel = { viewModel.cancel(job) },
                            onDelete = { confirmDelete = job }
                        )
                    }
                }
            }
        }
    }

    confirmDelete?.let { job ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete this edit?") },
            text = { Text("The edited video will be removed from Helios. Videos you saved to your gallery stay there.") },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(job); confirmDelete = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Keep") } }
        )
    }

    state.playing?.let { job ->
        val video = job.video
        if (video != null) {
            Dialog(
                onDismissRequest = { viewModel.play(null) },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    EditVideoPlayer(url = video.url, token = viewModel.token, modifier = Modifier.fillMaxSize())
                    Row(
                        Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { viewModel.play(null) }) {
                            Icon(Icons.Rounded.Close, "Close", tint = Color.White)
                        }
                        Text(
                            job.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.save(job) }) {
                            Icon(Icons.Rounded.Download, "Save to gallery", tint = Color.White)
                        }
                        IconButton(onClick = { viewModel.share(job) }) {
                            Icon(Icons.Rounded.Share, "Share", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyEdits(error: String?, onRetry: () -> Unit, onBrowse: () -> Unit, modifier: Modifier) {
    Column(modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(72.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Amber, Coral, Violet))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(
            if (error != null) "Couldn't load your edits" else "No edits yet",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            error ?: "Open a video and tap \"Create with this style\" to turn your own clip into that look.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = if (error != null) onRetry else onBrowse) {
            Text(if (error != null) "Try again" else "Browse videos")
        }
    }
}

@Composable
private fun EditCard(
    job: EditJob,
    busy: Boolean,
    onPlay: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val done = job.status == EditJobStatus.Completed && job.video != null
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(if (done) Modifier.clickable(onClick = onPlay) else Modifier)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusIcon(job)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    job.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    statusLine(job),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
            if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Amber)
        }

        if (job.status.isRunning) {
            Spacer(Modifier.height(12.dp))
            val fraction = when {
                job.status == EditJobStatus.Uploading -> job.uploadProgress
                job.totalSteps > 0 -> job.step.toFloat() / job.totalSteps
                else -> null
            }
            if (fraction != null) {
                LinearProgressIndicator(
                    progress = { fraction.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = Amber,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = Amber,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            }
        }

        val actions = buildList {
            when (job.status) {
                EditJobStatus.Completed -> if (job.video != null) {
                    add(Action("Watch", Icons.Rounded.PlayArrow, onPlay))
                    add(Action("Save", Icons.Rounded.Download, onSave))
                    add(Action("Share", Icons.Rounded.Share, onShare))
                }
                EditJobStatus.Failed -> if (job.canRetry) add(Action("Try again", Icons.Rounded.Refresh, onRetry))
                EditJobStatus.Queued, EditJobStatus.Processing -> add(Action("Cancel", Icons.Rounded.Close, onCancel))
                else -> Unit
            }
            if (job.status != EditJobStatus.Uploading && job.status != EditJobStatus.Cancelling) {
                add(Action("Delete", Icons.Rounded.DeleteOutline, onDelete))
            }
        }
        if (actions.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                actions.forEach { a ->
                    TextButton(onClick = a.onClick, enabled = !busy, contentPadding = PaddingValues(horizontal = 10.dp)) {
                        Icon(a.icon, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(a.label)
                    }
                }
            }
        }
    }
}

private data class Action(val label: String, val icon: ImageVector, val onClick: () -> Unit)

@Composable
private fun StatusIcon(job: EditJob) {
    val (icon, tint) = when (job.status) {
        EditJobStatus.Completed -> Icons.Rounded.PlayArrow to Green
        EditJobStatus.Failed -> Icons.Rounded.ErrorOutline to MaterialTheme.colorScheme.error
        EditJobStatus.Expired -> Icons.Rounded.Timer to MaterialTheme.colorScheme.onSurfaceVariant
        EditJobStatus.Cancelled -> Icons.Rounded.Close to MaterialTheme.colorScheme.onSurfaceVariant
        EditJobStatus.Queued -> Icons.Rounded.HourglassEmpty to Amber
        else -> Icons.Rounded.AutoAwesome to Amber
    }
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = tint)
    }
}

private fun statusLine(job: EditJob): String = when (job.status) {
    EditJobStatus.Uploading -> job.uploadProgress?.let { "Uploading ${(it * 100).roundToInt()}%" } ?: "Uploading"
    EditJobStatus.Queued -> when (val q = job.queuePosition) {
        null -> "Waiting in line"
        0 -> "You're next"
        1 -> "1 video ahead of you"
        else -> "$q videos ahead of you"
    }
    EditJobStatus.Processing -> buildString {
        append(job.progressLabel ?: "Editing")
        if (job.totalSteps > 0) append(" · step ${job.step} of ${job.totalSteps}")
    }
    EditJobStatus.Cancelling -> "Cancelling…"
    EditJobStatus.Completed -> buildString {
        append("Ready")
        job.video?.durationSeconds?.let { append(" · ${it.roundToInt()} s") }
        job.video?.fileSize?.let { append(" · ${formatMb(it)}") }
        daysLeft(job)?.let { append(" · $it") }
    }
    EditJobStatus.Failed -> job.error ?: "Something went wrong"
    EditJobStatus.Cancelled -> "Cancelled"
    EditJobStatus.Expired -> "Expired. Edits are kept for a limited time."
}

private fun daysLeft(job: EditJob): String? {
    val exp = job.expiresAt ?: return null
    val left = exp - Clock.System.now()
    val days = left.inWholeDays
    return when {
        left.isNegative() -> null
        days >= 1 -> "expires in $days day${if (days == 1L) "" else "s"}"
        else -> "expires in ${left.inWholeHours.coerceAtLeast(1)} h"
    }
}
