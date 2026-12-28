// app/src/main/java/com/example/stravaautonamer/ui/viewmodel/RouteFormViewModel.kt
package com.example.stravaautonamer.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.stravaautonamer.StravaAutoNamerApp
import com.example.stravaautonamer.data.repository.AccountRepository
import com.example.stravaautonamer.data.repository.RouteRepository
import com.example.stravaautonamer.domain.DEFAULT_RADIUS_M
import com.example.stravaautonamer.domain.GeoPoint
import com.example.stravaautonamer.domain.MatchDirection
import com.example.stravaautonamer.domain.Route
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [key] stays stable while dragging, so Compose can track the row. */
data class CheckpointInput(val key: Long, val lat: String = "", val lng: String = "")

data class RouteFormState(
    val nameTemplate: String = "",
    val nextNumber: String = "1",
    val radius: String = DEFAULT_RADIUS_M.toInt().toString(),
    val direction: MatchDirection = MatchDirection.STRICT_ORDER,
    val checkpoints: List<CheckpointInput> = listOf(CheckpointInput(0), CheckpointInput(1)),
    val error: String? = null,
    val saved: Boolean = false,
    val loading: Boolean = false
)

class RouteFormViewModel(
    savedState: SavedStateHandle,
    private val accountRepo: AccountRepository,
    private val routeRepo: RouteRepository
) : ViewModel() {
    private val routeId: Long = savedState["routeId"] ?: 0L
    private val athleteId = accountRepo.activeAthleteId.value
    private var nextKey = 2L

    private val _state = MutableStateFlow(RouteFormState(loading = routeId != 0L))
    val state = _state.asStateFlow()

    init {
        if (routeId != 0L && athleteId != null) viewModelScope.launch {
            val route = routeRepo.get(routeId, athleteId)
            _state.value = if (route == null) {
                RouteFormState(error = "Route not found")
            } else {
                RouteFormState(
                    nameTemplate = route.nameTemplate,
                    nextNumber = route.nextNumber.toString(),
                    radius = route.radiusMeters.toInt().toString(),
                    direction = route.direction,
                    checkpoints = route.checkpoints.map {
                        CheckpointInput(nextKey++, it.lat.toString(), it.lng.toString())
                    }
                )
            }
        }
    }

    fun setName(value: String) = edit { copy(nameTemplate = value) }
    fun setNextNumber(value: String) = edit { copy(nextNumber = value) }
    fun setRadius(value: String) = edit { copy(radius = value) }
    fun setDirection(value: MatchDirection) = edit { copy(direction = value) }

    fun addCheckpoint() = edit { copy(checkpoints = checkpoints + CheckpointInput(nextKey++)) }

    fun removeCheckpoint(key: Long) =
        edit { copy(checkpoints = checkpoints.filterNot { it.key == key }) }

    fun moveCheckpoint(from: Int, to: Int) = edit {
        if (from !in checkpoints.indices || to !in checkpoints.indices) this
        else copy(checkpoints = checkpoints.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun setLat(key: Long, value: String) {
        // Accepts a pasted "48.1486, 17.1077" pair, as map apps copy it.
        val pair = PAIR.matchEntire(value)
        update(key) {
            if (pair != null) it.copy(lat = pair.groupValues[1], lng = pair.groupValues[2])
            else it.copy(lat = value)
        }
    }

    fun setLng(key: Long, value: String) = update(key) { it.copy(lng = value) }

    fun save() {
        val form = _state.value
        val athlete = athleteId ?: return fail("No active account")
        if (form.loading) return

        val name = form.nameTemplate.trim()
        if (name.isEmpty()) return fail("Enter a route name")
        val number = form.nextNumber.trim().toIntOrNull()
        if (number == null || number < 0) return fail("Counter must be a whole number")
        val radius = parse(form.radius)
        if (radius == null || radius !in 10.0..1000.0) return fail("Radius must be 10 to 1000 m")
        if (form.checkpoints.size < 2) return fail("Add at least 2 checkpoints")

        val points = form.checkpoints.mapIndexed { index, input ->
            val lat = parse(input.lat)
            val lng = parse(input.lng)
            if (lat == null || lng == null || lat !in -90.0..90.0 || lng !in -180.0..180.0) {
                return fail("Checkpoint ${index + 1} is not a valid position")
            }
            GeoPoint(lat, lng)
        }

        viewModelScope.launch {
            routeRepo.save(
                Route(routeId, athlete, name, number, radius, form.direction, points)
            )
            _state.update { it.copy(saved = true, error = null) }
        }
    }

    // Slovak keyboards type a decimal comma.
    private fun parse(text: String) = text.trim().replace(',', '.').toDoubleOrNull()

    private fun fail(message: String) {
        _state.update { it.copy(error = message) }
    }

    private fun edit(change: RouteFormState.() -> RouteFormState) {
        _state.update { it.change().copy(error = null) }
    }

    private fun update(key: Long, change: (CheckpointInput) -> CheckpointInput) = edit {
        copy(checkpoints = checkpoints.map { if (it.key == key) change(it) else it })
    }

    companion object {
        private val PAIR = Regex("""\s*(-?\d+\.\d+)\s*,\s*(-?\d+\.\d+)\s*""")

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as StravaAutoNamerApp
                RouteFormViewModel(
                    createSavedStateHandle(), app.accountRepository, app.routeRepository
                )
            }
        }
    }
}
