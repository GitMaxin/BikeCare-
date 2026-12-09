package com.example.ai

import android.util.Log
import com.example.domain.Bike
import com.example.domain.ComponentLifespanDefaults
import com.example.domain.ComponentType
import com.example.domain.UsageProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

private const val TAG = "ComponentAiEstimator"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class ComponentLifespanEstimate(
    val estimatedKm: Int,
    val minKm: Int,
    val maxKm: Int,
    val reasonPtBr: String,
    val careTipPtBr: String,
    val detectedComponentType: ComponentType? = null
)

class ComponentAiEstimator {

    private val lifespanSchema = Schema.obj(
        properties = mapOf(
            "detectedComponentType" to Schema.enumeration(
                values = ComponentType.entries.map { it.value },
                description = "Tipo real do componente identificado a partir de Marca/Modelo (ou o tipo selecionado se genérico)"
            ),
            "estimatedKm" to Schema.integer(
                description = "Estimativa recomendada de vida útil em quilômetros (inteiro arredondado para múltiplos de 50 ou 100 km)"
            ),
            "minKm" to Schema.integer(
                description = "Limite inferior realista da faixa de vida útil em quilômetros"
            ),
            "maxKm" to Schema.integer(
                description = "Limite superior realista da faixa de vida útil em quilômetros"
            ),
            "reasonPtBr" to Schema.string(
                description = "Explicação objetiva em português (1 a 2 frases curtas) considerando modelo da peça, modalidade da bike e perfil de uso"
            ),
            "careTipPtBr" to Schema.string(
                description = "Uma dica prática curta em português para aumentar a durabilidade ou saber a hora certa da troca"
            )
        )
    )

    private val sharedSystemInstruction = content {
        text(
            "Você é um mecânico especialista em bicicletas (estrada, MTB, gravel e urbana). " +
                "Estime a vida útil realista em quilômetros para o componente informado considerando marca/modelo quando fornecido, " +
                "modalidade da bicicleta e condições de uso. Responda sempre em português do Brasil claro, direto e realista."
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = lifespanSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = buildConfig(level),
            systemInstruction = sharedSystemInstruction
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun estimateLifespan(
        bike: Bike,
        componentType: ComponentType,
        componentModelName: String,
        usageProfile: UsageProfile,
        riderWeightKg: Double? = null
    ): ComponentLifespanEstimate {
        val cleanModelName = componentModelName.trim().ifBlank { "Genérico / Não especificado" }
        val inferredType = ComponentLifespanDefaults.inferComponentTypeFromName(cleanModelName)
        val effectiveType = inferredType ?: componentType

        val validRiderWeight = riderWeightKg?.takeIf { it in 30.0..200.0 }
        val baselineKm = ComponentLifespanDefaults.suggestedLifespanKm(
            componentType = effectiveType,
            bikeType = bike.bikeType,
            usageProfile = usageProfile,
            bikeWeightKg = bike.weight,
            riderWeightKg = validRiderWeight
        ).toInt()

        val bikeDetails = buildString {
            append("Modalidade: ${bike.bikeType.label}")
            val brandModel = listOfNotNull(
                bike.brand?.takeIf { it.isNotBlank() },
                bike.model?.takeIf { it.isNotBlank() }
            ).joinToString(" ")
            if (brandModel.isNotBlank()) {
                append(" | Bike: $brandModel")
            } else if (bike.name.isNotBlank()) {
                append(" | Bike: ${bike.name}")
            }
            if (bike.weight != null) {
                append(" | Peso da bike: ${bike.weight} kg")
            }
        }
        val riderWeightLine = if (validRiderWeight != null) {
            "\n            - Peso do ciclista informado: ${validRiderWeight.toInt()} kg"
        } else {
            ""
        }

        val prompt = """
            Estime a vida útil em km do componente abaixo:
            - Marca/Modelo informado pelo usuário: $cleanModelName
            - Tipo selecionado no formulário: ${effectiveType.label}
            - Bicicleta: $bikeDetails
            - Perfil de uso: ${usageProfile.label} (${usageProfile.description})$riderWeightLine
            - Referência padrão do app para este perfil: $baselineKm km

            IMPORTANTE: Se "Marca/Modelo informado pelo usuário" descrever claramente um tipo específico de peça (ex.: "cassete grx 11v" é um cassete, "pneu pirelli" é um pneu, "pastilha shimano" é uma pastilha), SEMPRE avalie a peça real descrita em Marca/Modelo e retorne o código correspondente em detectedComponentType, mesmo que outro tipo tenha sido selecionado no formulário.
            Considere diferenças reais de durabilidade (ex.: compostos de borracha em pneus, grupos de entrada vs intermediários/top, pastilhas orgânicas vs metálicas, lubrificação a cera vs óleo em condições severas, e o impacto da massa total ciclista + bike no desgaste de pastilhas, discos e pneus quando o peso for informado).
            Se o modelo específico não tiver uma vida útil diferente do padrão ou for genérico, mantenha uma estimativa próxima à realidade da modalidade e explique brevemente.
        """.trimIndent()

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("A IA retornou uma resposta vazia. Tente novamente.")
        }

        val json = JSONObject(jsonString)
        val rawEstimated = json.getInt("estimatedKm").coerceIn(100, 100_000)
        val rawMin = json.optInt("minKm", (rawEstimated * 0.8).toInt()).coerceIn(100, 100_000)
        val rawMax = json.optInt("maxKm", (rawEstimated * 1.2).toInt()).coerceIn(100, 100_000)
        val minKm = min(rawMin, rawEstimated)
        val maxKm = max(rawMax, rawEstimated)
        val detectedRaw = json.optString("detectedComponentType").trim()
        val detectedType = ComponentType.entries.firstOrNull { it.value == detectedRaw } ?: inferredType
        val reason = json.optString("reasonPtBr").trim()
            .ifBlank { "Estimativa baseada na modalidade ${bike.bikeType.label} e uso ${usageProfile.label.lowercase()}." }
        val careTip = json.optString("careTipPtBr").trim()
            .ifBlank { "Acompanhe o desgaste visual periodicamente e mantenha a limpeza em dia." }

        return ComponentLifespanEstimate(
            estimatedKm = rawEstimated,
            minKm = minKm,
            maxKm = maxKm,
            reasonPtBr = reason,
            careTipPtBr = careTip,
            detectedComponentType = detectedType
        )
    }
}
