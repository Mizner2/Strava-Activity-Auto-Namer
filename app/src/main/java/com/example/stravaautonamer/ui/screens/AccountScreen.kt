// app/src/main/java/com/example/stravaautonamer/ui/screens/AccountScreen.kt
package com.example.stravaautonamer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stravaautonamer.data.local.AccountEntity
import com.example.stravaautonamer.ui.viewmodel.AccountViewModel

@Composable
fun AccountScreen(vm: AccountViewModel, onSelected: () -> Unit) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val activeId by vm.activeAthleteId.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val initialId = rememberSaveable { activeId ?: 0L }
    var removing by remember { mutableStateOf<AccountEntity?>(null) }

    // Continue once a new account has been connected.
    LaunchedEffect(activeId) {
        if (activeId != null && activeId != initialId) onSelected()
    }

    Screen("Accounts") { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(accounts, key = { it.athleteId }) { account ->
                Card(
                    onClick = { vm.select(account.athleteId); onSelected() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(account.displayName, Modifier.weight(1f).padding(vertical = 16.dp))
                        IconButton(onClick = { removing = account }) {
                            Icon(Icons.Default.Delete, "Remove account")
                        }
                    }
                }
            }
            item {
                Button(
                    onClick = { vm.connect(context) },
                    enabled = vm.isOAuthConfigured,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Connect Strava Account") }
            }
            item {
                OutlinedButton(onClick = { vm.useDemo() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Use Demo Mode")
                }
            }
            if (!vm.isOAuthConfigured) item { Text("No Strava credentials set, so only Demo Mode works.") }
            message?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
        }
    }

    removing?.let { account ->
        Confirm(
            "Remove ${account.displayName}? Its routes are deleted too.", "Remove",
            onConfirm = { vm.remove(account.athleteId) },
            onDismiss = { removing = null }
        )
    }
}
