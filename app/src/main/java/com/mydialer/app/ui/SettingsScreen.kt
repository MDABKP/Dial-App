package com.mydialer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mydialer.app.data.AppSettings
import com.mydialer.app.data.Contact
import com.mydialer.app.telecom.CallPlacer
import com.mydialer.app.util.PhoneUtils

@Composable
private fun SettingsPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { content() }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 4.dp),
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onChange(!checked) }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = 17.sp, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            if (subtitle != null) {
                Text(subtitle, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun ValueRow(title: String, value: String, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Text(title, fontSize = 17.sp)
        Text(value, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ChoiceDialog(
    title: String,
    options: List<Pair<String, String>>, // value to label
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value); onDismiss() }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = value == selected, onClick = { onSelect(value); onDismiss() })
                        Text(label, fontSize = 17.sp)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun SettingsScreen(
    isDefault: Boolean,
    onRequestDefault: () -> Unit,
    onOpenSpeedDial: () -> Unit,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    var dialog by remember { mutableStateOf<String?>(null) }
    val accounts = remember { CallPlacer.accounts(ctx) }
    val simOptions = buildList {
        add(AppSettings.SIM_SYSTEM to "System default")
        add(AppSettings.SIM_ASK to "Ask every time")
        accounts.forEach { add(CallPlacer.key(it) to CallPlacer.label(ctx, it)) }
    }
    val themeOptions = listOf(
        AppSettings.THEME_SYSTEM.toString() to "Follow system",
        AppSettings.THEME_DARK.toString() to "Dark",
        AppSettings.THEME_LIGHT.toString() to "Light",
    )
    val versionName = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""
    }

    SettingsPage("Settings", onBack) {
        SectionHeader("Dial pad")
        SwitchRow(
            "Search contacts by letters",
            "Press the keys under the letters to find a name. 6-2-7 finds Masum.",
            AppSettings.t9Enabled,
            onChange = AppSettings::setT9Enabled,
        )
        SwitchRow(
            "Match anywhere in the name",
            "Off: matches the start of the name or of any word in it.",
            AppSettings.t9Anywhere,
            enabled = AppSettings.t9Enabled,
            onChange = AppSettings::setT9Anywhere,
        )
        SwitchRow(
            "Vibrate on key press",
            "Also depends on the system touch feedback setting.",
            AppSettings.hapticKeys,
            onChange = AppSettings::setHapticKeys,
        )
        SwitchRow("Key tones", null, AppSettings.keyTones, onChange = AppSettings::setKeyTones)
        ValueRow(
            "Speed dial",
            "Long-press 2–9 on the dial pad to call. Long-press 1 for voicemail.",
            onOpenSpeedDial,
        )

        SectionHeader("Calls")
        ValueRow(
            "SIM for calls",
            simOptions.firstOrNull { it.first == AppSettings.simPref }?.second ?: "System default",
        ) { dialog = "sim" }
        SwitchRow(
            "Confirm before calling",
            "Ask before a call is placed from the call list or contacts.",
            AppSettings.confirmCall,
            onChange = AppSettings::setConfirmCall,
        )
        SwitchRow(
            "Group repeated calls",
            "Show consecutive calls with the same number as one row.",
            AppSettings.groupCalls,
            onChange = AppSettings::setGroupCalls,
        )
        SwitchRow(
            "Show SIM badge",
            "Mark which SIM a call used.",
            AppSettings.showSimBadge,
            onChange = AppSettings::setShowSimBadge,
        )

        SectionHeader("Contacts")
        ValueRow(
            "Sort by",
            if (AppSettings.contactSortLast) "Last name" else "First name",
        ) { dialog = "sort" }

        SectionHeader("Appearance")
        ValueRow(
            "Theme",
            themeOptions.first { it.first == AppSettings.themeMode.toString() }.second,
        ) { dialog = "theme" }

        SectionHeader("System")
        ValueRow(
            "Default phone app",
            if (isDefault) "This app is the default phone app" else "Not default. Tap to set.",
        ) { if (!isDefault) onRequestDefault() }
        ValueRow("About", "Dialer $versionName") { }
    }

    when (dialog) {
        "sim" -> ChoiceDialog("SIM for calls", simOptions, AppSettings.simPref, AppSettings::setSimPref) { dialog = null }
        "sort" -> ChoiceDialog(
            "Sort contacts by",
            listOf("first" to "First name", "last" to "Last name"),
            if (AppSettings.contactSortLast) "last" else "first",
            { AppSettings.setContactSortLast(it == "last") },
        ) { dialog = null }
        "theme" -> ChoiceDialog(
            "Theme",
            themeOptions,
            AppSettings.themeMode.toString(),
            { AppSettings.setThemeMode(it.toInt()) },
        ) { dialog = null }
    }
}

@Composable
fun SpeedDialScreen(contacts: List<Contact>, onBack: () -> Unit) {
    var pickFor by remember { mutableStateOf<String?>(null) }

    SettingsPage("Speed dial", onBack) {
        Text(
            "Long-press a number on the dial pad to call its contact.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("1", fontSize = 26.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(end = 20.dp))
            Column {
                Text("Voicemail", fontSize = 17.sp)
                Text("Fixed", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        for (k in 2..9) {
            val key = k.toString()
            val entry = AppSettings.speedDial[key]
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { pickFor = key }
                    .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("$k", fontSize = 26.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(end = 20.dp))
                Column(Modifier.weight(1f)) {
                    Text(entry?.name ?: "Not set", fontSize = 17.sp)
                    if (entry != null) {
                        Text(
                            PhoneUtils.display(entry.number),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (entry != null) {
                    IconButton(onClick = { AppSettings.clearSpeedDial(key) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove")
                    }
                }
            }
            HorizontalDivider(Modifier.padding(start = 20.dp), color = DialColors.divider)
        }
    }

    pickFor?.let { key ->
        ContactPickerDialog(
            contacts = contacts,
            onPick = { name, number ->
                AppSettings.setSpeedDial(key, name, number)
                pickFor = null
            },
            onDismiss = { pickFor = null },
        )
    }
}

@Composable
private fun ContactPickerDialog(
    contacts: List<Contact>,
    onPick: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var q by remember { mutableStateOf("") }
    var numberFor by remember { mutableStateOf<Contact?>(null) }
    val filtered = remember(contacts, q) {
        val t = q.trim()
        if (t.isEmpty()) {
            contacts
        } else {
            val qd = PhoneUtils.digits(t)
            contacts.filter { c ->
                c.name.contains(t, ignoreCase = true) ||
                    (qd.isNotEmpty() && c.numbers.any { PhoneUtils.digits(it).contains(qd) })
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose contact") },
        text = {
            Column {
                TextField(
                    value = q,
                    onValueChange = { q = it },
                    singleLine = true,
                    placeholder = { Text("Search") },
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(filtered, key = { it.id }) { c ->
                        Text(
                            c.name,
                            fontSize = 17.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (c.numbers.size == 1) onPick(c.name, c.numbers[0]) else numberFor = c
                                }
                                .padding(vertical = 12.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    numberFor?.let { c ->
        AlertDialog(
            onDismissRequest = { numberFor = null },
            title = { Text(c.name) },
            text = {
                Column {
                    c.numbers.forEach { n ->
                        TextButton(onClick = { onPick(c.name, n) }) { Text(PhoneUtils.display(n)) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { numberFor = null }) { Text("Back") } },
        )
    }
}
