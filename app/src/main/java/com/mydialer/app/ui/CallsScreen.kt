package com.mydialer.app.ui

import android.provider.CallLog
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mydialer.app.R
import com.mydialer.app.data.AppSettings
import com.mydialer.app.data.CallEntry
import com.mydialer.app.util.ContactMatch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun CallsScreen(
    entries: List<CallEntry>,
    dialText: String,
    matches: List<ContactMatch>,
    searching: Boolean,
    onSearchingChange: (Boolean) -> Unit,
    onCall: (String) -> Unit,
    onInfo: (CallEntry) -> Unit,
    onAddContact: (String?) -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var missedOnly by rememberSaveable { mutableStateOf(false) }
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
                    IconButton(onClick = { onSearchingChange(false); query = "" }) {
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
                modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(1f))
                SegmentedPill(
                    options = listOf("All", "Missed"),
                    selected = if (missedOnly) 1 else 0,
                    onSelect = { missedOnly = it == 1 },
                )
                Spacer(Modifier.width(8.dp))
                HeaderActions(
                    onSearch = { onSearchingChange(true) },
                    onAddContact = { onAddContact(null) },
                    onSettings = onSettings,
                )
            }
            Text(
                "Calls",
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 18.dp, top = 12.dp, bottom = 12.dp),
            )
        }

        if (dialText.isNotEmpty() && !searching) {
            DialMatches(
                dialText = dialText,
                matches = matches,
                onCall = onCall,
                onAddContact = { onAddContact(it) },
            )
        } else {
            if (shown.isEmpty()) {
                Text(
                    "No calls",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(shown, key = { it.id }) { entry ->
                    CallRow(entry, onCall = { onCall(entry.number) }, onInfo = { onInfo(entry) })
                }
            }
        }
    }
}

@Composable
private fun CallRow(entry: CallEntry, onCall: () -> Unit, onInfo: () -> Unit) {
    val missed = entry.isMissed
    val tint = if (missed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    val title = entry.name
        ?: entry.displayNumber.ifBlank { stringResource(R.string.private_number) }
    val countSuffix = if (entry.count > 1) " (${entry.count})" else ""
    val subtitle = if (entry.name != null) entry.displayNumber else ""

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = entry.number.isNotBlank(), onClick = onCall)
                .padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                directionArrow(entry.type),
                color = tint,
                fontSize = 20.sp,
                modifier = Modifier.width(28.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    title + countSuffix,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (missed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val showSim = AppSettings.showSimBadge && entry.simSlot > 0
                if (subtitle.isNotBlank() || showSim || entry.hd) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (showSim) {
                            SimBadge(entry.simSlot)
                            Spacer(Modifier.width(6.dp))
                        }
                        if (entry.hd) {
                            HdBadge()
                            Spacer(Modifier.width(6.dp))
                        }
                        if (subtitle.isNotBlank()) {
                            Text(
                                subtitle,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            Text(
                formatCallTime(entry.date),
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            IconButton(onClick = onInfo) {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = "Details",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 46.dp, end = 18.dp),
            color = DialColors.divider,
        )
    }
}

@Composable
private fun SimBadge(slot: Int) {
    Box(
        modifier = Modifier
            .size(17.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.onSurfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            slot.toString(),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.background,
        )
    }
}

@Composable
private fun HdBadge() {
    Box(
        modifier = Modifier
            .border(1.dp, MaterialTheme.colorScheme.onSurfaceVariant, RoundedCornerShape(3.dp))
            .padding(horizontal = 3.dp, vertical = 1.dp),
    ) {
        Text(
            "HD",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun directionArrow(type: Int): String = when (type) {
    CallLog.Calls.OUTGOING_TYPE -> "↖"
    CallLog.Calls.MISSED_TYPE -> "↙"
    CallLog.Calls.REJECTED_TYPE, CallLog.Calls.BLOCKED_TYPE -> "⊘"
    else -> "↘"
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
