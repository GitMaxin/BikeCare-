package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OilBarrel
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.notifications.BikeCareNotifier
import com.example.notifications.NotificationPreferences
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmber50
import com.example.ui.theme.WarningAmber700

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationSettingsSheet(
    preferences: NotificationPreferences,
    isStravaConnected: Boolean,
    sealantCount: Int,
    onToggleWearAlerts: (Boolean) -> Unit,
    onToggleStravaBackgroundSync: (Boolean) -> Unit,
    onToggleStravaSyncNotify: (Boolean) -> Unit,
    onToggleSealantReminder: (Boolean) -> Unit,
    onSelectSealantIntervalDays: (Int) -> Unit,
    onToggleLubeReminders: (Boolean) -> Unit,
    onSelectLubeIntervalKm: (Int) -> Unit,
    onSaveRiderWeight: (Double?) -> Unit,
    onSendTestNotification: () -> Unit,
    onPermissionMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasSystemPermission by remember {
        mutableStateOf(BikeCareNotifier.hasSystemPermission(context))
    }
    var pendingTestAfterPermission by remember { mutableStateOf(false) }
    var riderWeightInput by remember(preferences.riderWeightKg) {
        val initial = preferences.riderWeightKg?.let {
            if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
        } ?: ""
        mutableStateOf(initial)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasSystemPermission = BikeCareNotifier.hasSystemPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasSystemPermission = granted && BikeCareNotifier.hasSystemPermission(context)
        if (hasSystemPermission) {
            if (pendingTestAfterPermission) {
                pendingTestAfterPermission = false
                onSendTestNotification()
            } else {
                onPermissionMessage("Notificações ativadas!")
            }
        } else {
            pendingTestAfterPermission = false
            onPermissionMessage("Permissão negada. Você pode liberar nas configurações do Android.")
        }
    }

    fun openAndroidNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", context.packageName, null)
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    AppFormBottomSheet(onDismiss = onDismiss) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (hasSystemPermission) Emerald50 else WarningAmber50),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (hasSystemPermission) {
                        Icons.Filled.NotificationsActive
                    } else {
                        Icons.Filled.NotificationsOff
                    },
                    contentDescription = null,
                    tint = if (hasSystemPermission) Emerald600 else WarningAmber700,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Notificações e alertas",
                    style = MaterialTheme.typography.titleLarge,
                    color = Slate900
                )
                Text(
                    text = if (hasSystemPermission) {
                        "Alertas ativos neste aparelho"
                    } else {
                        "Permita notificações para receber os avisos"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500
                )
            }
        }

        if (!hasSystemPermission) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = WarningAmber50),
                border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "As notificações ainda não estão liberadas pelo sistema.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WarningAmber700,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Button(
                                onClick = {
                                    pendingTestAfterPermission = false
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("grant_notifications_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                            ) {
                                Text("Permitir", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        OutlinedButton(
                            onClick = { openAndroidNotificationSettings() },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f))
                        ) {
                            Text("Configurações", color = WarningAmber700, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // 1. Wear Alerts (20% and 10%)
        NotificationToggleRow(
            title = "Desgaste de peças (20% e 10%)",
            subtitle = "Avisa uma única vez por faixa quando uma peça chega a ≤ 20% (atenção) ou ≤ 10% (troca urgente).",
            checked = preferences.wearAlertsEnabled,
            enabled = true,
            testTag = "switch_wear_alerts",
            onCheckedChange = onToggleWearAlerts
        )

        HorizontalDivider(color = Slate100)

        // 2. Strava Background Sync
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NotificationToggleRow(
                title = "Sincronização automática do Strava",
                subtitle = if (isStravaConnected) {
                    "Busca novos pedais em segundo plano periodicamente e atualiza suas peças."
                } else {
                    "Conecte sua conta Strava na tela inicial para ativar a sincronização automática."
                },
                checked = preferences.stravaBackgroundSyncEnabled,
                enabled = isStravaConnected,
                testTag = "switch_strava_bg_sync",
                onCheckedChange = onToggleStravaBackgroundSync
            )

            if (isStravaConnected && preferences.stravaBackgroundSyncEnabled) {
                NotificationToggleRow(
                    title = "Avisar novos km do Strava",
                    subtitle = "Mostra um resumo discreto quando pedais novos forem importados em segundo plano.",
                    checked = preferences.stravaSyncNotificationsEnabled,
                    enabled = true,
                    testTag = "switch_strava_sync_msg",
                    onCheckedChange = onToggleStravaSyncNotify
                )
            }
        }

        HorizontalDivider(color = Slate100)

        // 3. Sealant Reminder (ONLY if at least one sealant component is registered)
        val hasSealant = sealantCount > 0
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NotificationToggleRow(
                title = "Lembrete por tempo de selante",
                subtitle = if (hasSealant) {
                    "Ativo para $sealantCount componente(s) de selante cadastrado(s). Avisa mesmo se você rodar pouco."
                } else {
                    "Só fica ativo se você cadastrar um componente do tipo Selante em alguma bike."
                },
                checked = hasSealant && preferences.sealantReminderEnabled,
                enabled = hasSealant,
                testTag = "switch_sealant_reminder",
                onCheckedChange = onToggleSealantReminder
            )

            if (hasSealant && preferences.sealantReminderEnabled) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WaterDrop,
                        contentDescription = null,
                        tint = Emerald600,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Intervalo do lembrete:",
                        style = MaterialTheme.typography.labelMedium,
                        color = Slate700
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(60, 90, 120).forEach { days ->
                        val selected = preferences.sealantIntervalDays == days
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectSealantIntervalDays(days) },
                            label = { Text("$days dias") },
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
                                selectedContainerColor = Emerald50,
                                selectedLabelColor = Emerald700,
                                selectedLeadingIconColor = Emerald700
                            ),
                            modifier = Modifier.testTag("sealant_days_$days")
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = Slate100)

        // 4. Chain Lube & Post-Rain Care Reminders
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NotificationToggleRow(
                title = "Lubrificação e limpeza pós-chuva",
                subtitle = "Lembra quando atingir a meta de km desde a última lubrificação ou após marcar um pedal na chuva.",
                checked = preferences.lubeRemindersEnabled,
                enabled = true,
                testTag = "switch_lube_reminders",
                onCheckedChange = onToggleLubeReminders
            )

            if (preferences.lubeRemindersEnabled) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.OilBarrel,
                        contentDescription = null,
                        tint = Emerald600,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Intervalo entre lubrificações:",
                        style = MaterialTheme.typography.labelMedium,
                        color = Slate700
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(200, 300, 400).forEach { km ->
                        val selected = preferences.lubeIntervalKm == km
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectLubeIntervalKm(km) },
                            label = { Text("$km km") },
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
                                selectedContainerColor = Emerald50,
                                selectedLabelColor = Emerald700,
                                selectedLeadingIconColor = Emerald700
                            ),
                            modifier = Modifier.testTag("lube_km_$km")
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = Slate100)

        // 5. Rider Weight Profile
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = null,
                    tint = Emerald600,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Perfil do ciclista",
                    style = MaterialTheme.typography.titleSmall,
                    color = Slate900,
                    fontWeight = FontWeight.SemiBold
                )
            }
            val parsedWeight = riderWeightInput.trim().replace(',', '.').toDoubleOrNull()
            val validWeight = parsedWeight?.takeIf { it in 30.0..200.0 }
            OutlinedTextField(
                value = riderWeightInput,
                onValueChange = { next ->
                    riderWeightInput = next
                    val parsed = next.trim().replace(',', '.').toDoubleOrNull()
                    val valid = parsed?.takeIf { it in 30.0..200.0 }
                    if (next.isBlank()) {
                        onSaveRiderWeight(null)
                    } else if (valid != null) {
                        onSaveRiderWeight(valid)
                    }
                },
                label = { Text("Seu peso (kg) — opcional") },
                placeholder = { Text("Ex: 75") },
                trailingIcon = if (riderWeightInput.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = {
                                riderWeightInput = ""
                                onSaveRiderWeight(null)
                            },
                            modifier = Modifier.testTag("clear_rider_weight_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Limpar peso",
                                tint = Slate400
                            )
                        }
                    }
                } else null,
                supportingText = {
                    val msg = when {
                        riderWeightInput.isNotBlank() && validWeight == null ->
                            "Digite um peso válido entre 30 e 200 kg."
                        validWeight != null ->
                            "Salvo (${validWeight.toInt()} kg) — ajusta pastilhas, discos e pneus."
                        else ->
                            "Opcional — usado para calibrar a vida útil de freios e pneus."
                    }
                    Text(msg)
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_rider_weight_input")
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    if (hasSystemPermission) {
                        onSendTestNotification()
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pendingTestAfterPermission = true
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        openAndroidNotificationSettings()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("test_notification_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Slate200)
            ) {
                Text("Testar aviso", color = Slate700, fontWeight = FontWeight.Medium)
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("close_notifications_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
            ) {
                Text("Concluir", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun NotificationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) Slate900 else Slate400,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) Slate500 else Slate400
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Emerald600,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Slate200
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
