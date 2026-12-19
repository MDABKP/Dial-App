package com.mydialer.app.ui

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.provider.CallLog
import android.provider.ContactsContract
import android.telecom.PhoneAccountHandle
import android.telephony.TelephonyManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.mydialer.app.DialerViewModel
import com.mydialer.app.data.AppSettings
import com.mydialer.app.data.CallEntry
import com.mydialer.app.data.Contact
import com.mydialer.app.telecom.CallPlacer
import com.mydialer.app.util.T9

private enum class Screen { Main, Settings, SpeedDial }

/** The SIM to use right now, or null when the user must be asked (or there is no SIM account). */
private fun pickHandle(ctx: Context, accounts: List<PhoneAccountHandle>): PhoneAccountHandle? {
    if (accounts.isEmpty()) return null
    if (accounts.size == 1) return accounts[0]
    return when (val pref = AppSettings.simPref) {
        AppSettings.SIM_ASK -> null
        AppSettings.SIM_SYSTEM -> CallPlacer.defaultAccount(ctx)
        else -> accounts.firstOrNull { CallPlacer.key(it) == pref } ?: CallPlacer.defaultAccount(ctx)
    }
}

@Composable
fun DialerApp(
    vm: DialerViewModel,
    pendingDial: String?,
    onPendingConsumed: () -> Unit,
) {
    val ctx = LocalContext.current

    var granted by remember { mutableStateOf(Perms.coreGranted(ctx)) }
    var isDefault by remember { mutableStateOf(isDefaultDialer(ctx)) }
    var resumeTick by remember { mutableIntStateOf(0) }
    var screen by remember { mutableStateOf(Screen.Main) }
    var tab by rememberSaveable { mutableStateOf(0) }
    // The dial pad is open every time the app is opened (state is not saved across launches).
    var padOpen by remember { mutableStateOf(true) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var dialText by rememberSaveable { mutableStateOf("") }
    var simPickFor by remember { mutableStateOf<String?>(null) }
    var confirmFor by remember { mutableStateOf<String?>(null) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        granted = Perms.coreGranted(ctx)
        if (granted) vm.refresh()
    }
    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { isDefault = isDefaultDialer(ctx) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted = Perms.coreGranted(ctx)
        isDefault = isDefaultDialer(ctx)
        resumeTick++
        padOpen = true
        vm.refresh()
    }

    // Reload the lists when a setting that changes how they are built is toggled.
    LaunchedEffect(AppSettings.contactSortLast, AppSettings.groupCalls) { vm.refresh() }

    LaunchedEffect(pendingDial) {
        if (pendingDial != null) {
            dialText = pendingDial
            tab = 0
            padOpen = true
            screen = Screen.Main
            onPendingConsumed()
        }
    }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

    fun doCall(number: String) {
        val accounts = CallPlacer.accounts(ctx)
        val handle = pickHandle(ctx, accounts)
        if (handle == null && accounts.size > 1) {
            simPickFor = number // "ask every time": let the user choose a SIM
            return
        }
        if (!CallPlacer.place(ctx, number, handle ?: accounts.firstOrNull())) {
            toast("Couldn't place the call. Check the phone permission.")
        }
    }

    /** Entry point for every call; honours "confirm before calling". */
    fun startCall(number: String) {
        if (number.isBlank()) return
        if (AppSettings.confirmCall) confirmFor = number else doCall(number)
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
        val contact = entry.contact
        if (contact != null) openContact(contact) else addContact(entry.number)
    }

    fun callVoicemail() {
        val number = try {
            ctx.getSystemService(TelephonyManager::class.java)?.voiceMailNumber
        } catch (e: SecurityException) {
            null
        }
        if (number.isNullOrBlank()) toast("Voicemail number is not set") else startCall(number)
    }

    fun speedDial(digit: String) {
        if (digit == "1") {
            callVoicemail()
            return
        }
        val entry = AppSettings.speedDial[digit]
        if (entry != null) startCall(entry.number) else toast("No speed dial for $digit. Set it in Settings.")
    }

    // Pressing call with nothing typed brings back the last number you called.
    fun onDialCall() {
        if (dialText.isEmpty()) {
            val last = vm.calls.firstOrNull { it.type == CallLog.Calls.OUTGOING_TYPE && it.number.isNotBlank() }
            if (last != null) dialText = last.number
        } else {
            val n = dialText
            dialText = ""
            startCall(n)
        }
    }

    val matches = remember(
        dialText, vm.contacts, AppSettings.t9Enabled, AppSettings.t9Anywhere,
    ) {
        T9.search(vm.contacts, dialText, AppSettings.t9Enabled, AppSettings.t9Anywhere)
    }

    val simBadge = remember(resumeTick, granted, AppSettings.simPref) {
        if (!granted) {
            null
        } else {
            val accounts = CallPlacer.accounts(ctx)
            if (accounts.size < 2) null else CallPlacer.slotOf(ctx, pickHandle(ctx, accounts)).takeIf { it > 0 }?.toString()
        }
    }

    when (screen) {
        Screen.Settings -> {
            BackHandler { screen = Screen.Main }
            SettingsScreen(
                isDefault = isDefault,
                onRequestDefault = ::requestDefaultDialer,
                onOpenSpeedDial = { screen = Screen.SpeedDial },
                onBack = { screen = Screen.Main },
            )
        }
        Screen.SpeedDial -> {
            BackHandler { screen = Screen.Settings }
            SpeedDialScreen(contacts = vm.contacts, onBack = { screen = Screen.Settings })
        }
        Screen.Main -> {
            val padVisible = granted && padOpen && tab == 0 && !searching
            // Back closes search first, then the pad stays as is.
            BackHandler(enabled = searching) { searching = false }

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    Column {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = padVisible,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            DialPad(
                                number = dialText,
                                simBadge = simBadge,
                                onNumberChange = { dialText = it },
                                onCall = ::onDialCall,
                                onHide = { padOpen = false },
                                onSpeedDial = ::speedDial,
                            )
                        }
                        NavPill(tab = tab, onTab = { tab = it; searching = false })
                    }
                },
                floatingActionButton = {
                    if (granted && tab == 0 && !padOpen && !searching) {
                        FloatingActionButton(
                            onClick = { padOpen = true },
                            containerColor = CallGreen,
                            contentColor = Color.White,
                        ) {
                            Icon(Icons.Filled.Dialpad, contentDescription = "Dial pad")
                        }
                    }
                },
            ) { padding ->
                Column(Modifier.fillMaxSize().padding(padding)) {
                    if (!granted) {
                        PermissionPrompt { permLauncher.launch(Perms.all()) }
                    } else {
                        if (!isDefault) DefaultDialerBanner(onClick = ::requestDefaultDialer)
                        when (tab) {
                            0 -> CallsScreen(
                                entries = vm.calls,
                                dialText = dialText,
                                matches = matches,
                                searching = searching,
                                onSearchingChange = { searching = it },
                                onCall = ::startCall,
                                onInfo = ::openInfo,
                                onAddContact = ::addContact,
                                onSettings = { screen = Screen.Settings },
                            )
                            else -> ContactsScreen(
                                contacts = vm.contacts,
                                onCall = ::startCall,
                                onOpen = ::openContact,
                                onAddContact = { addContact(null) },
                                onSettings = { screen = Screen.Settings },
                            )
                        }
                    }
                }
            }
        }
    }

    simPickFor?.let { number ->
        val accounts = CallPlacer.accounts(ctx)
        AlertDialog(
            onDismissRequest = { simPickFor = null },
            title = { Text("Call with") },
            text = {
                Column {
                    accounts.forEach { handle ->
                        TextButton(onClick = {
                            simPickFor = null
                            if (!CallPlacer.place(ctx, number, handle)) toast("Couldn't place the call")
                        }) { Text(CallPlacer.label(ctx, handle)) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { simPickFor = null }) { Text("Cancel") } },
        )
    }

    confirmFor?.let { number ->
        AlertDialog(
            onDismissRequest = { confirmFor = null },
            title = { Text("Call $number?") },
            confirmButton = { TextButton(onClick = { confirmFor = null; doCall(number) }) { Text("Call") } },
            dismissButton = { TextButton(onClick = { confirmFor = null }) { Text("Cancel") } },
        )
    }
}

/** Rounded "Calls | Contacts" switcher at the very bottom. */
@Composable
private fun NavPill(tab: Int, onTab: (Int) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .padding(top = 12.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.clip(CircleShape).background(DialColors.chip).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            NavItem(Icons.Filled.Call, "Calls", tab == 0) { onTab(0) }
            NavItem(Icons.Filled.Contacts, "Contacts", tab == 1) { onTab(1) }
        }
    }
}

@Composable
private fun NavItem(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) DialColors.chipSelected else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onBackground)
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onBackground,
        )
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
                "contacts, call log, phone and notifications. Nothing leaves your phone.",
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
