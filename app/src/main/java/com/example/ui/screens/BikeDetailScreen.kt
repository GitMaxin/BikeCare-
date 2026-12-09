package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OilBarrel
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.Bike
import com.example.domain.BikeCareCalculations
import com.example.domain.BikeComponent
import com.example.domain.Formatters
import com.example.notifications.BikeLubeState
import com.example.ui.UiState
import com.example.ui.components.ComponentProgressCard
import com.example.ui.components.DeleteConfirmationDialog
import com.example.ui.components.HealthRing
import com.example.ui.components.ReplaceComponentDialog
import com.example.ui.theme.CriaGold
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate300
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.StravaOrange700
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmber50
import com.example.ui.theme.WarningAmber700

@Composable
fun BikeDetailScreen(
    bikeId: String,
    bikesState: UiState<List<Bike>>,
    componentsState: UiState<List<BikeComponent>>,
    lubeState: BikeLubeState?,
    lubeIntervalKm: Int,
    onBack: () -> Unit,
    onEditBike: (Bike) -> Unit,
    onSaveMileage: (String, Double) -> Unit,
    onMarkBikeLubed: (Bike) -> Unit,
    onTogglePostRainClean: (Bike, Boolean) -> Unit,
    onAddComponent: (Bike) -> Unit,
    onEditComponent: (Bike, BikeComponent) -> Unit,
    onReplaceComponent: (Bike, BikeComponent, Double?) -> Unit,
    onDeleteComponent: (BikeComponent) -> Unit,
    onOpenMaintenanceHistory: (String) -> Unit
) {
    val bikes = (bikesState as? UiState.Success)?.data ?: emptyList()
    val bike = bikes.firstOrNull { it.id == bikeId }
    val allComponents = (componentsState as? UiState.Success)?.data ?: emptyList()

    var componentPendingDelete by remember { mutableStateOf<BikeComponent?>(null) }
    var componentPendingReplace by remember { mutableStateOf<BikeComponent?>(null) }

    if (componentPendingDelete != null) {
        val target = componentPendingDelete!!
        DeleteConfirmationDialog(
            title = "Excluir ${target.displayName}?",
            onConfirm = {
                componentPendingDelete = null
                onDeleteComponent(target)
            },
            onDismiss = { componentPendingDelete = null }
        )
    }

    if (componentPendingReplace != null && bike != null) {
        val target = componentPendingReplace!!
        ReplaceComponentDialog(
            component = target,
            bikeTotalKm = bike.totalKm,
            onConfirm = { calibratedKm ->
                componentPendingReplace = null
                onReplaceComponent(bike, target, calibratedKm)
            },
            onDismiss = { componentPendingReplace = null }
        )
    }

    if (bikesState is UiState.Success && bike == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Slate50)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Bicicleta não encontrada",
                    style = MaterialTheme.typography.titleLarge,
                    color = Slate900
                )
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(onClick = onBack) {
                    Text("Voltar para bikes", color = Emerald600)
                }
            }
        }
        return
    }

    if (bike == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Slate50),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.material3.CircularProgressIndicator(color = Emerald600)
        }
        return
    }

    // Sort components ascending by health (worst first!) per spec
    val bikeComponents = remember(allComponents, bike.id, bike.totalKm) {
        allComponents
            .filter { it.bikeId == bike.id }
            .sortedBy { BikeCareCalculations.componentHealthPercent(bike.totalKm, it) }
    }
    val bikeHealth = BikeCareCalculations.bikeHealthPercent(bike.totalKm, bikeComponents)

    var isEditingMileage by remember(bike.id) { mutableStateOf(false) }
    var mileageInput by remember(bike.totalKm) { mutableStateOf(bike.totalKm.toInt().toString()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate50),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Back button
        item {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onBack)
                    .padding(vertical = 6.dp, horizontal = 4.dp)
                    .testTag("bike_detail_back"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Voltar para Bikes",
                    tint = Emerald600,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Bikes",
                    style = MaterialTheme.typography.titleMedium,
                    color = Emerald600
                )
            }
        }

        // Dark Bike Header Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Slate900, Slate800)))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .background(Slate700),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!bike.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = bike.photoUrl,
                                contentDescription = bike.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.DirectionsBike,
                                contentDescription = null,
                                tint = Slate300,
                                modifier = Modifier.size(56.dp)
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp),
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f)
                        ) {
                            IconButton(
                                onClick = { onEditBike(bike) },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("detail_edit_bike_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Editar bicicleta",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = bike.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        val brandModel = listOfNotNull(
                            bike.brand?.takeIf { it.isNotBlank() },
                            bike.model?.takeIf { it.isNotBlank() }
                        ).joinToString(" · ").ifEmpty { "Sem marca" }

                        Text(
                            text = brandModel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Slate400
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = CriaGold.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = bike.bikeType.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CriaGold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (bike.year != null) {
                                Text(
                                    text = bike.year.toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Slate300
                                )
                            }
                            if (bike.weight != null) {
                                Text(
                                    text = "${bike.weight} kg",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Slate300
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2-card Grid: Mileage + HealthRing
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1.35f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Slate100)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Quilometragem",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500
                            )
                            if (!isEditingMileage) {
                                IconButton(
                                    onClick = {
                                        mileageInput = bike.totalKm.toInt().toString()
                                        isEditingMileage = true
                                    },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("edit_mileage_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "Editar quilometragem",
                                        tint = Emerald600,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        if (isEditingMileage) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                OutlinedTextField(
                                    value = mileageInput,
                                    onValueChange = { mileageInput = it },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Emerald600,
                                        unfocusedBorderColor = Emerald500
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("inline_mileage_input")
                                )
                                IconButton(
                                    onClick = {
                                        val parsed = mileageInput.trim().replace(',', '.').toDoubleOrNull()
                                        if (parsed != null && parsed >= 0.0) {
                                            onSaveMileage(bike.id, parsed)
                                        }
                                        isEditingMileage = false
                                    },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("save_inline_mileage_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Salvar quilometragem",
                                        tint = Emerald600
                                    )
                                }
                                IconButton(
                                    onClick = { isEditingMileage = false },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Cancelar edição",
                                        tint = Slate400
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = Formatters.formatKm(bike.totalKm),
                                style = MaterialTheme.typography.titleLarge,
                                color = Slate900,
                                fontWeight = FontWeight.Bold
                            )
                            if (!bike.stravaGearId.isNullOrBlank()) {
                                val uriHandler = LocalUriHandler.current
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Powered by Strava",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Slate500
                                    )
                                    Text(
                                        text = "View on Strava",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StravaOrange700,
                                        fontWeight = FontWeight.Bold,
                                        textDecoration = TextDecoration.Underline,
                                        modifier = Modifier.clickable {
                                            runCatching { uriHandler.openUri("https://www.strava.com/settings/gear") }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.weight(0.95f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, Slate100)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        HealthRing(
                            percent = bikeHealth,
                            size = 80.dp,
                            strokeWidth = 7.dp,
                            trackColor = Slate100,
                            textColor = Slate900
                        )
                    }
                }
            }
        }

        // Lube & Post-Rain Care Card
        item {
            LubeAndCareCard(
                bike = bike,
                lubeState = lubeState,
                lubeIntervalKm = lubeIntervalKm,
                onMarkLubed = { onMarkBikeLubed(bike) },
                onTogglePostRain = { needsClean -> onTogglePostRainClean(bike, needsClean) }
            )
        }

        // Components section header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Componentes",
                    style = MaterialTheme.typography.titleMedium,
                    color = Slate900
                )
                Button(
                    onClick = { onAddComponent(bike) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("add_component_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Adicionar", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (bikeComponents.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Slate100)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Nenhum componente cadastrado",
                            style = MaterialTheme.typography.titleMedium,
                            color = Slate900,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(onClick = { onAddComponent(bike) }) {
                            Text("Adicionar primeiro componente", color = Emerald600, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else {
            items(bikeComponents, key = { it.id }) { component ->
                ComponentProgressCard(
                    component = component,
                    bikeTotalKm = bike.totalKm,
                    showInstallDate = false,
                    showActions = true,
                    onReplace = { componentPendingReplace = component },
                    onEdit = { onEditComponent(bike, component) },
                    onDelete = { componentPendingDelete = component }
                )
            }
        }

        // Maintenance History Link Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenMaintenanceHistory(bike.id) }
                    .testTag("detail_maintenance_history_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Slate100)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Emerald50),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Build,
                            contentDescription = null,
                            tint = Emerald700,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Histórico de manutenção",
                        style = MaterialTheme.typography.titleMedium,
                        color = Slate900,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = Slate400
                    )
                }
            }
        }
    }
}

@Composable
private fun LubeAndCareCard(
    bike: Bike,
    lubeState: BikeLubeState?,
    lubeIntervalKm: Int,
    onMarkLubed: () -> Unit,
    onTogglePostRain: (Boolean) -> Unit
) {
    val lastLubeKm = lubeState?.lastLubeKm
    val kmSinceLube = lastLubeKm?.let { (bike.totalKm - it).coerceAtLeast(0.0) }
    val needsPostRain = lubeState?.needsPostRainClean == true
    val isDueByKm = kmSinceLube != null && kmSinceLube >= lubeIntervalKm
    val needsAttention = needsPostRain || isDueByKm

    val progress = if (kmSinceLube != null && lubeIntervalKm > 0) {
        (kmSinceLube / lubeIntervalKm.toDouble()).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("detail_lube_care_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (needsAttention) WarningAmber50 else Color.White
        ),
        border = BorderStroke(
            1.dp,
            if (needsAttention) WarningAmber.copy(alpha = 0.4f) else Slate100
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (needsAttention) WarningAmber.copy(alpha = 0.18f) else Emerald50),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (needsPostRain) Icons.Filled.WaterDrop else Icons.Filled.OilBarrel,
                            contentDescription = null,
                            tint = if (needsAttention) WarningAmber700 else Emerald700,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "Lubrificação e pós-chuva",
                        style = MaterialTheme.typography.titleMedium,
                        color = Slate900
                    )
                }

                val pillText = when {
                    needsPostRain -> "Pós-chuva"
                    isDueByKm -> "Lubrificar"
                    kmSinceLube != null -> "Em dia"
                    else -> "Novo"
                }
                Surface(
                    shape = CircleShape,
                    color = if (needsAttention) WarningAmber.copy(alpha = 0.2f) else Emerald50
                ) {
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (needsAttention) WarningAmber700 else Emerald700,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val mainSubtitle = when {
                    needsPostRain ->
                        "Pedal na chuva registrado — limpe, seque e lubrifique a transmissão."
                    kmSinceLube != null ->
                        "Rodou ${Formatters.formatKm(kmSinceLube)} de $lubeIntervalKm km desde a última lubrificação."
                    else ->
                        "Toque em \"Lubrifiquei\" após passar cera ou óleo para contar os próximos $lubeIntervalKm km."
                }
                Text(
                    text = mainSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate700
                )
                if (!lubeState?.lastLubeDate.isNullOrBlank()) {
                    Text(
                        text = "Última lubrificação: ${Formatters.formatDatePtBr(lubeState?.lastLubeDate.orEmpty())}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Slate500
                    )
                }
            }

            if (kmSinceLube != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = if (needsAttention) WarningAmber700 else Emerald600,
                    trackColor = if (needsAttention) WarningAmber.copy(alpha = 0.2f) else Slate100
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onMarkLubed,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_mark_lubed_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Lubrifiquei", fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = { onTogglePostRain(!needsPostRain) },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (needsPostRain) WarningAmber700 else Slate200
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("detail_post_rain_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.WaterDrop,
                        contentDescription = null,
                        tint = if (needsPostRain) WarningAmber700 else Slate500,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (needsPostRain) "Limpeza feita" else "Peguei chuva",
                        color = if (needsPostRain) WarningAmber700 else Slate700,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}
