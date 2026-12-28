// app/src/main/java/com/example/stravaautonamer/MainActivity.kt
package com.example.stravaautonamer

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stravaautonamer.data.repository.AccountRepository
import com.example.stravaautonamer.ui.viewmodel.AccountViewModel
import com.example.stravaautonamer.ui.viewmodel.DashboardViewModel
import com.example.stravaautonamer.ui.viewmodel.HistoryViewModel

class MainActivity : ComponentActivity() {
    private val accountVm: AccountViewModel by viewModels { AccountViewModel.Factory }
    private val dashboardVm: DashboardViewModel by viewModels { DashboardViewModel.Factory }
    private val historyVm: HistoryViewModel by viewModels { HistoryViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) accountVm.onRedirect(intent.data)

        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    val dashboard by dashboardVm.state.collectAsStateWithLifecycle()
                    val history by historyVm.state.collectAsStateWithLifecycle()
                    val accountMessage by accountVm.message.collectAsStateWithLifecycle()

                    Column(
                        Modifier
                            .safeDrawingPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Athlete: ${dashboard.athleteName}")
                        Button(onClick = { accountVm.useDemo() }) { Text("Use Demo Mode") }
                        Button(onClick = { accountVm.remove(AccountRepository.DEMO_ID) }) {
                            Text("Reset demo")
                        }
                        Button(
                            onClick = { accountVm.connect(this@MainActivity) },
                            enabled = accountVm.isOAuthConfigured
                        ) { Text("Connect Strava Account") }
                        accountMessage?.let { Text(it) }

                        Text("Recent matches (tap to rename)")
                        dashboard.proposals.forEach { proposal ->
                            Button(onClick = {
                                dashboardVm.open(proposal.match.activity.id)
                                dashboardVm.renameSelected()
                            }) {
                                Text("${proposal.match.activity.name} → ${proposal.proposedName}")
                            }
                        }
                        dashboard.progress?.let { Text(it) }
                        dashboard.message?.let { Text(it) }

                        Button(onClick = { historyVm.search("15") }, enabled = !history.busy) {
                            Text("Search last 15")
                        }
                        history.rows.forEach { row ->
                            Button(onClick = { historyVm.toggle(row.match.activity.id) }) {
                                Text(row.proposedName?.let { "✓ $it" } ?: "Not selected")
                            }
                        }
                        if (history.searched) {
                            Text("Found ${history.matches.size}")
                            Button(onClick = { historyVm.renameSelected() }) {
                                Text("Rename selected")
                            }
                        }
                        history.progress?.let { Text(it) }
                        history.message?.let { Text(it) }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        accountVm.onRedirect(intent.data)
    }
}
