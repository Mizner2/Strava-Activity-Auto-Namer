// app/src/main/java/com/example/stravaautonamer/data/remote/DemoStravaApi.kt
package com.example.stravaautonamer.data.remote

import com.example.stravaautonamer.domain.GeoPoint
import com.example.stravaautonamer.domain.Polyline
import java.time.Instant
import java.time.temporal.ChronoUnit

/** Offline fake used by Demo Mode. */
class DemoStravaApi : StravaApi {
    private val renamed = mutableMapOf<Long, String>()

    private val commute = line(GeoPoint(48.1486, 17.1077), GeoPoint(48.1600, 17.1300))
    private val tracks = mapOf(
        1001L to commute,
        1002L to commute.reversed(),
        1003L to line(GeoPoint(48.2000, 17.0000), GeoPoint(48.2100, 17.0200))
    )

    override suspend fun listActivities(auth: String, page: Int, perPage: Int): List<ActivityDto> =
        if (page > 1) emptyList()
        else tracks.keys.sorted().take(perPage).mapIndexed { index, id -> dto(id, index) }

    override suspend fun getStreams(auth: String, id: Long, keys: String, keyByType: Boolean) =
        StreamSetDto(LatLngStreamDto(tracks[id].orEmpty().map { listOf(it.lat, it.lng) }))

    override suspend fun updateActivity(auth: String, id: Long, update: ActivityUpdateDto): ActivityDto {
        renamed[id] = update.name
        return dto(id, 0)
    }

    private fun dto(id: Long, daysAgo: Int) = ActivityDto(
        id = id,
        name = renamed[id] ?: "Morning Ride",
        distance = 2100.0,
        startDate = Instant.now().minus(daysAgo.toLong(), ChronoUnit.DAYS).toString(),
        map = MapDto(Polyline.encode(tracks[id].orEmpty()))
    )

    private fun line(from: GeoPoint, to: GeoPoint) = (0..100).map {
        val t = it / 100.0
        GeoPoint(from.lat + (to.lat - from.lat) * t, from.lng + (to.lng - from.lng) * t)
    }
}
