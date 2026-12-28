// app/src/main/java/com/example/stravaautonamer/ui/screens/RoutesScreen.kt
package com.example.stravaautonamer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stravaautonamer.domain.Route
import com.example.stravaautonamer.ui.viewmodel.RoutesViewModel

@Composable
fun RoutesScreen(vm: RoutesViewModel, onBack: () -> Unit, onEdit: (Long) -> Unit) {
    val routes by vm.routes.collectAsStateWithLifecycle()
    var deleting by remember { mutableStateOf<Route?>(null) }

    Screen("All Defined Routes", onBack = onBack) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Button(onClick = { onEdit(0L) }, modifier = Modifier.fillMaxWidth()) {
                    Text("+ Add New Route")
                }
            }
            items(routes, key = { it.id }) { route ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                            Text(route.nameTemplate, style = MaterialTheme.typography.titleMedium)
                            Text("Next number: ${route.nextNumber} · ${route.checkpoints.size} checkpoints")
                        }
                        IconButton(onClick = { onEdit(route.id) }) { Icon(Icons.Default.Edit, "Edit") }
                        IconButton(onClick = { deleting = route }) { Icon(Icons.Default.Delete, "Delete") }
                    }
                }
            }
        }
    }

    deleting?.let { route ->
        Confirm(
            "Delete ${route.nameTemplate}?", "Delete",
            onConfirm = { vm.delete(route) },
            onDismiss = { deleting = null }
        )
    }
}
