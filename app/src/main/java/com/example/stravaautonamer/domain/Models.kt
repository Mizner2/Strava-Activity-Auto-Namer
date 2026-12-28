// app/src/main/java/com/example/stravaautonamer/domain/Models.kt
package com.example.stravaautonamer.domain

import java.time.Instant

const val DEFAULT_RADIUS_M = 100.0

data class GeoPoint(val lat: Double, val lng: Double)

enum class MatchDirection { STRICT_ORDER, EITHER_DIRECTION }

data class Route(
    val id: Long = 0,
    val athleteId: Long,
    val nameTemplate: String,
    val nextNumber: Int = 1,
    val radiusMeters: Double = DEFAULT_RADIUS_M,
    val direction: MatchDirection = MatchDirection.STRICT_ORDER,
    val checkpoints: List<GeoPoint> = emptyList()
) {
    fun nameFor(number: Int): String = nameTemplate.replace("{n}", number.toString())

    /** True if the name already follows this route's template. */
    fun isAlreadyNamed(name: String): Boolean {
        val pattern = nameTemplate.split("{n}").joinToString("\\d+") { Regex.escape(it) }
        return Regex(pattern).matches(name.trim())
    }
}

/** Held in memory only, never written to the database. */
data class ActivitySummary(
    val id: Long,
    val name: String,
    val startTime: Instant,
    val distanceMeters: Double
) {
    val stravaUrl: String get() = "https://www.strava.com/activities/$id"
}

data class RouteMatch(val activity: ActivitySummary, val route: Route)

data class RenameProposal(val match: RouteMatch, val number: Int) {
    val proposedName: String get() = match.route.nameFor(number)
}

/** Numbers matches oldest first per route; returns them newest first. */
fun List<RouteMatch>.numbered(): List<RenameProposal> {
    val next = mutableMapOf<Long, Int>()
    return sortedBy { it.activity.startTime }
        .map { match ->
            val number = next[match.route.id] ?: match.route.nextNumber
            next[match.route.id] = number + 1
            RenameProposal(match, number)
        }
        .reversed()
}

/** Drops renamed or orphaned matches and picks up new counters. */
fun List<RouteMatch>.stillPending(routes: List<Route>, processed: Set<Long>): List<RouteMatch> {
    val byId = routes.associateBy { it.id }
    return mapNotNull { match ->
        val route = byId[match.route.id]
        if (route == null || match.activity.id in processed) null else match.copy(route = route)
    }
}
