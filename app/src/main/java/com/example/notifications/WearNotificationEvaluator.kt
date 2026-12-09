package com.example.notifications

import android.content.Context
import com.example.domain.Bike
import com.example.domain.BikeCareCalculations
import com.example.domain.BikeComponent
import com.example.domain.ComponentType
import com.example.domain.Formatters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

object WearNotificationEvaluator {

    suspend fun evaluateWearAlerts(
        context: Context,
        prefsStore: NotificationPreferencesStore,
        userId: String,
        bikes: List<Bike>,
        components: List<BikeComponent>,
        notifyEnabled: Boolean
    ) {
        if (userId.isBlank() || bikes.isEmpty() || components.isEmpty()) return

        val bikesById = bikes.associateBy { it.id }
        val validComponents = components.filter { it.id.isNotBlank() && bikesById.containsKey(it.bikeId) }
        if (validComponents.isEmpty()) return

        val storedTiers = prefsStore.getWearTiers(userId, validComponents.map { it.id })
        val tierUpdates = mutableMapOf<String, WearAlertTier>()

        for (component in validComponents) {
            val bike = bikesById[component.bikeId] ?: continue
            val health = BikeCareCalculations.componentHealthPercent(bike.totalKm, component)
            val currentTier = when {
                health <= BikeCareCalculations.CRITICAL_THRESHOLD_PERCENT -> WearAlertTier.CRITICAL
                health <= BikeCareCalculations.WARNING_THRESHOLD_PERCENT -> WearAlertTier.WARNING
                else -> WearAlertTier.NONE
            }
            val previousTier = storedTiers[component.id] ?: WearAlertTier.NONE

            when {
                currentTier == WearAlertTier.NONE -> {
                    if (previousTier != WearAlertTier.NONE) {
                        tierUpdates[component.id] = WearAlertTier.NONE
                    }
                }
                currentTier.level > previousTier.level -> {
                    if (notifyEnabled && BikeCareNotifier.hasSystemPermission(context)) {
                        val remaining = BikeCareCalculations.remainingKm(bike.totalKm, component)
                        val isCritical = currentTier == WearAlertTier.CRITICAL
                        val title = if (isCritical) {
                            "Troca urgente: ${component.displayName} (${bike.name})"
                        } else {
                            "Atenção: ${component.displayName} (${bike.name})"
                        }
                        val body = when {
                            health <= 0 ->
                                "Vida útil atingida! Registre a troca para evitar desgaste em outras peças."
                            isCritical ->
                                "Restam apenas $health% (${Formatters.formatKm(remaining)}). Hora de programar a troca."
                            else ->
                                "Restam $health% de vida útil (~${Formatters.formatKm(remaining)})."
                        }
                        BikeCareNotifier.notifyWearAlert(
                            context = context,
                            componentId = component.id,
                            bikeId = bike.id,
                            title = title,
                            body = body,
                            isCritical = isCritical
                        )
                        tierUpdates[component.id] = currentTier
                    }
                }
            }
        }

        if (tierUpdates.isNotEmpty()) {
            prefsStore.saveWearTiers(userId, tierUpdates)
        }
    }

    suspend fun evaluateSealantReminders(
        context: Context,
        prefsStore: NotificationPreferencesStore,
        userId: String,
        bikes: List<Bike>,
        components: List<BikeComponent>,
        prefs: NotificationPreferences
    ) {
        if (!prefs.sealantReminderEnabled || userId.isBlank() || components.isEmpty()) return
        if (!BikeCareNotifier.hasSystemPermission(context)) return

        val bikesById = bikes.associateBy { it.id }
        val sealantComponents = components.filter {
            it.typeEnum == ComponentType.SEALANT &&
                it.id.isNotBlank() &&
                bikesById.containsKey(it.bikeId)
        }
        // Only run if the user actually has at least one Sealant component registered
        if (sealantComponents.isEmpty()) return

        val notifiedDates = prefsStore.getSealantNotifiedDates(userId, sealantComponents.map { it.id })
        val todayStartMs = startOfTodayMillis()

        for (component in sealantComponents) {
            val bike = bikesById[component.bikeId] ?: continue
            val installMs = parseIsoDateStartMillis(component.installDate) ?: continue
            val elapsedDays = TimeUnit.MILLISECONDS.toDays(todayStartMs - installMs).toInt()
            if (elapsedDays < prefs.sealantIntervalDays) continue

            val alreadyNotifiedForCycle = notifiedDates[component.id] == component.installDate
            if (alreadyNotifiedForCycle) continue

            BikeCareNotifier.notifySealantReminder(
                context = context,
                componentId = component.id,
                bikeId = bike.id,
                title = "Conferir selante (${bike.name})",
                body = "Já faz $elapsedDays dias desde o último registro de ${component.displayName}. Verifique ou complete o líquido tubeless."
            )
            prefsStore.markSealantNotified(userId, component.id, component.installDate)
        }
    }

    suspend fun evaluateLubeReminders(
        context: Context,
        prefsStore: NotificationPreferencesStore,
        userId: String,
        bikes: List<Bike>,
        components: List<BikeComponent>,
        prefs: NotificationPreferences,
        triggerPostRainNotification: Boolean
    ) {
        if (userId.isBlank() || bikes.isEmpty()) return

        val chainBikeIds = components
            .filter { it.typeEnum == ComponentType.CHAIN && it.bikeId.isNotBlank() }
            .map { it.bikeId }
            .toSet()

        val initialStates = prefsStore.getBikeLubeStates(userId, bikes.map { it.id })
        val missingBaselines = bikes
            .filter { bike -> bike.id in chainBikeIds && initialStates[bike.id]?.lastLubeKm == null }
            .associate { it.id to it.totalKm }
        if (missingBaselines.isNotEmpty()) {
            prefsStore.initializeBikeLubeIfMissing(userId, missingBaselines)
        }

        if (!prefs.lubeRemindersEnabled || !BikeCareNotifier.hasSystemPermission(context)) return

        val lubeStates = if (missingBaselines.isNotEmpty()) {
            prefsStore.getBikeLubeStates(userId, bikes.map { it.id })
        } else {
            initialStates
        }

        for (bike in bikes) {
            val state = lubeStates[bike.id] ?: continue

            if (triggerPostRainNotification && state.needsPostRainClean && !state.postRainNotified) {
                BikeCareNotifier.notifyLubeCare(
                    context = context,
                    bikeId = bike.id,
                    isPostRain = true,
                    title = "Limpar e lubrificar após chuva (${bike.name})",
                    body = "Você marcou que pegou chuva com esta bike. Limpe, seque e lubrifique a corrente para evitar ferrugem e desgaste acelerado."
                )
                prefsStore.markPostRainNotified(userId, bike.id)
            }

            val isTrackedForKmLube = bike.id in chainBikeIds || state.lastLubeKm != null
            val lastLubeKm = state.lastLubeKm
            if (!isTrackedForKmLube || lastLubeKm == null) continue

            val kmSinceLube = (bike.totalKm - lastLubeKm).coerceAtLeast(0.0)
            val alreadyNotifiedCycle = state.lastLubeNotifiedKm != null && state.lastLubeNotifiedKm >= lastLubeKm
            if (kmSinceLube >= prefs.lubeIntervalKm && !alreadyNotifiedCycle) {
                BikeCareNotifier.notifyLubeCare(
                    context = context,
                    bikeId = bike.id,
                    isPostRain = false,
                    title = "Hora de lubrificar a corrente (${bike.name})",
                    body = "Você já rodou ${Formatters.formatKm(kmSinceLube)} desde a última lubrificação (meta: ${prefs.lubeIntervalKm} km)."
                )
                prefsStore.markLubeNotified(userId, bike.id, bike.totalKm)
            }
        }
    }

    private fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun parseIsoDateStartMillis(isoDate: String): Long? {
        val trimmed = isoDate.trim()
        if (!trimmed.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) return null
        return runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                isLenient = false
            }
            sdf.parse(trimmed)?.time
        }.getOrNull()
    }
}
