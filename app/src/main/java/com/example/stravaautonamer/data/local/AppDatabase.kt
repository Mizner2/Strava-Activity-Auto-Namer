package com.example.stravaautonamer.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        AccountEntity::class,
        RouteEntity::class,
        CheckpointEntity::class,
        ProcessedActivityEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun routeDao(): RouteDao
    abstract fun processedActivityDao(): ProcessedActivityDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "strava_auto_namer.db"
            ).build()
    }
}
