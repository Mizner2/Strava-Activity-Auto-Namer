// app/src/main/java/com/example/stravaautonamer/data/repository/ActivityRepository.kt
package com.example.stravaautonamer.data.repository

import android.util.LruCache
import com.example.stravaautonamer.data.local.ProcessedActivityDao
import com.example.stravaautonamer.data.remote.ActivityDto
import com.example.stravaautonamer.data.remote.ActivityUpdateDto
import com.example.stravaautonamer.data.remote.RateLimitTracker
import com.example.stravaautonamer.domain.ActivitySummary
import com.example.stravaautonamer.domain.GeoPoint
import com.example.stravaautonamer.domain.Polyline
import com.example.stravaautonamer.domain.Route
import com.example.stravaautonamer.domain.RouteMatch
import com.example.stravaautonamer.domain.RouteMatcher
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.HttpException

data class ScanProgress(
    val checked: Int,
    val total: Int,
    /** Set while paused for Strava's rate limit. */
    val resumeAtMillis: Long? = null
)

class ActivityRepository(
    private val accounts: AccountRepository,
    private val routes: RouteRepository,
    private val processedDao: ProcessedActivityDao,
    private val rateLimits: RateLimitTracker,
    private val gpx: GpxLibrary
) {
    private val tracks = LruCache<Long, List<GeoPoint>>(60)
    private val renameMutex = Mutex()

    suspend fun processedIds(athleteId: Long): Set<Long> = processedDao.getIds(athleteId).toSet()

    /** Checks the last [count] activities and returns those that match a route. */
    suspend fun findMatches(
        athleteId: Long,
        count: Int,
        onProgress: (ScanProgress) -> Unit = {}
    ): List<RouteMatch> {
        val allRoutes = routes.getAll(athleteId)
        if (allRoutes.isEmpty()) return emptyList()
        if (athleteId == AccountRepository.DEMO_ID && gpx.rides.value.isNotEmpty()) {
            return findGpxMatches(athleteId, count, allRoutes, onProgress)
        }

        var checked = 0
        var total = count
        val onWait = { millis: Long ->
            onProgress(ScanProgress(checked, total, System.currentTimeMillis() + millis))
        }

        val activities = listRecent(athleteId, count, onWait)
        total = activities.size
        val processed = processedIds(athleteId)
        val matches = mutableListOf<RouteMatch>()

        for (dto in activities) {
            onProgress(ScanProgress(checked, total))
            val skip = dto.id in processed || allRoutes.any { it.isAlreadyNamed(dto.name) }
            if (!skip) {
                match(athleteId, dto, allRoutes, onWait)?.let {
                    matches += RouteMatch(dto.toSummary(), it)
                }
            }
            checked++
        }
        onProgress(ScanProgress(checked, total))
        return matches
    }

    private suspend fun findGpxMatches(
        athleteId: Long,
        count: Int,
        allRoutes: List<Route>,
        onProgress: (ScanProgress) -> Unit
    ): List<RouteMatch> {
        val rides = gpx.rides.value.sortedByDescending { it.startMillis }.take(count)
        val processed = processedIds(athleteId)
        val matches = mutableListOf<RouteMatch>()

        rides.forEachIndexed { index, ride ->
            onProgress(ScanProgress(index, rides.size))
            if (ride.id !in processed && allRoutes.none { it.isAlreadyNamed(ride.name) }) {
                val track = gpx.track(ride)
                val route = withContext(Dispatchers.Default) {
                    RouteMatcher.bestMatch(track, allRoutes)
                }
                if (route != null) {
                    val summary = ActivitySummary(
                        ride.id, ride.name, Instant.ofEpochMilli(ride.startMillis), ride.meters
                    )
                    matches += RouteMatch(summary, route)
                }
            }
        }
        onProgress(ScanProgress(rides.size, rides.size))
        return matches
    }

    /**
     * Renames with the route's current counter.
     * Returns the new name, or null if it was already renamed.
     */
    suspend fun rename(
        athleteId: Long,
        match: RouteMatch,
        onWait: (Long) -> Unit = {}
    ): String? = renameMutex.withLock {
        val activityId = match.activity.id
        if (activityId in processedIds(athleteId)) return@withLock null
        val route = requireNotNull(routes.get(match.route.id, athleteId)) { "Route was deleted" }
        val name = route.nameFor(route.nextNumber)

        if (athleteId == AccountRepository.DEMO_ID && gpx.rides.value.any { it.id == activityId }) {
            withContext(NonCancellable) {
                gpx.rename(activityId, name)
                processedDao.recordRename(athleteId, activityId, route.id)
            }
            return@withLock name
        }

        throttled(athleteId, onWait) {
            // Once sent, always record it, or the counter would drift.
            withContext(NonCancellable) {
                accounts.withApi(athleteId) { auth ->
                    updateActivity(auth, activityId, ActivityUpdateDto(name))
                }
                processedDao.recordRename(athleteId, activityId, route.id)
            }
        }
        name
    }

    private suspend fun listRecent(
        athleteId: Long,
        count: Int,
        onWait: (Long) -> Unit
    ): List<ActivityDto> {
        val perPage = count.coerceIn(1, 100)
        val result = mutableListOf<ActivityDto>()
        var page = 1
        while (result.size < count) {
            val batch = throttled(athleteId, onWait) {
                accounts.withApi(athleteId) { auth -> listActivities(auth, page, perPage) }
            }
            if (batch.isEmpty()) break
            result += batch
            page++
        }
        return result.take(count)
    }

    private suspend fun match(
        athleteId: Long,
        dto: ActivityDto,
        allRoutes: List<Route>,
        onWait: (Long) -> Unit
    ): Route? {
        val summary = dto.map?.summaryPolyline
        if (summary.isNullOrEmpty()) return null // no GPS

        // Cheap pre-check on the simplified line saves one request per non-match.
        val candidates = withContext(Dispatchers.Default) {
            val rough = Polyline.decode(summary)
            allRoutes.filter {
                RouteMatcher.matches(
                    rough, it.checkpoints, it.radiusMeters + PREFILTER_MARGIN_M,
                    it.direction, maxGapMeters = Double.MAX_VALUE
                )
            }
        }
        if (candidates.isEmpty()) return null

        val track = tracks.get(dto.id) ?: loadTrack(athleteId, dto.id, onWait).also {
            tracks.put(dto.id, it)
        }
        return withContext(Dispatchers.Default) { RouteMatcher.bestMatch(track, candidates) }
    }

    private suspend fun loadTrack(
        athleteId: Long,
        activityId: Long,
        onWait: (Long) -> Unit
    ): List<GeoPoint> = try {
        throttled(athleteId, onWait) {
            accounts.withApi(athleteId) { auth -> getStreams(auth, activityId, "latlng", true) }
        }.toPoints()
    } catch (e: HttpException) {
        if (e.code() == 404) emptyList() else throw e
    }

    /** Waits out the rate limit before running [action], and retries after a 429. */
    private suspend fun <T> throttled(
        athleteId: Long,
        onWait: (Long) -> Unit,
        action: suspend () -> T
    ): T {
        while (true) {
            val wait = if (athleteId == AccountRepository.DEMO_ID) 0L else rateLimits.waitMillis()
            if (wait > 0) {
                onWait(wait)
                delay(wait)
            }
            try {
                return action()
            } catch (e: HttpException) {
                if (e.code() != 429) throw e
            }
        }
    }

    private companion object {
        const val PREFILTER_MARGIN_M = 200.0
    }
}
