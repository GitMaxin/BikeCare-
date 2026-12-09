package com.example.domain

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.max
import kotlin.math.roundToInt

enum class BikeType(val value: String, val label: String) {
    ROAD("road", "Estrada"),
    MTB("mtb", "MTB"),
    GRAVEL("gravel", "Gravel"),
    URBAN("urban", "Urbana");

    companion object {
        fun fromValue(raw: String?): BikeType =
            entries.firstOrNull { it.value == raw } ?: ROAD
    }
}

enum class ComponentType(
    val value: String,
    val label: String,
    val defaultLifespanKm: Double
) {
    CHAIN("chain", "Corrente", 3000.0),
    CASSETTE("cassette", "Cassete", 10000.0),
    CHAINRINGS("chainrings", "Coroas", 15000.0),
    BRAKE_PADS("brake_pads", "Pastilhas", 1500.0),
    DISCS("discs", "Discos", 20000.0),
    TIRES("tires", "Pneus", 4000.0),
    SEALANT("sealant", "Selante", 2000.0),
    BEARINGS("bearings", "Rolamentos", 20000.0),
    OTHER("other", "Outro", 5000.0);

    companion object {
        fun fromValue(raw: String?): ComponentType =
            entries.firstOrNull { it.value == raw } ?: OTHER
    }
}

enum class HealthStatus {
    GOOD,
    WARNING,
    CRITICAL
}

@Keep
@IgnoreExtraProperties
data class Bike(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val brand: String? = null,
    val model: String? = null,
    val year: Int? = null,
    val weight: Double? = null,
    val type: String = BikeType.ROAD.value,
    val photoUrl: String? = null,
    val totalKm: Double = 0.0,
    val stravaGearId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val bikeType: BikeType
        get() = BikeType.fromValue(type)
}

@Keep
@IgnoreExtraProperties
data class BikeComponent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bikeId: String = "",
    val componentType: String = ComponentType.CHAIN.value,
    val customName: String? = null,
    val installDate: String = "",
    val kmAtInstall: Double = 0.0,
    val recommendedLifespan: Double = ComponentType.CHAIN.defaultLifespanKm,
    val customLifespan: Double? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: ComponentType
        get() = ComponentType.fromValue(componentType)

    val displayName: String
        get() = customName?.takeIf { it.isNotBlank() } ?: typeEnum.label
}

@Keep
@IgnoreExtraProperties
data class MaintenanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bikeId: String = "",
    val bikeName: String = "",
    val date: String = "",
    val description: String = "",
    val cost: Double = 0.0,
    val workshop: String? = null,
    val invoicePhotoUrl: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object BikeCareCalculations {

    fun componentUsageKm(bikeTotalKm: Double, component: BikeComponent): Double =
        max(0.0, bikeTotalKm - component.kmAtInstall)

    fun effectiveLifespanKm(component: BikeComponent): Double {
        val custom = component.customLifespan
        if (custom != null && custom > 0.0) return custom
        if (component.recommendedLifespan > 0.0) return component.recommendedLifespan
        return component.typeEnum.defaultLifespanKm
    }

    fun componentHealthPercent(bikeTotalKm: Double, component: BikeComponent): Int {
        val lifespan = effectiveLifespanKm(component)
        if (lifespan <= 0.0) return 100
        val usage = componentUsageKm(bikeTotalKm, component)
        val raw = 100.0 - (usage / lifespan) * 100.0
        return raw.roundToInt().coerceIn(0, 100)
    }

    fun remainingKm(bikeTotalKm: Double, component: BikeComponent): Double {
        val lifespan = effectiveLifespanKm(component)
        val usage = componentUsageKm(bikeTotalKm, component)
        return max(0.0, lifespan - usage)
    }

    fun bikeHealthPercent(bikeTotalKm: Double, components: List<BikeComponent>): Int {
        if (components.isEmpty()) return 100
        val avg = components.map { componentHealthPercent(bikeTotalKm, it) }.average()
        return avg.roundToInt().coerceIn(0, 100)
    }

    const val WARNING_THRESHOLD_PERCENT = 20
    const val CRITICAL_THRESHOLD_PERCENT = 10

    fun healthStatus(percent: Int): HealthStatus = when {
        percent > WARNING_THRESHOLD_PERCENT -> HealthStatus.GOOD
        percent > CRITICAL_THRESHOLD_PERCENT -> HealthStatus.WARNING
        else -> HealthStatus.CRITICAL
    }
}
