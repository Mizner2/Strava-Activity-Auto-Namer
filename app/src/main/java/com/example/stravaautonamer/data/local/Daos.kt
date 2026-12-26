package com.example.stravaautonamer.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.example.stravaautonamer.domain.Route
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY displayName")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE athleteId = :athleteId")
    suspend fun get(athleteId: Long): AccountEntity?

    // Upsert, not REPLACE: REPLACE deletes the row and cascades to all routes.
    @Upsert
    suspend fun upsert(account: AccountEntity)

    @Query("DELETE FROM accounts WHERE athleteId = :athleteId")
    suspend fun delete(athleteId: Long)
}

@Dao
abstract class RouteDao {
    @Transaction
    @Query("SELECT * FROM routes WHERE athleteId = :athleteId ORDER BY nameTemplate")
    abstract fun observeRoutes(athleteId: Long): Flow<List<RouteWithCheckpoints>>

    @Transaction
    @Query("SELECT * FROM routes WHERE athleteId = :athleteId ORDER BY id")
    abstract suspend fun getRoutes(athleteId: Long): List<RouteWithCheckpoints>

    @Transaction
    @Query("SELECT * FROM routes WHERE id = :routeId AND athleteId = :athleteId")
    abstract suspend fun getRoute(routeId: Long, athleteId: Long): RouteWithCheckpoints?

    @Query("DELETE FROM routes WHERE id = :routeId AND athleteId = :athleteId")
    abstract suspend fun delete(routeId: Long, athleteId: Long)

    @Insert
    protected abstract suspend fun insertRoute(route: RouteEntity): Long

    @Update
    protected abstract suspend fun updateRoute(route: RouteEntity)

    @Query("DELETE FROM checkpoints WHERE routeId = :routeId")
    protected abstract suspend fun deleteCheckpoints(routeId: Long)

    @Insert
    protected abstract suspend fun insertCheckpoints(checkpoints: List<CheckpointEntity>)

    @Transaction
    open suspend fun save(route: Route): Long {
        val id = if (route.id == 0L) {
            insertRoute(route.toEntity())
        } else {
            updateRoute(route.toEntity())
            route.id
        }
        deleteCheckpoints(id)
        insertCheckpoints(route.checkpoints.mapIndexed { index, point ->
            CheckpointEntity(routeId = id, position = index, lat = point.lat, lng = point.lng)
        })
        return id
    }
}

@Dao
abstract class ProcessedActivityDao {
    @Query("SELECT activityId FROM processed_activities WHERE athleteId = :athleteId")
    abstract suspend fun getIds(athleteId: Long): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract suspend fun insert(entity: ProcessedActivityEntity): Long

    @Query("UPDATE routes SET nextNumber = nextNumber + 1 WHERE id = :routeId AND athleteId = :athleteId")
    protected abstract suspend fun incrementCounter(routeId: Long, athleteId: Long)

    /** Call only after Strava accepts the rename. Safe to call twice. */
    @Transaction
    open suspend fun recordRename(athleteId: Long, activityId: Long, routeId: Long) {
        val rowId = insert(
            ProcessedActivityEntity(athleteId, activityId, System.currentTimeMillis())
        )
        if (rowId != -1L) incrementCounter(routeId, athleteId)
    }
}
