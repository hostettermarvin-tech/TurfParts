package com.example.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.IntervalUnit
import com.example.data.model.MeterUnit
import com.example.data.model.PartPurchase
import com.example.data.model.PartTypes
import com.example.data.model.ProfilePartItem
import com.example.data.model.ProfileServiceSchedule
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.SoftSageSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogPurchaseDialog(
    initialPart: ProfilePartItem? = null,
    existingPurchase: PartPurchase? = null,
    unitParts: List<ProfilePartItem>,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        catalogPartId: Long?,
        oemNumber: String,
        partName: String,
        qty: Int,
        unitCost: Double,
        supplier: String,
        poNumber: String,
        dateMillis: Long,
        notes: String
    ) -> Unit
) {
    var oem by remember { mutableStateOf(existingPurchase?.oemNumber ?: initialPart?.oemNumber ?: "") }
    var name by remember { mutableStateOf(existingPurchase?.partName ?: initialPart?.name ?: "") }
    var qtyText by remember { mutableStateOf((existingPurchase?.quantity ?: initialPart?.quantity ?: 1).toString()) }
    var costText by remember {
        mutableStateOf(
            when {
                existingPurchase != null -> existingPurchase.unitCost.toString()
                initialPart != null -> initialPart.unitCost.toString()
                else -> ""
            }
        )
    }
    var supplier by remember { mutableStateOf(existingPurchase?.supplier ?: initialPart?.supplier ?: "") }
    var poNumber by remember { mutableStateOf(existingPurchase?.invoiceOrPoNumber ?: "") }
    var notes by remember { mutableStateOf(existingPurchase?.notes ?: "") }
    var catalogId by remember { mutableStateOf(existingPurchase?.catalogPartId ?: initialPart?.catalogPartId) }
    var pickerExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingPurchase == null) "Log Part Purchase" else "Edit Purchase") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (existingPurchase == null && initialPart == null && unitParts.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = pickerExpanded,
                        onExpandedChange = { pickerExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = if (name.isBlank()) "Pick from machine parts (optional)" else name,
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = pickerExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            singleLine = true
                        )
                        ExposedDropdownMenu(expanded = pickerExpanded, onDismissRequest = { pickerExpanded = false }) {
                            unitParts.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text("${p.name} (${p.oemNumber})") },
                                    onClick = {
                                        oem = p.oemNumber
                                        name = p.name
                                        qtyText = p.quantity.toString()
                                        costText = p.unitCost.toString()
                                        supplier = p.supplier
                                        catalogId = p.catalogPartId
                                        pickerExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(value = oem, onValueChange = { oem = it }, label = { Text("OEM Part #") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Part Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText, onValueChange = { qtyText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = costText, onValueChange = { costText = it },
                        label = { Text("Unit Cost ($)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Supplier / Dealer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = poNumber, onValueChange = { poNumber = it }, label = { Text("PO / Invoice #") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        existingPurchase?.id ?: 0L,
                        catalogId,
                        oem.ifBlank { "N/A" },
                        name,
                        qtyText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                        costText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                        supplier,
                        poNumber,
                        existingPurchase?.purchaseDate ?: System.currentTimeMillis(),
                        notes
                    )
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogServiceDialog(
    currentMeter: Double,
    meterUnit: MeterUnit,
    schedules: List<ProfileServiceSchedule>,
    initialSchedule: ProfileServiceSchedule? = null,
    onDismiss: () -> Unit,
    onSave: (
        scheduleId: Long?,
        serviceName: String,
        meterReading: Double,
        technician: String,
        partsUsed: String,
        cost: Double,
        notes: String,
        updateUnitMeter: Boolean
    ) -> Unit
) {
    var selectedSchedule by remember { mutableStateOf(initialSchedule) }
    var serviceName by remember { mutableStateOf(initialSchedule?.serviceName ?: "") }
    var meterText by remember { mutableStateOf(currentMeter.toInt().toString()) }
    var technician by remember { mutableStateOf("") }
    var partsUsed by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var updateMeter by remember { mutableStateOf(true) }
    var schedExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Service Event") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (schedules.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = schedExpanded, onExpandedChange = { schedExpanded = it }) {
                        OutlinedTextField(
                            value = selectedSchedule?.serviceName ?: "Link to schedule (optional)",
                            onValueChange = {},
                            readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = schedExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            singleLine = true
                        )
                        ExposedDropdownMenu(expanded = schedExpanded, onDismissRequest = { schedExpanded = false }) {
                            DropdownMenuItem(text = { Text("One-off / Unscheduled Repair") }, onClick = {
                                if (serviceName == selectedSchedule?.serviceName) serviceName = ""
                                selectedSchedule = null
                                schedExpanded = false
                            })
                            schedules.forEach { s ->
                                DropdownMenuItem(text = { Text(s.serviceName) }, onClick = {
                                    selectedSchedule = s
                                    serviceName = s.serviceName
                                    schedExpanded = false
                                })
                            }
                        }
                    }
                }
                OutlinedTextField(value = serviceName, onValueChange = { serviceName = it }, label = { Text("Service Performed *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = meterText, onValueChange = { meterText = it },
                        label = { Text("Meter (${meterUnit.shortLabel})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = costText, onValueChange = { costText = it },
                        label = { Text("Cost ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = technician, onValueChange = { technician = it }, label = { Text("Technician") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = partsUsed, onValueChange = { partsUsed = it }, label = { Text("Parts Used") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = updateMeter, onCheckedChange = { updateMeter = it })
                    Text("Update machine meter reading", modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        selectedSchedule?.id,
                        serviceName,
                        meterText.toDoubleOrNull() ?: currentMeter,
                        technician,
                        partsUsed,
                        costText.toDoubleOrNull() ?: 0.0,
                        notes,
                        updateMeter
                    )
                },
                enabled = serviceName.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text("Log Service") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddScheduleDialog(
    currentMeter: Double,
    onDismiss: () -> Unit,
    onSave: (name: String, interval: Double, unit: IntervalUnit, warning: Double, lastMeter: Double?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var intervalText by remember { mutableStateOf("50") }
    var warningText by remember { mutableStateOf("10") }
    var selectedUnit by remember { mutableStateOf(IntervalUnit.HOURS) }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Service Schedule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Service Name *") }, placeholder = { Text("e.g. Grease Spindles") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = intervalText, onValueChange = { intervalText = it },
                        label = { Text("Every") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = selectedUnit.label, onValueChange = {}, readOnly = true,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable), singleLine = true
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            IntervalUnit.entries.forEach { u ->
                                DropdownMenuItem(text = { Text(u.label) }, onClick = { selectedUnit = u; expanded = false })
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = warningText, onValueChange = { warningText = it },
                    label = { Text("Warn when within (${selectedUnit.shortLabel})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        intervalText.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 50.0,
                        selectedUnit,
                        warningText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 10.0,
                        if (selectedUnit == IntervalUnit.DAYS) null else currentMeter
                    )
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditPartDialog(
    title: String,
    initial: ProfilePartItem? = null,
    onDismiss: () -> Unit,
    onSave: (oem: String, alt: String, name: String, type: String, supplier: String, cost: Double, qty: Int, notes: String) -> Unit
) {
    var oem by remember { mutableStateOf(initial?.oemNumber ?: "") }
    var alt by remember { mutableStateOf(initial?.altNumber ?: "") }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var type by remember { mutableStateOf(initial?.partType ?: PartTypes.ALL.first()) }
    var supplier by remember { mutableStateOf(initial?.supplier ?: "") }
    var costText by remember { mutableStateOf(initial?.unitCost?.toString() ?: "") }
    var qtyText by remember { mutableStateOf((initial?.quantity ?: 1).toString()) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = oem, onValueChange = { oem = it }, label = { Text("OEM Part # *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = alt, onValueChange = { alt = it }, label = { Text("Alternate / Aftermarket #") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Part Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = type, onValueChange = {}, readOnly = true, label = { Text("Part Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable), singleLine = true
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        PartTypes.ALL.forEach { t ->
                            DropdownMenuItem(text = { Text(t) }, onClick = { type = t; expanded = false })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = qtyText, onValueChange = { qtyText = it.filter { c -> c.isDigit() } }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = costText, onValueChange = { costText = it }, label = { Text("Cost ($)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Supplier") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Fitment Notes") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(oem, alt, name, type, supplier, costText.toDoubleOrNull() ?: 0.0, qtyText.toIntOrNull() ?: 1, notes)
                },
                enabled = oem.isNotBlank() && name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
