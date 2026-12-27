// app/src/main/java/com/example/stravaautonamer/data/remote/StravaDtos.kt
package com.example.stravaautonamer.data.remote

import com.example.stravaautonamer.domain.ActivitySummary
import com.example.stravaautonamer.domain.GeoPoint
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import java.time.Instant

@JsonClass(generateAdapter = true)
data class ActivityDto(
    val id: Long,
    val name: String,
    val distance: Double = 0.0,
    @Json(name = "start_date") val startDate: String,
    val map: MapDto? = null
) {
    fun toSummary() = ActivitySummary(id, name, Instant.parse(startDate), distance)
}

@JsonClass(generateAdapter = true)
data class MapDto(
    @Json(name = "summary_polyline") val summaryPolyline: String? = null
)

@JsonClass(generateAdapter = true)
data class StreamSetDto(val latlng: LatLngStreamDto? = null) {
    fun toPoints(): List<GeoPoint> =
        latlng?.data.orEmpty().mapNotNull { if (it.size == 2) GeoPoint(it[0], it[1]) else null }
}

@JsonClass(generateAdapter = true)
data class LatLngStreamDto(val data: List<List<Double>> = emptyList())

@JsonClass(generateAdapter = true)
data class ActivityUpdateDto(val name: String)

@JsonClass(generateAdapter = true)
data class TokenDto(
    @Json(name = "access_token") val accessToken: String,
    @Json(name = "refresh_token") val refreshToken: String,
    @Json(name = "expires_at") val expiresAt: Long,
    val athlete: AthleteDto? = null
)

@JsonClass(generateAdapter = true)
data class AthleteDto(
    val id: Long,
    val firstname: String? = null,
    val lastname: String? = null,
    val profile: String? = null
)
