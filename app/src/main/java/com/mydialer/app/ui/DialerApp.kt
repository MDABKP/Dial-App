package com.mydialer.app.ui

import android.app.role.RoleManager
import android.content.Intent
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.mydialer.app.DialerViewModel
import com.mydialer.app.data.CallEntry
import com.mydialer.app.data.Contact
import com.mydialer.app.telecom.CallPlacer
import com.mydialer.app.util.PhoneUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialerApp(
    vm: DialerViewModel,
    pendingDial: String?,
    onPendingConsumed: () -> Unit,
) {
    val ctx = LocalContext.current

    var granted by remember { mutableStateOf(Perms.coreGranted(ctx)) }
    var isDefault by remember { mutableStateOf(isDefaultDialer(ctx)) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showPad by rememberSaveable { mutableStateOf(false) }
    var dialText by rememberSaveable { mutableStateOf("") }
    var simPickFor by remember { mutableStateOf<String?>(null) }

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
        vm.refresh()
    }

    LaunchedEffect(pendingDial) {
        if (pendingDial != null) {
            dialText = pendingDial
            showPad = true
            onPendingConsumed()
        }
    }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

    fun startCall(number: String) {
        if (number.isBlank()) return
        val accounts = CallPlacer.accounts(ctx)
        val default = CallPlacer.defaultAccount(ctx)
        if (default == null && accounts.size > 1) {
            simPickFor = number // "ask every time": let the user choose a SIM
            return
        }
        if (!CallPlacer.place(ctx, number, default ?: accounts.firstOrNull())) {
            toast("Couldn't place the call. Check the phone permission.")
        }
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

    val suggestion = remember(dialText, vm.contacts) {
        val q = PhoneUtils.digits(dialText)
        if (q.length < 2) {
            null
        } else {
            vm.contacts.firstOrNull { c -> c.numbers.any { PhoneUtils.digits(it).contains(q) } }?.name
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Filled.Call, contentDescription = null) },
                    label = { Text("Calls") },
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Filled.Contacts, contentDescription = null) },
                    label = { Text("Contacts") },
                )
            }
        },
        floatingActionButton = {
            if (granted) {
                FloatingActionButton(
                    onClick = { if (tab == 0) showPad = true else addContact(null) },
                    containerColor = CallGreen,
                    contentColor = Color.White,
                ) {
                    Icon(
                        if (tab == 0) Icons.Filled.Dialpad else Icons.Filled.Add,
                        contentDescription = if (tab == 0) "Dial pad" else "Add contact",
                    )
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
                        onCall = ::startCall,
                        onInfo = ::openInfo,
                    )
                    else -> ContactsScreen(
                        contacts = vm.contacts,
                        onCall = ::startCall,
                        onOpen = ::openContact,
                    )
                }
            }
        }
    }

    if (showPad) {
        ModalBottomSheet(
            onDismissRequest = { showPad = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            DialPad(
                number = dialText,
                suggestion = suggestion,
                onNumberChange = { dialText = it },
                onCall = {
                    val n = dialText
                    showPad = false
                    dialText = ""
                    startCall(n)
                },
                onHide = { showPad = false },
            )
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
