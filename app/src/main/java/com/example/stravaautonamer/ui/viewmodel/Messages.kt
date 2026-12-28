// app/src/main/java/com/example/stravaautonamer/ui/viewmodel/Messages.kt
package com.example.stravaautonamer.ui.viewmodel

import com.example.stravaautonamer.data.repository.ScanProgress
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import retrofit2.HttpException

fun Throwable.userMessage(): String = when (this) {
    is HttpException -> when (code()) {
        401, 403 -> "Strava refused access (${code()}). Reconnect and check your API subscription."
        else -> "Strava error ${code()}"
    }
    is IOException -> "No connection to Strava"
    else -> message ?: "Something went wrong"
}

fun ScanProgress.describe(): String {
    val resume = resumeAtMillis ?: return "Checked $checked of $total"
    val time = DateTimeFormatter.ofPattern("HH:mm")
        .format(Instant.ofEpochMilli(resume).atZone(ZoneId.systemDefault()))
    return "Rate limit reached. Resumes at $time ($checked of $total)"
}
