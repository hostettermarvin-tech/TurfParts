package com.example.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.EquipmentCategory
import com.example.data.model.IntervalUnit
import com.example.data.model.MeterUnit
import com.example.data.model.PartCatalogItem
import com.example.data.model.PartTypes
import com.example.data.model.RuleTemplate
import com.example.ui.theme.ForestGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogPartDialog(
    initial: PartCatalogItem? = null,
    onDismiss: () -> Unit,
    onSave: (id: Long, oem: String, alt: String, name: String, type: String, supplier: String, cost: Double, notes: String) -> Unit
) {
    var oem by remember { mutableStateOf(initial?.oemNumber ?: "") }
    var alt by remember { mutableStateOf(initial?.altNumber ?: "") }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var type by remember { mutableStateOf(initial?.partType ?: PartTypes.ALL.first()) }
    var supplier by remember { mutableStateOf(initial?.supplier ?: "") }
    var cost by remember { mutableStateOf(initial?.unitCost?.toString() ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Catalog Part" else "Edit Catalog Part") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = oem, onValueChange = { oem = it }, label = { Text("OEM Part # *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = alt, onValueChange = { alt = it }, label = { Text("Alternate / Aftermarket #") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Part Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = type, onValueChange = {}, readOnly = true, label = { Text("Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable), singleLine = true
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        PartTypes.ALL.forEach { t ->
                            DropdownMenuItem(text = { Text(t) }, onClick = { type = t; expanded = false })
                        }
                    }
                }
                OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Supplier") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Unit Cost ($)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(initial?.id ?: 0L, oem, alt, name, type, supplier, cost.toDoubleOrNull() ?: 0.0, notes) },
                enabled = oem.isNotBlank() && name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleTemplateDialog(
    initial: RuleTemplate? = null,
    categories: List<EquipmentCategory>,
    catalogParts: List<PartCatalogItem>,
    onDismiss: () -> Unit,
    onSave: (
        id: Long,
        categoryId: Long,
        brand: String,
        model: String,
        engineSpec: String,
        oilSpec: String,
        fuelSpec: String,
        meterUnit: MeterUnit,
        notes: String,
        partsWithQty: List<Pair<Long, Int>>,
        schedules: List<Triple<String, Double, Pair<IntervalUnit, Double>>>
    ) -> Unit
) {
    var selectedCategory by remember {
        mutableStateOf(categories.firstOrNull { it.id == initial?.categoryId } ?: categories.firstOrNull())
    }
    var catExpanded by remember { mutableStateOf(false) }
    var brand by remember { mutableStateOf(initial?.brand ?: "") }
    var model by remember { mutableStateOf(initial?.model ?: "") }
    var engine by remember { mutableStateOf(initial?.engineSpec ?: "") }
    var oil by remember { mutableStateOf(initial?.oilSpec ?: "") }
    var fuel by remember { mutableStateOf(initial?.fuelSpec ?: "") }
    var meterUnit by remember { mutableStateOf(initial?.defaultMeterUnit ?: MeterUnit.HOURS) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var defaultServiceInterval by remember {
        mutableStateOf(initial?.schedules?.firstOrNull()?.intervalValue?.toInt()?.toString() ?: "100")
    }
    var defaultServiceName by remember {
        mutableStateOf(initial?.schedules?.firstOrNull()?.serviceName ?: "Routine Oil & Filter Service")
    }

    val firstSchedule = initial?.schedules?.firstOrNull()
    val serviceUnit = when {
        firstSchedule != null && (firstSchedule.intervalUnit == IntervalUnit.DAYS || meterUnit == initial.defaultMeterUnit) ->
            firstSchedule.intervalUnit
        meterUnit == MeterUnit.MILES -> IntervalUnit.MILES
        else -> IntervalUnit.HOURS
    }

    val selectedPartIds = remember {
        mutableStateMapOf<Long, Int>().apply {
            initial?.parts?.forEach { put(it.part.id, it.quantity) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Brand/Model Rule" else "Edit Rule Template") },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = it }) {
                    OutlinedTextField(
                        value = selectedCategory?.name ?: "Select category",
                        onValueChange = {}, readOnly = true, label = { Text("Category *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable), singleLine = true
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        categories.forEach { cat ->
                            DropdownMenuItem(text = { Text("${cat.name} (${cat.rangeStart}-${cat.rangeEnd})") }, onClick = {
                                selectedCategory = cat
                                catExpanded = false
                            })
                        }
                    }
                }
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Brand *") }, placeholder = { Text("e.g. Scag, Stihl, Ford") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model *") }, placeholder = { Text("e.g. Turf Tiger II") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = engine, onValueChange = { engine = it }, label = { Text("Engine / Spec") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = oil, onValueChange = { oil = it }, label = { Text("Oil Spec") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = fuel, onValueChange = { fuel = it }, label = { Text("Fuel Spec") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MeterUnit.entries.forEach { mu ->
                        TextButton(onClick = { meterUnit = mu }) {
                            Text(if (meterUnit == mu) "● ${mu.label}" else "○ ${mu.label}", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                OutlinedTextField(value = defaultServiceName, onValueChange = { defaultServiceName = it }, label = { Text("Default Service Interval") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = defaultServiceInterval, onValueChange = { defaultServiceInterval = it.filter { c -> c.isDigit() } },
                    label = { Text("Every (${serviceUnit.shortLabel})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())

                Text("Match Parts from Catalog (${selectedPartIds.size} selected)", style = MaterialTheme.typography.titleSmall)
                catalogParts.forEach { p ->
                    val checked = selectedPartIds.containsKey(p.id)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { on -> if (on) selectedPartIds[p.id] = 1 else selectedPartIds.remove(p.id) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.bodySmall)
                            Text(p.oemNumber, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val catId = selectedCategory?.id ?: return@Button
                    val intVal = defaultServiceInterval.toDoubleOrNull()?.coerceAtLeast(5.0) ?: 100.0
                    val warning = firstSchedule
                        ?.takeIf { it.intervalValue == intVal && it.intervalUnit == serviceUnit }
                        ?.warningThreshold
                        ?: (intVal * 0.15).coerceAtLeast(2.0)
                    val schedules = buildList {
                        if (defaultServiceName.isNotBlank()) {
                            add(Triple(defaultServiceName, intVal, serviceUnit to warning))
                        }
                        initial?.schedules?.drop(1)?.forEach {
                            add(Triple(it.serviceName, it.intervalValue, it.intervalUnit to it.warningThreshold))
                        }
                    }
                    onSave(
                        initial?.id ?: 0L,
                        catId,
                        brand,
                        model,
                        engine,
                        oil,
                        fuel,
                        meterUnit,
                        notes,
                        selectedPartIds.entries.map { it.key to it.value },
                        schedules
                    )
                },
                enabled = selectedCategory != null && brand.isNotBlank() && model.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text("Save Rule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ChangePinDialog(
    onDismiss: () -> Unit,
    onChangePin: (current: String, newPin: String) -> Unit
) {
    var current by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change Admin PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = current, onValueChange = { current = it.filter { c -> c.isDigit() }.take(6) }, label = { Text("Current PIN") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = newPin, onValueChange = { newPin = it.filter { c -> c.isDigit() }.take(6) }, label = { Text("New PIN (4–6 digits)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = confirm, onValueChange = { confirm = it.filter { c -> c.isDigit() }.take(6) }, label = { Text("Confirm New PIN") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onChangePin(current, newPin) },
                enabled = current.length >= 4 && newPin.length in 4..6 && newPin == confirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text("Update PIN") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
