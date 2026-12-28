// app/src/main/java/com/example/stravaautonamer/ui/screens/DashboardScreen.kt
package com.example.stravaautonamer.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stravaautonamer.data.repository.AccountRepository
import com.example.stravaautonamer.ui.viewmodel.DashboardViewModel
import com.example.stravaautonamer.ui.viewmodel.GpxViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    vm: DashboardViewModel,
    gpxVm: GpxViewModel,
    activeId: Long?,
    onAccounts: () -> Unit,
    onHistory: () -> Unit,
    onRoutes: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val rides by gpxVm.rides.collectAsStateWithLifecycle()
    val gpxMessage by gpxVm.message.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val isDemo = activeId == AccountRepository.DEMO_ID
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> gpxVm.import(uris) { vm.refresh() } }

    Screen(
        state.athleteName,
        actions = {
            IconButton(onClick = { vm.refresh() }) { Icon(Icons.Default.Refresh, "Refresh") }
            TextButton(onClick = onAccounts) { Text("Change Account") }
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRoutes) { Text("All Defined Routes") }
                    OutlinedButton(onClick = onHistory) { Text("Search & Rename History") }
                }
            }
            if (isDemo) item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("GPX test rides", style = MaterialTheme.typography.titleMedium)
                        rides.forEach {
                            Text("• ${it.name}" + if (it.fileUpdated) "" else " (saved in app only)")
                        }
                        Row {
                            TextButton(onClick = { picker.launch(arrayOf("*/*")) }) {
                                Text("Import GPX files")
                            }
                            if (rides.isNotEmpty()) {
                                TextButton(onClick = { gpxVm.clear { vm.refresh() } }) { Text("Clear") }
                            }
                        }
                        gpxMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
            item { Text("Recent Matched Activities", style = MaterialTheme.typography.titleLarge) }
            if (state.loading) item {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                state.progress?.let { Text(it) }
            }
            state.message?.let { item { Text(it) } }
            if (!state.loading && state.matches.isEmpty()) item {
                Text("No activities to rename. Check your routes, then refresh.")
            }
            items(state.proposals, key = { it.match.activity.id }) { proposal ->
                val activity = proposal.match.activity
                Card(onClick = { vm.open(activity.id) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(activity.name)
                        Text("→ ${proposal.proposedName}", style = MaterialTheme.typography.titleMedium)
                        Text(activity.details(), style = MaterialTheme.typography.bodySmall)
                        Text("Route: ${proposal.match.route.nameTemplate}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    state.selected?.let { match ->
        ModalBottomSheet(onDismissRequest = { vm.open(null) }) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(match.activity.name, style = MaterialTheme.typography.titleLarge)
                Text(match.activity.details())
                Text("Matched route: ${match.route.nameTemplate}")
                Text("New name: ${state.nameIfRenamedNow(match)}")
                if (state.hasOlderPending(match)) {
                    Text(
                        "An older ride on this route is not renamed yet. This one takes the next number.",
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (!isDemo) {
                    TextButton(onClick = { uriHandler.openUri(match.activity.stravaUrl) }) {
                        Text("Open on Strava")
                    }
                }
                state.message?.let { Text(it) }
                Button(
                    onClick = { vm.renameSelected() },
                    enabled = !state.renaming,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Auto-Rename") }
            }
        }
    }
}
