package com.mydialer.app.ui

import android.content.Intent
import android.net.Uri
import android.provider.CallLog
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mydialer.app.R
import com.mydialer.app.data.BlockedRepository
import com.mydialer.app.data.CallHistory
import com.mydialer.app.data.CallLogRepository
import com.mydialer.app.data.Contact
import com.mydialer.app.telecom.CallPlacer
import com.mydialer.app.util.PhoneUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/** Everything about one number: call, message, block, contact, and the full call history. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DetailsScreen(
    number: String,
    contact: Contact?,
    fallbackName: String?,
    sims: List<CallPlacer.SimInfo>,
    onBack: () -> Unit,
    onCall: (String) -> Unit,
    onCallWith: (String) -> Unit,
    onOpenContact: (Contact) -> Unit,
    onAddContact: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var history by remember { mutableStateOf<List<CallHistory>>(emptyList()) }
    var blocked by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val accounts = remember(sims) { sims.map { it.handle } }

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

    LaunchedEffect(number) {
        history = withContext(Dispatchers.IO) { CallLogRepository.historyFor(ctx, number, accounts) }
        blocked = withContext(Dispatchers.IO) { BlockedRepository.isBlocked(ctx, number) }
    }

    val title = contact?.name ?: fallbackName
        ?: PhoneUtils.display(number).ifBlank { stringResource(R.string.private_number) }
    val hasNumber = number.isNotBlank()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Avatar(name = title, photoUri = contact?.photoUri, size = 88.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    if (contact != null || fallbackName != null) {
                        Text(
                            PhoneUtils.display(number),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (blocked) {
                        Text("Blocked", color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
                    }
                }
            }

            if (hasNumber) {
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        ActionButton(
                            icon = Icons.Filled.Call,
                            label = "Call",
                            background = CallGreen,
                            tint = Color.White,
                            onClick = { onCall(number) },
                            onLongClick = { onCallWith(number) },
                        )
                        ActionButton(
                            icon = Icons.Filled.Sms,
                            label = "Message",
                            onClick = {
                                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number)))
                                runCatching { ctx.startActivity(intent) }.onFailure { toast("No messaging app found") }
                            },
                        )
                        ActionButton(
                            icon = Icons.Filled.Block,
                            label = if (blocked) "Unblock" else "Block",
                            tint = MaterialTheme.colorScheme.error,
                            onClick = {
                                if (!BlockedRepository.canBlock(ctx)) {
                                    toast("Set this app as the default phone app to block numbers")
                                } else {
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) {
                                            if (blocked) BlockedRepository.unblock(ctx, number)
                                            else BlockedRepository.block(ctx, number)
                                        }
                                        if (ok) blocked = !blocked else toast("Couldn't change the block list")
                                    }
                                }
                            },
                        )
                        ActionButton(
                            icon = if (contact != null) Icons.Filled.Person else Icons.Filled.PersonAdd,
                            label = if (contact != null) "Contact" else "Add",
                            onClick = { if (contact != null) onOpenContact(contact) else onAddContact(number) },
                        )
                    }
                }
            }

            item {
                Text(
                    "History",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 4.dp),
                )
            }
            if (history.isEmpty()) {
                item {
                    Text(
                        "No calls found",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                }
            }
            items(history, key = { it.id }) { HistoryRow(it) }

            if (history.isNotEmpty()) {
                item {
                    TextButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.padding(start = 8.dp, top = 8.dp).navigationBarsPadding(),
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("Delete history", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete history?") },
            text = { Text("All ${history.size} calls with this number will be removed from the call log.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { CallLogRepository.delete(ctx, history.map { it.id }) }
                        if (ok) {
                            history = emptyList()
                        } else {
                            toast("Couldn't delete. Set this app as the default phone app first.")
                        }
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    background: Color = MaterialTheme.colorScheme.surfaceVariant,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(background)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = tint)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HistoryRow(h: CallHistory) {
    val (icon, _) = directionIcon(h.type)
    val missed = h.type == CallLog.Calls.MISSED_TYPE
    val tint = if (missed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    val kind = when (h.type) {
        CallLog.Calls.OUTGOING_TYPE -> "Outgoing call"
        CallLog.Calls.MISSED_TYPE -> "Missed call"
        CallLog.Calls.REJECTED_TYPE -> "Rejected call"
        CallLog.Calls.BLOCKED_TYPE -> "Blocked call"
        else -> "Incoming call"
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(kind, color = if (missed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (h.simSlot > 0) {
                    SimBadge(h.simSlot)
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(h.date)),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            formatDuration(h.durationSec),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun formatDuration(sec: Long): String = when {
    sec <= 0 -> "-"
    sec >= 3600 -> "${sec / 3600}h ${(sec % 3600) / 60}m ${sec % 60}s"
    sec >= 60 -> "${sec / 60}m ${sec % 60}s"
    else -> "${sec}s"
}
