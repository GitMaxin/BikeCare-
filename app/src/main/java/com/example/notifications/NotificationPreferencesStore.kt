package com.example.notifications

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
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
    val sealantIntervalDays: Int = DEFAULT_SEALANT_INTERVAL_DAYS,
    val lubeRemindersEnabled: Boolean = true,
    val lubeIntervalKm: Int = DEFAULT_LUBE_INTERVAL_KM,
    val riderWeightKg: Double? = null
) {
    companion object {
        const val DEFAULT_SEALANT_INTERVAL_DAYS = 90
        const val DEFAULT_LUBE_INTERVAL_KM = 300
    }
}

data class BikeLubeState(
    val bikeId: String,
    val lastLubeKm: Double? = null,
    val lastLubeDate: String? = null,
    val needsPostRainClean: Boolean = false,
    val lastLubeNotifiedKm: Double? = null,
    val postRainNotified: Boolean = false
)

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
    private fun lubeEnabledKey(uid: String) = booleanPreferencesKey("notif_lube_$uid")
    private fun lubeIntervalKey(uid: String) = intPreferencesKey("notif_lube_km_$uid")
    private fun riderWeightKey(uid: String) = doublePreferencesKey("rider_weight_kg_$uid")

    private fun wearTierKey(uid: String, componentId: String) =
        intPreferencesKey("wear_tier_${uid}_$componentId")
    private fun sealantDateKey(uid: String, componentId: String) =
        stringPreferencesKey("sealant_notified_date_${uid}_$componentId")

    private fun lubeLastKmKey(uid: String, bikeId: String) =
        doublePreferencesKey("lube_last_km_${uid}_$bikeId")
    private fun lubeLastDateKey(uid: String, bikeId: String) =
        stringPreferencesKey("lube_last_date_${uid}_$bikeId")
    private fun lubeRainKey(uid: String, bikeId: String) =
        booleanPreferencesKey("lube_rain_${uid}_$bikeId")
    private fun lubeNotifiedKmKey(uid: String, bikeId: String) =
        doublePreferencesKey("lube_notified_km_${uid}_$bikeId")
    private fun lubeRainNotifiedKey(uid: String, bikeId: String) =
        booleanPreferencesKey("lube_rain_notified_${uid}_$bikeId")

    private val initialPermissionsPromptedKey =
        booleanPreferencesKey("initial_permissions_prompted")

    fun observePreferences(userId: String): Flow<NotificationPreferences> =
        appContext.notificationDataStore.data.map { prefs ->
            NotificationPreferences(
                wearAlertsEnabled = prefs[wearEnabledKey(userId)] ?: true,
                stravaBackgroundSyncEnabled = prefs[stravaSyncEnabledKey(userId)] ?: true,
                stravaSyncNotificationsEnabled = prefs[stravaNotifyEnabledKey(userId)] ?: true,
                sealantReminderEnabled = prefs[sealantEnabledKey(userId)] ?: true,
                sealantIntervalDays = (prefs[sealantDaysKey(userId)]
                    ?: NotificationPreferences.DEFAULT_SEALANT_INTERVAL_DAYS)
                    .coerceIn(30, 365),
                lubeRemindersEnabled = prefs[lubeEnabledKey(userId)] ?: true,
                lubeIntervalKm = (prefs[lubeIntervalKey(userId)]
                    ?: NotificationPreferences.DEFAULT_LUBE_INTERVAL_KM)
                    .coerceIn(100, 1000),
                riderWeightKg = prefs[riderWeightKey(userId)]?.takeIf { it in 30.0..200.0 }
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

    suspend fun setLubeRemindersEnabled(userId: String, enabled: Boolean) {
        appContext.notificationDataStore.edit { prefs ->
            prefs[lubeEnabledKey(userId)] = enabled
        }
    }

    suspend fun setLubeIntervalKm(userId: String, km: Int) {
        appContext.notificationDataStore.edit { prefs ->
            prefs[lubeIntervalKey(userId)] = km.coerceIn(100, 1000)
        }
    }

    suspend fun setRiderWeightKg(userId: String, weightKg: Double?) {
        appContext.notificationDataStore.edit { prefs ->
            val key = riderWeightKey(userId)
            if (weightKg != null && weightKg in 30.0..200.0) {
                prefs[key] = weightKg
            } else {
                prefs.remove(key)
            }
        }
    }

    fun observeBikeLubeStates(userId: String, bikeIds: List<String>): Flow<Map<String, BikeLubeState>> =
        appContext.notificationDataStore.data.map { prefs ->
            readBikeLubeStatesFromPrefs(prefs, userId, bikeIds)
        }

    suspend fun getBikeLubeStates(userId: String, bikeIds: Collection<String>): Map<String, BikeLubeState> {
        if (bikeIds.isEmpty()) return emptyMap()
        val prefs = appContext.notificationDataStore.data.first()
        return readBikeLubeStatesFromPrefs(prefs, userId, bikeIds)
    }

    private fun readBikeLubeStatesFromPrefs(
        prefs: Preferences,
        userId: String,
        bikeIds: Collection<String>
    ): Map<String, BikeLubeState> = bikeIds.associateWith { bikeId ->
        BikeLubeState(
            bikeId = bikeId,
            lastLubeKm = prefs[lubeLastKmKey(userId, bikeId)],
            lastLubeDate = prefs[lubeLastDateKey(userId, bikeId)],
            needsPostRainClean = prefs[lubeRainKey(userId, bikeId)] ?: false,
            lastLubeNotifiedKm = prefs[lubeNotifiedKmKey(userId, bikeId)],
            postRainNotified = prefs[lubeRainNotifiedKey(userId, bikeId)] ?: false
        )
    }

    suspend fun initializeBikeLubeIfMissing(userId: String, bikeBaselines: Map<String, Double>) {
        if (bikeBaselines.isEmpty()) return
        appContext.notificationDataStore.edit { prefs ->
            bikeBaselines.forEach { (bikeId, currentKm) ->
                val key = lubeLastKmKey(userId, bikeId)
                if (prefs[key] == null) {
                    prefs[key] = currentKm.coerceAtLeast(0.0)
                }
            }
        }
    }

    suspend fun markBikeLubed(userId: String, bikeId: String, currentKm: Double, dateIso: String) {
        if (bikeId.isBlank()) return
        appContext.notificationDataStore.edit { prefs ->
            prefs[lubeLastKmKey(userId, bikeId)] = currentKm.coerceAtLeast(0.0)
            prefs[lubeLastDateKey(userId, bikeId)] = dateIso
            prefs[lubeRainKey(userId, bikeId)] = false
            prefs[lubeRainNotifiedKey(userId, bikeId)] = false
            prefs.remove(lubeNotifiedKmKey(userId, bikeId))
        }
    }

    suspend fun setBikePostRainClean(userId: String, bikeId: String, needsClean: Boolean) {
        if (bikeId.isBlank()) return
        appContext.notificationDataStore.edit { prefs ->
            prefs[lubeRainKey(userId, bikeId)] = needsClean
            prefs[lubeRainNotifiedKey(userId, bikeId)] = false
        }
    }

    suspend fun markLubeNotified(userId: String, bikeId: String, bikeTotalKm: Double) {
        appContext.notificationDataStore.edit { prefs ->
            prefs[lubeNotifiedKmKey(userId, bikeId)] = bikeTotalKm
        }
    }

    suspend fun markPostRainNotified(userId: String, bikeId: String) {
        appContext.notificationDataStore.edit { prefs ->
            prefs[lubeRainNotifiedKey(userId, bikeId)] = true
        }
    }

    suspend fun clearBikeLubeState(userId: String, bikeId: String) {
        if (bikeId.isBlank()) return
        appContext.notificationDataStore.edit { prefs ->
            prefs.remove(lubeLastKmKey(userId, bikeId))
            prefs.remove(lubeLastDateKey(userId, bikeId))
            prefs.remove(lubeRainKey(userId, bikeId))
            prefs.remove(lubeNotifiedKmKey(userId, bikeId))
            prefs.remove(lubeRainNotifiedKey(userId, bikeId))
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

    suspend fun hasPromptedInitialPermissions(): Boolean =
        appContext.notificationDataStore.data.first()[initialPermissionsPromptedKey] ?: false

    suspend fun markInitialPermissionsPrompted() {
        appContext.notificationDataStore.edit { prefs ->
            prefs[initialPermissionsPromptedKey] = true
        }
    }
}
