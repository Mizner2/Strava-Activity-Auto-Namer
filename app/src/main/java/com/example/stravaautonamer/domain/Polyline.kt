// app/src/main/java/com/example/stravaautonamer/domain/Polyline.kt
package com.example.stravaautonamer.domain

import kotlin.math.roundToInt

/** Google encoded polyline format, used by Strava's map.summary_polyline. */
object Polyline {
    fun decode(encoded: String): List<GeoPoint> {
        val points = mutableListOf<GeoPoint>()
        var index = 0
        var lat = 0
        var lng = 0

        fun nextDelta(): Int {
            var result = 0
            var shift = 0
            var chunk: Int
            do {
                chunk = encoded[index++].code - 63
                result = result or ((chunk and 0x1f) shl shift)
                shift += 5
            } while (chunk >= 0x20)
            return if (result and 1 != 0) (result shr 1).inv() else result shr 1
        }

        while (index < encoded.length) {
            lat += nextDelta()
            lng += nextDelta()
            points += GeoPoint(lat / 1e5, lng / 1e5)
        }
        return points
    }

    fun encode(points: List<GeoPoint>): String {
        val out = StringBuilder()
        var previousLat = 0
        var previousLng = 0

        fun append(delta: Int) {
            var value = if (delta < 0) (delta shl 1).inv() else delta shl 1
            while (value >= 0x20) {
                out.append(((0x20 or (value and 0x1f)) + 63).toChar())
                value = value shr 5
            }
            out.append((value + 63).toChar())
        }

        for (point in points) {
            val lat = (point.lat * 1e5).roundToInt()
            val lng = (point.lng * 1e5).roundToInt()
            append(lat - previousLat)
            append(lng - previousLng)
            previousLat = lat
            previousLng = lng
        }
        return out.toString()
    }
}
