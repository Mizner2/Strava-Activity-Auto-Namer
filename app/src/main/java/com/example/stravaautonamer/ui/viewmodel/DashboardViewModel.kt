// app/src/main/java/com/example/stravaautonamer/ui/viewmodel/DashboardViewModel.kt
package com.example.stravaautonamer.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.stravaautonamer.StravaAutoNamerApp
import com.example.stravaautonamer.data.repository.AccountRepository
import com.example.stravaautonamer.data.repository.ActivityRepository
import com.example.stravaautonamer.data.repository.RouteRepository
import com.example.stravaautonamer.domain.RouteMatch
import com.example.stravaautonamer.domain.numbered
import com.example.stravaautonamer.domain.stillPending
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DashboardState(
    val athleteName: String = "",
    val matches: List<RouteMatch> = emptyList(),
    val loading: Boolean = false,
    val progress: String? = null,
    val message: String? = null,
    val selectedActivityId: Long? = null,
    val renaming: Boolean = false
) {
    val proposals get() = matches.numbered()
    val selected get() = matches.firstOrNull { it.activity.id == selectedActivityId }

    /** A single rename takes the next free number right away. */
    fun nameIfRenamedNow(match: RouteMatch) = match.route.nameFor(match.route.nextNumber)

    fun hasOlderPending(match: RouteMatch) = matches.any {
        it.route.id == match.route.id && it.activity.startTime < match.activity.startTime
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    private val accountRepo: AccountRepository,
    private val routeRepo: RouteRepository,
    private val activityRepo: ActivityRepository
) : ViewModel() {
    private val _state = MutableStateFlow(DashboardState())
    val state = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            combine(accountRepo.accounts, accountRepo.activeAthleteId) { list, id ->
                list.firstOrNull { it.athleteId == id }?.displayName.orEmpty()
            }.collect { name -> _state.update { it.copy(athleteName = name) } }
        }
        viewModelScope.launch {
            var lastKey: Any? = null
            accountRepo.activeAthleteId
                .flatMapLatest { id ->
                    if (id == null) flowOf(null) else routeRepo.observe(id).map { id to it }
                }
                .collect { current ->
                    // Reload when the account or a route definition changes, not on counters.
                    val key = current?.let { (id, routes) ->
                        id to routes.map { it.copy(nextNumber = 0) }
                    }
                    if (key != lastKey) {
                        lastKey = key
                        refresh()
                    } else if (current != null) {
                        val (id, routes) = current
                        val done = activityRepo.processedIds(id)
                        _state.update { it.copy(matches = it.matches.stillPending(routes, done)) }
                    }
                }
        }
    }

    fun refresh() {
        loadJob?.cancel()
        _state.update { DashboardState(athleteName = it.athleteName) }
        val id = accountRepo.activeAthleteId.value ?: return

        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            try {
                val found = activityRepo.findMatches(id, RECENT_COUNT) { progress ->
                    _state.update { it.copy(progress = progress.describe()) }
                }
                _state.update { it.copy(matches = found, loading = false, progress = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(loading = false, progress = null, message = e.userMessage())
                }
            }
        }
    }

    fun open(activityId: Long?) = _state.update { it.copy(selectedActivityId = activityId) }

    fun renameSelected() {
        val match = _state.value.selected ?: return
        val id = accountRepo.activeAthleteId.value ?: return
        if (_state.value.renaming) return

        viewModelScope.launch {
            _state.update { it.copy(renaming = true, message = null) }
            try {
                val name = activityRepo.rename(id, match)
                _state.update {
                    it.copy(
                        matches = it.matches.filterNot { m -> m.activity.id == match.activity.id },
                        selectedActivityId = null,
                        renaming = false,
                        message = name?.let { n -> "Renamed to $n" } ?: "Already renamed"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(renaming = false, message = e.userMessage()) }
            }
        }
    }

    companion object {
        private const val RECENT_COUNT = 15

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as StravaAutoNamerApp
                DashboardViewModel(app.accountRepository, app.routeRepository, app.activityRepository)
            }
        }
    }
}
