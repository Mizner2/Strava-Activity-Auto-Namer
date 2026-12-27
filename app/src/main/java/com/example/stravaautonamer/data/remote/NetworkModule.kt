// app/src/main/java/com/example/stravaautonamer/data/remote/NetworkModule.kt
package com.example.stravaautonamer.data.remote

import com.example.stravaautonamer.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

object NetworkModule {
    // Keep the current host until Strava confirms the date for the new one.
    private const val API_URL = "https://www.strava.com/api/v3/"
    private const val AUTH_URL = "https://www.strava.com/"

    fun api(tracker: RateLimitTracker): StravaApi =
        retrofit(API_URL, client().addInterceptor(tracker).build())
            .create(StravaApi::class.java)

    fun authApi(): StravaAuthApi =
        retrofit(AUTH_URL, client().build()).create(StravaAuthApi::class.java)

    private fun client() = OkHttpClient.Builder().apply {
        if (BuildConfig.DEBUG) {
            // BASIC never logs headers or bodies, so tokens stay out of Logcat.
            addInterceptor(HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC))
        }
    }

    private fun retrofit(baseUrl: String, client: OkHttpClient) = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create())
        .build()
}
