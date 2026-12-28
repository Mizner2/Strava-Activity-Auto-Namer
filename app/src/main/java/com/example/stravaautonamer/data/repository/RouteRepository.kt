// app/src/main/java/com/example/stravaautonamer/data/repository/RouteRepository.kt
package com.example.stravaautonamer.data.repository

import com.example.stravaautonamer.data.local.RouteDao
import com.example.stravaautonamer.domain.GeoPoint
import com.example.stravaautonamer.domain.Route
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RouteRepository(private val dao: RouteDao) {
    fun observe(athleteId: Long): Flow<List<Route>> =
        dao.observeRoutes(athleteId).map { list -> list.map { it.toDomain() } }

    suspend fun getAll(athleteId: Long): List<Route> =
        dao.getRoutes(athleteId).map { it.toDomain() }

    suspend fun get(routeId: Long, athleteId: Long): Route? =
        dao.getRoute(routeId, athleteId)?.toDomain()

    suspend fun save(route: Route) {
        dao.save(route)
    }

    suspend fun delete(routeId: Long, athleteId: Long) = dao.delete(routeId, athleteId)

    /** Sample routes that match the Demo Mode activities. */
    suspend fun seedDemoRoutes() {
        val id = AccountRepository.DEMO_ID
        if (getAll(id).isNotEmpty()) return
        val home = GeoPoint(48.1486, 17.1077)
        val work = GeoPoint(48.1600, 17.1300)
        save(Route(athleteId = id, nameTemplate = "Ride to work #{n}", checkpoints = listOf(home, work)))
        save(Route(athleteId = id, nameTemplate = "Ride home #{n}", checkpoints = listOf(work, home)))
    }
}
