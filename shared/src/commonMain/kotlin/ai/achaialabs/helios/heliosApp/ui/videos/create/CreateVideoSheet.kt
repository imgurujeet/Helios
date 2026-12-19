package ai.achaialabs.helios.heliosApp.ui.videos.create

import ai.achaialabs.helios.heliosApp.domain.model.EditStyleHint
import ai.achaialabs.helios.heliosApp.editor.rememberVideoPicker
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

private val Amber = Color(0xFFF59E0B)
private val Coral = Color(0xFFFF6B6B)
private val Violet = Color(0xFF8B5CF6)
private val BrandGradient = Brush.linearGradient(listOf(Amber, Coral, Violet))

/**
 * "Create with this style": rules, today's quota, then pick a video, check it on
 * the phone and hand it to the background upload. Closes once started.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateVideoSheet(
    promptId: String,
    hint: EditStyleHint? = null,
    onDismiss: () -> Unit,
    onOpenMyEdits: () -> Unit,
    onStarted: () -> Unit,
    viewModel: CreateVideoViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pick = rememberVideoPicker { viewModel.onPicked(it) }

    LaunchedEffect(promptId) { viewModel.open(promptId, hint) }
    LaunchedEffect(state.started) { if (state.started) onStarted() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 18.dp)
                .navigationBarsPadding()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(BrandGradient),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Create with this style", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        state.style?.title ?: hint?.title ?: "AI video edit",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            when {
                state.loading -> Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Amber)
                }

                state.blocker != null -> {
                    Notice(state.blocker!!)
                    Spacer(Modifier.height(18.dp))
                    OutlinedButton(onClick = onOpenMyEdits, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                        Text("Open My edits")
                    }
                }

                else -> {
                    val style = state.style!!
                    val usage = state.usage
                    Rules(
                        maxSeconds = style.maxVideoSeconds,
                        maxMb = style.maxUploadMb,
                        retentionDays = usage?.retentionDays ?: 7
                    )
                    if (usage != null) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "${usage.remainingToday} of ${usage.maxJobsPerDay} edits left today",
                            style = MaterialTheme.typography.labelLarge,
                            color = Amber
                        )
                    }
                    Spacer(Modifier.height(16.dp))

                    state.pickError?.let {
                        Notice(it, isError = true)
                        Spacer(Modifier.height(12.dp))
                    }

                    val picked = state.picked
                    if (picked == null) {
                        GradientButton("Choose a video", Icons.Rounded.VideoLibrary, onClick = pick)
                    } else {
                        PickedRow(
                            name = picked.displayName,
                            details = listOfNotNull(
                                picked.durationSeconds?.let { "${it.roundToInt()} s" },
                                picked.sizeBytes?.let { formatMb(it) }
                            ).joinToString(" · "),
                            onClear = viewModel::clearPick
                        )
                        Spacer(Modifier.height(14.dp))
                        GradientButton("Start AI edit", Icons.Rounded.AutoAwesome, onClick = viewModel::confirm)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "You can leave the app. We'll notify you when it's ready.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "See my edits",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenMyEdits)
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Rules(maxSeconds: Int, maxMb: Int, retentionDays: Int) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Rule("MP4 or MOV, up to $maxSeconds seconds")
        Rule("Up to $maxMb MB")
        Rule("Editing usually takes a few minutes")
        Rule("Your edit is kept for $retentionDays days. Save it to keep it.")
    }
}

@Composable
private fun Rule(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.CheckCircle, null, tint = Amber, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Notice(text: String, isError: Boolean = false) {
    val color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isError) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Info, null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = if (isError) color else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun PickedRow(name: String, details: String, onClear: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, Amber.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.VideoLibrary, null, tint = Amber)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (details.isNotEmpty()) {
                Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        IconButton(onClick = onClear) { Icon(Icons.Rounded.Close, "Choose another video") }
    }
}

@Composable
internal fun GradientButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp)).background(BrandGradient),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White),
        shape = RoundedCornerShape(26.dp)
    ) {
        Icon(icon, null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}

internal fun formatMb(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 10) "${mb.roundToInt()} MB" else "${(mb * 10).roundToInt() / 10.0} MB"
}
