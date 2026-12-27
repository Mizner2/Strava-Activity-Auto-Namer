// app/src/main/java/com/example/stravaautonamer/data/remote/RateLimitTracker.kt
package com.example.stravaautonamer.data.remote

import okhttp3.Interceptor
import okhttp3.Response

/** Reads Strava's rate limit headers so bulk scans know when to pause. */
class RateLimitTracker : Interceptor {
    @Volatile private var blockedUntil = 0L

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        val prefix = if (request.method == "GET") "X-ReadRateLimit" else "X-RateLimit"
        val limits = parse(response.header("$prefix-Limit"))
        val usage = parse(response.header("$prefix-Usage"))
        val now = System.currentTimeMillis()

        val dailyHit = limits.size == 2 && usage.size == 2 && usage[1] >= limits[1]
        val shortHit = limits.size == 2 && usage.size == 2 && usage[0] >= limits[0]

        blockedUntil = when {
            dailyHit -> nextBoundary(now, DAY_MS)          // resets at midnight UTC
            shortHit || response.code == 429 -> nextBoundary(now, QUARTER_MS)
            else -> blockedUntil
        }
        return response
    }

    /** How long to wait before the next request; 0 if none. */
    fun waitMillis(): Long = (blockedUntil - System.currentTimeMillis()).coerceAtLeast(0)

    private fun parse(header: String?) =
        header?.split(",")?.mapNotNull { it.trim().toIntOrNull() }.orEmpty()

    private fun nextBoundary(now: Long, period: Long) = (now / period + 1) * period + 1_000

    private companion object {
        const val QUARTER_MS = 15 * 60 * 1000L
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}
