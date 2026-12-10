package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OilBarrel
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.Bike
import com.example.domain.BikeCareCalculations
import com.example.domain.BikeComponent
import com.example.domain.Formatters
import com.example.notifications.BikeLubeState
import com.example.strava.StravaSession
import com.example.ui.UiState
import com.example.ui.components.ComponentProgressCard
import com.example.ui.components.HealthRing
import com.example.ui.theme.CriaGold
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.StravaOrange
import com.example.ui.theme.StravaOrange50
import com.example.ui.theme.StravaOrange700
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmber50
import com.example.ui.theme.WarningAmber700
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    bikesState: UiState<List<Bike>>,
    componentsState: UiState<List<BikeComponent>>,
    bikeLubeStates: Map<String, BikeLubeState>,
    lubeIntervalKm: Int,
    selectedBikeId: String?,
    stravaSession: StravaSession,
    isStravaConfigured: Boolean,
    isStravaBusy: Boolean,
    hasNotificationPermission: Boolean,
    onSelectBike: (String) -> Unit,
    onAddFirstBike: () -> Unit,
    onManageBike: (String) -> Unit,
    onMarkBikeLubed: (Bike) -> Unit,
    onStravaClicked: () -> Unit,
    onStravaQuickSyncClicked: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onRetrySync: () -> Unit = {},
    onSignOut: () -> Unit
) {
    var showSignOutConfirm by remember { mutableStateOf(false) }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            containerColor = Color.White,
            title = { Text("Sair da conta?", color = Slate900) },
            text = { Text("Você precisará entrar novamente com sua conta Google para acessar suas bikes.", color = Slate500) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = CriticalRed)
                ) {
                    Text("Sair", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text("Cancelar", color = Slate500)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate50),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(42.dp),
                        shape = CircleShape,
                        border = BorderStroke(1.5.dp, Emerald600.copy(alpha = 0.25f))
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.bikecare_icon_fg),
                            contentDescription = "Logo BikeCare",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column {
                        Text(
                            text = "BIKECARE",
                            style = MaterialTheme.typography.labelSmall,
                            color = Slate400,
                            letterSpacing = 1.5.sp
                        )
                        Text(
                            text = "Olá! 👋",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Slate900
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenNotificationSettings,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("notification_settings_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (hasNotificationPermission) {
                                    Icons.Outlined.Notifications
                                } else {
                                    Icons.Filled.Notifications
                                },
                                contentDescription = "Configurar notificações",
                                tint = if (hasNotificationPermission) Slate500 else WarningAmber700
                            )
                            if (!hasNotificationPermission) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(WarningAmber)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { showSignOutConfirm = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sair da conta",
                            tint = Slate500
                        )
                    }
                }
            }
        }

        when (bikesState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Emerald600)
                    }
                }
            }

            is UiState.Error -> {
                item {
                    ErrorBannerCard(
                        message = bikesState.message,
                        onRetry = onRetrySync
                    )
                }
            }

            is UiState.Success -> {
                val bikes = bikesState.data
                val linkedBikesCount = bikes.count { !it.stravaGearId.isNullOrBlank() }
                if (bikes.isEmpty()) {
                    item {
                        EmptyHomeCard(onAddFirstBike = onAddFirstBike)
                    }
                    item {
                        StravaIntegrationCard(
                            session = stravaSession,
                            isConfigured = isStravaConfigured,
                            isBusy = isStravaBusy,
                            linkedBikesCount = 0,
                            onCardClick = onStravaClicked,
                            onQuickSyncClick = onStravaQuickSyncClicked
                        )
                    }
                } else {
                    val activeBike = bikes.firstOrNull { it.id == selectedBikeId } ?: bikes.first()
                    val allComponents = (componentsState as? UiState.Success)?.data ?: emptyList()
                    val bikeComponents = allComponents.filter { it.bikeId == activeBike.id }
                    val bikeHealth = BikeCareCalculations.bikeHealthPercent(activeBike.totalKm, bikeComponents)
                    val alertComponents = bikeComponents
                        .filter {
                            BikeCareCalculations.componentHealthPercent(activeBike.totalKm, it) <= BikeCareCalculations.WARNING_THRESHOLD_PERCENT
                        }
                        .sortedBy { BikeCareCalculations.componentHealthPercent(activeBike.totalKm, it) }

                    // 1. Strava integration card
                    item {
                        StravaIntegrationCard(
                            session = stravaSession,
                            isConfigured = isStravaConfigured,
                            isBusy = isStravaBusy,
                            linkedBikesCount = linkedBikesCount,
                            onCardClick = onStravaClicked,
                            onQuickSyncClick = onStravaQuickSyncClicked
                        )
                    }

                    // 2. Bike selector (if 2+ bikes)
                    if (bikes.size > 1) {
                        item {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(bikes, key = { it.id }) { bike ->
                                    val selected = bike.id == activeBike.id
                                    Surface(
                                        shape = CircleShape,
                                        color = if (selected) Emerald600 else Slate100,
                                        modifier = Modifier
                                            .height(40.dp)
                                            .clickable { onSelectBike(bike.id) }
                                            .testTag("home_bike_chip_${bike.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(if (selected) Emerald500 else Slate700),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (!bike.photoUrl.isNullOrBlank()) {
                                                    AsyncImage(
                                                        model = bike.photoUrl,
                                                        contentDescription = null,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Filled.DirectionsBike,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = bike.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) Color.White else Slate700,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Dark Hero Health Card
                    item {
                        HeroHealthCard(
                            bike = activeBike,
                            bikeHealth = bikeHealth,
                            componentCount = bikeComponents.size,
                            onClick = { onManageBike(activeBike.id) }
                        )
                    }

                    // 4. Alert card if any component <= 20% remaining health
                    if (alertComponents.isNotEmpty()) {
                        item {
                            AttentionAlertCard(
                                bikeTotalKm = activeBike.totalKm,
                                alertComponents = alertComponents,
                                onClick = { onManageBike(activeBike.id) }
                            )
                        }
                    }

                    // 4b. Lube / post-rain alert banner when due
                    val activeLubeState = bikeLubeStates[activeBike.id]
                    val kmSinceLube = activeLubeState?.lastLubeKm?.let {
                        (activeBike.totalKm - it).coerceAtLeast(0.0)
                    }
                    val needsPostRain = activeLubeState?.needsPostRainClean == true
                    val lubeDue = kmSinceLube != null && kmSinceLube >= lubeIntervalKm
                    if (needsPostRain || lubeDue) {
                        item {
                            LubeAlertBannerCard(
                                needsPostRain = needsPostRain,
                                kmSinceLube = kmSinceLube ?: 0.0,
                                lubeIntervalKm = lubeIntervalKm,
                                onCardClick = { onManageBike(activeBike.id) },
                                onMarkLubed = { onMarkBikeLubed(activeBike) }
                            )
                        }
                    }

                    // 5. Components section header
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
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onManageBike(activeBike.id) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("manage_components_link"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Gerenciar",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Emerald600
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = Emerald600,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (componentsState is UiState.Error) {
                        item {
                            ErrorBannerCard(message = componentsState.message)
                        }
                    } else if (bikeComponents.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onManageBike(activeBike.id) },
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
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Adicione componentes para calcular a saúde",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Slate500,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(bikeComponents, key = { it.id }) { component ->
                            ComponentProgressCard(
                                component = component,
                                bikeTotalKm = activeBike.totalKm
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHomeCard(onAddFirstBike: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Slate100)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(CriaGold),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.DirectionsBike,
                    contentDescription = null,
                    tint = Emerald600,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Bem-vindo ao BikeCare",
                style = MaterialTheme.typography.titleLarge,
                color = Slate900,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Cadastre sua primeira bicicleta para acompanhar a saúde dos componentes e manutenções.",
                style = MaterialTheme.typography.bodyMedium,
                color = Slate500,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onAddFirstBike,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_add_bike_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Adicionar bicicleta", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun StravaIntegrationCard(
    session: StravaSession,
    isConfigured: Boolean,
    isBusy: Boolean,
    linkedBikesCount: Int,
    onCardClick: () -> Unit,
    onQuickSyncClick: () -> Unit
) {
    val isConnected = isConfigured && session.isConnected
    val containerColor = if (isConnected) Color.White else StravaOrange50
    val borderColor = if (isConnected) Emerald600.copy(alpha = 0.25f) else StravaOrange.copy(alpha = 0.2f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isBusy, onClick = onCardClick)
            .testTag("strava_integration_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StravaOrange),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.DirectionsRun,
                    contentDescription = "Strava",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isConnected -> session.athleteName.ifBlank { "Atleta conectado" }
                        else -> "Sincronizar quilometragem"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = Slate900,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when {
                    !isConfigured -> "Configure suas credenciais no painel Secrets"
                    isBusy && !isConnected -> "Aguardando autorização no navegador..."
                    isConnected -> {
                        val lastSync = if (session.lastSyncEpochMs > 0L) {
                            val sdf = SimpleDateFormat("dd/MM HH:mm", Locale("pt", "BR"))
                            " • ${sdf.format(Date(session.lastSyncEpochMs))}"
                        } else {
                            ""
                        }
                        "Powered by Strava • $linkedBikesCount bike(s)$lastSync"
                    }
                    else -> "Importe suas bikes e km • Powered by Strava"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (isBusy) {
                CircularProgressIndicator(
                    color = StravaOrange,
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .size(24.dp)
                        .padding(2.dp)
                )
            } else if (isConnected) {
                Surface(
                    shape = CircleShape,
                    color = Emerald600.copy(alpha = 0.14f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onQuickSyncClick)
                        .testTag("strava_quick_sync_button")
                ) {
                    Text(
                        text = "Sincronizar",
                        style = MaterialTheme.typography.labelSmall,
                        color = Emerald700,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = StravaOrange
                ) {
                    Text(
                        text = if (isConfigured) "Connect with Strava" else "Configurar",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroHealthCard(
    bike: Bike,
    bikeHealth: Int,
    componentCount: Int,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(Slate900, Slate800)))
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Saúde da Bike",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = bike.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = CriaGold,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    HealthRing(
                        percent = bikeHealth,
                        size = 130.dp,
                        strokeWidth = 10.dp,
                        label = "Geral"
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HeroMetricItem(
                            label = "Quilometragem",
                            value = Formatters.formatKm(bike.totalKm)
                        )
                        HeroMetricItem(
                            label = "Componentes",
                            value = "$componentCount ativos"
                        )
                        HeroMetricItem(
                            label = "Tipo",
                            value = bike.bikeType.label
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricItem(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Slate400
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun AttentionAlertCard(
    bikeTotalKm: Double,
    alertComponents: List<BikeComponent>,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = WarningAmber50),
        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = "Atenção necessária",
                    tint = WarningAmber700,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Atenção necessária",
                    style = MaterialTheme.typography.titleMedium,
                    color = WarningAmber700
                )
            }
            alertComponents.forEach { comp ->
                val health = BikeCareCalculations.componentHealthPercent(bikeTotalKm, comp)
                val isCritical = health <= BikeCareCalculations.CRITICAL_THRESHOLD_PERCENT
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = comp.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Slate900
                    )
                    Text(
                        text = "$health%",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isCritical) CriticalRed else WarningAmber700
                    )
                }
            }
        }
    }
}

@Composable
private fun LubeAlertBannerCard(
    needsPostRain: Boolean,
    kmSinceLube: Double,
    lubeIntervalKm: Int,
    onCardClick: () -> Unit,
    onMarkLubed: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick)
            .testTag("home_lube_alert_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = WarningAmber50),
        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(WarningAmber.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (needsPostRain) Icons.Filled.WaterDrop else Icons.Filled.OilBarrel,
                    contentDescription = null,
                    tint = WarningAmber700,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (needsPostRain) "Limpeza pós-chuva pendente" else "Hora de lubrificar a corrente",
                    style = MaterialTheme.typography.titleSmall,
                    color = WarningAmber700,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (needsPostRain) {
                        "Limpe, seque e lubrifique após o pedal na chuva."
                    } else {
                        "${Formatters.formatKm(kmSinceLube)} rodados (meta: $lubeIntervalKm km)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate700
                )
            }
            Button(
                onClick = onMarkLubed,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("home_mark_lubed_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Lubrifiquei", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun ErrorBannerCard(
    message: String,
    onRetry: (() -> Unit)? = null
) {
    val isPermissionError = message.contains("PERMISSION_DENIED", ignoreCase = true) ||
        message.contains("insufficient permissions", ignoreCase = true)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CriticalRed.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isPermissionError) {
                    "Não foi possível acessar seus dados na nuvem ($message)."
                } else {
                    message
                },
                color = CriticalRed,
                style = MaterialTheme.typography.bodyMedium
            )
            if (isPermissionError) {
                Text(
                    text = "Toque em \"Tentar novamente\" para renovar seu login ou tente sair e entrar novamente.",
                    color = Slate500,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (onRetry != null) {
                TextButton(
                    onClick = onRetry,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("error_retry_button")
                ) {
                    Text(
                        text = "Tentar novamente",
                        color = Emerald600,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
