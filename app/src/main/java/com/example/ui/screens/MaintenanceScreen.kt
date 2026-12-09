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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReceiptLong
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.Bike
import com.example.domain.Formatters
import com.example.domain.MaintenanceRecord
import com.example.ui.UiState
import com.example.ui.components.DeleteConfirmationDialog
import com.example.ui.components.PhotoPreviewDialog
import com.example.ui.theme.CriaGold
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900

@Composable
fun MaintenanceScreen(
    bikesState: UiState<List<Bike>>,
    maintenanceState: UiState<List<MaintenanceRecord>>,
    selectedFilterBikeId: String?,
    onSelectFilterBike: (String?) -> Unit,
    onAddMaintenanceClick: () -> Unit,
    onEditMaintenanceClick: (MaintenanceRecord) -> Unit,
    onDeleteMaintenance: (MaintenanceRecord) -> Unit
) {
    var recordPendingDelete by remember { mutableStateOf<MaintenanceRecord?>(null) }
    var previewPhotoUrl by remember { mutableStateOf<String?>(null) }

    if (recordPendingDelete != null) {
        val target = recordPendingDelete!!
        DeleteConfirmationDialog(
            title = "Excluir este registro?",
            onConfirm = {
                recordPendingDelete = null
                onDeleteMaintenance(target)
            },
            onDismiss = { recordPendingDelete = null }
        )
    }

    if (!previewPhotoUrl.isNullOrBlank()) {
        PhotoPreviewDialog(
            photoUrl = previewPhotoUrl!!,
            title = "Foto da nota fiscal",
            onDismiss = { previewPhotoUrl = null }
        )
    }

    val bikes = (bikesState as? UiState.Success)?.data ?: emptyList()
    val records = (maintenanceState as? UiState.Success)?.data ?: emptyList()
    val filteredRecords = remember(records, selectedFilterBikeId) {
        val base = if (selectedFilterBikeId == null) records else records.filter { it.bikeId == selectedFilterBikeId }
        base.sortedByDescending { it.date }
    }
    val countLabel = if (filteredRecords.size == 1) "1 registro" else "${filteredRecords.size} registros"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate50),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Manutenção",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Slate900
                    )
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate400
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Emerald600)
                        .clickable(onClick = onAddMaintenanceClick)
                        .testTag("add_maintenance_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Registrar manutenção",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        if (bikes.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        val active = selectedFilterBikeId == null
                        Surface(
                            shape = CircleShape,
                            color = if (active) Emerald600 else Slate100,
                            modifier = Modifier
                                .height(36.dp)
                                .clickable { onSelectFilterBike(null) }
                                .testTag("maintenance_filter_all")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Todas",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) Color.White else Slate700
                                )
                            }
                        }
                    }

                    items(bikes, key = { it.id }) { bike ->
                        val active = selectedFilterBikeId == bike.id
                        Surface(
                            shape = CircleShape,
                            color = if (active) Emerald600 else Slate100,
                            modifier = Modifier
                                .height(36.dp)
                                .clickable { onSelectFilterBike(bike.id) }
                                .testTag("maintenance_filter_${bike.id}")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = bike.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) Color.White else Slate700
                                )
                            }
                        }
                    }
                }
            }
        }

        when (maintenanceState) {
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
                item { ErrorBannerCard(message = maintenanceState.message) }
            }

            is UiState.Success -> {
                if (filteredRecords.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, Slate100)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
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
                                        imageVector = Icons.Filled.ReceiptLong,
                                        contentDescription = null,
                                        tint = Emerald600,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "Nenhum registro de manutenção",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Slate900
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = onAddMaintenanceClick,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("empty_add_maintenance_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Registrar manutenção", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                } else {
                    items(filteredRecords, key = { it.id }) { record ->
                        MaintenanceRecordCard(
                            record = record,
                            onEdit = { onEditMaintenanceClick(record) },
                            onDelete = { recordPendingDelete = record },
                            onInvoiceClick = { url -> previewPhotoUrl = url }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MaintenanceRecordCard(
    record: MaintenanceRecord,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onInvoiceClick: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Slate100),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarToday,
                        contentDescription = null,
                        tint = Slate400,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = Formatters.formatDatePtBr(record.date),
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate500
                    )
                    Surface(
                        shape = CircleShape,
                        color = Emerald50
                    ) {
                        Text(
                            text = record.bikeName.ifBlank { "Sem bike" },
                            style = MaterialTheme.typography.labelSmall,
                            color = Emerald700,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = record.description,
                    style = MaterialTheme.typography.titleMedium,
                    color = Slate900
                )

                if (!record.workshop.isNullOrBlank()) {
                    Text(
                        text = record.workshop,
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate500
                    )
                }

                if (!record.notes.isNullOrBlank()) {
                    Text(
                        text = record.notes,
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = Slate400
                    )
                }

                if (record.cost > 0.0) {
                    Text(
                        text = Formatters.formatCurrencyBrl(record.cost),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Emerald600
                    )
                }

                if (!record.invoicePhotoUrl.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    AsyncImage(
                        model = record.invoicePhotoUrl,
                        contentDescription = "Nota fiscal",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onInvoiceClick(record.invoicePhotoUrl) }
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("edit_maintenance_${record.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Editar registro",
                        tint = Slate500,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("delete_maintenance_${record.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Excluir registro",
                        tint = CriticalRed,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
