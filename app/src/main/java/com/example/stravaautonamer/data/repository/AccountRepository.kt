// app/src/main/java/com/example/stravaautonamer/data/repository/AccountRepository.kt
package com.example.stravaautonamer.data.repository

import android.content.Context
import com.example.stravaautonamer.auth.TokenCipher
import com.example.stravaautonamer.data.local.AccountDao
import com.example.stravaautonamer.data.local.AccountEntity
import com.example.stravaautonamer.data.remote.StravaApi
import com.example.stravaautonamer.data.remote.StravaAuthApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Credentials
import retrofit2.HttpException

class AccountRepository(
    context: Context,
    private val dao: AccountDao,
    private val liveApi: StravaApi,
    private val demoApi: StravaApi,
    private val authApi: StravaAuthApi,
    private val cipher: TokenCipher,
    private val clientId: String,
    private val clientSecret: String
) {
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)
    private val refreshMutex = Mutex()

    private val _activeAthleteId = MutableStateFlow(
        if (prefs.contains(KEY_ACTIVE)) prefs.getLong(KEY_ACTIVE, 0) else null
    )
    val activeAthleteId: StateFlow<Long?> = _activeAthleteId.asStateFlow()

    val accounts: Flow<List<AccountEntity>> = dao.observeAll()

    fun select(athleteId: Long) {
        prefs.edit().putLong(KEY_ACTIVE, athleteId).apply()
        _activeAthleteId.value = athleteId
    }

    suspend fun addFromCode(code: String) {
        val token = authApi.exchangeCode(clientId, clientSecret, code)
        val athlete = requireNotNull(token.athlete) { "Strava returned no athlete" }
        val name = listOfNotNull(athlete.firstname, athlete.lastname).joinToString(" ")
        dao.upsert(
            AccountEntity(
                athleteId = athlete.id,
                displayName = name.ifBlank { "Athlete ${athlete.id}" },
                avatarUrl = athlete.profile,
                encryptedAccessToken = cipher.encrypt(token.accessToken),
                encryptedRefreshToken = cipher.encrypt(token.refreshToken),
                expiresAtEpochSeconds = token.expiresAt
            )
        )
        select(athlete.id)
    }

    suspend fun addDemoAccount() {
        dao.upsert(
            AccountEntity(DEMO_ID, "Demo Athlete", null, "", "", Long.MAX_VALUE, isDemo = true)
        )
        select(DEMO_ID)
    }

    /** Runs a Strava call with a valid token, retrying once after a 401. */
    suspend fun <T> withApi(athleteId: Long, call: suspend StravaApi.(auth: String) -> T): T {
        if (athleteId == DEMO_ID) return demoApi.call("Bearer demo")

        val token = accessToken(athleteId, rejected = null)
        return try {
            liveApi.call("Bearer $token")
        } catch (e: HttpException) {
            if (e.code() != 401) throw e
            liveApi.call("Bearer ${accessToken(athleteId, rejected = token)}")
        }
    }

    // Serialized: Strava can rotate the refresh token, so two refreshes must not race.
    private suspend fun accessToken(athleteId: Long, rejected: String?): String =
        refreshMutex.withLock {
            val account = requireNotNull(dao.get(athleteId)) { "Account not found" }
            val current = cipher.decrypt(account.encryptedAccessToken)
            val expiresSoon =
                account.expiresAtEpochSeconds < System.currentTimeMillis() / 1000 + 300
            if (!expiresSoon && current != rejected) return@withLock current

            val token = authApi.refresh(
                clientId, clientSecret, cipher.decrypt(account.encryptedRefreshToken)
            )
            dao.upsert(
                account.copy(
                    encryptedAccessToken = cipher.encrypt(token.accessToken),
                    encryptedRefreshToken = cipher.encrypt(token.refreshToken),
                    expiresAtEpochSeconds = token.expiresAt
                )
            )
            token.accessToken
        }

    /** Disconnects the account. Also deletes its routes and history. */
    suspend fun remove(athleteId: Long) {
        val account = dao.get(athleteId) ?: return
        if (!account.isDemo) {
            try {
                authApi.revoke(
                    Credentials.basic(clientId, clientSecret),
                    cipher.decrypt(account.encryptedRefreshToken)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Offline or already revoked: still remove it locally.
            }
        }
        dao.delete(athleteId)
        if (_activeAthleteId.value == athleteId) {
            prefs.edit().remove(KEY_ACTIVE).apply()
            _activeAthleteId.value = null
        }
    }

    companion object {
        const val DEMO_ID = -1L
        private const val KEY_ACTIVE = "active_athlete"
    }
}
