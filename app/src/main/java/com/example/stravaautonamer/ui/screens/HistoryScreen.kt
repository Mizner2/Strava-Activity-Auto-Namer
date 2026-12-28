// app/src/main/java/com/example/stravaautonamer/ui/screens/HistoryScreen.kt
package com.example.stravaautonamer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stravaautonamer.ui.viewmodel.HistoryViewModel

@Composable
fun HistoryScreen(vm: HistoryViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    var count by rememberSaveable { mutableStateOf("15") }
    var confirming by remember { mutableStateOf(false) }
    val leave = { vm.close(); onBack() }
    BackHandler(onBack = leave)

    Screen("Search & Rename History", onBack = leave) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().padding(horizontal = 16.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = count,
                    onValueChange = { count = it },
                    label = { Text("Search last X activities") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { vm.search(count) }, enabled = !state.busy) { Text("Search") }
            }
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.progress?.let { Text(it) }
            state.message?.let { Text(it) }
            if (state.searched) Text("${state.matches.size} to rename")

            LazyColumn(Modifier.weight(1f)) {
                items(state.rows, key = { it.match.activity.id }) { row ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(row.selected, onCheckedChange = { vm.toggle(row.match.activity.id) })
                        Column(Modifier.padding(vertical = 8.dp)) {
                            Text(row.match.activity.name)
                            Text(row.proposedName?.let { "→ $it" } ?: "Skipped")
                            Text(row.match.activity.details())
                        }
                    }
                }
            }
            if (state.matches.isNotEmpty()) {
                Button(
                    onClick = { confirming = true },
                    enabled = !state.busy && state.selectedIds.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) { Text("Rename ${state.selectedIds.size} activities") }
            }
        }
    }

    if (confirming) {
        Confirm(
            "Rename ${state.selectedIds.size} activities?", "Rename",
            onConfirm = { vm.renameSelected() },
            onDismiss = { confirming = false }
        )
    }
}
