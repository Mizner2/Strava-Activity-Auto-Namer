// app/src/main/java/com/example/stravaautonamer/domain/Models.kt
package com.example.stravaautonamer.domain

import java.time.Instant

data class GeoPoint(val lat: Double, val lng: Double)

enum class MatchDirection { STRICT_ORDER, EITHER_DIRECTION }

data class Route(
    val id: Long = 0,
    val athleteId: Long,
    val nameTemplate: String,
    val nextNumber: Int = 1,
    val radiusMeters: Double = 75.0,
    val direction: MatchDirection = MatchDirection.STRICT_ORDER,
    val checkpoints: List<GeoPoint> = emptyList()
) {
    fun nameFor(number: Int): String = nameTemplate.replace("{n}", number.toString())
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

data class RenameProposal(
    val activity: ActivitySummary,
    val route: Route,
    val number: Int
) {
    val proposedName: String get() = route.nameFor(number)
}
