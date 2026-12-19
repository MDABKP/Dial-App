package com.mydialer.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mydialer.app.util.PhoneUtils
import com.mydialer.app.util.T9

/** Contacts matching the digits typed on the dial pad (by name letters or by number). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchResults(
    hits: List<T9.Hit>,
    query: String,
    onCall: (String) -> Unit,
    onCallWith: (String) -> Unit,
    onAddContact: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val highlight = MaterialTheme.colorScheme.primary
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp),
    ) {
        if (hits.isEmpty()) {
            item(key = "none") {
                Text(
                    "No matching contacts",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }
        }
        items(hits, key = { it.contact.id }) { hit ->
            val number = hit.number
            val shown = remember(number) { PhoneUtils.display(number) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        enabled = number != null,
                        onClick = { if (number != null) onCall(number) },
                        onLongClick = { if (number != null) onCallWith(number) },
                    )
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(hit.contact.name, hit.contact.photoUri, size = 42.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        highlighted(hit.contact.name, hit.nameChars, highlight),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (shown.isNotBlank()) {
                        Text(
                            highlighted(shown, numberHighlight(shown, hit.numberDigitIdx), highlight),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        if (PhoneUtils.digits(query).length >= 3) {
            item(key = "add") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(onClick = onAddContact)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = highlight)
                    Spacer(Modifier.width(16.dp))
                    Text("Add \"$query\" to contacts", color = highlight)
                }
            }
        }
    }
}

private fun highlighted(text: String, idx: IntArray?, color: Color): AnnotatedString =
    buildAnnotatedString {
        append(text)
        idx?.forEach { i ->
            if (i in text.indices) {
                addStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold), i, i + 1)
            }
        }
    }

/** Converts "digit positions of the number" to character positions inside the formatted string. */
private fun numberHighlight(display: String, digitIdx: IntArray?): IntArray? {
    if (digitIdx == null) return null
    val wanted = digitIdx.toHashSet()
    val out = ArrayList<Int>()
    var d = 0
    display.forEachIndexed { i, ch ->
        if (ch.isDigit()) {
            if (d in wanted) out.add(i)
            d++
        }
    }
    return out.toIntArray()
}
