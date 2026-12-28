// app/src/main/java/com/example/stravaautonamer/MainActivity.kt
package com.example.stravaautonamer

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.stravaautonamer.ui.navigation.AppNavHost
import com.example.stravaautonamer.ui.theme.AppTheme
import com.example.stravaautonamer.ui.viewmodel.AccountViewModel
import com.example.stravaautonamer.ui.viewmodel.DashboardViewModel
import com.example.stravaautonamer.ui.viewmodel.GpxViewModel
import com.example.stravaautonamer.ui.viewmodel.HistoryViewModel

class MainActivity : ComponentActivity() {
    private val accountVm: AccountViewModel by viewModels { AccountViewModel.Factory }
    private val dashboardVm: DashboardViewModel by viewModels { DashboardViewModel.Factory }
    private val historyVm: HistoryViewModel by viewModels { HistoryViewModel.Factory }
    private val gpxVm: GpxViewModel by viewModels { GpxViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) accountVm.onRedirect(intent.data)
        setContent { AppTheme { AppNavHost(accountVm, dashboardVm, historyVm, gpxVm) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        accountVm.onRedirect(intent.data)
    }
}
