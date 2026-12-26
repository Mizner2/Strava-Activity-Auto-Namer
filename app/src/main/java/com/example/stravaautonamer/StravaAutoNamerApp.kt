package com.example.stravaautonamer

import android.app.Application
import com.example.stravaautonamer.data.local.AppDatabase

class StravaAutoNamerApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.create(this) }
}
