// app/src/main/java/com/example/stravaautonamer/ui/navigation/AppNavHost.kt
package com.example.stravaautonamer.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.stravaautonamer.ui.screens.AccountScreen
import com.example.stravaautonamer.ui.screens.DashboardScreen
import com.example.stravaautonamer.ui.screens.HistoryScreen
import com.example.stravaautonamer.ui.screens.RouteFormScreen
import com.example.stravaautonamer.ui.screens.RoutesScreen
import com.example.stravaautonamer.ui.viewmodel.AccountViewModel
import com.example.stravaautonamer.ui.viewmodel.DashboardViewModel
import com.example.stravaautonamer.ui.viewmodel.GpxViewModel
import com.example.stravaautonamer.ui.viewmodel.HistoryViewModel
import com.example.stravaautonamer.ui.viewmodel.RouteFormViewModel
import com.example.stravaautonamer.ui.viewmodel.RoutesViewModel

@Composable
fun AppNavHost(
    accountVm: AccountViewModel,
    dashboardVm: DashboardViewModel,
    historyVm: HistoryViewModel,
    gpxVm: GpxViewModel
) {
    val nav = rememberNavController()
    val activeId by accountVm.activeAthleteId.collectAsStateWithLifecycle()
    val start = remember { if (accountVm.activeAthleteId.value == null) "accounts" else "dashboard" }

    NavHost(nav, startDestination = start) {
        composable("accounts") {
            AccountScreen(accountVm) {
                nav.navigate("dashboard") { popUpTo(nav.graph.id) { inclusive = true } }
            }
        }
        composable("dashboard") {
            DashboardScreen(
                dashboardVm, gpxVm, activeId,
                onAccounts = dropUnlessResumed { nav.navigate("accounts") },
                onHistory = dropUnlessResumed { nav.navigate("history") },
                onRoutes = dropUnlessResumed { nav.navigate("routes") }
            )
        }
        composable("history") {
            HistoryScreen(historyVm, onBack = { nav.popBackStack("dashboard", false) })
        }
        composable("routes") {
            RoutesScreen(
                viewModel(factory = RoutesViewModel.Factory),
                onBack = { nav.popBackStack("dashboard", false) },
                onEdit = { id -> nav.navigate("form/$id") { launchSingleTop = true } }
            )
        }
        composable(
            "form/{routeId}",
            arguments = listOf(navArgument("routeId") { type = NavType.LongType })
        ) { entry ->
            RouteFormScreen(
                viewModel(factory = RouteFormViewModel.Factory),
                isNew = entry.arguments?.getLong("routeId") == 0L,
                onDone = { nav.popBackStack("routes", false) }
            )
        }
    }
}
