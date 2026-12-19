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
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mydialer.app.util.ContactMatch
import com.mydialer.app.util.PhoneUtils

/** Contacts matching the keys typed on the dial pad (by name letters or by number). */
@Composable
fun DialMatches(
    dialText: String,
    matches: List<ContactMatch>,
    onCall: (String) -> Unit,
    onAddContact: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
        if (matches.isEmpty()) {
            item(key = "none") {
                Text(
                    "No matching contacts",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                )
            }
        }
        items(matches, key = { it.contact.id }) { m ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCall(m.number) }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(m.contact.name, m.contact.photoUri, size = 44.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        highlighted(m.contact.name, m.nameRange),
                        fontSize = 20.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        PhoneUtils.display(m.number),
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
        item(key = "add") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAddContact(dialText) }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(16.dp))
                Text("Add to contacts", fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

private fun highlighted(name: String, range: IntRange?): AnnotatedString {
    if (range == null) return AnnotatedString(name)
    val start = range.first.coerceIn(0, name.length)
    val end = (range.last + 1).coerceIn(start, name.length)
    return buildAnnotatedString {
        append(name.substring(0, start))
        withStyle(SpanStyle(color = CallGreen, fontWeight = FontWeight.Bold)) {
            append(name.substring(start, end))
        }
        append(name.substring(end))
    }
}
