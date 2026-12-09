package com.example.strava

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.stravaDataStore: DataStore<Preferences> by preferencesDataStore(name = "strava_session")

data class StravaSession(
    val accessToken: String = "",
    val refreshToken: String = "",
    val expiresAtEpochSec: Long = 0L,
    val athleteName: String = "",
    val lastSyncEpochMs: Long = 0L
) {
    val isConnected: Boolean
        get() = accessToken.isNotBlank() && refreshToken.isNotBlank()
}

class StravaTokenStore(private val context: Context) {

    private fun accessTokenKey(uid: String) = stringPreferencesKey("strava_access_$uid")
    private fun refreshTokenKey(uid: String) = stringPreferencesKey("strava_refresh_$uid")
    private fun expiresAtKey(uid: String) = longPreferencesKey("strava_expires_$uid")
    private fun athleteNameKey(uid: String) = stringPreferencesKey("strava_athlete_$uid")
    private fun lastSyncKey(uid: String) = longPreferencesKey("strava_sync_$uid")

    fun observeSession(userId: String): Flow<StravaSession> =
        context.applicationContext.stravaDataStore.data.map { prefs ->
            StravaSession(
                accessToken = prefs[accessTokenKey(userId)].orEmpty(),
                refreshToken = prefs[refreshTokenKey(userId)].orEmpty(),
                expiresAtEpochSec = prefs[expiresAtKey(userId)] ?: 0L,
                athleteName = prefs[athleteNameKey(userId)].orEmpty(),
                lastSyncEpochMs = prefs[lastSyncKey(userId)] ?: 0L
            )
        }

    suspend fun getSession(userId: String): StravaSession = observeSession(userId).first()

    suspend fun saveSession(
        userId: String,
        accessToken: String,
        refreshToken: String,
        expiresAtEpochSec: Long,
        athleteName: String
    ) {
        context.applicationContext.stravaDataStore.edit { prefs ->
            prefs[accessTokenKey(userId)] = accessToken
            prefs[refreshTokenKey(userId)] = refreshToken
            prefs[expiresAtKey(userId)] = expiresAtEpochSec
            prefs[athleteNameKey(userId)] = athleteName
        }
    }

    suspend fun markSynced(userId: String, timestampMs: Long = System.currentTimeMillis()) {
        context.applicationContext.stravaDataStore.edit { prefs ->
            prefs[lastSyncKey(userId)] = timestampMs
        }
    }

    suspend fun clearSession(userId: String) {
        context.applicationContext.stravaDataStore.edit { prefs ->
            prefs.remove(accessTokenKey(userId))
            prefs.remove(refreshTokenKey(userId))
            prefs.remove(expiresAtKey(userId))
            prefs.remove(athleteNameKey(userId))
            prefs.remove(lastSyncKey(userId))
        }
    }
}
