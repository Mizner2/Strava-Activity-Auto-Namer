// app/src/main/java/com/example/stravaautonamer/data/repository/GpxLibrary.kt
package com.example.stravaautonamer.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import com.example.stravaautonamer.domain.GeoPoint
import com.example.stravaautonamer.domain.GpxParser
import com.example.stravaautonamer.domain.RouteMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class GpxRide(
    val id: Long,
    val uri: String,
    val fileName: String,
    val name: String,
    val startMillis: Long,
    val meters: Double,
    val fingerprint: Int,
    val fileUpdated: Boolean = true
)

/** GPX files picked on the phone, used as activities in Demo Mode. */
class GpxLibrary(private val context: Context) {
    private val prefs = context.getSharedPreferences("gpx_library", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val _rides = MutableStateFlow(load())
    val rides = _rides.asStateFlow()

    /** Returns the names of files that could not be read. */
    suspend fun import(uris: List<Uri>): List<String> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val failed = mutableListOf<String>()
            val result = _rides.value.toMutableList()
            val baseId = System.currentTimeMillis() * 100

            uris.map { it to displayName(it) }.sortedBy { it.second }
                .forEachIndexed { index, (uri, fileName) ->
                    persist(uri)
                    val track = runCatching { read(uri) }.getOrNull()
                    if (track == null || track.points.size < 2) {
                        failed += fileName
                        return@forEachIndexed
                    }
                    val fingerprint = track.points.hashCode()
                    if (result.any { it.fingerprint == fingerprint }) return@forEachIndexed

                    result += GpxRide(
                        id = baseId + index,
                        uri = uri.toString(),
                        fileName = fileName,
                        name = track.name?.takeIf { it.isNotEmpty() } ?: fileName,
                        // Without timestamps, keep file name order for numbering.
                        startMillis = track.startTime?.toEpochMilli() ?: (result.size * 1000L),
                        meters = track.points.zipWithNext()
                            .sumOf { (a, b) -> RouteMatcher.haversineMeters(a, b) },
                        fingerprint = fingerprint
                    )
                }
            save(result)
            failed
        }
    }

    suspend fun track(ride: GpxRide): List<GeoPoint> = withContext(Dispatchers.IO) {
        runCatching { read(Uri.parse(ride.uri)).points }.getOrDefault(emptyList())
    }

    suspend fun rename(id: Long, newName: String) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val ride = _rides.value.firstOrNull { it.id == id } ?: return@withContext
            val uri = Uri.parse(ride.uri)
            val written = runCatching {
                val resolver = context.contentResolver
                val xml = requireNotNull(resolver.openInputStream(uri))
                    .bufferedReader().use { it.readText() }
                requireNotNull(resolver.openOutputStream(uri, "wt"))
                    .bufferedWriter().use { it.write(GpxParser.withName(xml, newName)) }
            }.isSuccess
            save(_rides.value.map {
                if (it.id == id) it.copy(name = newName, fileUpdated = written) else it
            })
        }
    }

    suspend fun clear() = mutex.withLock { save(emptyList()) }

    private fun read(uri: Uri) =
        requireNotNull(context.contentResolver.openInputStream(uri)).use(GpxParser::parse)

    private fun persist(uri: Uri) {
        val resolver = context.contentResolver
        val read = Intent.FLAG_GRANT_READ_URI_PERMISSION
        val write = Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { resolver.takePersistableUriPermission(uri, read or write) }
            .recoverCatching { resolver.takePersistableUriPermission(uri, read) }
    }

    private fun displayName(uri: Uri): String = runCatching {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull() ?: uri.lastPathSegment ?: "ride.gpx"

    private fun save(rides: List<GpxRide>) {
        val array = JSONArray()
        rides.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id).put("uri", it.uri).put("file", it.fileName)
                    .put("name", it.name).put("start", it.startMillis)
                    .put("meters", it.meters).put("print", it.fingerprint)
                    .put("updated", it.fileUpdated)
            )
        }
        prefs.edit().putString("rides", array.toString()).apply()
        _rides.value = rides
    }

    private fun load(): List<GpxRide> {
        val array = JSONArray(prefs.getString("rides", "[]"))
        return List(array.length()) { i ->
            val o = array.getJSONObject(i)
            GpxRide(
                o.getLong("id"), o.getString("uri"), o.getString("file"), o.getString("name"),
                o.getLong("start"), o.getDouble("meters"), o.getInt("print"),
                o.getBoolean("updated")
            )
        }
    }
}
