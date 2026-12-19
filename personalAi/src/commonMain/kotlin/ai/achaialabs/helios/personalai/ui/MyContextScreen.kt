package ai.achaialabs.helios.personalai.ui

import ai.achaialabs.helios.personalai.model.ContextCategory
import ai.achaialabs.helios.personalai.model.ContextItem
import ai.achaialabs.helios.personalai.model.ContextSource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel

/**
 * My Context: everything Helios knows about the user, where it came from, and
 * full control over it (review, edit, switch off, delete, connect sources).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyContextScreen(
    onBack: () -> Unit,
    viewModel: MyContextViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    var editing by remember { mutableStateOf<EditTarget?>(null) }
    var consentFor by remember { mutableStateOf<ContextSource?>(null) }
    var disconnectFor by remember { mutableStateOf<ContextSource?>(null) }
    var confirmDeleteAll by remember { mutableStateOf(false) }

    val connector = rememberContextSourceConnector(
        onStarted = viewModel::onImportStarted,
        onImported = viewModel::onImported,
        onFailed = viewModel::onImportFailed
    )

    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it); viewModel.consumeMessage() }
    }

    val settings = settingsState.settings
    val disabled = settings.disabledCategories

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("My Context", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                actions = {
                    if (state.refreshing) {
                        CircularProgressIndicator(Modifier.padding(12.dp).size(20.dp), strokeWidth = 2.dp)
                    } else {
                        IconButton(onClick = viewModel::refreshNow) { Icon(Icons.Rounded.Refresh, "Refresh now") }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = EditTarget(null) },
                containerColor = HeliosColors.SunOrange,
                contentColor = Color.White
            ) { Icon(Icons.Rounded.Add, "Add something about you") }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { PrivacyBanner(cloudBackup = settings.cloudBackup) }

            item { SectionTitle("Connect sources (optional)") }
            item {
                SourceGrid(
                    connected = settings.connectedSources,
                    supported = connector.supported,
                    busy = state.busySource,
                    onConnect = { source -> consentFor = source },
                    onDisconnect = { source -> disconnectFor = source }
                )
            }

            if (state.suggestions.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { SectionTitle("Review suggestions (${state.suggestions.size})") }
                        TextButton(onClick = viewModel::dismissAll) { Text("Dismiss all") }
                        TextButton(onClick = viewModel::approveAll) { Text("Approve all", color = HeliosColors.Accent) }
                    }
                }
                item {
                    Text(
                        "Helios found these. They're not used until you approve them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(state.suggestions, key = { "s" + it.id }) { item ->
                    SuggestionRow(
                        item = item,
                        onApprove = { viewModel.approve(item) },
                        onEdit = { editing = EditTarget(item) },
                        onDismiss = { viewModel.delete(item) }
                    )
                }
            }

            val grouped = state.approved.groupBy { it.category }
            if (grouped.isEmpty()) {
                item { EmptyContext(onAdd = { editing = EditTarget(null) }) }
            }
            ContextCategory.entries.forEach { category ->
                val list = grouped[category] ?: return@forEach
                item(key = "h" + category.name) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { SectionTitle(category.title) }
                        if (category in disabled) {
                            Text("Not used", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                items(list, key = { it.id }) { item ->
                    ContextRow(
                        item = item,
                        categoryDisabled = category in disabled,
                        onToggle = { viewModel.setEnabled(item, it) },
                        onEdit = { editing = EditTarget(item) },
                        onDelete = { viewModel.delete(item) }
                    )
                }
            }

            item {
                Spacer(Modifier.height(8.dp))
                PersonalAiSettingsContent(
                    state = settingsState,
                    onEngineMode = viewModel::setEngineMode,
                    onAutoUpdate = viewModel::setAutoUpdate,
                    onCloudBackup = viewModel::setCloudBackup,
                    onCategoryUsed = viewModel::setCategoryUsed,
                    onDownloadModel = viewModel::downloadModel,
                    onDeleteModel = { viewModel.deleteModel() },
                    scrollable = false,
                    horizontalPadding = 0.dp
                )
            }
            item {
                TextButton(onClick = { confirmDeleteAll = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(6.dp))
                    Text("Delete all my context", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    editing?.let { target ->
        EditContextDialog(
            item = target.item,
            onDismiss = { editing = null },
            onSave = { category, label, value ->
                if (target.item == null) viewModel.add(category, label, value)
                else viewModel.edit(target.item, category, label, value)
                editing = null
            }
        )
    }

    consentFor?.let { source ->
        SourceConsentDialog(
            source = source,
            onAllow = {
                consentFor = null
                connector.connect(source)
            },
            onDismiss = { consentFor = null }
        )
    }

    disconnectFor?.let { source ->
        AlertDialog(
            onDismissRequest = { disconnectFor = null },
            title = { Text("Disconnect ${source.title}?") },
            text = { Text("Helios will stop reading ${source.title}. Do you also want to remove what it learned from it?") },
            confirmButton = {
                TextButton(onClick = { viewModel.disconnect(source, removeItems = true); disconnectFor = null }) {
                    Text("Disconnect & remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.disconnect(source, removeItems = false); disconnectFor = null }) {
                    Text("Just disconnect")
                }
            }
        )
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Delete everything?") },
            text = { Text("This removes all your personal context from this phone and from your Helios backup. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteEverything(); confirmDeleteAll = false }) {
                    Text("Delete all", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text("Cancel") } }
        )
    }
}

private data class EditTarget(val item: ContextItem?)

@Composable
private fun PrivacyBanner(cloudBackup: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(HeliosColors.SunOrange.copy(alpha = 0.10f))
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(Icons.Rounded.Shield, null, tint = HeliosColors.Accent)
        Spacer(Modifier.width(10.dp))
        Column {
            Text("You're in control", fontWeight = FontWeight.SemiBold)
            Text(
                "Helios only uses what you approve here. " +
                    if (cloudBackup) "It's stored on this phone and backed up to your Helios account."
                    else "It's stored only on this phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun ContextSource.icon(): ImageVector = when (this) {
    ContextSource.GMAIL -> Icons.Rounded.Email
    ContextSource.CALENDAR -> Icons.Rounded.CalendarMonth
    ContextSource.DRIVE -> Icons.Rounded.Folder
    ContextSource.DOCUMENT -> Icons.Rounded.Description
    ContextSource.PHOTO -> Icons.Rounded.Image
    ContextSource.MANUAL -> Icons.Rounded.Edit
}

private fun ContextSource.blurb(): String = when (this) {
    ContextSource.GMAIL -> "Your tone and role from recent sent emails"
    ContextSource.CALENDAR -> "Projects and routines from event titles"
    ContextSource.DRIVE -> "Projects from your file names"
    ContextSource.DOCUMENT -> "Pick text documents to learn from"
    ContextSource.PHOTO -> "Read text in photos, like a business card"
    ContextSource.MANUAL -> ""
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceGrid(
    connected: Set<ContextSource>,
    supported: Set<ContextSource>,
    busy: ContextSource?,
    onConnect: (ContextSource) -> Unit,
    onDisconnect: (ContextSource) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        maxItemsInEachRow = 2
    ) {
        (ContextSource.entries - ContextSource.MANUAL).forEach { source ->
            val isConnected = source in connected
            val available = source in supported
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .border(
                        1.dp,
                        if (isConnected) HeliosColors.SunOrange.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(18.dp)
                    )
                    .clickable(enabled = available && busy == null) {
                        if (isConnected) onDisconnect(source) else onConnect(source)
                    }
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(source.icon(), null, tint = HeliosColors.Accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(source.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    if (busy == source) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    source.blurb(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    when {
                        !available -> "Not available"
                        isConnected -> "Connected · tap to disconnect"
                        source.isGoogle -> "Connect"
                        else -> "Choose"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isConnected) HeliosColors.Accent else MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SuggestionRow(item: ContextItem, onApprove: () -> Unit, onEdit: () -> Unit, onDismiss: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .clickable(onClick = onEdit)
            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("${item.category.title} · ${item.label}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(item.value, fontWeight = FontWeight.Medium)
            Text("From ${item.source.title}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Dismiss") }
        IconButton(onClick = onApprove) { Icon(Icons.Rounded.Check, "Approve", tint = HeliosColors.Accent) }
    }
}

@Composable
private fun ContextRow(
    item: ContextItem,
    categoryDisabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (item.enabled && !categoryDisabled) 0.5f else 0.2f))
            .clickable(onClick = onEdit)
            .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(item.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(item.value, fontWeight = FontWeight.Medium)
            if (item.source != ContextSource.MANUAL) {
                Text("From ${item.source.title}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(
            checked = item.enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedTrackColor = HeliosColors.SunOrange, checkedThumbColor = Color.White)
        )
        IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, "Delete") }
    }
}

@Composable
private fun EmptyContext(onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HeliosAiGlyph(size = 72.dp)
        Text("Tell Helios about you", fontWeight = FontWeight.SemiBold)
        Text(
            "Add your work, business, audience or favourite tone, or connect a source. Everything is optional.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )
        Button(
            onClick = onAdd,
            colors = ButtonDefaults.buttonColors(containerColor = HeliosColors.SunOrange, contentColor = Color.White)
        ) { Text("Add something about you") }
    }
}

private fun labelHint(category: ContextCategory): Pair<String, String> = when (category) {
    ContextCategory.PROFESSION -> "Role" to "e.g. Fashion designer"
    ContextCategory.BUSINESS -> "Business name" to "e.g. Nova Threads, a clothing brand"
    ContextCategory.AUDIENCE -> "Audience" to "e.g. Young professionals in India"
    ContextCategory.WRITING_STYLE -> "Tone" to "e.g. Friendly, warm, a little playful"
    ContextCategory.INTERESTS -> "Interest" to "e.g. Sustainable fashion"
    ContextCategory.PROJECTS -> "Project" to "e.g. Winter 2026 collection"
    ContextCategory.GOALS -> "Goal" to "e.g. Grow Instagram to 10k followers"
    ContextCategory.PREFERENCES -> "Preference" to "e.g. Short posts, no emojis"
    ContextCategory.PERSONAL -> "Detail" to "e.g. Based in Mumbai"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditContextDialog(
    item: ContextItem?,
    onDismiss: () -> Unit,
    onSave: (ContextCategory, String, String) -> Unit
) {
    var category by remember { mutableStateOf(item?.category ?: ContextCategory.BUSINESS) }
    var label by remember { mutableStateOf(item?.label ?: labelHint(category).first) }
    var value by remember { mutableStateOf(item?.value ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (item == null) "Add to My Context" else "Edit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Type", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ContextCategory.entries.forEach { c ->
                        val selected = c == category
                        Text(
                            c.title,
                            fontSize = 13.sp,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) HeliosColors.SunOrange else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    if (label.isBlank() || label == labelHint(category).first) label = labelHint(c).first
                                    category = c
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("Details") },
                    placeholder = { Text(labelHint(category).second) },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(category, label.ifBlank { labelHint(category).first }, value) },
                enabled = value.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = HeliosColors.SunOrange, contentColor = Color.White)
            ) { Text(if (item?.pendingReview == true) "Save & approve" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
    )
}

/** Helios' own explanation, shown before the system consent / picker screen. */
@Composable
private fun SourceConsentDialog(source: ContextSource, onAllow: () -> Unit, onDismiss: () -> Unit) {
    val what = when (source) {
        ContextSource.GMAIL -> "read subjects and short previews of your recent sent emails (read-only)"
        ContextSource.CALENDAR -> "read the titles of your recent and upcoming events (read-only)"
        ContextSource.DRIVE -> "read the names of your recent files, not their contents (read-only)"
        ContextSource.DOCUMENT -> "read only the documents you pick"
        ContextSource.PHOTO -> "read text in only the photos you pick"
        ContextSource.MANUAL -> ""
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(source.icon(), null, tint = HeliosColors.Accent) },
        title = { Text("Connect ${source.title}?") },
        text = {
            Text(
                "Helios will $what on this phone to suggest things about you, like your role, projects or tone.\n\n" +
                    "• Processing happens on your device\n" +
                    "• You review every suggestion before it's used\n" +
                    "• Disconnect or delete any time"
            )
        },
        confirmButton = {
            Button(
                onClick = onAllow,
                colors = ButtonDefaults.buttonColors(containerColor = HeliosColors.SunOrange, contentColor = Color.White)
            ) { Text("Continue") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
    )
}
