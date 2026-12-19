package ai.achaialabs.helios.personalai.ui

import ai.achaialabs.helios.personalai.engine.OnDeviceModelStatus
import ai.achaialabs.helios.personalai.library.LibraryPrompt
import ai.achaialabs.helios.personalai.model.AiEngineMode
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

// ---------------------------------------------------------------------------
// Status strip: offline model + "what Helios knows" in one quiet card
// ---------------------------------------------------------------------------

@Composable
internal fun StatusStrip(
    mode: AiEngineMode,
    model: ModelUiState,
    usableCount: Int,
    pendingCount: Int,
    onOpenModel: () -> Unit,
    onDownloadModel: () -> Unit,
    onManageContext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            // Model row shows in both modes, so Download is always reachable.
            StripRow(
                icon = { HeliosAiGlyph(size = 22.dp, rotate = false) },
                title = when {
                    model.installed -> model.info?.name ?: "Offline AI"
                    model.downloading -> "Adding offline model…"
                    else -> "Offline AI model"
                },
                subtitle = null,
                onClick = onOpenModel,
                trailing = {
                    if (!model.installed && !model.downloading &&
                        (model.status == OnDeviceModelStatus.DOWNLOADABLE || model.canImport)
                    ) {
                        Button(
                            onClick = onDownloadModel,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(32.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = HeliosColors.SunOrange, contentColor = Color.White)
                        ) { Text("Download", style = MaterialTheme.typography.labelLarge) }
                    } else ModelBadge(model)
                }
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )
            StripRow(
                icon = { Icon(Icons.Rounded.Person, null, tint = HeliosAiGradient.Coral, modifier = Modifier.size(18.dp)) },
                title = when (usableCount) {
                    0 -> "My Context"
                    else -> "My Context · $usableCount"
                },
                subtitle = null,
                onClick = onManageContext,
                trailing = {
                    if (pendingCount > 0) StatusBadge("$pendingCount to review", HeliosColors.SunOrange)
                    else Icon(Icons.Rounded.ChevronRight, "Manage My Context", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            )
        }
    }
}

/** Short state badge for the offline model. */
@Composable
internal fun ModelBadge(model: ModelUiState) = when {
    model.installed -> StatusBadge("Installed", Color(0xFF4CAF50))
    model.downloading -> StatusBadge(model.fraction?.let { "${(it * 100).toInt()}%" } ?: "Adding…", HeliosColors.SunOrange)
    else -> StatusBadge("Not installed", MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun StatusBadge(text: String, color: Color) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

/**
 * Everything about the offline model in one place: is it installed, add it
 * (download or import a file), check it really works, or clear it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OfflineModelPanel(
    model: ModelUiState,
    onDownload: () -> Unit,
    onImport: () -> Unit,
    onCheck: () -> Unit,
    onClear: () -> Unit
) {
    val name = model.info?.name ?: "Offline AI model"
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.5f))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HeliosAiGlyph(size = 24.dp, rotate = false)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(name, fontWeight = FontWeight.SemiBold)
                Text(
                    when {
                        model.installed -> "On this phone" + (if (model.storageMb > 0) " · ${model.storageMb} MB" else "")
                        model.downloading -> model.progress ?: "Adding…"
                        model.status == OnDeviceModelStatus.DOWNLOADABLE ->
                            "Smarter offline prompts" + (model.info?.sizeMb?.let { " · $it MB" } ?: "")
                        model.canImport -> "Smarter offline prompts · about 584 MB"
                        else -> "Not supported on this phone · built-in engine is used"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ModelBadge(model)
        }

        AnimatedVisibility(visible = model.downloading) {
            val f = model.fraction
            val bar = Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(50))
            if (f != null) LinearProgressIndicator(progress = { f }, modifier = bar, color = HeliosColors.SunOrange)
            else LinearProgressIndicator(modifier = bar, color = HeliosColors.SunOrange)
        }

        model.error?.let {
            Spacer(Modifier.height(8.dp))
            Text("Couldn't add the model: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        model.checkResult?.let { check ->
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (check.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline, null,
                    tint = if (check.ok) Color(0xFF4CAF50) else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(check.message, style = MaterialTheme.typography.bodySmall)
            }
        }

        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (model.installed) {
                OutlinedButton(onClick = onCheck, enabled = !model.checking, shape = RoundedCornerShape(50)) {
                    if (model.checking) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = HeliosColors.SunOrange)
                        Spacer(Modifier.width(8.dp))
                        Text("Checking…")
                    } else Text("Check model")
                }
            } else if (!model.downloading) {
                if (model.status == OnDeviceModelStatus.DOWNLOADABLE || model.canImport) {
                    Button(
                        onClick = onDownload,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = HeliosColors.SunOrange, contentColor = Color.White)
                    ) { Text("Download") }
                }
                if (model.canImport) {
                    OutlinedButton(onClick = onImport, shape = RoundedCornerShape(50)) { Text("Import file") }
                }
            }
            if (model.installed || model.downloading || model.storageMb > 0) {
                TextButton(onClick = onClear) {
                    Text(if (model.downloading) "Cancel" else "Clear", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun StripRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String?,
    onClick: (() -> Unit)?,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing()
    }
}

// ---------------------------------------------------------------------------
// Helios library: image cards + full search
// ---------------------------------------------------------------------------

@Composable
internal fun LibrarySection(
    title: String,
    prompts: List<LibraryPrompt>,
    onPick: (LibraryPrompt) -> Unit,
    onSearchAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Tap one to make it yours",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onSearchAll) {
                Text("Search all", color = HeliosColors.Accent, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(prompts, key = { it.id }) { prompt ->
                LibraryCard(prompt = prompt, onClick = { onPick(prompt) }, modifier = Modifier.width(140.dp))
            }
        }
    }
}

@Composable
internal fun LibraryCard(prompt: LibraryPrompt, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(modifier.clip(shape).clickable(onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.8f)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (prompt.imageUrl != null) {
                AsyncImage(
                    model = prompt.imageUrl,
                    contentDescription = prompt.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            // Soft fade so the badges stay readable on bright images.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Transparent, Color.Transparent)))
            )
            Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (prompt.isVideo) Badge(Icons.Rounded.PlayArrow)
                if (prompt.isPremium) Badge(Icons.Rounded.WorkspacePremium)
            }
        }
        Text(
            prompt.title,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 2.dp, end = 2.dp, top = 6.dp, bottom = 2.dp)
        )
        prompt.category?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

@Composable
private fun Badge(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Box(
        Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)).padding(4.dp)
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(13.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibrarySearchSheet(
    query: String,
    results: List<LibraryPrompt>,
    searching: Boolean,
    onQueryChange: (String) -> Unit,
    onPick: (LibraryPrompt) -> Unit,
    onDismiss: () -> Unit
) {
    LaunchedEffect(Unit) { onQueryChange(query) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text("Helios library", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Pick a prompt and Personal AI adapts it to you",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(50),
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = {
                    if (searching) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = HeliosColors.SunOrange)
                    else if (query.isNotEmpty()) IconButton(onClick = { onQueryChange("") }) { Icon(Icons.Rounded.Close, "Clear") }
                },
                placeholder = { Text("Search portraits, logos, reels, posters…") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = HeliosColors.SunOrange,
                    cursorColor = HeliosColors.SunOrange
                )
            )
            Spacer(Modifier.height(12.dp))
            if (results.isEmpty() && !searching) {
                Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (query.isBlank()) "Loading popular prompts…" else "No prompts found for \"$query\"",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 32.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp)
                ) {
                    items(results, key = { it.id }) { prompt ->
                        LibraryCard(prompt = prompt, onClick = { onPick(prompt) })
                    }
                }
            }
        }
    }
}
