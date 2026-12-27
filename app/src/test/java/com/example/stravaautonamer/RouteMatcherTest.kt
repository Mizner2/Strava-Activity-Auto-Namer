// app/src/test/java/com/example/stravaautonamer/RouteMatcherTest.kt
package com.example.stravaautonamer

import com.example.stravaautonamer.domain.GeoPoint
import com.example.stravaautonamer.domain.MatchDirection
import com.example.stravaautonamer.domain.Polyline
import com.example.stravaautonamer.domain.RouteMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteMatcherTest {
    private val a = GeoPoint(48.1400, 17.1000)
    private val b = GeoPoint(48.1400, 17.1100)
    private val c = GeoPoint(48.1500, 17.1100)

    /** Points every ~20 m or less along the corners. */
    private fun track(vararg corners: GeoPoint): List<GeoPoint> =
        corners.toList().zipWithNext().flatMap { (from, to) ->
            (0..100).map {
                val t = it / 100.0
                GeoPoint(from.lat + (to.lat - from.lat) * t, from.lng + (to.lng - from.lng) * t)
            }
        }

    @Test fun matchesInOrder() =
        assertTrue(RouteMatcher.matches(track(a, b, c), listOf(a, b, c), 75.0))

    @Test fun strictRejectsReverse() =
        assertFalse(RouteMatcher.matches(track(c, b, a), listOf(a, b, c), 75.0))

    @Test fun eitherAcceptsReverse() = assertTrue(
        RouteMatcher.matches(track(c, b, a), listOf(a, b, c), 75.0, MatchDirection.EITHER_DIRECTION)
    )

    @Test fun rejectsMissedCheckpoint() =
        assertFalse(RouteMatcher.matches(track(a, b), listOf(a, b, c), 75.0))

    @Test fun matchesLoop() =
        assertTrue(RouteMatcher.matches(track(a, b, c, a), listOf(a, c, a), 75.0))

    @Test fun findsCheckpointBetweenTwoFixes() {
        val sparse = listOf(GeoPoint(48.1400, 17.1000), GeoPoint(48.1400, 17.1030))
        val middle = GeoPoint(48.1400, 17.1015)
        assertTrue(RouteMatcher.matches(sparse, listOf(middle), 30.0))
    }

    @Test fun doesNotBridgeLargeGap() =
        assertFalse(
            RouteMatcher.matches(listOf(a, b), listOf(GeoPoint(48.1400, 17.1050)), 75.0)
        )

    @Test fun orderHoldsWithinOneSegment() {
        val sparse = listOf(GeoPoint(48.1400, 17.1000), GeoPoint(48.1400, 17.1030))
        val first = GeoPoint(48.1400, 17.1005)
        val second = GeoPoint(48.1400, 17.1025)
        assertTrue(RouteMatcher.matches(sparse, listOf(first, second), 20.0))
        assertFalse(RouteMatcher.matches(sparse, listOf(second, first), 20.0))
    }

    @Test fun haversineIsCorrect() =
        assertEquals(1112.0, RouteMatcher.haversineMeters(b, c), 2.0)

    @Test fun polylineRoundTrips() =
        assertEquals(listOf(a, b, c), Polyline.decode(Polyline.encode(listOf(a, b, c))))
}
