package com.mydialer.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mydialer.app.data.AppSettings
import com.mydialer.app.data.Contact
import com.mydialer.app.util.PhoneUtils

private sealed interface Row_ {
    data class Header(val text: String, val key: String) : Row_
    data class Item(val contact: Contact, val key: String) : Row_
}

@Composable
fun ContactsScreen(
    contacts: List<Contact>,
    onCall: (String) -> Unit,
    onOpen: (Contact) -> Unit,
    onAddContact: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var pickNumberFor by remember { mutableStateOf<Contact?>(null) }

    val sortLast = AppSettings.contactSortLast
    val rows = remember(contacts, query, sortLast) {
        val filtered = if (query.isBlank()) {
            contacts
        } else {
            val qd = PhoneUtils.digits(query)
            contacts.filter { c ->
                c.name.contains(query.trim(), ignoreCase = true) ||
                    (qd.isNotEmpty() && c.numbers.any { PhoneUtils.digits(it).contains(qd) })
            }
        }
        buildList<Row_> {
            val starred = filtered.filter { it.starred }
            if (starred.isNotEmpty()) {
                add(Row_.Header("★", "h-star"))
                starred.forEach { add(Row_.Item(it, "s${it.id}")) }
            }
            var lastLetter = ""
            var headerCount = 0
            filtered.forEach { c ->
                val keyName = if (sortLast) c.name.trim().substringAfterLast(' ') else c.name
                val first = keyName.firstOrNull { it.isLetterOrDigit() }
                val letter = if (first != null && first.isLetter()) first.uppercaseChar().toString() else "#"
                if (letter != lastLetter) {
                    add(Row_.Header(letter, "h${headerCount++}"))
                    lastLetter = letter
                }
                add(Row_.Item(c, "c${c.id}"))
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
                    IconButton(onClick = { searching = false; query = "" }) {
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
                Column(Modifier.weight(1f)) {
                    Text("Contacts", fontSize = 40.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${contacts.size} contacts",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HeaderActions(
                    onSearch = { searching = true },
                    onAddContact = onAddContact,
                    onSettings = onSettings,
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            items(
                rows,
                key = { if (it is Row_.Item) it.key else (it as Row_.Header).key },
            ) { row ->
                when (row) {
                    is Row_.Header -> Text(
                        row.text,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
                    )
                    is Row_.Item -> ContactRow(
                        contact = row.contact,
                        onOpen = { onOpen(row.contact) },
                        onCall = {
                            val c = row.contact
                            if (c.numbers.size == 1) onCall(c.numbers[0]) else pickNumberFor = c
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
                        TextButton(onClick = { pickNumberFor = null; onCall(number) }) {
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

@Composable
private fun ContactRow(contact: Contact, onOpen: () -> Unit, onCall: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = 20.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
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
        IconButton(onClick = onCall) {
            Icon(Icons.Filled.Call, contentDescription = "Call", tint = MaterialTheme.colorScheme.primary)
        }
    }
}
