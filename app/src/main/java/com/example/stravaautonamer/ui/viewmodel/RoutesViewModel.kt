// app/src/main/java/com/example/stravaautonamer/ui/viewmodel/RoutesViewModel.kt
package com.example.stravaautonamer.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.stravaautonamer.StravaAutoNamerApp
import com.example.stravaautonamer.data.repository.AccountRepository
import com.example.stravaautonamer.data.repository.RouteRepository
import com.example.stravaautonamer.domain.Route
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class RoutesViewModel(
    accountRepo: AccountRepository,
    private val routeRepo: RouteRepository
) : ViewModel() {
    val routes = accountRepo.activeAthleteId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else routeRepo.observe(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun delete(route: Route) {
        viewModelScope.launch { routeRepo.delete(route.id, route.athleteId) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as StravaAutoNamerApp
                RoutesViewModel(app.accountRepository, app.routeRepository)
            }
        }
    }
}
