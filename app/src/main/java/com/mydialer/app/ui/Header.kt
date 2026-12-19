package com.mydialer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CircleIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(DialColors.chip)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** "All | Missed" style pill with one highlighted option. */
@Composable
fun SegmentedPill(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.clip(CircleShape).background(DialColors.chip).padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { i, label ->
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (i == selected) DialColors.chipSelected else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, fontSize = 17.sp, color = MaterialTheme.colorScheme.onBackground)
            }
        }
    }
}

/** Search button + three-dot menu (Add contact, Settings). */
@Composable
fun HeaderActions(onSearch: () -> Unit, onAddContact: () -> Unit, onSettings: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    CircleIconButton(onClick = onSearch) {
        Icon(Icons.Filled.Search, contentDescription = "Search")
    }
    Spacer(Modifier.width(8.dp))
    Box {
        CircleIconButton(onClick = { menu = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = "More options")
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Add contact") }, onClick = { menu = false; onAddContact() })
            DropdownMenuItem(text = { Text("Settings") }, onClick = { menu = false; onSettings() })
        }
    }
}
