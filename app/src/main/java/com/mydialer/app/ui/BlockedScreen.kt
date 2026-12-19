package com.mydialer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mydialer.app.data.BlockedRepository
import com.mydialer.app.data.Contact
import com.mydialer.app.util.PhoneUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BlockedScreen(
    contactIndex: Map<String, Contact>,
    isDefault: Boolean,
    onRequestDefault: () -> Unit,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val canBlock = remember(isDefault) { BlockedRepository.canBlock(ctx) }
    var numbers by remember { mutableStateOf<List<String>>(emptyList()) }
    var adding by remember { mutableStateOf(false) }

    fun reload() {
        scope.launch { numbers = withContext(Dispatchers.IO) { BlockedRepository.list(ctx) } }
    }
    LaunchedEffect(canBlock) { reload() }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Blocked numbers", style = MaterialTheme.typography.headlineSmall)
        }

        if (!canBlock) {
            Column(Modifier.fillMaxWidth().padding(24.dp)) {
                Text(
                    "Only the default phone app can manage the block list. Set this app as the " +
                        "default phone app, then come back.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.padding(8.dp))
                Button(onClick = onRequestDefault) { Text("Set as default phone app") }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { adding = true }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(16.dp))
                Text("Add a number", color = MaterialTheme.colorScheme.primary)
            }

            if (numbers.isEmpty()) {
                Text(
                    "No blocked numbers",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(numbers, key = { it }) { number ->
                    val name = contactIndex[PhoneUtils.normalize(number)]?.name
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(name ?: PhoneUtils.display(number), style = MaterialTheme.typography.titleMedium)
                            if (name != null) {
                                Text(
                                    PhoneUtils.display(number),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        IconButton(onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { BlockedRepository.unblock(ctx, number) }
                                reload()
                            }
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = "Unblock")
                        }
                    }
                }
                item { Spacer(Modifier.navigationBarsPadding()) }
            }
        }
    }

    if (adding) {
        TextInputDialog(
            title = "Block a number",
            initial = "",
            hint = "Phone number",
            onSave = { text ->
                adding = false
                val n = text.trim()
                if (n.isNotEmpty()) {
                    scope.launch {
                        withContext(Dispatchers.IO) { BlockedRepository.block(ctx, n) }
                        reload()
                    }
                }
            },
            onDismiss = { adding = false },
        )
    }
}
