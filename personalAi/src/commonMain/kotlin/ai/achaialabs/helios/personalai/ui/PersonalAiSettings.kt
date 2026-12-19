package ai.achaialabs.helios.personalai.ui

import ai.achaialabs.helios.personalai.engine.OnDeviceModelStatus
import ai.achaialabs.helios.personalai.model.AiEngineMode
import ai.achaialabs.helios.personalai.model.ContextCategory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Personal AI settings, used in the Personal AI bottom sheet and in My Context. */
@Composable
fun PersonalAiSettingsContent(
    state: SettingsUiState,
    onEngineMode: (AiEngineMode) -> Unit,
    onAutoUpdate: (Boolean) -> Unit,
    onCloudBackup: (Boolean) -> Unit,
    onCategoryUsed: (ContextCategory, Boolean) -> Unit,
    onDownloadModel: () -> Unit,
    onDeleteModel: (() -> Unit)? = null,
    onOpenMyContext: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true,
    horizontalPadding: Dp = 20.dp
) {
    val s = state.settings
    val base = modifier.fillMaxWidth().padding(horizontal = horizontalPadding)
    Column(
        (if (scrollable) base.verticalScroll(rememberScrollState()) else base).navigationBarsPadding()
    ) {
        SectionTitle("AI engine")
        EngineRadio(
            title = "Offline · private",
            subtitle = when (state.modelStatus) {
                OnDeviceModelStatus.AVAILABLE -> "Uses the on-device AI model. Nothing leaves your phone."
                else -> "Runs on your phone with Helios' built-in personalisation. Nothing leaves your phone."
            },
            selected = s.engineMode == AiEngineMode.OFFLINE,
            onClick = { onEngineMode(AiEngineMode.OFFLINE) }
        )
        val model = state.model
        Column(Modifier.padding(start = 48.dp)) {
            when {
                model.downloading ->
                    Text(model.progress ?: "Offline AI model is downloading…", style = MaterialTheme.typography.labelMedium)
                model.status == OnDeviceModelStatus.DOWNLOADABLE ->
                    TextButton(onClick = onDownloadModel) {
                        Text(
                            "Download ${model.info?.name ?: "offline AI model"}" +
                                (model.info?.sizeMb?.let { " (~$it MB)" } ?: ""),
                            color = HeliosColors.Accent
                        )
                    }
                model.status == OnDeviceModelStatus.AVAILABLE && model.info?.removable == true ->
                    TextButton(onClick = { onDeleteModel?.invoke() }) {
                        Text(
                            "Remove ${model.info.name}" + (model.info.sizeMb?.let { " · frees ~$it MB" } ?: ""),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
            }
            model.error?.let {
                Text("Download stopped: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
        }
        EngineRadio(
            title = "Online · smarter",
            subtitle = "Uses Helios online with Google Gemini for deeper understanding. Sends your request and the details it uses.",
            selected = s.engineMode == AiEngineMode.ONLINE,
            onClick = { onEngineMode(AiEngineMode.ONLINE) }
        )

        Divider()
        SectionTitle("Memory")
        ToggleRow(
            title = "Automatic updates",
            subtitle = "Check connected sources once a day for new suggestions",
            checked = s.autoUpdate,
            onChange = onAutoUpdate
        )
        ToggleRow(
            title = "Back up to my Helios account",
            subtitle = "Keep your context in sync across devices. Off means it stays only on this phone.",
            checked = s.cloudBackup,
            onChange = onCloudBackup
        )

        Divider()
        SectionTitle("What Helios can use")
        ContextCategory.entries.forEach { category ->
            ToggleRow(
                title = category.title,
                subtitle = null,
                checked = category !in s.disabledCategories,
                onChange = { onCategoryUsed(category, it) }
            )
        }

        if (onOpenMyContext != null) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onOpenMyContext, modifier = Modifier.fillMaxWidth()) {
                Text("Review and edit My Context", color = HeliosColors.Accent, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = HeliosColors.Accent,
        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)
    )
}

@Composable
private fun Divider() = HorizontalDivider(
    Modifier.padding(vertical = 10.dp),
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
)

@Composable
private fun EngineRadio(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = HeliosColors.SunOrange)
        )
        Spacer(Modifier.width(4.dp))
        Column(Modifier.padding(top = 10.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = HeliosColors.SunOrange, checkedThumbColor = Color.White)
        )
    }
}
