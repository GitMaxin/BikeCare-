package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.Bike
import com.example.domain.BikeComponent
import com.example.domain.BikeType
import com.example.domain.ComponentType
import com.example.domain.MaintenanceRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BikeCareRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "Usuário precisa estar autenticado para acessar os dados." }
        return uid
    }

    fun observeBikes(userId: String): Flow<List<Bike>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Usuário autenticado divergente." }
        val path = "users/$uid/bikes"
        emitAll(
            db.collection("users").document(uid).collection("bikes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Bike::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    fun observeComponents(userId: String): Flow<List<BikeComponent>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Usuário autenticado divergente." }
        val path = "users/$uid/components"
        emitAll(
            db.collection("users").document(uid).collection("components")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BikeComponent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    fun observeMaintenance(userId: String): Flow<List<MaintenanceRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Usuário autenticado divergente." }
        val path = "users/$uid/maintenance"
        emitAll(
            db.collection("users").document(uid).collection("maintenance")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MaintenanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.date }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, path)
                    throw error
                }
        )
    }

    suspend fun getBikesOnce(userId: String): List<Bike> {
        val uid = requireUserId()
        check(uid == userId) { "Usuário autenticado divergente." }
        val snapshot = db.collection("users").document(uid).collection("bikes").get().await()
        return snapshot.toObjects(Bike::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    }

    suspend fun getComponentsOnce(userId: String): List<BikeComponent> {
        val uid = requireUserId()
        check(uid == userId) { "Usuário autenticado divergente." }
        val snapshot = db.collection("users").document(uid).collection("components").get().await()
        return snapshot.toObjects(BikeComponent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    }

    private fun logStreamErrorIfActive(error: Throwable, uid: String, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
    }

    suspend fun saveBike(
        existingBikeId: String?,
        name: String,
        brand: String?,
        model: String?,
        year: Int?,
        weight: Double?,
        type: BikeType,
        photoUrl: String?,
        totalKm: Double,
        stravaGearId: String? = null
    ): Result<String> {
        val cleanName = name.trim()
        val cleanBrand = brand?.trim()?.takeIf { it.isNotBlank() }?.take(60)
        val cleanModel = model?.trim()?.takeIf { it.isNotBlank() }?.take(60)
        val cleanPhoto = photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(1000)
        val cleanStravaGearId = stravaGearId?.trim()?.takeIf { it.isNotBlank() }?.take(64)

        if (cleanName.isEmpty() || cleanName.length > 80) {
            return Result.failure(IllegalArgumentException("Nome da bicicleta deve ter entre 1 e 80 caracteres."))
        }
        if (year != null && year !in 1900..2100) {
            return Result.failure(IllegalArgumentException("Ano inválido."))
        }
        if (weight != null && (weight <= 0.0 || weight > 100.0)) {
            return Result.failure(IllegalArgumentException("Peso deve ser maior que 0 e até 100 kg."))
        }
        if (totalKm < 0.0 || totalKm > 1_000_000.0) {
            return Result.failure(IllegalArgumentException("Quilometragem inválida."))
        }

        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Usuário não autenticado."))
        val bikesCol = db.collection("users").document(uid).collection("bikes")
        val docRef = if (existingBikeId.isNullOrBlank()) bikesCol.document() else bikesCol.document(existingBikeId)
        val op = if (existingBikeId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE

        return try {
            if (existingBikeId.isNullOrBlank()) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "brand" to cleanBrand,
                    "model" to cleanModel,
                    "year" to year,
                    "weight" to weight,
                    "type" to type.value,
                    "photoUrl" to cleanPhoto,
                    "totalKm" to totalKm,
                    "stravaGearId" to cleanStravaGearId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val batch = db.batch()
                val updateMap = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "type" to type.value,
                    "totalKm" to totalKm,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                updateMap["brand"] = cleanBrand ?: FieldValue.delete()
                updateMap["model"] = cleanModel ?: FieldValue.delete()
                updateMap["year"] = year ?: FieldValue.delete()
                updateMap["weight"] = weight ?: FieldValue.delete()
                updateMap["photoUrl"] = cleanPhoto ?: FieldValue.delete()
                batch.update(docRef, updateMap)

                // Keep denormalized bikeName in sync for maintenance and expense charts
                val maintenanceSnap = db.collection("users").document(uid)
                    .collection("maintenance")
                    .whereEqualTo("bikeId", existingBikeId)
                    .get()
                    .await()
                for (mDoc in maintenanceSnap.documents) {
                    if (mDoc.getString("bikeName") != cleanName) {
                        batch.update(
                            mDoc.reference,
                            mapOf(
                                "bikeName" to cleanName,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                batch.commit().await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateBikeMileage(bikeId: String, totalKm: Double): Result<Unit> {
        if (bikeId.isBlank() || totalKm < 0.0 || totalKm > 1_000_000.0) {
            return Result.failure(IllegalArgumentException("Quilometragem inválida."))
        }
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Usuário não autenticado."))
        val docRef = db.collection("users").document(uid).collection("bikes").document(bikeId)
        return try {
            docRef.update(
                mapOf(
                    "totalKm" to totalKm,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun linkAndSyncStravaGear(
        bikeId: String,
        stravaGearId: String?,
        totalKm: Double
    ): Result<Unit> {
        val cleanGearId = stravaGearId?.trim()?.takeIf { it.isNotBlank() }?.take(64)
        if (bikeId.isBlank() || totalKm < 0.0 || totalKm > 1_000_000.0) {
            return Result.failure(IllegalArgumentException("Dados inválidos para sincronização Strava."))
        }
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Usuário não autenticado."))
        val docRef = db.collection("users").document(uid).collection("bikes").document(bikeId)
        return try {
            val updateMap = mutableMapOf<String, Any>(
                "stravaGearId" to (cleanGearId ?: FieldValue.delete()),
                "totalKm" to totalKm,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteBike(bikeId: String): Result<Unit> {
        if (bikeId.isBlank()) {
            return Result.failure(IllegalArgumentException("ID da bicicleta inválido."))
        }
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Usuário não autenticado."))
        val userDoc = db.collection("users").document(uid)
        val bikeRef = userDoc.collection("bikes").document(bikeId)
        return try {
            val compsSnap = userDoc.collection("components")
                .whereEqualTo("bikeId", bikeId)
                .get()
                .await()
            val maintSnap = userDoc.collection("maintenance")
                .whereEqualTo("bikeId", bikeId)
                .get()
                .await()

            val batch = db.batch()
            compsSnap.documents.forEach { batch.delete(it.reference) }
            maintSnap.documents.forEach { batch.delete(it.reference) }
            batch.delete(bikeRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, bikeRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveComponent(
        existingComponentId: String?,
        bikeId: String,
        componentType: ComponentType,
        customName: String?,
        installDate: String,
        kmAtInstall: Double,
        recommendedLifespan: Double,
        customLifespan: Double?,
        notes: String?
    ): Result<Unit> {
        if (bikeId.isBlank()) {
            return Result.failure(IllegalArgumentException("Bicicleta inválida."))
        }
        val cleanCustomName = customName?.trim()?.takeIf { it.isNotBlank() }?.take(80)
        val cleanNotes = notes?.trim()?.takeIf { it.isNotBlank() }?.take(500)
        val validDate = installDate.trim().takeIf { it.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) }
            ?: return Result.failure(IllegalArgumentException("Data de instalação inválida."))
        if (kmAtInstall < 0.0 || kmAtInstall > 1_000_000.0) {
            return Result.failure(IllegalArgumentException("KM na instalação inválido."))
        }
        if (recommendedLifespan < 0.0 || recommendedLifespan > 1_000_000.0) {
            return Result.failure(IllegalArgumentException("Vida útil recomendada inválida."))
        }
        if (customLifespan != null && (customLifespan <= 0.0 || customLifespan > 1_000_000.0)) {
            return Result.failure(IllegalArgumentException("Vida útil personalizada inválida."))
        }

        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Usuário não autenticado."))
        val col = db.collection("users").document(uid).collection("components")
        val docRef = if (existingComponentId.isNullOrBlank()) col.document() else col.document(existingComponentId)
        val op = if (existingComponentId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE

        return try {
            if (existingComponentId.isNullOrBlank()) {
                val payload = mapOf(
                    "userId" to uid,
                    "bikeId" to bikeId,
                    "componentType" to componentType.value,
                    "customName" to cleanCustomName,
                    "installDate" to validDate,
                    "kmAtInstall" to kmAtInstall,
                    "recommendedLifespan" to recommendedLifespan,
                    "customLifespan" to customLifespan,
                    "notes" to cleanNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "componentType" to componentType.value,
                    "installDate" to validDate,
                    "kmAtInstall" to kmAtInstall,
                    "recommendedLifespan" to recommendedLifespan,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                updateMap["customName"] = cleanCustomName ?: FieldValue.delete()
                updateMap["customLifespan"] = customLifespan ?: FieldValue.delete()
                updateMap["notes"] = cleanNotes ?: FieldValue.delete()
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteComponent(componentId: String): Result<Unit> {
        if (componentId.isBlank()) {
            return Result.failure(IllegalArgumentException("Componente inválido."))
        }
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Usuário não autenticado."))
        val docRef = db.collection("users").document(uid).collection("components").document(componentId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveMaintenanceRecord(
        existingRecordId: String?,
        bikeId: String,
        bikeName: String,
        date: String,
        description: String,
        cost: Double,
        workshop: String?,
        invoicePhotoUrl: String?,
        notes: String?
    ): Result<Unit> {
        if (bikeId.isBlank()) {
            return Result.failure(IllegalArgumentException("Selecione uma bicicleta."))
        }
        val cleanBikeName = bikeName.trim().take(80).ifEmpty { "Bicicleta" }
        val cleanDescription = description.trim()
        if (cleanDescription.isEmpty() || cleanDescription.length > 200) {
            return Result.failure(IllegalArgumentException("Descrição deve ter entre 1 e 200 caracteres."))
        }
        val validDate = date.trim().takeIf { it.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) }
            ?: return Result.failure(IllegalArgumentException("Data inválida."))
        if (cost < 0.0 || cost > 10_000_000.0) {
            return Result.failure(IllegalArgumentException("Valor inválido."))
        }

        val cleanWorkshop = workshop?.trim()?.takeIf { it.isNotBlank() }?.take(100)
        val cleanInvoice = invoicePhotoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(1000)
        val cleanNotes = notes?.trim()?.takeIf { it.isNotBlank() }?.take(500)

        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Usuário não autenticado."))
        val col = db.collection("users").document(uid).collection("maintenance")
        val docRef = if (existingRecordId.isNullOrBlank()) col.document() else col.document(existingRecordId)
        val op = if (existingRecordId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE

        return try {
            if (existingRecordId.isNullOrBlank()) {
                val payload = mapOf(
                    "userId" to uid,
                    "bikeId" to bikeId,
                    "bikeName" to cleanBikeName,
                    "date" to validDate,
                    "description" to cleanDescription,
                    "cost" to cost,
                    "workshop" to cleanWorkshop,
                    "invoicePhotoUrl" to cleanInvoice,
                    "notes" to cleanNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "bikeId" to bikeId,
                    "bikeName" to cleanBikeName,
                    "date" to validDate,
                    "description" to cleanDescription,
                    "cost" to cost,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                updateMap["workshop"] = cleanWorkshop ?: FieldValue.delete()
                updateMap["invoicePhotoUrl"] = cleanInvoice ?: FieldValue.delete()
                updateMap["notes"] = cleanNotes ?: FieldValue.delete()
                docRef.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMaintenanceRecord(recordId: String): Result<Unit> {
        if (recordId.isBlank()) {
            return Result.failure(IllegalArgumentException("Registro inválido."))
        }
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Usuário não autenticado."))
        val docRef = db.collection("users").document(uid).collection("maintenance").document(recordId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }
}
