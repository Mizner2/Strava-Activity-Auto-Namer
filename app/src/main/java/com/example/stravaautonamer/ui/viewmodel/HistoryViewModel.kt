// app/src/main/java/com/example/stravaautonamer/ui/viewmodel/HistoryViewModel.kt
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HistoryRow(val match: RouteMatch, val selected: Boolean, val proposedName: String?)

data class HistoryState(
    val matches: List<RouteMatch> = emptyList(),
    val selectedIds: Set<Long> = emptySet(),
    val busy: Boolean = false,
    val searched: Boolean = false,
    val progress: String? = null,
    val message: String? = null
) {
    /** Numbers follow the selection, so unticking a row leaves no gap. */
    val rows: List<HistoryRow>
        get() {
            val names = matches.filter { it.activity.id in selectedIds }
                .numbered()
                .associate { it.match.activity.id to it.proposedName }
            return matches.sortedByDescending { it.activity.startTime }.map {
                HistoryRow(it, it.activity.id in selectedIds, names[it.activity.id])
            }
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val accountRepo: AccountRepository,
    routeRepo: RouteRepository,
    private val activityRepo: ActivityRepository
) : ViewModel() {
    private val _state = MutableStateFlow(HistoryState())
    val state = _state.asStateFlow()

    private var job: Job? = null

    init {
        // Old results are invalid after an account switch or a route edit.
        viewModelScope.launch {
            accountRepo.activeAthleteId
                .flatMapLatest { id ->
                    if (id == null) flowOf(null)
                    else routeRepo.observe(id).map { routes ->
                        id to routes.map { it.copy(nextNumber = 0) }
                    }
                }
                .distinctUntilChanged()
                .collect { close() }
        }
    }

    fun search(input: String) {
        val count = input.trim().toIntOrNull()
        if (count == null || count <= 0) {
            _state.update { it.copy(message = "Enter a whole number above 0") }
            return
        }
        val id = accountRepo.activeAthleteId.value ?: return

        job?.cancel()
        job = viewModelScope.launch {
            _state.value = HistoryState(busy = true)
            try {
                val found = activityRepo.findMatches(id, count) { progress ->
                    _state.update { it.copy(progress = progress.describe()) }
                }
                _state.value = HistoryState(
                    matches = found,
                    selectedIds = found.map { it.activity.id }.toSet(),
                    searched = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = HistoryState(message = e.userMessage())
            }
        }
    }

    fun toggle(activityId: Long) {
        if (_state.value.busy) return
        _state.update {
            val ids = it.selectedIds
            it.copy(selectedIds = if (activityId in ids) ids - activityId else ids + activityId)
        }
    }

    fun renameSelected() {
        if (_state.value.busy) return
        val id = accountRepo.activeAthleteId.value ?: return
        val queue = _state.value.matches
            .filter { it.activity.id in _state.value.selectedIds }
            .sortedBy { it.activity.startTime } // oldest gets the lowest number
        if (queue.isEmpty()) return

        job = viewModelScope.launch {
            var done = 0
            _state.update { it.copy(busy = true, message = null) }
            try {
                for (match in queue) {
                    _state.update { it.copy(progress = "Renaming ${done + 1} of ${queue.size}") }
                    activityRepo.rename(id, match) { wait ->
                        val resume = System.currentTimeMillis() + wait
                        _state.update {
                            it.copy(
                                progress = com.example.stravaautonamer.data.repository
                                    .ScanProgress(done, queue.size, resume).describe()
                            )
                        }
                    }
                    done++
                    _state.update {
                        it.copy(
                            matches = it.matches - match,
                            selectedIds = it.selectedIds - match.activity.id
                        )
                    }
                }
                _state.update { it.copy(busy = false, progress = null, message = "Renamed $done") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        busy = false,
                        progress = null,
                        message = "Renamed $done of ${queue.size}. ${e.userMessage()}"
                    )
                }
            }
        }
    }

    /** Cancels any work and clears the results. */
    fun close() {
        job?.cancel()
        _state.value = HistoryState()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as StravaAutoNamerApp
                HistoryViewModel(app.accountRepository, app.routeRepository, app.activityRepository)
            }
        }
    }
}
