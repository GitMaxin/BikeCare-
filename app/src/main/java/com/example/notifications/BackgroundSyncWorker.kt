package com.example.notifications

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.BikeCareRepository
import com.example.domain.ComponentType
import com.example.domain.Formatters
import com.example.strava.StravaOAuthManager
import com.example.strava.StravaTokenStore
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlin.math.abs

class StravaBackgroundSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val uid = Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            return Result.success()
        }

        val prefsStore = NotificationPreferencesStore(applicationContext)
        val prefs = prefsStore.getPreferences(uid)
        val tokenStore = StravaTokenStore(applicationContext)
        val session = tokenStore.getSession(uid)
        val stravaManager = StravaOAuthManager(applicationContext, tokenStore)

        if (!stravaManager.isConfigured() || !session.isConnected || !prefs.stravaBackgroundSyncEnabled) {
            BackgroundWorkScheduler.syncStravaWorker(applicationContext, shouldRun = false)
            return Result.success()
        }

        return try {
            val repository = BikeCareRepository(applicationContext)
            val localBikes = repository.getBikesOnce(uid)
            val linkedBikes = localBikes.filter { !it.stravaGearId.isNullOrBlank() }
            if (linkedBikes.isEmpty()) {
                return Result.success()
            }

            val athleteResult = stravaManager.fetchAthleteWithAutoRefresh(uid)
            val athlete = athleteResult.getOrElse { err ->
                Log.w(TAG, "Background Strava fetch failed: ${err.javaClass.simpleName}")
                return Result.retry()
            }

            val gearById = athlete.bikes.associateBy { it.id }
            val updatedBikeMap = localBikes.associateBy { it.id }.toMutableMap()
            var updatedCount = 0
            var totalAddedKm = 0.0
            var lastUpdatedBikeName: String? = null
            var lastUpdatedBikeId: String? = null
            var lastUpdatedBikeTotalKm = 0.0

            for (bike in linkedBikes) {
                val gearId = bike.stravaGearId ?: continue
                val gear = gearById[gearId] ?: continue
                if (abs(bike.totalKm - gear.distanceKm) >= 0.01) {
                    val saveRes = repository.linkAndSyncStravaGear(bike.id, gear.id, gear.distanceKm)
                    if (saveRes.isSuccess) {
                        updatedCount++
                        val delta = (gear.distanceKm - bike.totalKm).coerceAtLeast(0.0)
                        totalAddedKm += delta
                        lastUpdatedBikeName = bike.name
                        lastUpdatedBikeId = bike.id
                        lastUpdatedBikeTotalKm = gear.distanceKm
                        updatedBikeMap[bike.id] = bike.copy(totalKm = gear.distanceKm)
                    }
                }
            }

            val components = repository.getComponentsOnce(uid)
            val updatedBikesList = updatedBikeMap.values.toList()

            if (updatedCount > 0 && totalAddedKm >= 0.5 && prefs.stravaSyncNotificationsEnabled) {
                val title = if (updatedCount == 1 && !lastUpdatedBikeName.isNullOrBlank()) {
                    "Strava sincronizado: ${lastUpdatedBikeName}"
                } else {
                    "Strava sincronizado em $updatedCount bikes"
                }
                val body = if (updatedCount == 1 && !lastUpdatedBikeName.isNullOrBlank()) {
                    "+${Formatters.formatKm(totalAddedKm)} adicionados (total ${Formatters.formatKm(lastUpdatedBikeTotalKm)})."
                } else {
                    "+${Formatters.formatKm(totalAddedKm)} somados nas suas bicicletas vinculadas."
                }
                BikeCareNotifier.notifyStravaSync(
                    context = applicationContext,
                    title = title,
                    body = body,
                    targetBikeId = if (updatedCount == 1) lastUpdatedBikeId else null
                )
            }

            WearNotificationEvaluator.evaluateWearAlerts(
                context = applicationContext,
                prefsStore = prefsStore,
                userId = uid,
                bikes = updatedBikesList,
                components = components,
                notifyEnabled = prefs.wearAlertsEnabled
            )
            WearNotificationEvaluator.evaluateLubeReminders(
                context = applicationContext,
                prefsStore = prefsStore,
                userId = uid,
                bikes = updatedBikesList,
                components = components,
                prefs = prefs,
                triggerPostRainNotification = true
            )

            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "StravaBackgroundSyncWorker failed", e)
            Result.retry()
        }
    }

    private companion object {
        const val TAG = "StravaBgSyncWorker"
    }
}

class SealantReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val uid = Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            return Result.success()
        }

        val prefsStore = NotificationPreferencesStore(applicationContext)
        val prefs = prefsStore.getPreferences(uid)
        if (!prefs.sealantReminderEnabled && !prefs.lubeRemindersEnabled) {
            BackgroundWorkScheduler.syncSealantWorker(applicationContext, shouldRun = false)
            return Result.success()
        }

        return try {
            val repository = BikeCareRepository(applicationContext)
            val components = repository.getComponentsOnce(uid)
            val bikes = repository.getBikesOnce(uid)
            val lubeStates = prefsStore.getBikeLubeStates(uid, bikes.map { it.id })

            val hasSealant = components.any { it.typeEnum == ComponentType.SEALANT }
            val hasLubeTracking = components.any { it.typeEnum == ComponentType.CHAIN } ||
                lubeStates.values.any { it.lastLubeKm != null || it.needsPostRainClean }

            val shouldRunSealant = hasSealant && prefs.sealantReminderEnabled
            val shouldRunLube = hasLubeTracking && prefs.lubeRemindersEnabled
            if (!shouldRunSealant && !shouldRunLube) {
                BackgroundWorkScheduler.syncSealantWorker(applicationContext, shouldRun = false)
                return Result.success()
            }

            if (shouldRunSealant) {
                WearNotificationEvaluator.evaluateSealantReminders(
                    context = applicationContext,
                    prefsStore = prefsStore,
                    userId = uid,
                    bikes = bikes,
                    components = components,
                    prefs = prefs
                )
            }
            if (shouldRunLube) {
                WearNotificationEvaluator.evaluateLubeReminders(
                    context = applicationContext,
                    prefsStore = prefsStore,
                    userId = uid,
                    bikes = bikes,
                    components = components,
                    prefs = prefs,
                    triggerPostRainNotification = true
                )
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "SealantReminderWorker failed", e)
            Result.retry()
        }
    }

    private companion object {
        const val TAG = "SealantReminderWorker"
    }
}
