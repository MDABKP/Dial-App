package com.mydialer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mydialer.app.data.AppSettings
import com.mydialer.app.update.UpdateState

@Composable
fun SettingsScreen(
    settings: AppSettings,
    isDefault: Boolean,
    simCount: Int,
    update: UpdateState,
    onCheckUpdate: () -> Unit,
    onOpenUpdate: () -> Unit,
    onOpenBlocked: () -> Unit,
    onRequestDefault: () -> Unit,
    onBack: () -> Unit,
) {
    var editReplies by remember { mutableStateOf(false) }
    var editRepo by remember { mutableStateOf(false) }
    var editToken by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val version = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "-"
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Settings", style = MaterialTheme.typography.headlineSmall)
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Section("Dial pad")
            SwitchRow(
                "Open dial pad on launch",
                "Show the dial pad every time the app opens",
                settings.dialpadOnLaunch,
            ) { settings.dialpadOnLaunch = it }
            SwitchRow(
                "T9 search",
                "Find contacts by the letters under the keys (6-2-7-8-6 finds Masum)",
                settings.t9,
            ) { settings.t9 = it }
            SwitchRow("Key tones", null, settings.keyTone) { settings.keyTone = it }
            SwitchRow("Vibrate on key press", null, settings.haptic) { settings.haptic = it }
            SwitchRow("Show letters on keys", null, settings.showLetters) { settings.showLetters = it }

            Section("Calls")
            ChoiceRow(
                title = "Tapping a call in the list",
                options = listOf(true to "Calls that number", false to "Opens the details"),
                selected = settings.tapToCall,
            ) { settings.tapToCall = it }
            SwitchRow(
                "Group repeated calls",
                "Show consecutive calls with the same number as one line",
                settings.groupCalls,
            ) { settings.groupCalls = it }
            ChoiceRow(
                title = if (simCount < 2) "SIM for calls (needs two SIMs)" else "SIM for calls",
                options = listOf(
                    "last" to "Last used SIM",
                    "1" to "SIM 1",
                    "2" to "SIM 2",
                    "ask" to "Always ask",
                ),
                selected = settings.simMode,
            ) { settings.simMode = it }

            SettingItem(
                title = "Quick reply messages",
                subtitle = "The texts offered by \"SMS reply\" on an incoming call",
                onClick = { editReplies = true },
            )
            SettingItem(
                title = "Blocked numbers",
                subtitle = "Calls from these numbers never ring",
                onClick = onOpenBlocked,
            )

            Section("During a call")
            SwitchRow(
                "Turn screen off near ear",
                "Uses the proximity sensor. Switched off automatically on speaker.",
                settings.proximity,
            ) { settings.proximity = it }

            Section("Look")
            ChoiceRow(
                title = "Theme",
                options = listOf(
                    AppSettings.THEME_SYSTEM to "Same as system",
                    AppSettings.THEME_DARK to "Dark",
                    AppSettings.THEME_LIGHT to "Light",
                ),
                selected = settings.theme,
            ) { settings.theme = it }

            Section("Updates")
            SwitchRow(
                "Check for updates automatically",
                "Once a day, when the app opens. Only talks to GitHub.",
                settings.autoUpdate,
            ) { settings.autoUpdate = it }
            SettingItem(
                title = "Check for updates now",
                subtitle = updateStatus(update),
                onClick = when (update) {
                    is UpdateState.Available, is UpdateState.Downloading, is UpdateState.Ready -> onOpenUpdate
                    is UpdateState.Checking -> null
                    else -> onCheckUpdate
                },
            )
            SettingItem(
                title = "GitHub repository",
                subtitle = settings.updateRepo.ifBlank { "Not set (owner/name)" },
                onClick = { editRepo = true },
            )
            SettingItem(
                title = "Access token",
                subtitle = if (settings.updateToken.isBlank()) "Only needed if the repository is private" else "Set",
                onClick = { editToken = true },
            )

            Section("About")
            SettingItem(
                title = "Default phone app",
                subtitle = if (isDefault) "This app is the default" else "Not default. Tap to set it.",
                onClick = if (isDefault) null else onRequestDefault,
            )
            SettingItem(title = "Version", subtitle = version, onClick = null)
        }
    }

    if (editReplies) {
        TextInputDialog(
            title = "Quick reply messages",
            initial = settings.quickReplies,
            singleLine = false,
            hint = "One message per line",
            onSave = {
                settings.quickReplies = it
                editReplies = false
            },
            onDismiss = { editReplies = false },
        )
    }
    if (editRepo) {
        TextInputDialog(
            title = "GitHub repository",
            initial = settings.updateRepo,
            hint = "owner/name",
            onSave = {
                settings.updateRepo = it.trim()
                editRepo = false
            },
            onDismiss = { editRepo = false },
        )
    }
    if (editToken) {
        TextInputDialog(
            title = "Access token",
            initial = settings.updateToken,
            hint = "GitHub token (read-only)",
            password = true,
            onSave = {
                settings.updateToken = it.trim()
                editToken = false
            },
            onDismiss = { editToken = false },
        )
    }
}

private fun updateStatus(u: UpdateState): String = when (u) {
    is UpdateState.Idle -> "Tap to check"
    is UpdateState.Checking -> "Checking..."
    is UpdateState.UpToDate -> "You have the latest version"
    is UpdateState.Available -> "Version ${u.info.version} is available. Tap to update."
    is UpdateState.Downloading -> "Downloading..."
    is UpdateState.Ready -> "Version ${u.info.version} is ready to install. Tap to install."
    is UpdateState.Failed -> u.message
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 4.dp),
    )
}

@Composable
private fun SettingItem(title: String, subtitle: String?, onClick: (() -> Unit)?) {
    val base = Modifier.fillMaxWidth()
    Column(
        (if (onClick != null) base.clickable(onClick = onClick) else base)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun <T> ChoiceRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.first == selected }?.second ?: ""
    SettingItem(title = title, subtitle = current, onClick = { open = true })
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column {
                    options.forEach { (value, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelect(value)
                                    open = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = value == selected, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        )
    }
}
