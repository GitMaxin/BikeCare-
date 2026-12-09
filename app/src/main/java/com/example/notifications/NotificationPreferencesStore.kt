package com.example.notifications

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.notificationDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "bikecare_notifications"
)

data class NotificationPreferences(
    val wearAlertsEnabled: Boolean = true,
    val stravaBackgroundSyncEnabled: Boolean = true,
    val stravaSyncNotificationsEnabled: Boolean = true,
    val sealantReminderEnabled: Boolean = true,
    val sealantIntervalDays: Int = DEFAULT_SEALANT_INTERVAL_DAYS
) {
    companion object {
        const val DEFAULT_SEALANT_INTERVAL_DAYS = 90
    }
}

enum class WearAlertTier(val level: Int) {
    NONE(0),
    WARNING(1),
    CRITICAL(2);

    companion object {
        fun fromLevel(level: Int): WearAlertTier =
            entries.firstOrNull { it.level == level } ?: NONE
    }
}

class NotificationPreferencesStore(context: Context) {

    private val appContext = context.applicationContext

    private fun wearEnabledKey(uid: String) = booleanPreferencesKey("notif_wear_$uid")
    private fun stravaSyncEnabledKey(uid: String) = booleanPreferencesKey("notif_strava_bg_$uid")
    private fun stravaNotifyEnabledKey(uid: String) = booleanPreferencesKey("notif_strava_msg_$uid")
    private fun sealantEnabledKey(uid: String) = booleanPreferencesKey("notif_sealant_$uid")
    private fun sealantDaysKey(uid: String) = intPreferencesKey("notif_sealant_days_$uid")
    private fun wearTierKey(uid: String, componentId: String) =
        intPreferencesKey("wear_tier_${uid}_$componentId")
    private fun sealantDateKey(uid: String, componentId: String) =
        stringPreferencesKey("sealant_notified_date_${uid}_$componentId")

    fun observePreferences(userId: String): Flow<NotificationPreferences> =
        appContext.notificationDataStore.data.map { prefs ->
            NotificationPreferences(
                wearAlertsEnabled = prefs[wearEnabledKey(userId)] ?: true,
                stravaBackgroundSyncEnabled = prefs[stravaSyncEnabledKey(userId)] ?: true,
                stravaSyncNotificationsEnabled = prefs[stravaNotifyEnabledKey(userId)] ?: true,
                sealantReminderEnabled = prefs[sealantEnabledKey(userId)] ?: true,
                sealantIntervalDays = (prefs[sealantDaysKey(userId)]
                    ?: NotificationPreferences.DEFAULT_SEALANT_INTERVAL_DAYS)
                    .coerceIn(30, 365)
            )
        }

    suspend fun getPreferences(userId: String): NotificationPreferences =
        observePreferences(userId).first()

    suspend fun setWearAlertsEnabled(userId: String, enabled: Boolean) {
        appContext.notificationDataStore.edit { prefs ->
            prefs[wearEnabledKey(userId)] = enabled
        }
    }

    suspend fun setStravaBackgroundSyncEnabled(userId: String, enabled: Boolean) {
        appContext.notificationDataStore.edit { prefs ->
            prefs[stravaSyncEnabledKey(userId)] = enabled
        }
    }

    suspend fun setStravaSyncNotificationsEnabled(userId: String, enabled: Boolean) {
        appContext.notificationDataStore.edit { prefs ->
            prefs[stravaNotifyEnabledKey(userId)] = enabled
        }
    }

    suspend fun setSealantReminderEnabled(userId: String, enabled: Boolean) {
        appContext.notificationDataStore.edit { prefs ->
            prefs[sealantEnabledKey(userId)] = enabled
        }
    }

    suspend fun setSealantIntervalDays(userId: String, days: Int) {
        appContext.notificationDataStore.edit { prefs ->
            prefs[sealantDaysKey(userId)] = days.coerceIn(30, 365)
        }
    }

    suspend fun getWearTiers(
        userId: String,
        componentIds: Collection<String>
    ): Map<String, WearAlertTier> {
        if (componentIds.isEmpty()) return emptyMap()
        val prefs = appContext.notificationDataStore.data.first()
        return componentIds.associateWith { compId ->
            WearAlertTier.fromLevel(prefs[wearTierKey(userId, compId)] ?: 0)
        }
    }

    suspend fun saveWearTiers(userId: String, updates: Map<String, WearAlertTier>) {
        if (updates.isEmpty()) return
        appContext.notificationDataStore.edit { prefs ->
            updates.forEach { (compId, tier) ->
                val key = wearTierKey(userId, compId)
                if (tier == WearAlertTier.NONE) {
                    prefs.remove(key)
                } else {
                    prefs[key] = tier.level
                }
            }
        }
    }

    suspend fun getSealantNotifiedDates(
        userId: String,
        componentIds: Collection<String>
    ): Map<String, String> {
        if (componentIds.isEmpty()) return emptyMap()
        val prefs = appContext.notificationDataStore.data.first()
        return componentIds.mapNotNull { compId ->
            val date = prefs[sealantDateKey(userId, compId)]
            if (date.isNullOrBlank()) null else compId to date
        }.toMap()
    }

    suspend fun markSealantNotified(userId: String, componentId: String, installDate: String) {
        appContext.notificationDataStore.edit { prefs ->
            prefs[sealantDateKey(userId, componentId)] = installDate
        }
    }

    suspend fun resetComponentAlertState(userId: String, componentId: String) {
        if (componentId.isBlank()) return
        appContext.notificationDataStore.edit { prefs ->
            prefs.remove(wearTierKey(userId, componentId))
            prefs.remove(sealantDateKey(userId, componentId))
        }
    }
}
