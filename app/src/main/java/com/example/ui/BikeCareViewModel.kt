package com.example.ui

import android.content.Intent
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BikeCareRepository
import com.example.domain.Bike
import com.example.domain.BikeComponent
import com.example.domain.BikeType
import com.example.domain.ComponentType
import com.example.domain.Formatters
import com.example.domain.MaintenanceRecord
import com.example.strava.StravaGearDto
import com.example.strava.StravaOAuthManager
import com.example.strava.StravaSession
import com.example.strava.StravaTokenStore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class BikeCareViewModel(
    private val repository: BikeCareRepository,
    private val stravaOAuthManager: StravaOAuthManager,
    stravaTokenStore: StravaTokenStore,
    private val currentUserId: String
) : ViewModel() {

    val bikesState: StateFlow<UiState<List<Bike>>> = repository.observeBikes(currentUserId)
        .map<List<Bike>, UiState<List<Bike>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing bikes", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Erro ao carregar bicicletas"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val componentsState: StateFlow<UiState<List<BikeComponent>>> = repository.observeComponents(currentUserId)
        .map<List<BikeComponent>, UiState<List<BikeComponent>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing components", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Erro ao carregar componentes"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val maintenanceState: StateFlow<UiState<List<MaintenanceRecord>>> = repository.observeMaintenance(currentUserId)
        .map<List<MaintenanceRecord>, UiState<List<MaintenanceRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing maintenance", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Erro ao carregar manutenções"))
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

    val isStravaConfigured: Boolean
        get() = stravaOAuthManager.isConfigured()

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

    fun dismissStravaSetupSheet() {
        _showStravaSetupSheet.value = false
    }

    fun dismissStravaLinkSheet() {
        _showStravaLinkSheet.value = false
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
                .onSuccess { _snackbarEvents.emit("Componente excluído.") }
                .onFailure { _snackbarEvents.emit(it.localizedMessage ?: "Erro ao excluir componente.") }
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

    private companion object {
        const val TAG = "BikeCareVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
