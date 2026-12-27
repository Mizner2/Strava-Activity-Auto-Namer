// app/src/main/java/com/example/stravaautonamer/StravaAutoNamerApp.kt
package com.example.stravaautonamer

import android.app.Application
import com.example.stravaautonamer.auth.StravaOAuth
import com.example.stravaautonamer.auth.TokenCipher
import com.example.stravaautonamer.data.local.AppDatabase
import com.example.stravaautonamer.data.remote.DemoStravaApi
import com.example.stravaautonamer.data.remote.NetworkModule
import com.example.stravaautonamer.data.remote.RateLimitTracker
import com.example.stravaautonamer.data.repository.AccountRepository

class StravaAutoNamerApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.create(this) }
    val rateLimits = RateLimitTracker()

    val oauth: StravaOAuth by lazy {
        StravaOAuth(this, BuildConfig.STRAVA_CLIENT_ID, BuildConfig.STRAVA_REDIRECT_URI)
    }

    val accountRepository: AccountRepository by lazy {
        AccountRepository(
            context = this,
            dao = database.accountDao(),
            liveApi = NetworkModule.api(rateLimits),
            demoApi = DemoStravaApi(),
            authApi = NetworkModule.authApi(),
            cipher = TokenCipher(),
            clientId = BuildConfig.STRAVA_CLIENT_ID,
            clientSecret = BuildConfig.STRAVA_CLIENT_SECRET
        )
    }
}
