// app/src/main/java/com/example/stravaautonamer/data/local/Entities.kt
package com.example.stravaautonamer.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.stravaautonamer.domain.GeoPoint
import com.example.stravaautonamer.domain.MatchDirection
import com.example.stravaautonamer.domain.Route

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val athleteId: Long,
    val displayName: String,
    val avatarUrl: String?,
    /** Encrypted with an Android Keystore key; never store plain tokens. */
    val encryptedAccessToken: String,
    val encryptedRefreshToken: String,
    val expiresAtEpochSeconds: Long,
    val isDemo: Boolean = false
)

@Entity(
    tableName = "routes",
    foreignKeys = [ForeignKey(
        entity = AccountEntity::class,
        parentColumns = ["athleteId"],
        childColumns = ["athleteId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("athleteId")]
)
data class RouteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val athleteId: Long,
    val nameTemplate: String,
    val nextNumber: Int,
    val radiusMeters: Double,
    val direction: MatchDirection
)

@Entity(
    tableName = "checkpoints",
    foreignKeys = [ForeignKey(
        entity = RouteEntity::class,
        parentColumns = ["id"],
        childColumns = ["routeId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("routeId")]
)
data class CheckpointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routeId: Long,
    val position: Int,
    val lat: Double,
    val lng: Double
)

@Entity(
    tableName = "processed_activities",
    primaryKeys = ["athleteId", "activityId"],
    foreignKeys = [ForeignKey(
        entity = AccountEntity::class,
        parentColumns = ["athleteId"],
        childColumns = ["athleteId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class ProcessedActivityEntity(
    val athleteId: Long,
    val activityId: Long,
    val processedAtEpochMillis: Long
)

data class RouteWithCheckpoints(
    @Embedded val route: RouteEntity,
    @Relation(parentColumn = "id", entityColumn = "routeId")
    val checkpoints: List<CheckpointEntity>
) {
    fun toDomain() = Route(
        id = route.id,
        athleteId = route.athleteId,
        nameTemplate = route.nameTemplate,
        nextNumber = route.nextNumber,
        radiusMeters = route.radiusMeters,
        direction = route.direction,
        checkpoints = checkpoints.sortedBy { it.position }.map { GeoPoint(it.lat, it.lng) }
    )
}

fun Route.toEntity() = RouteEntity(id, athleteId, nameTemplate, nextNumber, radiusMeters, direction)
