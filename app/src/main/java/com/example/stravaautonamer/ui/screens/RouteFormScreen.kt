// app/src/main/java/com/example/stravaautonamer/ui/screens/RouteFormScreen.kt
package com.example.stravaautonamer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stravaautonamer.domain.MatchDirection
import com.example.stravaautonamer.ui.viewmodel.RouteFormViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun RouteFormScreen(vm: RouteFormViewModel, isNew: Boolean, onDone: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val points = vm.state.value.checkpoints
        vm.moveCheckpoint(
            points.indexOfFirst { it.key == from.key },
            points.indexOfFirst { it.key == to.key }
        )
    }
    LaunchedEffect(state.saved) { if (state.saved) onDone() }

    Screen(if (isNew) "New Route" else "Edit Route", onBack = onDone) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
                .imePadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "fields") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        state.nameTemplate, vm::setName,
                        label = { Text("Name template, e.g. Ride to work #{n}") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        state.nextNumber, vm::setNextNumber,
                        label = { Text("Next number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        state.radius, vm::setRadius,
                        label = { Text("Match radius (m)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    listOf(
                        MatchDirection.STRICT_ORDER to "Strict Order",
                        MatchDirection.EITHER_DIRECTION to "Either Direction"
                    ).forEach { (value, label) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(state.direction == value, onClick = { vm.setDirection(value) })
                            Text(label)
                        }
                    }
                    Text("Checkpoints (hold ☰ and drag to reorder)", style = MaterialTheme.typography.titleMedium)
                    Text("You can paste \"lat, lng\" into the latitude field.")
                }
            }
            itemsIndexed(state.checkpoints, key = { _, point -> point.key }) { index, point ->
                ReorderableItem(reorder, key = point.key) { _ ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Menu, "Drag",
                                    Modifier.longPressDraggableHandle().padding(12.dp)
                                )
                                Text("Checkpoint ${index + 1}", Modifier.weight(1f))
                                IconButton(onClick = { vm.removeCheckpoint(point.key) }) {
                                    Icon(Icons.Default.Delete, "Delete checkpoint")
                                }
                            }
                            OutlinedTextField(
                                point.lat, { vm.setLat(point.key, it) },
                                label = { Text("Latitude") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                point.lng, { vm.setLng(point.key, it) },
                                label = { Text("Longitude") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
            item(key = "buttons") {
                Column(Modifier.padding(bottom = 16.dp)) {
                    OutlinedButton(onClick = vm::addCheckpoint, modifier = Modifier.fillMaxWidth()) {
                        Text("Add checkpoint")
                    }
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = vm::save, enabled = !state.loading) { Text("Save") }
                        OutlinedButton(onClick = onDone) { Text("Cancel") }
                    }
                }
            }
        }
    }
}
