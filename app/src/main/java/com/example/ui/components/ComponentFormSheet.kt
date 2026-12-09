package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.Bike
import com.example.domain.BikeCareCalculations
import com.example.domain.BikeComponent
import com.example.domain.ComponentLifespanDefaults
import com.example.domain.ComponentType
import com.example.domain.Formatters
import com.example.domain.UsageProfile
import com.example.ui.AiEstimateUiState
import com.example.ui.theme.CriaCream
import com.example.ui.theme.CriaPurple
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.CriticalRed50
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ComponentFormSheet(
    bike: Bike,
    editingComponent: BikeComponent?,
    savedRiderWeightKg: Double?,
    aiEstimateState: AiEstimateUiState,
    onEstimateWithAi: (ComponentType, String, UsageProfile, Double?) -> Unit,
    onSaveRiderWeight: (Double?) -> Unit,
    onClearAiEstimate: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        componentType: ComponentType,
        customName: String?,
        installDate: String,
        kmAtInstall: Double,
        recommendedLifespan: Double,
        customLifespan: Double?,
        notes: String?
    ) -> Unit
) {
    val isEditing = editingComponent != null

    var selectedType by remember(editingComponent) {
        mutableStateOf(editingComponent?.typeEnum ?: ComponentType.CHAIN)
    }
    var customName by remember(editingComponent) { mutableStateOf(editingComponent?.customName ?: "") }
    val installDate = remember(editingComponent) {
        editingComponent?.installDate?.takeIf { it.isNotBlank() } ?: Formatters.todayIsoDate()
    }
    var alreadyUsedKmText by remember(editingComponent, bike.totalKm) {
        val initialUsed = if (editingComponent != null) {
            BikeCareCalculations.componentUsageKm(bike.totalKm, editingComponent)
        } else {
            bike.totalKm
        }
        mutableStateOf(initialUsed.roundToInt().toString())
    }
    var selectedProfile by remember(editingComponent) { mutableStateOf(UsageProfile.STANDARD) }
    var riderWeightText by remember(savedRiderWeightKg) {
        val formatted = savedRiderWeightKg?.let {
            if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
        } ?: ""
        mutableStateOf(formatted)
    }
    val rawRiderWeight = riderWeightText.trim().replace(',', '.').toDoubleOrNull()
    val validRiderWeight = rawRiderWeight?.takeIf { it in 30.0..200.0 }
    val isWeightSensitive = ComponentLifespanDefaults.isWeightSensitive(selectedType)

    var userEditedLifespanManually by remember(editingComponent) { mutableStateOf(isEditing) }
    var lifespanText by remember(editingComponent, bike.bikeType) {
        val initialKm = if (editingComponent != null) {
            BikeCareCalculations.effectiveLifespanKm(editingComponent)
        } else {
            ComponentLifespanDefaults.suggestedLifespanKm(
                componentType = ComponentType.CHAIN,
                bikeType = bike.bikeType,
                usageProfile = UsageProfile.STANDARD,
                bikeWeightKg = bike.weight,
                riderWeightKg = savedRiderWeightKg
            )
        }
        mutableStateOf(initialKm.toInt().toString())
    }
    var notes by remember(editingComponent) { mutableStateOf(editingComponent?.notes ?: "") }
    var typeExpanded by remember { mutableStateOf(false) }
    var userManuallyPickedType by remember(editingComponent) { mutableStateOf(isEditing) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(aiEstimateState) {
        if (aiEstimateState is AiEstimateUiState.Success) {
            val detected = aiEstimateState.estimate.detectedComponentType
            if (!isEditing && !userManuallyPickedType && detected != null && detected != selectedType) {
                selectedType = detected
            }
            lifespanText = aiEstimateState.estimate.estimatedKm.toString()
            userEditedLifespanManually = false
            errorMsg = null
        }
    }

    AppFormBottomSheet(
        onDismiss = {
            onClearAiEstimate()
            onDismiss()
        }
    ) {
            Text(
                text = if (isEditing) "Editar componente" else "Novo componente",
                style = MaterialTheme.typography.titleLarge,
                color = Slate900
            )

            if (!errorMsg.isNullOrBlank()) {
                Text(text = errorMsg!!, color = CriticalRed, style = MaterialTheme.typography.bodySmall)
            }

            ExposedDropdownMenuBox(
                expanded = typeExpanded,
                onExpandedChange = { typeExpanded = it }
            ) {
                OutlinedTextField(
                    value = selectedType.label,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Tipo *") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = typeExpanded,
                    onDismissRequest = { typeExpanded = false }
                ) {
                    ComponentType.entries.forEach { t ->
                        val baseForBike = ComponentLifespanDefaults.suggestedLifespanKm(
                            componentType = t,
                            bikeType = bike.bikeType,
                            usageProfile = UsageProfile.STANDARD,
                            bikeWeightKg = bike.weight,
                            riderWeightKg = validRiderWeight
                        )
                        DropdownMenuItem(
                            text = { Text("${t.label} (~${Formatters.formatKm(baseForBike)})") },
                            onClick = {
                                selectedType = t
                                userManuallyPickedType = true
                                if (!isEditing) {
                                    userEditedLifespanManually = false
                                    lifespanText = ComponentLifespanDefaults
                                        .suggestedLifespanKm(
                                            componentType = t,
                                            bikeType = bike.bikeType,
                                            usageProfile = selectedProfile,
                                            bikeWeightKg = bike.weight,
                                            riderWeightKg = validRiderWeight
                                        )
                                        .toInt()
                                        .toString()
                                }
                                onClearAiEstimate()
                                typeExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = customName,
                onValueChange = { newValue ->
                    customName = newValue
                    if (!isEditing && !userManuallyPickedType) {
                        val inferred = ComponentLifespanDefaults.inferComponentTypeFromName(newValue)
                        if (inferred != null && inferred != selectedType) {
                            selectedType = inferred
                            userEditedLifespanManually = false
                            lifespanText = ComponentLifespanDefaults
                                .suggestedLifespanKm(
                                    componentType = inferred,
                                    bikeType = bike.bikeType,
                                    usageProfile = selectedProfile,
                                    bikeWeightKg = bike.weight,
                                    riderWeightKg = validRiderWeight
                                )
                                .toInt()
                                .toString()
                            onClearAiEstimate()
                        }
                    }
                },
                label = { Text("Modelo / Nome da peça") },
                placeholder = { Text("Ex: Cassete Tourney, Corrente GRX, Pneu Pirelli") },
                supportingText = {
                    Text("Opcional — informar marca ou modelo ajuda a IA a estimar com precisão")
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("component_name_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Quanto esta peça já rodou?",
                    style = MaterialTheme.typography.labelLarge,
                    color = Slate700
                )

                val parsedUsedKm = alreadyUsedKmText.trim().replace(',', '.').toDoubleOrNull()
                if (bike.totalKm > 0.0) {
                    val isSameAsBike = parsedUsedKm != null && abs(parsedUsedKm - bike.totalKm) <= 1.0
                    val isBrandNew = parsedUsedKm != null && parsedUsedKm == 0.0
                    val isCustomUsage = !isSameAsBike && !isBrandNew

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = isSameAsBike,
                            onClick = {
                                alreadyUsedKmText = bike.totalKm.roundToInt().toString()
                                errorMsg = null
                            },
                            label = { Text("Mesma da bike (${Formatters.formatKm(bike.totalKm)})") },
                            leadingIcon = if (isSameAsBike) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CriaCream,
                                selectedLabelColor = CriaPurple,
                                selectedLeadingIconColor = CriaPurple
                            ),
                            modifier = Modifier.testTag("usage_preset_same_as_bike")
                        )

                        FilterChip(
                            selected = isBrandNew,
                            onClick = {
                                alreadyUsedKmText = "0"
                                errorMsg = null
                            },
                            label = { Text("Peça nova (0 km)") },
                            leadingIcon = if (isBrandNew) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CriaCream,
                                selectedLabelColor = CriaPurple,
                                selectedLeadingIconColor = CriaPurple
                            ),
                            modifier = Modifier.testTag("usage_preset_brand_new")
                        )

                        FilterChip(
                            selected = isCustomUsage,
                            onClick = {
                                if (isSameAsBike || isBrandNew) {
                                    alreadyUsedKmText = ""
                                }
                                errorMsg = null
                            },
                            label = { Text("Já usada") },
                            leadingIcon = if (isCustomUsage) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CriaCream,
                                selectedLabelColor = CriaPurple,
                                selectedLeadingIconColor = CriaPurple
                            ),
                            modifier = Modifier.testTag("usage_preset_custom")
                        )
                    }
                }

                OutlinedTextField(
                    value = alreadyUsedKmText,
                    onValueChange = {
                        alreadyUsedKmText = it
                        errorMsg = null
                    },
                    label = { Text("KM já rodados na peça") },
                    placeholder = { Text("Ex: 300") },
                    supportingText = {
                        val supportText = when {
                            bike.totalKm <= 0.0 ->
                                "A bike está com 0 km; o desgaste começa a contar a partir das próximas pedaladas."
                            parsedUsedKm == null ->
                                "Informe quantos km a peça já rodou (de 0 até ${Formatters.formatKm(bike.totalKm)})."
                            parsedUsedKm > bike.totalKm + 1.0 ->
                                "Não pode ultrapassar o odômetro atual da bike (${Formatters.formatKm(bike.totalKm)})."
                            parsedUsedKm == 0.0 ->
                                "Peça zerada — começa a contar a partir dos ${Formatters.formatKm(bike.totalKm)} atuais da bike."
                            abs(parsedUsedKm - bike.totalKm) <= 1.0 ->
                                "Deduzido que esta peça rodou todos os ${Formatters.formatKm(bike.totalKm)} com a bike."
                            else -> {
                                val installOdo = max(0.0, bike.totalKm - parsedUsedKm)
                                "Já tem ${Formatters.formatKm(parsedUsedKm)} de uso (colocada aos ${Formatters.formatKm(installOdo)} da bike)."
                            }
                        }
                        Text(supportText)
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("component_used_km_input")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Perfil de uso (${bike.bikeType.label})",
                    style = MaterialTheme.typography.labelLarge,
                    color = Slate700
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    UsageProfile.entries.forEach { profile ->
                        val selected = selectedProfile == profile
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedProfile = profile
                                userEditedLifespanManually = false
                                lifespanText = ComponentLifespanDefaults
                                    .suggestedLifespanKm(
                                        componentType = selectedType,
                                        bikeType = bike.bikeType,
                                        usageProfile = profile,
                                        bikeWeightKg = bike.weight,
                                        riderWeightKg = validRiderWeight
                                    )
                                    .toInt()
                                    .toString()
                                onClearAiEstimate()
                            },
                            label = {
                                Text(
                                    text = if (profile == UsageProfile.STANDARD) {
                                        profile.label
                                    } else {
                                        "${profile.label} (${profile.badgeText})"
                                    }
                                )
                            },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CriaCream,
                                selectedLabelColor = CriaPurple,
                                selectedLeadingIconColor = CriaPurple
                            ),
                            modifier = Modifier.testTag("usage_profile_${profile.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = selectedProfile.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500
                )
            }

            if (isWeightSensitive) {
                OutlinedTextField(
                    value = riderWeightText,
                    onValueChange = { next ->
                        riderWeightText = next
                        errorMsg = null
                        val parsed = next.trim().replace(',', '.').toDoubleOrNull()
                        val valid = parsed?.takeIf { it in 30.0..200.0 }
                        if (!isEditing && !userEditedLifespanManually && (next.isBlank() || valid != null)) {
                            lifespanText = ComponentLifespanDefaults
                                .suggestedLifespanKm(
                                    componentType = selectedType,
                                    bikeType = bike.bikeType,
                                    usageProfile = selectedProfile,
                                    bikeWeightKg = bike.weight,
                                    riderWeightKg = valid
                                )
                                .toInt()
                                .toString()
                            onClearAiEstimate()
                        }
                    },
                    label = { Text("Seu peso (kg) — opcional") },
                    placeholder = { Text("Ex: 75") },
                    supportingText = {
                        val effectiveBikeKg = bike.weight?.takeIf { it in 4.0..35.0 }
                            ?: ComponentLifespanDefaults.defaultBikeWeightKg(bike.bikeType)
                        val supportText = when {
                            riderWeightText.isNotBlank() && validRiderWeight == null ->
                                "Informe um peso entre 30 e 200 kg (ou deixe em branco)."
                            validRiderWeight != null -> {
                                val mult = ComponentLifespanDefaults.weightMultiplier(
                                    componentType = selectedType,
                                    bikeType = bike.bikeType,
                                    bikeWeightKg = bike.weight,
                                    riderWeightKg = validRiderWeight
                                )
                                val deltaPct = ((mult - 1.0) * 100.0).roundToInt()
                                val sign = if (deltaPct >= 0) "+$deltaPct%" else "$deltaPct%"
                                val totalMass = (validRiderWeight + effectiveBikeKg).roundToInt()
                                "Massa total ~${totalMass} kg (${sign} na vida útil estimada de ${selectedType.label.lowercase()})."
                            }
                            else ->
                                "Opcional — ajusta o desgaste de freios e pneus pelo peso total."
                        }
                        Text(supportText)
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("component_rider_weight_input")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = lifespanText,
                    onValueChange = {
                        lifespanText = it
                        userEditedLifespanManually = true
                        errorMsg = null
                    },
                    label = { Text("Vida útil estimada (km) *") },
                    supportingText = {
                        val baseline = ComponentLifespanDefaults.suggestedLifespanKm(
                            componentType = selectedType,
                            bikeType = bike.bikeType,
                            usageProfile = selectedProfile,
                            bikeWeightKg = bike.weight,
                            riderWeightKg = validRiderWeight
                        )
                        val weightSuffix = if (isWeightSensitive && validRiderWeight != null) {
                            " · ${validRiderWeight.toInt()} kg"
                        } else {
                            ""
                        }
                        Text("Base ${bike.bikeType.label} (${selectedProfile.label}$weightSuffix): ${Formatters.formatKm(baseline)}")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("component_lifespan_input")
                )

                val isAiLoading = aiEstimateState is AiEstimateUiState.Loading
                OutlinedButton(
                    onClick = {
                        if (isWeightSensitive && riderWeightText.isNotBlank() && validRiderWeight == null) {
                            errorMsg = "Informe um peso válido entre 30 e 200 kg ou deixe em branco."
                            return@OutlinedButton
                        }
                        if (isWeightSensitive && validRiderWeight != savedRiderWeightKg) {
                            onSaveRiderWeight(validRiderWeight)
                        }
                        onEstimateWithAi(selectedType, customName, selectedProfile, validRiderWeight ?: savedRiderWeightKg)
                    },
                    enabled = !isAiLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("estimate_lifespan_ai_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CriaPurple.copy(alpha = 0.45f))
                ) {
                    if (isAiLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = CriaPurple
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Estimando com IA...", color = CriaPurple, fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = CriaPurple,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Estimar com IA", color = CriaPurple, fontWeight = FontWeight.SemiBold)
                    }
                }

                when (aiEstimateState) {
                    is AiEstimateUiState.Success -> {
                        val estimate = aiEstimateState.estimate
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Slate50),
                            border = BorderStroke(1.dp, CriaPurple.copy(alpha = 0.25f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Sugestão IA: ${Formatters.formatKm(estimate.estimatedKm.toDouble())}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = CriaPurple
                                    )
                                    Text(
                                        text = "Faixa: ${Formatters.formatNumber(estimate.minKm.toDouble())} – ${Formatters.formatKm(estimate.maxKm.toDouble())}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Slate500
                                    )
                                }
                                Text(
                                    text = estimate.reasonPtBr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Slate700
                                )
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.TipsAndUpdates,
                                        contentDescription = null,
                                        tint = CriaPurple,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = estimate.careTipPtBr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate500
                                    )
                                }
                                if (lifespanText.trim().toIntOrNull() != estimate.estimatedKm) {
                                    TextButton(
                                        onClick = { lifespanText = estimate.estimatedKm.toString() },
                                        modifier = Modifier.testTag("apply_ai_estimate_button")
                                    ) {
                                        Text(
                                            text = "Reaplicar ${Formatters.formatKm(estimate.estimatedKm.toDouble())}",
                                            color = CriaPurple,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    is AiEstimateUiState.Error -> {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = CriticalRed50),
                            border = BorderStroke(1.dp, CriticalRed.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = aiEstimateState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CriticalRed
                                )
                                TextButton(
                                    onClick = {
                                        onEstimateWithAi(
                                            selectedType,
                                            customName,
                                            selectedProfile,
                                            validRiderWeight ?: savedRiderWeightKg
                                        )
                                    }
                                ) {
                                    Text("Tentar novamente", color = CriticalRed, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    else -> Unit
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Observações") },
                placeholder = { Text("Notas sobre o componente...") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onClearAiEstimate()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Slate200)
                ) {
                    Text("Cancelar", color = Slate500)
                }
                Button(
                    onClick = {
                        val parsedUsedKm = alreadyUsedKmText.trim().replace(',', '.').toDoubleOrNull()
                        val parsedLifespan = lifespanText.trim().replace(',', '.').toDoubleOrNull()
                        if (isWeightSensitive && riderWeightText.isNotBlank() && validRiderWeight == null) {
                            errorMsg = "Informe um peso válido entre 30 e 200 kg ou deixe em branco."
                            return@Button
                        }
                        if (parsedUsedKm == null || parsedUsedKm < 0.0 || parsedLifespan == null || parsedLifespan <= 0.0) {
                            errorMsg = "Informe uma quilometragem válida e vida útil maior que 0."
                            return@Button
                        }
                        if (parsedUsedKm > bike.totalKm + 1.0) {
                            errorMsg = "Os km já rodados na peça não podem ser maiores que o odômetro atual da bike (${Formatters.formatKm(bike.totalKm)})."
                            return@Button
                        }
                        if (isWeightSensitive && validRiderWeight != savedRiderWeightKg) {
                            onSaveRiderWeight(validRiderWeight)
                        }
                        val kmInstall = if (abs(parsedUsedKm - bike.totalKm) <= 1.0) {
                            0.0
                        } else {
                            max(0.0, bike.totalKm - parsedUsedKm)
                        }
                        onClearAiEstimate()
                        onSave(
                            selectedType,
                            customName.trim().takeIf { it.isNotEmpty() },
                            installDate,
                            kmInstall,
                            parsedLifespan,
                            null,
                            notes.trim().takeIf { it.isNotEmpty() }
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_component_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                ) {
                    Text(
                        text = if (isEditing) "Salvar" else "Adicionar",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
    }
}
