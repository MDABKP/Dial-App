package com.mydialer.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mydialer.app.data.Contact
import com.mydialer.app.util.PhoneUtils

private sealed interface ListRow {
    data class Header(val text: String, val key: String) : ListRow
    data class Item(val contact: Contact, val key: String) : ListRow
}

@Composable
fun ContactsScreen(
    contacts: List<Contact>,
    onCall: (String) -> Unit,
    onCallWith: (String) -> Unit,
    onOpen: (Contact) -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var pickNumberFor by remember { mutableStateOf<Contact?>(null) }
    var pickWithSim by remember { mutableStateOf(false) }

    val rows = remember(contacts, query) {
        val filtered = if (query.isBlank()) {
            contacts
        } else {
            val qd = PhoneUtils.digits(query)
            contacts.filter { c ->
                c.name.contains(query.trim(), ignoreCase = true) ||
                    (qd.isNotEmpty() && c.numbers.any { PhoneUtils.digits(it).contains(qd) })
            }
        }
        buildList<ListRow> {
            val starred = filtered.filter { it.starred }
            if (starred.isNotEmpty()) {
                add(ListRow.Header("★", "h-star"))
                starred.forEach { add(ListRow.Item(it, "s${it.id}")) }
            }
            var lastLetter = ""
            var headerCount = 0
            filtered.forEach { c ->
                val first = c.name.firstOrNull { it.isLetterOrDigit() }
                val letter = if (first != null && first.isLetter()) first.uppercaseChar().toString() else "#"
                if (letter != lastLetter) {
                    add(ListRow.Header(letter, "h${headerCount++}"))
                    lastLetter = letter
                }
                add(ListRow.Item(c, "c${c.id}"))
            }
        }
    }

    Column(modifier.fillMaxSize()) {
        if (searching) {
            TextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Search contacts") },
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
                Column(Modifier.weight(1f)) {
                    Text("Contacts", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "${contacts.size} contacts",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { searching = true }) {
                    Icon(Icons.Filled.Search, contentDescription = "Search")
                }
                OverflowMenu(onSettings)
            }
        }

        val bottom = 96.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottom),
        ) {
            items(
                rows,
                key = { if (it is ListRow.Item) it.key else (it as ListRow.Header).key },
            ) { row ->
                when (row) {
                    is ListRow.Header -> Text(
                        row.text,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
                    )
                    is ListRow.Item -> ContactRow(
                        contact = row.contact,
                        onOpen = { onOpen(row.contact) },
                        onCall = {
                            val c = row.contact
                            if (c.numbers.size == 1) {
                                onCall(c.numbers[0])
                            } else {
                                pickWithSim = false
                                pickNumberFor = c
                            }
                        },
                        onCallLong = {
                            val c = row.contact
                            if (c.numbers.size == 1) {
                                onCallWith(c.numbers[0])
                            } else {
                                pickWithSim = true
                                pickNumberFor = c
                            }
                        },
                    )
                }
            }
        }
    }

    pickNumberFor?.let { contact ->
        AlertDialog(
            onDismissRequest = { pickNumberFor = null },
            title = { Text(contact.name) },
            text = {
                Column {
                    contact.numbers.forEach { number ->
                        TextButton(onClick = {
                            pickNumberFor = null
                            if (pickWithSim) onCallWith(number) else onCall(number)
                        }) {
                            Text(PhoneUtils.display(number))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pickNumberFor = null }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContactRow(
    contact: Contact,
    onOpen: () -> Unit,
    onCall: () -> Unit,
    onCallLong: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onOpen)
            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(contact.name, contact.photoUri)
        Spacer(Modifier.width(16.dp))
        Text(
            contact.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .combinedClickable(onClick = onCall, onLongClick = onCallLong),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Call, contentDescription = "Call", tint = MaterialTheme.colorScheme.primary)
        }
    }
}
