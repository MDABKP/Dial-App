package com.mydialer.app.ui

import android.app.role.RoleManager
import android.content.Intent
import android.provider.CallLog
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.mydialer.app.DialerViewModel
import com.mydialer.app.data.AppSettings
import com.mydialer.app.data.CallEntry
import com.mydialer.app.data.Contact
import com.mydialer.app.telecom.CallPlacer
import com.mydialer.app.update.UpdateChecker
import com.mydialer.app.update.UpdateState
import com.mydialer.app.util.PhoneUtils
import com.mydialer.app.util.T9

@Composable
fun DialerApp(
    vm: DialerViewModel,
    pendingDial: String?,
    onPendingConsumed: () -> Unit,
) {
    val ctx = LocalContext.current
    val settings = remember { AppSettings.get(ctx) }

    var granted by remember { mutableStateOf(Perms.coreGranted(ctx)) }
    var isDefault by remember { mutableStateOf(isDefaultDialer(ctx)) }
    var sims by remember { mutableStateOf(CallPlacer.sims(ctx)) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var padOpen by rememberSaveable { mutableStateOf(settings.dialpadOnLaunch) }
    var dialText by rememberSaveable { mutableStateOf("") }
    var simPickFor by remember { mutableStateOf<String?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showBlocked by rememberSaveable { mutableStateOf(false) }
    var detailsNumber by rememberSaveable { mutableStateOf<String?>(null) }
    var updateDialog by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        granted = Perms.coreGranted(ctx)
        sims = CallPlacer.sims(ctx)
        if (granted) vm.refresh()
    }
    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { isDefault = isDefaultDialer(ctx) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted = Perms.coreGranted(ctx)
        isDefault = isDefaultDialer(ctx)
        sims = CallPlacer.sims(ctx)
        if (settings.dialpadOnLaunch) padOpen = true
        vm.refresh()
    }

    // Reload the call log when "group repeated calls" is switched
    LaunchedEffect(settings.groupCalls) { vm.refresh() }

    LaunchedEffect(pendingDial) {
        if (pendingDial != null) {
            tab = 0
            dialText = pendingDial
            padOpen = true
            onPendingConsumed()
        }
    }

    BackHandler(enabled = showBlocked) { showBlocked = false }
    BackHandler(enabled = showSettings && !showBlocked) { showSettings = false }
    BackHandler(enabled = detailsNumber != null && !showSettings && !showBlocked) { detailsNumber = null }

    // Quietly look for a new version once a day
    LaunchedEffect(Unit) { vm.autoCheckForUpdate() }

    val updateState = vm.update
    LaunchedEffect(updateState) {
        when (updateState) {
            is UpdateState.Available ->
                if (updateState.manual || updateState.info.version != settings.skippedVersion) updateDialog = true
            is UpdateState.UpToDate ->
                if (updateState.manual) Toast.makeText(ctx, "You have the latest version", Toast.LENGTH_SHORT).show()
            is UpdateState.Failed ->
                if (updateState.show) Toast.makeText(ctx, updateState.message, Toast.LENGTH_LONG).show()
            else -> Unit
        }
    }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

    /** Index into [sims] to use by default; null means "ask"; -1 means no SIM info (let the system choose). */
    fun defaultSimIndex(): Int? {
        if (sims.size < 2) return if (sims.isEmpty()) -1 else 0
        return when (settings.simMode) {
            "ask" -> null
            "1" -> 0
            "2" -> 1
            else -> settings.lastSim.coerceIn(0, sims.size - 1)
        }
    }

    fun startCall(number: String, simIndex: Int? = null) {
        if (number.isBlank()) return
        val idx = simIndex ?: defaultSimIndex()
        if (idx == null) {
            simPickFor = number
            return
        }
        val handle = sims.getOrNull(idx)?.handle
        if (CallPlacer.place(ctx, number, handle)) {
            if (sims.size >= 2 && idx >= 0) settings.lastSim = idx
        } else {
            toast("Couldn't place the call. Check the phone permission.")
        }
    }

    fun callWithChoice(number: String) {
        if (sims.size >= 2) simPickFor = number else startCall(number)
    }

    fun callFromPad(simIndex: Int? = null) {
        if (dialText.isBlank()) {
            // Empty pad: fill in the last dialled number, like the system dialer
            vm.calls.firstOrNull { it.type == CallLog.Calls.OUTGOING_TYPE && it.number.isNotBlank() }
                ?.let { dialText = it.number }
            return
        }
        val number = dialText
        dialText = ""
        startCall(number, simIndex)
    }

    fun requestDefaultDialer() {
        val rm = ctx.getSystemService(RoleManager::class.java)
        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_DIALER)) {
            roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER))
        } else {
            toast("Default phone app is not available on this device")
        }
    }

    fun addContact(number: String?) {
        val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
            type = ContactsContract.RawContacts.CONTENT_TYPE
            if (!number.isNullOrBlank()) putExtra(ContactsContract.Intents.Insert.PHONE, number)
        }
        runCatching { ctx.startActivity(intent) }.onFailure { toast("No contacts app found") }
    }

    fun openContact(contact: Contact) {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, contact.lookupUri)) }
            .onFailure { toast("Couldn't open contact") }
    }

    fun openInfo(entry: CallEntry) {
        if (entry.number.isBlank()) toast("Private number") else detailsNumber = entry.number
    }

    if (showBlocked) {
        BlockedScreen(
            contactIndex = vm.contactIndex,
            isDefault = isDefault,
            onRequestDefault = { requestDefaultDialer() },
            onBack = { showBlocked = false },
        )
    } else if (showSettings) {
        SettingsScreen(
            settings = settings,
            isDefault = isDefault,
            simCount = sims.size,
            update = vm.update,
            onCheckUpdate = { vm.checkForUpdate(true) },
            onOpenUpdate = { updateDialog = true },
            onOpenBlocked = { showBlocked = true },
            onRequestDefault = { requestDefaultDialer() },
            onBack = { showSettings = false },
        )
    } else if (detailsNumber != null) {
        val number = detailsNumber.orEmpty()
        DetailsScreen(
            number = number,
            contact = vm.contactIndex[PhoneUtils.normalize(number)],
            fallbackName = vm.calls.firstOrNull { it.number == number }?.cachedName,
            sims = sims,
            onBack = { detailsNumber = null },
            onCall = { startCall(it) },
            onCallWith = { callWithChoice(it) },
            onOpenContact = { openContact(it) },
            onAddContact = { addContact(it) },
        )
    } else {
    val showResults = granted && tab == 0 && padOpen && settings.t9 && dialText.isNotEmpty()
    val hits = remember(vm.t9Index, dialText, showResults) {
        if (showResults) T9.search(vm.t9Index, dialText) else emptyList()
    }
    val simBadge = if (sims.size >= 2) defaultSimIndex()?.let { (it + 1).toString() } else null
    val otherSim: (() -> Unit)? = if (sims.size >= 2) {
        {
            val current = defaultSimIndex() ?: 0
            callFromPad(if (current == 0) 1 else 0)
        }
    } else {
        null
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            if (granted && !isDefault) DefaultDialerBanner(onClick = { requestDefaultDialer() })

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    !granted -> PermissionPrompt { permLauncher.launch(Perms.all()) }
                    tab == 1 -> ContactsScreen(
                        contacts = vm.contacts,
                        onCall = { startCall(it) },
                        onCallWith = { callWithChoice(it) },
                        onOpen = { openContact(it) },
                        onSettings = { showSettings = true },
                    )
                    showResults -> SearchResults(
                        hits = hits,
                        query = dialText,
                        onCall = { startCall(it) },
                        onCallWith = { callWithChoice(it) },
                        onAddContact = { addContact(dialText) },
                    )
                    else -> CallsScreen(
                        entries = vm.calls,
                        tapToCall = settings.tapToCall,
                        onCall = { startCall(it) },
                        onCallWith = { callWithChoice(it) },
                        onInfo = { openInfo(it) },
                        onSettings = { showSettings = true },
                    )
                }
            }

            if (granted && tab == 0) {
                AnimatedVisibility(
                    visible = padOpen,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    DialPanel(
                        number = dialText,
                        simBadge = simBadge,
                        showLetters = settings.showLetters,
                        keyTone = settings.keyTone,
                        haptic = settings.haptic,
                        onNumberChange = { dialText = it },
                        onCall = { callFromPad() },
                        onCallOtherSim = otherSim,
                        onHide = { padOpen = false },
                    )
                }
            }
        }

        if (granted) {
            BottomPill(
                tab = tab,
                onTab = { tab = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 10.dp),
            )
            if (tab == 1 || !padOpen) {
                FloatingActionButton(
                    onClick = { if (tab == 0) padOpen = true else addContact(null) },
                    containerColor = CallGreen,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 16.dp, bottom = 10.dp),
                ) {
                    Icon(
                        if (tab == 0) Icons.Filled.Dialpad else Icons.Filled.Add,
                        contentDescription = if (tab == 0) "Dial pad" else "Add contact",
                    )
                }
            }
        }
    }

    }

    simPickFor?.let { number ->
        AlertDialog(
            onDismissRequest = { simPickFor = null },
            title = { Text("Call with") },
            text = {
                Column {
                    sims.forEachIndexed { i, sim ->
                        TextButton(onClick = {
                            simPickFor = null
                            startCall(number, i)
                        }) { Text(sim.label) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { simPickFor = null }) { Text("Cancel") } },
        )
    }

    UpdateDialogs(
        state = vm.update,
        open = updateDialog,
        onClose = { updateDialog = false },
        onDownload = { vm.downloadUpdate() },
        onCancel = { vm.cancelDownload() },
        onSkip = { settings.skippedVersion = it },
    )
}

@Composable
private fun UpdateDialogs(
    state: UpdateState,
    open: Boolean,
    onClose: () -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onSkip: (String) -> Unit,
) {
    val ctx = LocalContext.current
    if (!open) return
    when (state) {
        is UpdateState.Available -> AlertDialog(
            onDismissRequest = onClose,
            title = { Text("Update available: ${state.info.version}") },
            text = {
                Column {
                    if (state.info.size > 0) {
                        Text("Size: %.1f MB".format(state.info.size / 1048576.0))
                    }
                    if (state.info.notes.isNotBlank()) {
                        Text(
                            state.info.notes.trim().take(400),
                            modifier = Modifier.padding(top = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = onDownload) { Text("Download") } },
            dismissButton = {
                TextButton(onClick = {
                    if (!state.manual) onSkip(state.info.version)
                    onClose()
                }) { Text("Later") }
            },
        )
        is UpdateState.Downloading -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Downloading ${state.info.version}") },
            text = {
                Column {
                    LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                    Text(
                        "${(state.progress * 100).toInt()}%",
                        modifier = Modifier.padding(top = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = {
                    onCancel()
                    onClose()
                }) { Text("Cancel") }
            },
        )
        is UpdateState.Ready -> AlertDialog(
            onDismissRequest = onClose,
            title = { Text("Ready to install ${state.info.version}") },
            text = { Text("The update has been downloaded. Install it now?") },
            confirmButton = {
                TextButton(onClick = {
                    val started = UpdateChecker.install(ctx, state.file)
                    if (!started) {
                        Toast.makeText(
                            ctx,
                            "Allow \"Install unknown apps\" for this app, then press Install again",
                            Toast.LENGTH_LONG,
                        ).show()
                    } else {
                        onClose()
                    }
                }) { Text("Install") }
            },
            dismissButton = { TextButton(onClick = onClose) { Text("Later") } },
        )
        else -> Unit
    }
}

@Composable
private fun BottomPill(tab: Int, onTab: (Int) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(40.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shadowElevation = 6.dp,
    ) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
            PillItem(Icons.Filled.Call, Icons.Outlined.Call, "Calls", tab == 0) { onTab(0) }
            PillItem(Icons.Filled.Contacts, Icons.Outlined.Contacts, "Contacts", tab == 1) { onTab(1) }
        }
    }
}

@Composable
private fun PillItem(
    selectedIcon: ImageVector,
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .width(104.dp)
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(if (selected) selectedIcon else icon, contentDescription = null, tint = color)
        Text(label, color = color, fontSize = 11.sp)
    }
}

@Composable
private fun PermissionPrompt(onGrant: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Permissions needed", style = MaterialTheme.typography.headlineSmall)
        Text(
            "To show your contacts and call history and to place calls, the app needs access to " +
                "contacts, call log, phone and notifications. Your data stays on your phone; the only " +
                "network use is checking GitHub for app updates.",
            modifier = Modifier.padding(vertical = 16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onGrant) { Text("Grant permissions") }
    }
}

@Composable
private fun DefaultDialerBanner(onClick: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Set as default phone app to receive calls here",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onClick) { Text("Set") }
        }
    }
}
