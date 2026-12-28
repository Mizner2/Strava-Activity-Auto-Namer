// app/src/main/java/com/example/stravaautonamer/MainActivity.kt
package com.example.stravaautonamer

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.stravaautonamer.auth.OAuthResult
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val app get() = application as StravaAutoNamerApp
    private var message by mutableStateOf("Batch 2 ready")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleRedirect(intent)

        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    val accounts by app.accountRepository.accounts
                        .collectAsStateWithLifecycle(emptyList())
                    val active by app.accountRepository.activeAthleteId
                        .collectAsStateWithLifecycle()

                    Column(
                        Modifier.safeDrawingPadding().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        accounts.forEach { account ->
                            TextButton(onClick = { app.accountRepository.select(account.athleteId) }) {
                                val mark = if (account.athleteId == active) "✓ " else ""
                                Text(mark + account.displayName)
                            }
                        }
                        Button(
                            onClick = { app.oauth.launch(this@MainActivity) },
                            enabled = app.oauth.isConfigured
                        ) { Text("Connect Strava Account") }
                        Button(onClick = { runUi { app.accountRepository.addDemoAccount() } }) {
                            Text("Use Demo Mode")
                        }
                        Button(onClick = ::loadActivities, enabled = active != null) {
                            Text("Test: load activities")
                        }
                        Text(message)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleRedirect(intent)
    }

    private fun handleRedirect(intent: Intent) {
        when (val result = app.oauth.parseRedirect(intent.data)) {
            is OAuthResult.Success -> runUi {
                app.accountRepository.addFromCode(result.code)
                message = "Connected"
            }
            is OAuthResult.Failure -> message = result.message
            null -> Unit
        }
    }

    private fun loadActivities() = runUi {
        val id = app.accountRepository.activeAthleteId.value ?: return@runUi
        val list = app.accountRepository.withApi(id) { auth -> listActivities(auth, 1, 5) }
        message = list.joinToString("\n") { it.name }.ifEmpty { "No activities" }
    }

    private fun runUi(block: suspend () -> Unit) {
        lifecycleScope.launch {
            try {
                block()
            } catch (e: Exception) {
                message = "Error: ${e.message}"
            }
        }
    }
}
