// app/src/main/java/com/example/stravaautonamer/auth/StravaOAuth.kt
package com.example.stravaautonamer.auth

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import java.util.UUID

sealed interface OAuthResult {
    data class Success(val code: String) : OAuthResult
    data class Failure(val message: String) : OAuthResult
}

class StravaOAuth(
    context: Context,
    private val clientId: String,
    private val redirectUri: String
) {
    private val prefs = context.getSharedPreferences("oauth", Context.MODE_PRIVATE)

    val isConfigured: Boolean get() = clientId.isNotBlank()

    /** Opens the Strava app if installed, otherwise a Custom Tab. */
    fun launch(activityContext: Context) {
        val state = UUID.randomUUID().toString()
        prefs.edit().putString("state", state).apply()

        val url = Uri.parse("https://www.strava.com/oauth/mobile/authorize").buildUpon()
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("redirect_uri", redirectUri)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("approval_prompt", "force")
            .appendQueryParameter("scope", "read,activity:read_all,activity:write")
            .appendQueryParameter("state", state)
            .build()

        try {
            activityContext.startActivity(
                Intent(Intent.ACTION_VIEW, url).setPackage("com.strava")
            )
        } catch (e: ActivityNotFoundException) {
            CustomTabsIntent.Builder().build().launchUrl(activityContext, url)
        }
    }

    /** Returns null if the URI is not a fresh OAuth redirect. */
    fun parseRedirect(uri: Uri?): OAuthResult? {
        if (uri == null || !uri.toString().startsWith(redirectUri)) return null
        val expected = prefs.getString("state", null) ?: return null
        if (uri.getQueryParameter("state") != expected) {
            return OAuthResult.Failure("Login response did not match the request. Try again.")
        }
        prefs.edit().remove("state").apply()

        uri.getQueryParameter("error")?.let { return OAuthResult.Failure("Strava login cancelled.") }

        val granted = uri.getQueryParameter("scope").orEmpty().split(",")
        if ("activity:read_all" !in granted || "activity:write" !in granted) {
            return OAuthResult.Failure("Please leave all Strava permissions ticked.")
        }
        val code = uri.getQueryParameter("code")
            ?: return OAuthResult.Failure("Strava returned no authorization code.")
        return OAuthResult.Success(code)
    }
}
