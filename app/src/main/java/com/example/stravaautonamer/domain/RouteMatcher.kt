// app/src/main/java/com/example/stravaautonamer/domain/RouteMatcher.kt
package com.example.stravaautonamer.domain

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object RouteMatcher {
    private const val EARTH_RADIUS_M = 6_371_000.0

    /** Longest GPS gap we treat as a straight line between two fixes. */
    const val DEFAULT_MAX_GAP_M = 300.0

    fun haversineMeters(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val sinLat = sin(dLat / 2)
        val sinLng = sin(dLng / 2)
        val h = sinLat * sinLat +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sinLng * sinLng
        return 2 * EARTH_RADIUS_M * asin(min(1.0, sqrt(h)))
    }

    /** True if the track passes every checkpoint in the required order. */
    fun matches(
        track: List<GeoPoint>,
        checkpoints: List<GeoPoint>,
        radiusMeters: Double,
        direction: MatchDirection = MatchDirection.STRICT_ORDER,
        maxGapMeters: Double = DEFAULT_MAX_GAP_M
    ): Boolean {
        if (track.isEmpty() || checkpoints.isEmpty()) return false
        if (visitsInOrder(track, checkpoints, radiusMeters, maxGapMeters)) return true
        return direction == MatchDirection.EITHER_DIRECTION &&
            visitsInOrder(track, checkpoints.asReversed(), radiusMeters, maxGapMeters)
    }

    /**
     * The most specific matching route: most checkpoints first, then the
     * tightest radius. Returns null if nothing matches.
     */
    fun bestMatch(track: List<GeoPoint>, routes: List<Route>): Route? =
        routes
            .filter { matches(track, it.checkpoints, it.radiusMeters, it.direction) }
            .sortedWith(
                compareByDescending<Route> { it.checkpoints.size }
                    .thenBy { it.radiusMeters }
                    .thenBy { it.id }
            )
            .firstOrNull()

    private fun visitsInOrder(
        track: List<GeoPoint>,
        checkpoints: List<GeoPoint>,
        radius: Double,
        maxGap: Double
    ): Boolean {
        // Position along the track: segment index plus fraction (0..1) within it.
        var segment = 0
        var fraction = 0.0
        val lastSegment = (track.size - 2).coerceAtLeast(0)

        for (checkpoint in checkpoints) {
            var found = false
            while (segment <= lastSegment) {
                val start = track[segment]
                val end = track.getOrElse(segment + 1) { start }
                val t = closestFraction(checkpoint, start, end, fraction, maxGap)
                if (haversineMeters(checkpoint, interpolate(start, end, t)) <= radius) {
                    fraction = t
                    found = true
                    break
                }
                segment++
                fraction = 0.0
            }
            if (!found) return false
        }
        return true
    }

    /** Closest point to p on the part of segment a-b that starts at minFraction. */
    private fun closestFraction(
        p: GeoPoint,
        a: GeoPoint,
        b: GeoPoint,
        minFraction: Double,
        maxGap: Double
    ): Double {
        // Across a large GPS gap, only the recorded fixes count.
        if (haversineMeters(a, b) > maxGap) {
            val canUseStart = minFraction == 0.0
            return if (canUseStart && haversineMeters(p, a) <= haversineMeters(p, b)) 0.0 else 1.0
        }
        // Flat-earth projection is accurate enough over a short segment.
        val lngScale = cos(Math.toRadians(a.lat))
        val bx = (b.lng - a.lng) * lngScale
        val by = b.lat - a.lat
        val px = (p.lng - a.lng) * lngScale
        val py = p.lat - a.lat
        val lengthSquared = bx * bx + by * by
        if (lengthSquared == 0.0) return minFraction
        return ((px * bx + py * by) / lengthSquared).coerceIn(minFraction, 1.0)
    }

    private fun interpolate(a: GeoPoint, b: GeoPoint, t: Double) =
        GeoPoint(a.lat + (b.lat - a.lat) * t, a.lng + (b.lng - a.lng) * t)
}
