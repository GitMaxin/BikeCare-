package com.example.domain

import kotlin.math.max
import kotlin.math.roundToInt

enum class UsageProfile(
    val label: String,
    val badgeText: String,
    val multiplier: Double,
    val description: String
) {
    SEVERE(
        label = "Severo",
        badgeText = "-25%",
        multiplier = 0.75,
        description = "Chuva, lama, trilhas pesadas ou pedais intensos"
    ),
    STANDARD(
        label = "Padrão",
        badgeText = "Base",
        multiplier = 1.0,
        description = "Uso misto regular com lubrificação normal"
    ),
    LIGHT(
        label = "Leve / Cera",
        badgeText = "+25%",
        multiplier = 1.25,
        description = "Asfalto seco, corrente encerada ou rolo"
    )
}

object ComponentLifespanDefaults {

    fun baseLifespanKm(componentType: ComponentType, bikeType: BikeType): Double =
        when (componentType) {
            ComponentType.CHAIN -> when (bikeType) {
                BikeType.ROAD -> 3500.0
                BikeType.GRAVEL -> 2500.0
                BikeType.MTB -> 2000.0
                BikeType.URBAN -> 4000.0
            }
            ComponentType.CASSETTE -> when (bikeType) {
                BikeType.ROAD -> 10000.0
                BikeType.GRAVEL -> 7500.0
                BikeType.MTB -> 6000.0
                BikeType.URBAN -> 12000.0
            }
            ComponentType.CHAINRINGS -> when (bikeType) {
                BikeType.ROAD -> 18000.0
                BikeType.GRAVEL -> 14000.0
                BikeType.MTB -> 10000.0
                BikeType.URBAN -> 20000.0
            }
            ComponentType.BRAKE_PADS -> when (bikeType) {
                BikeType.ROAD -> 2500.0
                BikeType.GRAVEL -> 1800.0
                BikeType.MTB -> 1200.0
                BikeType.URBAN -> 3000.0
            }
            ComponentType.DISCS -> when (bikeType) {
                BikeType.ROAD -> 20000.0
                BikeType.GRAVEL -> 16000.0
                BikeType.MTB -> 12000.0
                BikeType.URBAN -> 22000.0
            }
            ComponentType.TIRES -> when (bikeType) {
                BikeType.ROAD -> 4500.0
                BikeType.GRAVEL -> 3500.0
                BikeType.MTB -> 3000.0
                BikeType.URBAN -> 6000.0
            }
            ComponentType.SEALANT -> when (bikeType) {
                BikeType.ROAD -> 2500.0
                BikeType.GRAVEL -> 2000.0
                BikeType.MTB -> 2000.0
                BikeType.URBAN -> 3000.0
            }
            ComponentType.BEARINGS -> when (bikeType) {
                BikeType.ROAD -> 20000.0
                BikeType.GRAVEL -> 12000.0
                BikeType.MTB -> 8000.0
                BikeType.URBAN -> 20000.0
            }
            ComponentType.OTHER -> when (bikeType) {
                BikeType.ROAD -> 5000.0
                BikeType.GRAVEL -> 5000.0
                BikeType.MTB -> 4000.0
                BikeType.URBAN -> 6000.0
            }
        }

    fun suggestedLifespanKm(
        componentType: ComponentType,
        bikeType: BikeType,
        usageProfile: UsageProfile = UsageProfile.STANDARD
    ): Double {
        val raw = baseLifespanKm(componentType, bikeType) * usageProfile.multiplier
        val roundedHundred = ((raw / 100.0).roundToInt() * 100).toDouble()
        return max(200.0, roundedHundred)
    }

    fun inferComponentTypeFromName(rawName: String): ComponentType? {
        val text = rawName.trim().lowercase()
        if (text.isBlank()) return null

        return when {
            containsAnyWord(text, "selante", "sealant") -> ComponentType.SEALANT
            containsAnyWord(text, "cassete", "cassette", "k7", "pinhão", "pinhao", "cog") ||
                SHIMANO_CASSETTE_REGEX.containsMatchIn(text) -> ComponentType.CASSETTE
            containsAnyWord(text, "corrente", "chain") ||
                SHIMANO_CHAIN_REGEX.containsMatchIn(text) -> ComponentType.CHAIN
            containsAnyWord(text, "coroa", "coroas", "chainring", "chainrings", "pedivela") -> ComponentType.CHAINRINGS
            containsAnyWord(text, "pastilha", "pastilhas", "sapata", "sapatas") ||
                text.contains("brake pad") -> ComponentType.BRAKE_PADS
            containsAnyWord(text, "disco", "discos", "rotor", "rotores") ||
                SHIMANO_ROTOR_REGEX.containsMatchIn(text) -> ComponentType.DISCS
            containsAnyWord(text, "pneu", "pneus", "tire", "tires", "tyre", "câmara", "camara") -> ComponentType.TIRES
            containsAnyWord(text, "rolamento", "rolamentos", "bearing", "bearings") ||
                text.contains("movimento central") ||
                text.contains("caixa de direção") ||
                text.contains("caixa de direcao") -> ComponentType.BEARINGS
            else -> null
        }
    }

    private fun containsAnyWord(text: String, vararg words: String): Boolean =
        words.any { word -> Regex("(?<![\\p{L}\\p{N}])${Regex.escape(word)}(?![\\p{L}\\p{N}])").containsMatchIn(text) }

    private val SHIMANO_CASSETTE_REGEX = Regex("\\bcs[- ]?[a-z0-9]+")
    private val SHIMANO_CHAIN_REGEX = Regex("\\bcn[- ]?[a-z0-9]+")
    private val SHIMANO_ROTOR_REGEX = Regex("\\b(?:sm-)?rt[- ]?[a-z0-9]+")
}
