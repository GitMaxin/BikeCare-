package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.Bike
import com.example.domain.BikeComponent
import com.example.domain.BikeType
import com.example.domain.ComponentType
import com.example.domain.Formatters
import com.example.domain.MaintenanceRecord
import com.example.domain.MediaStorageHelper
import com.example.ui.theme.CriticalRed
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BikeFormSheet(
    editingBike: Bike?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        brand: String?,
        model: String?,
        year: Int?,
        weight: Double?,
        type: BikeType,
        photoUrl: String?,
        totalKm: Double
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(editingBike) { mutableStateOf(editingBike?.name ?: "") }
    var brand by remember(editingBike) { mutableStateOf(editingBike?.brand ?: "") }
    var model by remember(editingBike) { mutableStateOf(editingBike?.model ?: "") }
    var yearText by remember(editingBike) { mutableStateOf(editingBike?.year?.toString() ?: "") }
    var weightText by remember(editingBike) { mutableStateOf(editingBike?.weight?.toString() ?: "") }
    var selectedType by remember(editingBike) { mutableStateOf(editingBike?.bikeType ?: BikeType.ROAD) }
    var photoUrl by remember(editingBike) { mutableStateOf(editingBike?.photoUrl) }
    var totalKmText by remember(editingBike) {
        mutableStateOf(
            if (editingBike == null) "0" else editingBike.totalKm.toInt().toString()
        )
    }
    var typeExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val persisted = MediaStorageHelper.persistPickedImage(context, uri)
                if (persisted != null) photoUrl = persisted
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (editingBike == null) "Nova bicicleta" else "Editar bicicleta",
                style = MaterialTheme.typography.titleLarge,
                color = Slate900
            )

            // Photo picker area (112x112)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Slate50)
                        .border(1.5.dp, Slate200, RoundedCornerShape(16.dp))
                        .clickable {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("bike_photo_picker"),
                    contentAlignment = Alignment.Center
                ) {
                    if (!photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = "Foto da bicicleta",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AddAPhoto,
                            contentDescription = "Adicionar foto da bicicleta",
                            tint = Slate400,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Toque para adicionar foto",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500
                )
            }

            if (!errorMsg.isNullOrBlank()) {
                Text(
                    text = errorMsg!!,
                    color = CriticalRed,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorMsg = null },
                label = { Text("Nome *") },
                placeholder = { Text("Ex: Speed Force") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bike_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = { Text("Marca") },
                    placeholder = { Text("Ex: Trek") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Modelo") },
                    placeholder = { Text("Ex: Émonda SLR") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = yearText,
                    onValueChange = { yearText = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text("Ano") },
                    placeholder = { Text("2024") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it },
                    label = { Text("Peso (kg)") },
                    placeholder = { Text("7.5") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                ExposedDropdownMenuBox(
                    expanded = typeExpanded,
                    onExpandedChange = { typeExpanded = it },
                    modifier = Modifier.weight(1.2f)
                ) {
                    OutlinedTextField(
                        value = selectedType.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Tipo") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        singleLine = true,
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = typeExpanded,
                        onDismissRequest = { typeExpanded = false }
                    ) {
                        BikeType.entries.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.label) },
                                onClick = {
                                    selectedType = t
                                    typeExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = totalKmText,
                onValueChange = { totalKmText = it },
                label = { Text("Quilometragem atual (km)") },
                placeholder = { Text("0") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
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
                        val trimmedName = name.trim()
                        if (trimmedName.isEmpty()) {
                            errorMsg = "Informe o nome da bicicleta."
                            return@Button
                        }
                        val parsedYear = yearText.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
                        if (yearText.isNotBlank() && (parsedYear == null || parsedYear !in 1900..2100)) {
                            errorMsg = "Ano inválido (1900 a 2100)."
                            return@Button
                        }
                        val parsedWeight = weightText.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.toDoubleOrNull()
                        if (weightText.isNotBlank() && (parsedWeight == null || parsedWeight <= 0.0 || parsedWeight > 100.0)) {
                            errorMsg = "Peso inválido."
                            return@Button
                        }
                        val parsedKm = totalKmText.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.toDoubleOrNull() ?: 0.0
                        if (parsedKm < 0.0) {
                            errorMsg = "Quilometragem deve ser 0 ou maior."
                            return@Button
                        }
                        onSave(
                            trimmedName,
                            brand.trim().takeIf { it.isNotEmpty() },
                            model.trim().takeIf { it.isNotEmpty() },
                            parsedYear,
                            parsedWeight,
                            selectedType,
                            photoUrl,
                            parsedKm
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_bike_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                ) {
                    Text(
                        text = if (editingBike == null) "Adicionar" else "Salvar",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComponentFormSheet(
    editingComponent: BikeComponent?,
    currentBikeKm: Double,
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = editingComponent != null

    var selectedType by remember(editingComponent) {
        mutableStateOf(editingComponent?.typeEnum ?: ComponentType.CHAIN)
    }
    var customName by remember(editingComponent) { mutableStateOf(editingComponent?.customName ?: "") }
    var installDate by remember(editingComponent) {
        mutableStateOf(editingComponent?.installDate?.takeIf { it.isNotBlank() } ?: Formatters.todayIsoDate())
    }
    var kmAtInstallText by remember(editingComponent, currentBikeKm) {
        mutableStateOf(
            (editingComponent?.kmAtInstall ?: currentBikeKm).toInt().toString()
        )
    }
    var recommendedLifespanText by remember(editingComponent) {
        mutableStateOf(
            (editingComponent?.recommendedLifespan ?: ComponentType.CHAIN.defaultLifespanKm).toInt().toString()
        )
    }
    var customLifespanText by remember(editingComponent) {
        mutableStateOf(editingComponent?.customLifespan?.toInt()?.toString() ?: "")
    }
    var notes by remember(editingComponent) { mutableStateOf(editingComponent?.notes ?: "") }
    var typeExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        IsoDatePickerDialog(
            initialIsoDate = installDate,
            onDateSelected = {
                installDate = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        DropdownMenuItem(
                            text = { Text("${t.label} (${Formatters.formatKm(t.defaultLifespanKm)})") },
                            onClick = {
                                selectedType = t
                                if (!isEditing) {
                                    recommendedLifespanText = t.defaultLifespanKm.toInt().toString()
                                }
                                typeExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = customName,
                onValueChange = { customName = it },
                label = { Text("Nome personalizado") },
                placeholder = { Text("Ex: Pneu traseiro") },
                supportingText = { Text("Deixe vazio para usar o nome do tipo") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = Formatters.formatDatePtBr(installDate),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Data de instalação") },
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Filled.CalendarToday, contentDescription = "Selecionar data")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showDatePicker = true }
                )
                OutlinedTextField(
                    value = kmAtInstallText,
                    onValueChange = { kmAtInstallText = it },
                    label = { Text("KM na instalação") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = recommendedLifespanText,
                    onValueChange = { recommendedLifespanText = it },
                    label = { Text("Vida útil recomendada") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = customLifespanText,
                    onValueChange = { customLifespanText = it },
                    label = { Text("Vida útil personalizada") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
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
                    onClick = onDismiss,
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
                        val kmInstall = kmAtInstallText.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
                        val recLife = recommendedLifespanText.trim().replace(',', '.').toDoubleOrNull()
                            ?: selectedType.defaultLifespanKm
                        val custLife = customLifespanText.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.toDoubleOrNull()
                        if (kmInstall < 0.0 || recLife < 0.0 || (custLife != null && custLife <= 0.0)) {
                            errorMsg = "Verifique os valores de quilometragem e vida útil."
                            return@Button
                        }
                        onSave(
                            selectedType,
                            customName.trim().takeIf { it.isNotEmpty() },
                            installDate,
                            kmInstall,
                            recLife,
                            custLife,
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaintenanceFormSheet(
    bikes: List<Bike>,
    editingRecord: MaintenanceRecord?,
    preselectedBikeId: String?,
    onDismiss: () -> Unit,
    onSave: (
        bikeId: String,
        bikeName: String,
        date: String,
        description: String,
        cost: Double,
        workshop: String?,
        invoicePhotoUrl: String?,
        notes: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialBike = remember(bikes, editingRecord, preselectedBikeId) {
        val targetId = editingRecord?.bikeId ?: preselectedBikeId
        bikes.firstOrNull { it.id == targetId } ?: bikes.firstOrNull()
    }

    var selectedBike by remember(initialBike) { mutableStateOf(initialBike) }
    var description by remember(editingRecord) { mutableStateOf(editingRecord?.description ?: "") }
    var date by remember(editingRecord) {
        mutableStateOf(editingRecord?.date?.takeIf { it.isNotBlank() } ?: Formatters.todayIsoDate())
    }
    var costText by remember(editingRecord) {
        mutableStateOf(
            if (editingRecord != null && editingRecord.cost > 0.0) {
                editingRecord.cost.toString().replace('.', ',')
            } else {
                ""
            }
        )
    }
    var workshop by remember(editingRecord) { mutableStateOf(editingRecord?.workshop ?: "") }
    var invoicePhotoUrl by remember(editingRecord) { mutableStateOf(editingRecord?.invoicePhotoUrl) }
    var notes by remember(editingRecord) { mutableStateOf(editingRecord?.notes ?: "") }
    var bikeExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val invoicePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val persisted = MediaStorageHelper.persistPickedImage(context, uri)
                if (persisted != null) invoicePhotoUrl = persisted
            }
        }
    }

    if (showDatePicker) {
        IsoDatePickerDialog(
            initialIsoDate = date,
            onDateSelected = {
                date = it
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (editingRecord == null) "Nova manutenção" else "Editar registro",
                style = MaterialTheme.typography.titleLarge,
                color = Slate900
            )

            if (!errorMsg.isNullOrBlank()) {
                Text(text = errorMsg!!, color = CriticalRed, style = MaterialTheme.typography.bodySmall)
            }

            ExposedDropdownMenuBox(
                expanded = bikeExpanded,
                onExpandedChange = { bikeExpanded = it }
            ) {
                OutlinedTextField(
                    value = selectedBike?.name ?: "Selecione...",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Bicicleta *") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = bikeExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = bikeExpanded,
                    onDismissRequest = { bikeExpanded = false }
                ) {
                    bikes.forEach { b ->
                        DropdownMenuItem(
                            text = { Text(b.name) },
                            onClick = {
                                selectedBike = b
                                bikeExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it; errorMsg = null },
                label = { Text("Descrição *") },
                placeholder = { Text("Ex: Troca de corrente e cassete") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("maintenance_description_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = Formatters.formatDatePtBr(date),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Data") },
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Filled.CalendarToday, contentDescription = "Selecionar data")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showDatePicker = true }
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it },
                    label = { Text("Valor (R$)") },
                    placeholder = { Text("0,00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("maintenance_cost_input")
                )
            }

            OutlinedTextField(
                value = workshop,
                onValueChange = { workshop = it },
                label = { Text("Oficina") },
                placeholder = { Text("Ex: Bike Shop Centro") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Foto da nota fiscal",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Slate50)
                            .border(1.5.dp, Slate200, RoundedCornerShape(12.dp))
                            .clickable {
                                invoicePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("invoice_photo_picker"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!invoicePhotoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = invoicePhotoUrl,
                                contentDescription = "Foto da nota fiscal",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.AddAPhoto,
                                contentDescription = "Adicionar foto da nota fiscal",
                                tint = Slate400,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    if (!invoicePhotoUrl.isNullOrBlank()) {
                        TextButton(onClick = { invoicePhotoUrl = null }) {
                            Text("Remover foto", color = CriticalRed)
                        }
                    } else {
                        Text(
                            text = "Toque para anexar",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate400
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Observações") },
                placeholder = { Text("Notas...") },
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
                    onClick = onDismiss,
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
                        val bike = selectedBike
                        if (bike == null) {
                            errorMsg = "Cadastre uma bicicleta antes de registrar manutenção."
                            return@Button
                        }
                        val cleanDesc = description.trim()
                        if (cleanDesc.isEmpty()) {
                            errorMsg = "Informe a descrição do serviço."
                            return@Button
                        }
                        val parsedCost = costText.trim()
                            .replace("R$", "")
                            .replace(" ", "")
                            .replace(',', '.')
                            .takeIf { it.isNotEmpty() }
                            ?.toDoubleOrNull() ?: 0.0
                        if (parsedCost < 0.0) {
                            errorMsg = "Valor não pode ser negativo."
                            return@Button
                        }
                        onSave(
                            bike.id,
                            bike.name,
                            date,
                            cleanDesc,
                            parsedCost,
                            workshop.trim().takeIf { it.isNotEmpty() },
                            invoicePhotoUrl,
                            notes.trim().takeIf { it.isNotEmpty() }
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_maintenance_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                ) {
                    Text(
                        text = if (editingRecord == null) "Adicionar" else "Salvar",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IsoDatePickerDialog(
    initialIsoDate: String,
    onDateSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val initialMillis = remember(initialIsoDate) {
        try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            sdf.parse(initialIsoDate)?.time
        } catch (_: Exception) {
            null
        }
    }
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                            timeZone = TimeZone.getTimeZone("UTC")
                        }
                        onDateSelected(sdf.format(Date(millis)))
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text("OK", color = Emerald600)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = Slate500)
            }
        }
    ) {
        DatePicker(state = state)
    }
}
