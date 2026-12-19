package com.mydialer.app.ui

import android.provider.CallLog
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mydialer.app.R
import com.mydialer.app.data.CallEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun CallsScreen(
    entries: List<CallEntry>,
    tapToCall: Boolean,
    onCall: (String) -> Unit,
    onCallWith: (String) -> Unit,
    onInfo: (CallEntry) -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var missedOnly by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    val shown = remember(entries, missedOnly, query) {
        entries.filter { (!missedOnly || it.isMissed) && it.matches(query) }
    }

    Column(modifier.fillMaxSize()) {
        if (searching) {
            TextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Search calls") },
                leadingIcon = {
                    IconButton(onClick = {
                        searching = false
                        query = ""
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    }
                },
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth().padding(8.dp),
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Calls", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                FilterChip(selected = !missedOnly, onClick = { missedOnly = false }, label = { Text("All") })
                Spacer(Modifier.width(8.dp))
                FilterChip(selected = missedOnly, onClick = { missedOnly = true }, label = { Text("Missed") })
                IconButton(onClick = { searching = true }) {
                    Icon(Icons.Filled.Search, contentDescription = "Search")
                }
                OverflowMenu(onSettings)
            }
        }

        if (shown.isEmpty()) {
            Text(
                "No calls",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(32.dp),
            )
        }

        val bottom = 96.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottom),
        ) {
            items(shown, key = { it.id }) { entry ->
                CallRow(
                    entry = entry,
                    onClick = { if (tapToCall) onCall(entry.number) else onInfo(entry) },
                    onLongClick = { onCallWith(entry.number) },
                    onInfo = { onInfo(entry) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CallRow(
    entry: CallEntry,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onInfo: () -> Unit,
) {
    val missed = entry.isMissed
    val (icon, desc) = directionIcon(entry.type)
    val tint = if (missed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    val title = entry.name
        ?: entry.displayNumber.ifBlank { stringResource(R.string.private_number) }
    val countSuffix = if (entry.count > 1) " (${entry.count})" else ""

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 20.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title + countSuffix,
                style = MaterialTheme.typography.titleMedium,
                color = if (missed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (entry.simSlot > 0 || (entry.name != null && entry.displayNumber.isNotBlank())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (entry.simSlot > 0) {
                        SimBadge(entry.simSlot)
                        Spacer(Modifier.width(6.dp))
                    }
                    if (entry.name != null && entry.displayNumber.isNotBlank()) {
                        Text(
                            entry.displayNumber,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Text(
            formatCallTime(entry.date),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        IconButton(onClick = onInfo) {
            Icon(Icons.Filled.Info, contentDescription = "Details", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun SimBadge(slot: Int) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .background(MaterialTheme.colorScheme.onSurfaceVariant, RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            slot.toString(),
            color = MaterialTheme.colorScheme.background,
            fontSize = 10.sp,
        )
    }
}

internal fun directionIcon(type: Int): Pair<ImageVector, String> = when (type) {
    CallLog.Calls.OUTGOING_TYPE -> Icons.AutoMirrored.Filled.CallMade to "Outgoing"
    CallLog.Calls.MISSED_TYPE -> Icons.AutoMirrored.Filled.CallMissed to "Missed"
    CallLog.Calls.REJECTED_TYPE, CallLog.Calls.BLOCKED_TYPE -> Icons.Filled.Block to "Rejected"
    else -> Icons.AutoMirrored.Filled.CallReceived to "Incoming"
}

/** Time today, "Yesterday", then M/d, then M/d/yy for other years. */
private fun formatCallTime(ts: Long): String {
    val then = Calendar.getInstance().apply { timeInMillis = ts }
    val now = Calendar.getInstance()
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    fun sameDay(a: Calendar, b: Calendar) =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    return when {
        sameDay(then, now) -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ts))
        sameDay(then, yesterday) -> "Yesterday"
        then.get(Calendar.YEAR) == now.get(Calendar.YEAR) ->
            SimpleDateFormat("M/d", Locale.getDefault()).format(Date(ts))
        else -> SimpleDateFormat("M/d/yy", Locale.getDefault()).format(Date(ts))
    }
}
