package com.example.ui

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ComponentAiEstimator
import com.example.ai.ComponentLifespanEstimate
import com.example.auth.authStateFlow
import com.example.data.BikeCareRepository
import com.example.domain.Bike
import com.example.domain.BikeComponent
import com.example.domain.BikeType
import com.example.domain.ComponentType
import com.example.domain.Formatters
import com.example.domain.MaintenanceRecord
import com.example.domain.UsageProfile
import com.example.notifications.BackgroundWorkScheduler
import com.example.notifications.BikeCareNotifier
import com.example.notifications.BikeLubeState
import com.example.notifications.NotificationPreferences
import com.example.notifications.NotificationPreferencesStore
import com.example.notifications.WearNotificationEvaluator
import com.example.strava.StravaGearDto
import com.example.strava.StravaOAuthManager
import com.example.strava.StravaSession
import com.example.strava.StravaTokenStore
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiEstimateUiState {
    data object Idle : AiEstimateUiState
    data object Loading : AiEstimateUiState
    data class Success(val estimate: ComponentLifespanEstimate) : AiEstimateUiState
    data class Error(val message: String) : AiEstimateUiState
}

class BikeCareViewModel(
    appContext: Context,
    private val repository: BikeCareRepository,
    private val stravaOAuthManager: StravaOAuthManager,
    stravaTokenStore: StravaTokenStore,
    private val notificationPrefsStore: NotificationPreferencesStore,
    private val currentUserId: String
) : ViewModel() {
    private val appContext = appContext.applicationContext

    private val syncRetryTrigger = MutableStateFlow(0)
    private val activeAuthUid = Firebase.auth.authStateFlow()
        .map { it?.uid }
        .distinctUntilChanged()
    private val dataSyncTrigger = combine(activeAuthUid, syncRetryTrigger) { uid, retry ->
        uid to retry
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val bikesState: StateFlow<UiState<List<Bike>>> = dataSyncTrigger
        .flatMapLatest { (uid, _) ->
            if (uid != currentUserId) {
                flowOf(UiState.Loading)
            } else {
                repository.observeBikes(currentUserId)
                    .map<List<Bike>, UiState<List<Bike>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        if (Firebase.auth.currentUser?.uid != currentUserId) {
                            emit(UiState.Loading)
                        } else {
                            val rootError = firestoreError ?: error
                            Log.w(TAG, "Error observing bikes", rootError)
                            emit(UiState.Error(rootError.localizedMessage ?: "Erro ao carregar bicicletas"))
                        }
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val componentsState: StateFlow<UiState<List<BikeComponent>>> = dataSyncTrigger
        .flatMapLatest { (uid, _) ->
            if (uid != currentUserId) {
                flowOf(UiState.Loading)
            } else {
                repository.observeComponents(currentUserId)
                    .map<List<BikeComponent>, UiState<List<BikeComponent>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        if (Firebase.auth.currentUser?.uid != currentUserId) {
                            emit(UiState.Loading)
                        } else {
                            val rootError = firestoreError ?: error
                            Log.w(TAG, "Error observing components", rootError)
                            emit(UiState.Error(rootError.localizedMessage ?: "Erro ao carregar componentes"))
                        }
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val maintenanceState: StateFlow<UiState<List<MaintenanceRecord>>> = dataSyncTrigger
        .flatMapLatest { (uid, _) ->
            if (uid != currentUserId) {
                flowOf(UiState.Loading)
            } else {
                repository.observeMaintenance(currentUserId)
                    .map<List<MaintenanceRecord>, UiState<List<MaintenanceRecord>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        if (Firebase.auth.currentUser?.uid != currentUserId) {
                            emit(UiState.Loading)
                        } else {
                            val rootError = firestoreError ?: error
                            Log.w(TAG, "Error observing maintenance", rootError)
                            emit(UiState.Error(rootError.localizedMessage ?: "Erro ao carregar manutenções"))
                        }
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val stravaSession: StateFlow<StravaSession> = stravaTokenStore.observeSession(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = StravaSession()
        )

    val notificationPreferences: StateFlow<NotificationPreferences> =
        notificationPrefsStore.observePreferences(currentUserId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = NotificationPreferences()
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val bikeLubeStates: StateFlow<Map<String, BikeLubeState>> = bikesState
        .map { state -> (state as? UiState.Success)?.data.orEmpty().map { it.id } }
        .distinctUntilChanged()
        .flatMapLatest { bikeIds ->
            if (bikeIds.isEmpty()) {
                flowOf(emptyMap())
            } else {
                notificationPrefsStore.observeBikeLubeStates(currentUserId, bikeIds)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap()
        )

    val isStravaConfigured: Boolean
        get() = stravaOAuthManager.isConfigured()

    init {
        viewModelScope.launch {
            var lastStravaWorkerState: Boolean? = null
            var lastSealantWorkerState: Boolean? = null
            combine(
                bikesState,
                componentsState,
                stravaSession,
                notificationPreferences
            ) { bikesUi, compsUi, session, prefs ->
                NotificationEvalInput(bikesUi, compsUi, session, prefs)
            }.collect { (bikesUi, compsUi, session, prefs) ->
                val shouldRunStrava = isStravaConfigured &&
                    session.isConnected &&
                    prefs.stravaBackgroundSyncEnabled
                if (lastStravaWorkerState != shouldRunStrava) {
                    BackgroundWorkScheduler.syncStravaWorker(this@BikeCareViewModel.appContext, shouldRunStrava)
                    lastStravaWorkerState = shouldRunStrava
                }

                val bikes = (bikesUi as? UiState.Success)?.data
                val components = (compsUi as? UiState.Success)?.data
                if (bikes != null && components != null) {
                    val lubeStates = notificationPrefsStore.getBikeLubeStates(currentUserId, bikes.map { it.id })
                    val hasSealant = components.any { it.typeEnum == ComponentType.SEALANT }
                    val hasLubeTracking = components.any { it.typeEnum == ComponentType.CHAIN } ||
                        lubeStates.values.any { it.lastLubeKm != null || it.needsPostRainClean }
                    val shouldRunDailyReminder = (hasSealant && prefs.sealantReminderEnabled) ||
                        (hasLubeTracking && prefs.lubeRemindersEnabled)
                    if (lastSealantWorkerState != shouldRunDailyReminder) {
                        BackgroundWorkScheduler.syncSealantWorker(
                            this@BikeCareViewModel.appContext,
                            shouldRunDailyReminder
                        )
                        lastSealantWorkerState = shouldRunDailyReminder
                    }

                    WearNotificationEvaluator.evaluateWearAlerts(
                        context = this@BikeCareViewModel.appContext,
                        prefsStore = notificationPrefsStore,
                        userId = currentUserId,
                        bikes = bikes,
                        components = components,
                        notifyEnabled = prefs.wearAlertsEnabled
                    )
                    WearNotificationEvaluator.evaluateSealantReminders(
                        context = this@BikeCareViewModel.appContext,
                        prefsStore = notificationPrefsStore,
                        userId = currentUserId,
                        bikes = bikes,
                        components = components,
                        prefs = prefs
                    )
                    WearNotificationEvaluator.evaluateLubeReminders(
                        context = this@BikeCareViewModel.appContext,
                        prefsStore = notificationPrefsStore,
                        userId = currentUserId,
                        bikes = bikes,
                        components = components,
                        prefs = prefs,
                        triggerPostRainNotification = false
                    )
                }
            }
        }
    }

    private val _stravaBikes = MutableStateFlow<List<StravaGearDto>>(emptyList())
    val stravaBikes: StateFlow<List<StravaGearDto>> = _stravaBikes.asStateFlow()

    private val _isStravaBusy = MutableStateFlow(false)
    val isStravaBusy: StateFlow<Boolean> = _isStravaBusy.asStateFlow()

    private val _showStravaSetupSheet = MutableStateFlow(false)
    val showStravaSetupSheet: StateFlow<Boolean> = _showStravaSetupSheet.asStateFlow()

    private val _showStravaLinkSheet = MutableStateFlow(false)
    val showStravaLinkSheet: StateFlow<Boolean> = _showStravaLinkSheet.asStateFlow()

    private val _selectedHomeBikeId = MutableStateFlow<String?>(null)
    val selectedHomeBikeId: StateFlow<String?> = _selectedHomeBikeId.asStateFlow()

    private val _maintenanceFilterBikeId = MutableStateFlow<String?>(null)
    val maintenanceFilterBikeId: StateFlow<String?> = _maintenanceFilterBikeId.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val componentAiEstimator by lazy { ComponentAiEstimator() }
    private var aiEstimateJob: Job? = null

    private val _aiEstimateState = MutableStateFlow<AiEstimateUiState>(AiEstimateUiState.Idle)
    val aiEstimateState: StateFlow<AiEstimateUiState> = _aiEstimateState.asStateFlow()

    fun estimateComponentLifespan(
        bike: Bike,
        componentType: ComponentType,
        componentModelName: String,
        usageProfile: UsageProfile,
        riderWeightKgOverride: Double? = null
    ) {
        aiEstimateJob?.cancel()
        aiEstimateJob = viewModelScope.launch {
            _aiEstimateState.value = AiEstimateUiState.Loading
            try {
                val effectiveRiderWeight = riderWeightKgOverride ?: notificationPreferences.value.riderWeightKg
                val estimate = componentAiEstimator.estimateLifespan(
                    bike = bike,
                    componentType = componentType,
                    componentModelName = componentModelName,
                    usageProfile = usageProfile,
                    riderWeightKg = effectiveRiderWeight
                )
                _aiEstimateState.value = AiEstimateUiState.Success(estimate)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI lifespan estimation timed out after fallback attempt", e)
                _aiEstimateState.value = AiEstimateUiState.Error(
                    "A estimativa por IA demorou demais para responder. Tente novamente."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI lifespan estimation failed", e)
                _aiEstimateState.value = AiEstimateUiState.Error(
                    e.localizedMessage ?: "Não foi possível consultar a IA agora."
                )
            }
        }
    }

    fun clearAiEstimate() {
        aiEstimateJob?.cancel()
        aiEstimateJob = null
        _aiEstimateState.value = AiEstimateUiState.Idle
    }

    fun selectHomeBike(bikeId: String) {
        _selectedHomeBikeId.value = bikeId
    }

    fun selectMaintenanceFilter(bikeId: String?) {
        _maintenanceFilterBikeId.value = bikeId
    }

    fun showMessage(message: String) {
        viewModelScope.launch {
            _snackbarEvents.emit(message)
        }
    }

    fun retryDataSync() {
        viewModelScope.launch {
            runCatching { Firebase.auth.currentUser?.getIdToken(true)?.await() }
            syncRetryTrigger.value += 1
        }
    }

    fun dismissStravaSetupSheet() {
        _showStravaSetupSheet.value = false
    }

    fun dismissStravaLinkSheet() {
        _showStravaLinkSheet.value = false
    }

    fun setWearAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            notificationPrefsStore.setWearAlertsEnabled(currentUserId, enabled)
        }
    }

    fun setStravaBackgroundSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            notificationPrefsStore.setStravaBackgroundSyncEnabled(currentUserId, enabled)
        }
    }

    fun setStravaSyncNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            notificationPrefsStore.setStravaSyncNotificationsEnabled(currentUserId, enabled)
        }
    }

    fun setSealantReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            notificationPrefsStore.setSealantReminderEnabled(currentUserId, enabled)
        }
    }

    fun setSealantIntervalDays(days: Int) {
        viewModelScope.launch {
            notificationPrefsStore.setSealantIntervalDays(currentUserId, days)
        }
    }

    fun setRiderWeightKg(weightKg: Double?) {
        viewModelScope.launch {
            notificationPrefsStore.setRiderWeightKg(currentUserId, weightKg)
        }
    }

    fun setLubeRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            notificationPrefsStore.setLubeRemindersEnabled(currentUserId, enabled)
        }
    }

    fun setLubeIntervalKm(km: Int) {
        viewModelScope.launch {
            notificationPrefsStore.setLubeIntervalKm(currentUserId, km)
        }
    }

    fun markBikeLubed(bike: Bike) {
        viewModelScope.launch {
            notificationPrefsStore.markBikeLubed(
                userId = currentUserId,
                bikeId = bike.id,
                currentKm = bike.totalKm,
                dateIso = Formatters.todayIsoDate()
            )
            _snackbarEvents.emit("Lubrificação registrada! Contador zerado para ${bike.name}.")
        }
    }

    fun toggleBikePostRainClean(bike: Bike, needsClean: Boolean) {
        viewModelScope.launch {
            notificationPrefsStore.setBikePostRainClean(
                userId = currentUserId,
                bikeId = bike.id,
                needsClean = needsClean
            )
            val msg = if (needsClean) {
                "Chuva registrada em ${bike.name}. Lembrete de limpeza pós-pedal ativado."
            } else {
                "Limpeza pós-chuva marcada como concluída!"
            }
            _snackbarEvents.emit(msg)
        }
    }

    fun sendTestNotification() {
        BikeCareNotifier.notifyTestAlert(appContext)
        showMessage("Notificação de teste enviada!")
    }

    fun onStravaCardClicked(launchBrowser: (Intent) -> Unit) {
        if (!isStravaConfigured) {
            _showStravaSetupSheet.value = true
            return
        }
        if (stravaSession.value.isConnected) {
            _showStravaLinkSheet.value = true
            if (!_isStravaBusy.value) {
                syncStravaBikes(silentIfNoChange = true)
            }
            return
        }
        if (_isStravaBusy.value) return

        viewModelScope.launch {
            _isStravaBusy.value = true
            try {
                val result = stravaOAuthManager.startOAuthAndFetchBikes(currentUserId, launchBrowser)
                result.onSuccess { athlete ->
                    _stravaBikes.value = athlete.bikes
                    val (_, updatedCount) = syncLinkedBikes(athlete.bikes)
                    _showStravaLinkSheet.value = true
                    val msg = buildString {
                        append("Strava conectado! ${athlete.bikes.size} bike(s) encontrada(s).")
                        if (updatedCount > 0) append(" $updatedCount atualizada(s).")
                    }
                    _snackbarEvents.emit(msg)
                }.onFailure { err ->
                    _snackbarEvents.emit(err.localizedMessage ?: "Não foi possível conectar ao Strava.")
                }
            } finally {
                _isStravaBusy.value = false
            }
        }
    }

    fun syncStravaBikes(silentIfNoChange: Boolean = false) {
        if (!isStravaConfigured) {
            _showStravaSetupSheet.value = true
            return
        }
        if (_isStravaBusy.value) return

        viewModelScope.launch {
            _isStravaBusy.value = true
            try {
                val result = stravaOAuthManager.fetchAthleteWithAutoRefresh(currentUserId)
                result.onSuccess { athlete ->
                    _stravaBikes.value = athlete.bikes
                    val (linkedCount, updatedCount) = syncLinkedBikes(athlete.bikes)
                    val message = when {
                        updatedCount > 0 -> "Strava sincronizado! $updatedCount bike(s) atualizada(s)."
                        linkedCount > 0 && !silentIfNoChange -> "Quilometragem já está atualizada com o Strava!"
                        linkedCount == 0 && !silentIfNoChange -> "Strava sincronizado! Vincule uma bicicleta para atualizar o km."
                        else -> null
                    }
                    if (message != null) {
                        _snackbarEvents.emit(message)
                    }
                }.onFailure { err ->
                    _snackbarEvents.emit(err.localizedMessage ?: "Erro ao sincronizar com o Strava.")
                }
            } finally {
                _isStravaBusy.value = false
            }
        }
    }

    fun linkBikeToStravaGear(bikeId: String, gear: StravaGearDto) {
        viewModelScope.launch {
            val currentBikes = (bikesState.value as? UiState.Success)?.data.orEmpty()
            // Ensure 1:1 link by detaching any other bike previously linked to the same Strava gear
            currentBikes
                .filter { it.id != bikeId && it.stravaGearId == gear.id }
                .forEach { previous ->
                    repository.linkAndSyncStravaGear(previous.id, null, previous.totalKm)
                }

            repository.linkAndSyncStravaGear(bikeId, gear.id, gear.distanceKm)
                .onSuccess {
                    _snackbarEvents.emit("Vinculada ao Strava (${Formatters.formatKm(gear.distanceKm)})!")
                }
                .onFailure { err ->
                    _snackbarEvents.emit(err.localizedMessage ?: "Erro ao vincular bicicleta.")
                }
        }
    }

    fun unlinkBikeFromStrava(bikeId: String) {
        viewModelScope.launch {
            val currentBike = (bikesState.value as? UiState.Success)?.data?.firstOrNull { it.id == bikeId }
            val currentKm = currentBike?.totalKm ?: 0.0
            repository.linkAndSyncStravaGear(bikeId, null, currentKm)
                .onSuccess {
                    _snackbarEvents.emit("Vínculo com Strava removido.")
                }
                .onFailure { err ->
                    _snackbarEvents.emit(err.localizedMessage ?: "Erro ao desvincular bicicleta.")
                }
        }
    }

    fun importStravaBike(gear: StravaGearDto) {
        viewModelScope.launch {
            val inferredType = inferBikeType(gear)
            val cleanName = gear.name.trim().ifBlank { "Bike Strava" }.take(80)
            repository.saveBike(
                existingBikeId = null,
                name = cleanName,
                brand = gear.brandName,
                model = gear.modelName,
                year = null,
                weight = null,
                type = inferredType,
                photoUrl = null,
                totalKm = gear.distanceKm,
                stravaGearId = gear.id
            ).onSuccess { savedId ->
                if (_selectedHomeBikeId.value == null) {
                    _selectedHomeBikeId.value = savedId
                }
                _snackbarEvents.emit("Bicicleta \"$cleanName\" importada do Strava!")
            }.onFailure { err ->
                _snackbarEvents.emit(err.localizedMessage ?: "Erro ao importar bicicleta do Strava.")
            }
        }
    }

    fun disconnectStrava() {
        viewModelScope.launch {
            stravaOAuthManager.disconnect(currentUserId)
            _stravaBikes.value = emptyList()
            _showStravaLinkSheet.value = false
            _snackbarEvents.emit("Strava desconectado.")
        }
    }

    private suspend fun syncLinkedBikes(stravaGears: List<StravaGearDto>): Pair<Int, Int> {
        val gearById = stravaGears.associateBy { it.id }
        val localBikes = (bikesState.value as? UiState.Success)?.data.orEmpty()
        var linkedCount = 0
        var updatedCount = 0
        for (bike in localBikes) {
            val gearId = bike.stravaGearId?.takeIf { it.isNotBlank() } ?: continue
            val gear = gearById[gearId] ?: continue
            linkedCount++
            if (abs(bike.totalKm - gear.distanceKm) >= 0.01) {
                val res = repository.linkAndSyncStravaGear(bike.id, gear.id, gear.distanceKm)
                if (res.isSuccess) {
                    updatedCount++
                }
            }
        }
        return linkedCount to updatedCount
    }

    private fun inferBikeType(gear: StravaGearDto): BikeType {
        val haystack = "${gear.name} ${gear.modelName.orEmpty()}".lowercase()
        return when {
            haystack.contains("mtb") || haystack.contains("mountain") || haystack.contains("trail") || haystack.contains("xc") -> BikeType.MTB
            haystack.contains("gravel") || haystack.contains("cx") -> BikeType.GRAVEL
            haystack.contains("urban") || haystack.contains("city") || haystack.contains("commut") -> BikeType.URBAN
            else -> BikeType.ROAD
        }
    }

    fun saveBike(
        existingBikeId: String?,
        name: String,
        brand: String?,
        model: String?,
        year: Int?,
        weight: Double?,
        type: BikeType,
        photoUrl: String?,
        totalKm: Double,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.saveBike(
                existingBikeId = existingBikeId,
                name = name,
                brand = brand,
                model = model,
                year = year,
                weight = weight,
                type = type,
                photoUrl = photoUrl,
                totalKm = totalKm
            )
            result.onSuccess { savedId ->
                if (_selectedHomeBikeId.value == null) {
                    _selectedHomeBikeId.value = savedId
                }
                _snackbarEvents.emit(
                    if (existingBikeId == null) "Bicicleta adicionada!" else "Bicicleta atualizada!"
                )
                onComplete(true)
            }.onFailure { err ->
                _snackbarEvents.emit(err.localizedMessage ?: "Erro ao salvar bicicleta.")
                onComplete(false)
            }
        }
    }

    fun updateBikeMileage(bikeId: String, totalKm: Double, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.updateBikeMileage(bikeId, totalKm)
            result.onSuccess {
                _snackbarEvents.emit("Quilometragem atualizada!")
                onComplete(true)
            }.onFailure { err ->
                _snackbarEvents.emit(err.localizedMessage ?: "Erro ao atualizar quilometragem.")
                onComplete(false)
            }
        }
    }

    fun deleteBike(bikeId: String, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.deleteBike(bikeId)
            result.onSuccess {
                notificationPrefsStore.clearBikeLubeState(currentUserId, bikeId)
                if (_selectedHomeBikeId.value == bikeId) {
                    _selectedHomeBikeId.value = null
                }
                if (_maintenanceFilterBikeId.value == bikeId) {
                    _maintenanceFilterBikeId.value = null
                }
                _snackbarEvents.emit("Bicicleta excluída.")
                onComplete(true)
            }.onFailure { err ->
                _snackbarEvents.emit(err.localizedMessage ?: "Erro ao excluir bicicleta.")
                onComplete(false)
            }
        }
    }

    fun saveComponent(
        existingComponentId: String?,
        bikeId: String,
        componentType: ComponentType,
        customName: String?,
        installDate: String,
        kmAtInstall: Double,
        recommendedLifespan: Double,
        customLifespan: Double?,
        notes: String?,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.saveComponent(
                existingComponentId = existingComponentId,
                bikeId = bikeId,
                componentType = componentType,
                customName = customName,
                installDate = installDate,
                kmAtInstall = kmAtInstall,
                recommendedLifespan = recommendedLifespan,
                customLifespan = customLifespan,
                notes = notes
            )
            result.onSuccess {
                _snackbarEvents.emit(
                    if (existingComponentId == null) "Componente adicionado!" else "Componente atualizado!"
                )
                onComplete(true)
            }.onFailure { err ->
                _snackbarEvents.emit(err.localizedMessage ?: "Erro ao salvar componente.")
                onComplete(false)
            }
        }
    }

    fun deleteComponent(componentId: String) {
        viewModelScope.launch {
            repository.deleteComponent(componentId)
                .onSuccess {
                    notificationPrefsStore.resetComponentAlertState(currentUserId, componentId)
                    _snackbarEvents.emit("Componente excluído.")
                }
                .onFailure { _snackbarEvents.emit(it.localizedMessage ?: "Erro ao excluir componente.") }
        }
    }

    fun replaceComponent(
        component: BikeComponent,
        currentBikeKm: Double,
        updatedLifespanKm: Double? = null
    ) {
        val nextLifespan = updatedLifespanKm?.takeIf { it >= 100.0 }
            ?: com.example.domain.BikeCareCalculations.effectiveLifespanKm(component)
        viewModelScope.launch {
            repository.saveComponent(
                existingComponentId = component.id,
                bikeId = component.bikeId,
                componentType = component.typeEnum,
                customName = component.customName,
                installDate = Formatters.todayIsoDate(),
                kmAtInstall = currentBikeKm,
                recommendedLifespan = nextLifespan,
                customLifespan = null,
                notes = component.notes
            ).onSuccess {
                notificationPrefsStore.resetComponentAlertState(currentUserId, component.id)
                _snackbarEvents.emit("Troca registrada! Desgaste zerado para ${component.displayName}.")
            }.onFailure { err ->
                _snackbarEvents.emit(err.localizedMessage ?: "Erro ao registrar troca do componente.")
            }
        }
    }

    fun saveMaintenanceRecord(
        existingRecordId: String?,
        bikeId: String,
        bikeName: String,
        date: String,
        description: String,
        cost: Double,
        workshop: String?,
        invoicePhotoUrl: String?,
        notes: String?,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.saveMaintenanceRecord(
                existingRecordId = existingRecordId,
                bikeId = bikeId,
                bikeName = bikeName,
                date = date,
                description = description,
                cost = cost,
                workshop = workshop,
                invoicePhotoUrl = invoicePhotoUrl,
                notes = notes
            )
            result.onSuccess {
                _snackbarEvents.emit(
                    if (existingRecordId == null) "Manutenção registrada!" else "Registro atualizado!"
                )
                onComplete(true)
            }.onFailure { err ->
                _snackbarEvents.emit(err.localizedMessage ?: "Erro ao salvar manutenção.")
                onComplete(false)
            }
        }
    }

    fun deleteMaintenanceRecord(recordId: String) {
        viewModelScope.launch {
            repository.deleteMaintenanceRecord(recordId)
                .onSuccess { _snackbarEvents.emit("Registro excluído.") }
                .onFailure { _snackbarEvents.emit(it.localizedMessage ?: "Erro ao excluir registro.") }
        }
    }

    private data class NotificationEvalInput(
        val bikesUi: UiState<List<Bike>>,
        val compsUi: UiState<List<BikeComponent>>,
        val session: StravaSession,
        val prefs: NotificationPreferences
    )

    private companion object {
        const val TAG = "BikeCareVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
