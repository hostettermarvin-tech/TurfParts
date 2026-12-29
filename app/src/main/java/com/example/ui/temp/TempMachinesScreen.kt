package com.example.ui.temp

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.SerialDecodeResult
import com.example.data.model.EquipmentCategory
import com.example.data.model.EquipmentProfileSummary
import com.example.data.model.MeterUnit
import com.example.data.model.TempPurpose
import com.example.ui.components.CategoryAvatar
import com.example.ui.components.PdfReadyChip
import com.example.ui.components.ServiceAlertBadge
import com.example.ui.components.formatDateShort
import com.example.ui.components.formatMeter
import com.example.ui.components.pickerDateToLocal
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ForestGreenContainer
import com.example.ui.theme.MonoStyles
import com.example.ui.theme.OnForestGreenContainer
import com.example.ui.theme.OnWorkshopAmberContainer
import com.example.ui.theme.TurfEmerald
import com.example.ui.theme.WorkshopAmberContainer

@Composable
fun TempMachinesScreen(
    viewModel: TempMachinesViewModel,
    onOpenProfile: (Long) -> Unit,
    onOpenPdf: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<EquipmentProfileSummary?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    viewModel.refreshSuggestedUnit()
                    showAddDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_temp_machine_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add temporary machine")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Temp & Custom",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Rentals, winter servicing, and side jobs — no Admin PIN needed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.isFetchingPdf || state.statusBanner != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (state.isFetchingPdf) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.PictureAsPdf,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = state.statusBanner.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            if (!state.isFetchingPdf) {
                                IconButton(
                                    onClick = { viewModel.dismissBanner() }
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Dismiss message",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.selectedPurpose == null,
                        onClick = { viewModel.selectPurpose(null) },
                        label = { Text("All (${state.allTempCount})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("temp_filter_all")
                    )
                    TempPurpose.entries.forEach { purpose ->
                        FilterChip(
                            selected = state.selectedPurpose == purpose,
                            onClick = { viewModel.selectPurpose(purpose) },
                            label = { Text(purpose.label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = purposeIcon(purpose),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("temp_filter_${purpose.name.lowercase()}")
                        )
                    }
                }
            }

            if (state.profiles.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Handyman,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "No temporary machines here",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Track rentals, winter tractor projects, or customer repairs with full offline parts breakdowns.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    viewModel.refreshSuggestedUnit()
                                    showAddDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.testTag("temp_empty_add_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Temp Machine")
                            }
                        }
                    }
                }
            } else {
                items(state.profiles, key = { it.id }) { profile ->
                    TempMachineCard(
                        profile = profile,
                        onOpenProfile = {
                            viewModel.recordLookup(profile)
                            onOpenProfile(profile.id)
                        },
                        onOpenPdf = { pdfId ->
                            viewModel.recordLookup(profile)
                            onOpenPdf(profile.id, pdfId)
                        },
                        onPromote = { viewModel.promoteToFleet(profile) },
                        onDelete = { deleteCandidate = profile }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddTempMachineDialog(
            suggestedUnitNumber = state.suggestedUnitNumber,
            categories = state.categories,
            isBusy = state.isCreating,
            errorMessage = state.createError,
            onDecodeSerial = { serial, hintBrand, hintModel, cb ->
                viewModel.decodeSerial(serial, hintBrand, hintModel, cb)
            },
            onDismiss = {
                if (!state.isCreating) {
                    showAddDialog = false
                    viewModel.clearCreateError()
                }
            },
            onCreate = { unit, catId, brand, model, year, serial, meter, meterUnit, purpose, owner, dueDate, notes, eng, oil, fuel, portal, autoFetch ->
                viewModel.createTempMachine(
                    unitNumber = unit,
                    categoryId = catId,
                    brand = brand,
                    model = model,
                    modelYear = year,
                    serialNumber = serial,
                    meterReading = meter,
                    meterUnit = meterUnit,
                    purpose = purpose,
                    ownerOrVendor = owner,
                    returnOrDueDate = dueDate,
                    notes = notes,
                    engineSpec = eng,
                    oilSpec = oil,
                    fuelSpec = fuel,
                    sourceManualUrl = portal,
                    autoFetchPdf = autoFetch,
                    onCreated = { showAddDialog = false }
                )
            }
        )
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Remove Unit #${target.unitNumber}?") },
            text = { Text("Remove ${target.brand} ${target.model} from Temporary Machines?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTempMachine(target)
                        deleteCandidate = null
                    },
                    modifier = Modifier.testTag("confirm_delete_temp_button")
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TempMachineCard(
    profile: EquipmentProfileSummary,
    onOpenProfile: () -> Unit,
    onOpenPdf: (Long) -> Unit,
    onPromote: () -> Unit,
    onDelete: () -> Unit
) {
    val purpose = TempPurpose.fromStored(profile.tempPurpose)
    val badgeBg = when (purpose) {
        TempPurpose.WINTER_SERVICE -> MaterialTheme.colorScheme.primaryContainer
        TempPurpose.RENTAL -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val badgeFg = when (purpose) {
        TempPurpose.WINTER_SERVICE -> MaterialTheme.colorScheme.onPrimaryContainer
        TempPurpose.RENTAL -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Card(
        onClick = onOpenProfile,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("temp_card_${profile.unitNumber}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CategoryAvatar(
                    iconKey = profile.categoryIconKey,
                    brand = profile.brand,
                    model = profile.model,
                    categoryName = profile.categoryName,
                    size = 46.dp
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "#${profile.unitNumber}",
                            style = MonoStyles.UnitBadge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(color = badgeBg, shape = RoundedCornerShape(999.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = purposeIcon(purpose),
                                    contentDescription = null,
                                    tint = badgeFg,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = purpose.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeFg,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    Text(
                        text = "${profile.brand} ${profile.model}".trim(),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaText = buildString {
                        if (profile.tempOwnerOrVendor.isNotBlank()) append(profile.tempOwnerOrVendor)
                        if (profile.currentMeterReading > 0) {
                            if (isNotEmpty()) append(" · ")
                            append("${formatMeter(profile.currentMeterReading)} ${profile.meterUnit.shortLabel}")
                        }
                    }.ifBlank { profile.categoryName }
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (profile.tempReturnOrDueDate != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (purpose == TempPurpose.RENTAL) {
                            "Return due ${formatDateShort(profile.tempReturnOrDueDate)}"
                        } else {
                            "Target ${formatDateShort(profile.tempReturnOrDueDate)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (profile.primaryPdfId != null) {
                        PdfReadyChip(
                            label = "PDF (${profile.primaryPdfPages}p)",
                            onClick = { onOpenPdf(profile.primaryPdfId) },
                            modifier = Modifier.testTag("temp_pdf_${profile.unitNumber}")
                        )
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "No PDF yet",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    ServiceAlertBadge(status = profile.worstServiceStatus)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPromote,
                        modifier = Modifier.testTag("promote_temp_${profile.unitNumber}")
                    ) {
                        Icon(
                            Icons.Rounded.ArrowUpward,
                            contentDescription = "Promote to permanent Fleet",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_temp_${profile.unitNumber}")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove temporary machine",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTempMachineDialog(
    suggestedUnitNumber: String,
    categories: List<EquipmentCategory>,
    isBusy: Boolean,
    errorMessage: String?,
    onDecodeSerial: (String, String, String, (Result<SerialDecodeResult>) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onCreate: (
        unit: String,
        catId: Long?,
        brand: String,
        model: String,
        year: Int?,
        serial: String,
        meter: Double,
        meterUnit: MeterUnit,
        purpose: TempPurpose,
        owner: String,
        dueDate: Long?,
        notes: String,
        engineSpec: String,
        oilSpec: String,
        fuelSpec: String,
        portalUrl: String,
        autoFetch: Boolean
    ) -> Unit
) {
    var unit by remember(suggestedUnitNumber) { mutableStateOf(suggestedUnitNumber) }
    var purpose by remember { mutableStateOf(TempPurpose.WINTER_SERVICE) }
    var serial by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var yearText by remember { mutableStateOf("") }
    var owner by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf<Long?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var meterText by remember { mutableStateOf("0") }
    var meterUnit by remember { mutableStateOf(MeterUnit.HOURS) }
    var notes by remember { mutableStateOf("") }
    var engineSpec by remember { mutableStateOf("") }
    var oilSpec by remember { mutableStateOf("") }
    var fuelSpec by remember { mutableStateOf("") }
    var portalUrl by remember { mutableStateOf("") }
    var autoFetchPdf by remember { mutableStateOf(true) }
    var catExpanded by remember { mutableStateOf(false) }
    var selectedCategoryId by remember(categories) {
        mutableStateOf(
            categories.firstOrNull { it.name.contains("Specialty", ignoreCase = true) }?.id
                ?: categories.firstOrNull()?.id
        )
    }

    var isDecoding by remember { mutableStateOf(false) }
    var decodeStatus by remember { mutableStateOf<String?>(null) }
    var decodeError by remember { mutableStateOf<String?>(null) }
    var lastAutoDecodedVin by remember { mutableStateOf("") }

    fun triggerDecode() {
        val clean = serial.trim().uppercase().replace(Regex("[\\s-]"), "")
        if (clean.length < 4 || isDecoding) return
        isDecoding = true
        decodeError = null
        decodeStatus = "Looking up serial / VIN details…"
        onDecodeSerial(clean, brand.trim(), model.trim()) { res ->
            isDecoding = false
            res.onSuccess { decoded ->
                if (decoded.brand.isNotBlank()) brand = decoded.brand
                if (decoded.model.isNotBlank()) model = decoded.model
                if (decoded.modelYear != null) yearText = decoded.modelYear.toString()
                meterUnit = decoded.meterUnit
                if (decoded.engineSpec.isNotBlank()) engineSpec = decoded.engineSpec
                if (decoded.oilSpec.isNotBlank()) oilSpec = decoded.oilSpec
                if (decoded.fuelSpec.isNotBlank()) fuelSpec = decoded.fuelSpec
                if (decoded.officialPortalUrl.isNotBlank()) portalUrl = decoded.officialPortalUrl
                if (decoded.categoryName.isNotBlank()) {
                    categories.firstOrNull {
                        it.name.equals(decoded.categoryName, ignoreCase = true) ||
                            it.name.contains(decoded.categoryName, ignoreCase = true) ||
                            decoded.categoryName.contains(it.name, ignoreCase = true)
                    }?.let { selectedCategoryId = it.id }
                }
                decodeStatus = buildString {
                    append("${decoded.sourceLabel} (${decoded.confidence})")
                    if (decoded.duplicateUnitNumber != null) {
                        append(" · Already on Unit #${decoded.duplicateUnitNumber}")
                    }
                    if (decoded.notes.isNotBlank()) append("\n${decoded.notes}")
                }
            }.onFailure { err ->
                decodeStatus = null
                decodeError = err.message ?: "Could not auto-fill from this serial number."
            }
        }
    }

    // Auto-trigger once when a complete 17-character VIN is entered
    LaunchedEffect(serial) {
        val clean = serial.trim().uppercase().replace(Regex("[\\s-]"), "")
        if (clean.length == 17 &&
            clean.matches(Regex("^[A-HJ-NPR-Z0-9]{17}$")) &&
            clean != lastAutoDecodedVin &&
            !isDecoding
        ) {
            lastAutoDecodedVin = clean
            triggerDecode()
        }
    }

    val selectedCat = categories.firstOrNull { it.id == selectedCategoryId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Temp Machine") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Purpose", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TempPurpose.entries.forEach { p ->
                        FilterChip(
                            selected = purpose == p,
                            onClick = { purpose = p },
                            label = { Text(p.label, maxLines = 1) },
                            modifier = Modifier.testTag("dialog_purpose_${p.name.lowercase()}")
                        )
                    }
                }

                // Serial # / VIN at the top with Auto-Fill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = serial,
                        onValueChange = { serial = it.uppercase() },
                        label = { Text("Serial # or 17-char VIN") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(onSearch = { triggerDecode() }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("temp_serial_input")
                    )
                    Button(
                        onClick = { triggerDecode() },
                        enabled = !isDecoding && serial.trim().length >= 4,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                        modifier = Modifier
                            .height(56.dp)
                            .testTag("temp_autofill_serial_button")
                    ) {
                        if (isDecoding) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = "Auto-fill from serial", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (decodeStatus != null || decodeError != null) {
                    Surface(
                        color = if (decodeError != null) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = decodeError ?: decodeStatus.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (decodeError != null) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Unit #") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(0.42f)
                            .testTag("temp_unit_input")
                    )
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Year") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.58f)
                    )
                }

                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = it }) {
                    OutlinedTextField(
                        value = selectedCat?.name ?: "Equipment",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                        singleLine = true
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = {
                                    selectedCategoryId = cat.id
                                    catExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = { Text("Brand (e.g., John Deere, Bobcat)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("temp_brand_input")
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Model (e.g., X590, MT100)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("temp_model_input")
                )
                if (engineSpec.isNotBlank() || oilSpec.isNotBlank() || fuelSpec.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Auto-filled specs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            if (engineSpec.isNotBlank()) Text("Engine: $engineSpec", style = MaterialTheme.typography.bodySmall)
                            if (oilSpec.isNotBlank()) Text("Oil: $oilSpec", style = MaterialTheme.typography.bodySmall)
                            if (fuelSpec.isNotBlank()) Text("Fuel: $fuelSpec", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                OutlinedTextField(
                    value = owner,
                    onValueChange = { owner = it },
                    label = {
                        Text(if (purpose == TempPurpose.RENTAL) "Rental Vendor" else "Owner / Shop")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("temp_due_date_button")
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        val label = if (purpose == TempPurpose.RENTAL) "Return date" else "Target date"
                        Text(dueDate?.let { "$label: ${formatDateShort(it)}" } ?: "$label (optional)")
                    }
                    if (dueDate != null) {
                        IconButton(onClick = { dueDate = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear date")
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = meterText,
                        onValueChange = { meterText = it },
                        label = { Text("Meter") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.55f)
                    )
                    OutlinedButton(
                        onClick = {
                            meterUnit = if (meterUnit == MeterUnit.HOURS) MeterUnit.MILES else MeterUnit.HOURS
                        },
                        modifier = Modifier
                            .weight(0.45f)
                            .height(56.dp)
                    ) {
                        Text(meterUnit.label)
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Winter job list") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-fetch full parts PDF",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Searches web for official PDF or compiles offline breakdown.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = autoFetchPdf,
                            onCheckedChange = { autoFetchPdf = it },
                            modifier = Modifier.testTag("temp_autofetch_switch")
                        )
                    }
                }
                if (errorMessage != null) {
                    Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(
                        unit.trim(),
                        selectedCategoryId,
                        brand.trim(),
                        model.trim(),
                        yearText.toIntOrNull(),
                        serial.trim().uppercase(),
                        meterText.toDoubleOrNull() ?: 0.0,
                        meterUnit,
                        purpose,
                        owner.trim(),
                        dueDate,
                        notes.trim(),
                        engineSpec.trim(),
                        oilSpec.trim(),
                        fuelSpec.trim(),
                        portalUrl.trim(),
                        autoFetchPdf
                    )
                },
                enabled = !isBusy && unit.isNotBlank() && brand.isNotBlank() && model.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.testTag("confirm_add_temp_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Create")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dueDate = pickerState.selectedDateMillis?.let(::pickerDateToLocal)
                        showDatePicker = false
                    },
                    enabled = pickerState.selectedDateMillis != null
                ) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private fun purposeIcon(purpose: TempPurpose): ImageVector = when (purpose) {
    TempPurpose.RENTAL -> Icons.Rounded.LocalShipping
    TempPurpose.WINTER_SERVICE -> Icons.Rounded.AcUnit
    TempPurpose.CUSTOM_JOB -> Icons.Rounded.Build
    TempPurpose.CUSTOMER_REPAIR -> Icons.Rounded.Storefront
}
