package com.example.ui.admin

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiLookupState
import com.example.data.ai.AiPartSuggestion
import com.example.data.ai.SerialDecodeResult
import com.example.data.model.DataModeStatus
import com.example.data.model.EquipmentCategory
import com.example.data.model.IntervalUnit
import com.example.data.model.MeterUnit
import com.example.data.model.PartCatalogItem
import com.example.data.model.PdfDocumentInfo
import com.example.data.model.RuleTemplate
import com.example.data.parts.BuyPartTarget
import com.example.ui.ai.AiPartsLookupSheet
import com.example.ui.components.CategoryAvatar
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.PendingDelete
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatFileSize
import com.example.ui.parts.PartBuySheet
import com.example.ui.theme.AlertRed
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ForestGreenContainer
import com.example.ui.theme.MonoStyles
import com.example.ui.theme.OnForestGreenContainer
import com.example.ui.theme.SageBorder
import com.example.ui.theme.SoftSageSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    isUnlocked: Boolean,
    isDefaultPin: Boolean,
    pinError: String?,
    activeSubTab: AdminSubTab,
    categories: List<EquipmentCategory>,
    rules: List<RuleTemplate>,
    catalogParts: List<PartCatalogItem>,
    suggestedStartNumber: String,
    dataModeStatus: DataModeStatus,
    aiState: AiLookupState,
    isFetchingPdf: Boolean = false,
    darkMode: Boolean = false,
    onToggleDarkMode: () -> Unit = {},
    onUnlockPin: (String) -> Unit,
    onClearPinError: () -> Unit,
    onLockAdmin: () -> Unit,
    onSelectSubTab: (AdminSubTab) -> Unit,
    onRefreshSuggestedNumber: (EquipmentCategory) -> Unit,
    onDecodeSerial: (String, String, String, (Result<SerialDecodeResult>) -> Unit) -> Unit = { _, _, _, _ -> },
    onGenerateProfiles: (Long, Int, Int, Double, Int?, Boolean, String, String, String, String, String) -> Unit,
    onCreateDirectFromSerial: (String, Long, String, String, Int?, String, Double, MeterUnit, String, String, String, String, String, Boolean) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onSaveCatalogPart: (Long, String, String, String, String, String, Double, String) -> Unit,
    onDeleteCatalogPart: (Long) -> Unit,
    onSaveRule: (Long, Long, String, String, String, String, String, MeterUnit, String, List<Pair<Long, Int>>, List<Triple<String, Double, Pair<IntervalUnit, Double>>>) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onSyncRule: (Long) -> Unit,
    onAttachPdfToRule: (Long, android.net.Uri) -> Unit,
    onUnlinkPdfFromRule: (Long, Long) -> Unit,
    onPreviewPdf: (PdfDocumentInfo) -> Unit,
    onChangePin: (String, String, (Boolean) -> Unit) -> Unit,
    onExportSnapshot: ((Intent) -> Unit) -> Unit,
    onResetSampleFleet: () -> Unit,
    onClearAllData: () -> Unit,
    onAiSearch: (String, String, String, String) -> Unit,
    onAiReset: () -> Unit,
    onSaveAiSuggestion: (AiPartSuggestion) -> Unit
) {
    if (!isUnlocked) {
        AdminPinGate(
            isDefaultPin = isDefaultPin,
            pinError = pinError,
            onSubmitPin = onUnlockPin,
            onClearError = onClearPinError
        )
        return
    }

    val context = LocalContext.current
    var showRuleDialog by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<RuleTemplate?>(null) }
    var showPartDialog by remember { mutableStateOf(false) }
    var editingPart by remember { mutableStateOf<PartCatalogItem?>(null) }
    var catalogSearchQuery by remember { mutableStateOf("") }
    var buyTarget by remember { mutableStateOf<BuyPartTarget?>(null) }
    var showAiSheet by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<PendingDelete?>(null) }
    var pendingPdfRuleId by remember { mutableStateOf<Long?>(null) }

    val filteredCatalogParts = remember(catalogParts, catalogSearchQuery) {
        val q = catalogSearchQuery.trim().lowercase()
        if (q.isEmpty()) catalogParts else catalogParts.filter { part ->
            part.name.lowercase().contains(q) ||
                part.oemNumber.lowercase().contains(q) ||
                part.altNumber.lowercase().contains(q) ||
                part.supplier.lowercase().contains(q) ||
                part.partType.lowercase().contains(q) ||
                part.notes.lowercase().contains(q)
        }
    }

    val rulePdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val rId = pendingPdfRuleId
        if (uri != null && rId != null) {
            onAttachPdfToRule(rId, uri)
        }
        pendingPdfRuleId = null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header with Lock button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Admin Console", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                    Text(
                        "Rules, PDFs, auto-generator & local vault",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onLockAdmin,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("admin_lock_button")
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Lock")
                }
            }
        }

        // Sub-Tab Selector
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                AdminSubTab.entries.forEachIndexed { idx, tab ->
                    SegmentedButton(
                        selected = activeSubTab == tab,
                        onClick = { onSelectSubTab(tab) },
                        shape = SegmentedButtonDefaults.itemShape(idx, AdminSubTab.entries.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}")
                    ) {
                        Text(tab.label, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // 1. AUTO-GENERATOR TAB
        if (activeSubTab == AdminSubTab.GENERATE) {
            item {
                AutoGenerateCard(
                    categories = categories,
                    rules = rules,
                    suggestedStartNumber = suggestedStartNumber,
                    isFetchingPdf = isFetchingPdf,
                    onCategoryChanged = onRefreshSuggestedNumber,
                    onDecodeSerial = onDecodeSerial,
                    onGenerate = onGenerateProfiles,
                    onCreateDirectFromSerial = onCreateDirectFromSerial
                )
            }
        }

        // 2. RULES TAB (Brand + Model + Category + PDFs + Sync)
        if (activeSubTab == AdminSubTab.RULES) {
            item {
                Button(
                    onClick = { editingRule = null; showRuleDialog = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_new_rule_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Brand / Model Rule")
                }
            }
            items(rules, key = { it.id }) { rule ->
                RuleCard(
                    rule = rule,
                    onEdit = { editingRule = rule; showRuleDialog = true },
                    onAttachPdf = {
                        pendingPdfRuleId = rule.id
                        rulePdfPicker.launch(arrayOf("application/pdf"))
                    },
                    onPreviewPdf = onPreviewPdf,
                    onUnlinkPdf = { pdfId -> onUnlinkPdfFromRule(rule.id, pdfId) },
                    onSync = { onSyncRule(rule.id) },
                    onDelete = {
                        pendingDelete = PendingDelete(
                            "Delete this rule?",
                            "${rule.brand} ${rule.model} will no longer be available for generating units. Existing units are kept."
                        ) { onDeleteRule(rule.id) }
                    }
                )
            }
        }

        // 3. MASTER PARTS CATALOG (+ Gemini AI Search)
        if (activeSubTab == AdminSubTab.PARTS) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showAiSheet = true },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_ai_lookup_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("AI Lookup")
                    }
                    OutlinedButton(
                        onClick = { editingPart = null; showPartDialog = true },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Part")
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = catalogSearchQuery,
                    onValueChange = { catalogSearchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_parts_search_input"),
                    placeholder = { Text("Search catalog by name, part #, or supplier") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    },
                    trailingIcon = {
                        if (catalogSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { catalogSearchQuery = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear catalog search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )
            }
            if (catalogSearchQuery.isNotBlank()) {
                item {
                    Text(
                        text = "${filteredCatalogParts.size} of ${catalogParts.size} parts",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (filteredCatalogParts.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Text("No matching parts", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Try a different part name, OEM number, or supplier.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredCatalogParts, key = { it.id }) { part ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(part.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Part #: ${part.oemNumber}${if (part.altNumber.isNotBlank()) " · Alt ${part.altNumber}" else ""}",
                                    style = MonoStyles.PartNumber,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${part.partType} · ${formatCurrency(part.unitCost)} · ${part.supplier}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    buyTarget = BuyPartTarget(
                                        partName = part.name,
                                        oemNumber = part.oemNumber,
                                        altNumber = part.altNumber,
                                        supplier = part.supplier
                                    )
                                },
                                modifier = Modifier.testTag("admin_catalog_buy_button_${part.id}")
                            ) {
                                Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Buy part online", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { editingPart = part; showPartDialog = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit part", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = {
                                    pendingDelete = PendingDelete(
                                        "Delete catalog part?",
                                        "${part.name} (${part.oemNumber}) will be removed from the master catalog."
                                    ) { onDeleteCatalogPart(part.id) }
                                }
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete part", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // 4. SETTINGS (PIN, Offline PDF Vault, Local Only v1 / v2 Export, Reset/Clear)
        if (activeSubTab == AdminSubTab.SETTINGS) {
            // Appearance
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = if (darkMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dark Mode", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (darkMode) "Dark colors enabled" else "Light colors enabled",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = darkMode,
                            onCheckedChange = { onToggleDarkMode() },
                            modifier = Modifier.testTag("admin_dark_mode_switch")
                        )
                    }
                }
            }

            // Storage Mode & v2 Readiness Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(dataModeStatus.modeLabel, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Text(
                            dataModeStatus.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${dataModeStatus.profileCount} Units · ${dataModeStatus.ruleCount} Rules · ${dataModeStatus.catalogPartCount} Parts · ${dataModeStatus.purchaseCount} Purchases · ${dataModeStatus.serviceLogCount} Service Logs",
                            style = MonoStyles.Metric,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Button(
                            onClick = {
                                onExportSnapshot { intent ->
                                    context.startActivity(Intent.createChooser(intent, "Export TurfParts JSON Snapshot"))
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_export_json_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export JSON Snapshot")
                        }
                    }
                }
            }

            // Offline PDF Vault Summary
            item {
                val vault = dataModeStatus.pdfVault
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Offline PDF Vault", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            "${vault.totalDocuments} PDF(s) stored locally · ${formatFileSize(vault.totalBytes)}",
                            style = MonoStyles.Metric,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "${vault.importedCount} imported manual(s) · ${vault.generatedCount} generated breakdown sheet(s)" +
                                if (vault.missingFilesCount > 0) " · ${vault.missingFilesCount} missing" else " · All verified",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Security & Reset Controls
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { showPinDialog = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isDefaultPin) "Change Starter PIN (1234)" else "Change Admin PIN")
                        }
                        OutlinedButton(
                            onClick = { showResetConfirm = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reset to Sample Fleet & PDFs")
                        }
                        OutlinedButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clear All Local Data")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    // Dialogs
    pendingDelete?.let { ConfirmDeleteDialog(it, onDismiss = { pendingDelete = null }) }

    if (showRuleDialog) {
        RuleTemplateDialog(
            initial = editingRule,
            categories = categories,
            catalogParts = catalogParts,
            onDismiss = { showRuleDialog = false },
            onSave = { id, catId, brand, model, eng, oil, fuel, unit, notes, parts, scheds ->
                onSaveRule(id, catId, brand, model, eng, oil, fuel, unit, notes, parts, scheds)
                showRuleDialog = false
            }
        )
    }

    if (showPartDialog) {
        CatalogPartDialog(
            initial = editingPart,
            onDismiss = { showPartDialog = false },
            onSave = { id, oem, alt, name, type, supplier, cost, notes ->
                onSaveCatalogPart(id, oem, alt, name, type, supplier, cost, notes)
                showPartDialog = false
            }
        )
    }

    buyTarget?.let { target ->
        PartBuySheet(target = target, onDismiss = { buyTarget = null })
    }

    if (showAiSheet) {
        AiPartsLookupSheet(
            title = "AI Catalog Part Lookup",
            equipmentContext = "Search any landscaping machine or OEM number",
            aiState = aiState,
            saveButtonLabel = "Save to Master Catalog",
            onSearch = { q -> onAiSearch("Landscaping Equipment", "", "", q) },
            onSaveSuggestion = {
                onSaveAiSuggestion(it)
                showAiSheet = false
                onAiReset()
            },
            onDismiss = {
                showAiSheet = false
                onAiReset()
            }
        )
    }

    if (showPinDialog) {
        ChangePinDialog(
            onDismiss = { showPinDialog = false },
            onChangePin = { cur, next ->
                onChangePin(cur, next) { ok -> if (ok) showPinDialog = false }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset to Sample Fleet?") },
            text = { Text("This replaces current local data with the starter landscaping fleet, PDFs, purchase records, and service logs.") },
            confirmButton = {
                Button(onClick = { onResetSampleFleet(); showResetConfirm = false }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) {
                    Text("Reset")
                }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear All Local Data?") },
            text = { Text("This permanently removes all equipment profiles, PDFs, purchases, and service history from this device.") },
            confirmButton = {
                Button(
                    onClick = { onClearAllData(); showClearConfirm = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AutoGenerateCard(
    categories: List<EquipmentCategory>,
    rules: List<RuleTemplate>,
    suggestedStartNumber: String,
    isFetchingPdf: Boolean,
    onCategoryChanged: (EquipmentCategory) -> Unit,
    onDecodeSerial: (String, String, String, (Result<SerialDecodeResult>) -> Unit) -> Unit,
    onGenerate: (Long, Int, Int, Double, Int?, Boolean, String, String, String, String, String) -> Unit,
    onCreateDirectFromSerial: (String, Long, String, String, Int?, String, Double, MeterUnit, String, String, String, String, String, Boolean) -> Unit
) {
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    val selectedCategory = categories.firstOrNull { it.id == selectedCategoryId } ?: categories.firstOrNull()
    var catExpanded by remember { mutableStateOf(false) }
    val matchingRules = remember(rules, selectedCategory) {
        if (selectedCategory == null) rules else rules.filter { it.categoryId == selectedCategory.id }
    }
    var selectedRuleId by remember { mutableStateOf<Long?>(null) }
    val selectedRule = matchingRules.firstOrNull { it.id == selectedRuleId } ?: matchingRules.firstOrNull()
    var ruleExpanded by remember { mutableStateOf(false) }

    var serialText by remember { mutableStateOf("") }
    var decodedResult by remember { mutableStateOf<SerialDecodeResult?>(null) }
    var isDecoding by remember { mutableStateOf(false) }
    var decodeError by remember { mutableStateOf<String?>(null) }
    var lastAutoDecodedVin by remember { mutableStateOf("") }
    var useDirectFromDecoded by remember { mutableStateOf(false) }

    var startNumber by remember(suggestedStartNumber) { mutableStateOf(suggestedStartNumber) }
    var countText by remember { mutableStateOf("1") }
    var meterText by remember { mutableStateOf("0") }
    var yearText by remember { mutableStateOf("2026") }
    var autoFetchPdf by remember { mutableStateOf(true) }

    fun triggerDecode() {
        val clean = serialText.trim().uppercase().replace(Regex("[\\s-]"), "")
        if (clean.length < 4 || isDecoding) return
        isDecoding = true
        decodeError = null
        decodedResult = null
        useDirectFromDecoded = false
        onDecodeSerial(clean, "", "") decoded@{ res ->
            isDecoding = false
            // The serial was edited while the lookup ran, so this answer is for a different machine
            if (serialText.trim().uppercase().replace(Regex("[\\s-]"), "") != clean) return@decoded
            res.onSuccess { decoded ->
                decodedResult = decoded
                if (decoded.modelYear != null) yearText = decoded.modelYear.toString()
                countText = "1"
                val matchedCat = categories.firstOrNull { cat ->
                    decoded.categoryName.isNotBlank() && (
                        cat.name.equals(decoded.categoryName, ignoreCase = true) ||
                            cat.name.contains(decoded.categoryName, ignoreCase = true) ||
                            decoded.categoryName.contains(cat.name, ignoreCase = true)
                        )
                }
                if (matchedCat != null) {
                    selectedCategoryId = matchedCat.id
                }
                val matchedRule = rules.firstOrNull { rule ->
                    decoded.brand.isNotBlank() && decoded.model.isNotBlank() &&
                        rule.brand.contains(decoded.brand, ignoreCase = true) &&
                        (rule.model.contains(decoded.model, ignoreCase = true) || decoded.model.contains(rule.model, ignoreCase = true))
                } ?: rules.firstOrNull { rule ->
                    decoded.brand.isNotBlank() && rule.brand.equals(decoded.brand, ignoreCase = true) &&
                        (matchedCat == null || rule.categoryId == matchedCat.id)
                }
                if (matchedRule != null) {
                    selectedCategoryId = matchedRule.categoryId
                    selectedRuleId = matchedRule.id
                    useDirectFromDecoded = false
                } else {
                    useDirectFromDecoded = decoded.brand.isNotBlank() && decoded.model.isNotBlank()
                }
            }.onFailure { err ->
                decodeError = err.message ?: "Could not auto-fill from this serial number."
            }
        }
    }

    LaunchedEffect(serialText) {
        val clean = serialText.trim().uppercase().replace(Regex("[\\s-]"), "")
        if (clean.length == 17 &&
            clean.matches(Regex("^[A-HJ-NPR-Z0-9]{17}$")) &&
            clean != lastAutoDecodedVin &&
            !isDecoding
        ) {
            lastAutoDecodedVin = clean
            triggerDecode()
        }
    }

    LaunchedEffect(selectedCategory) {
        selectedCategory?.let { onCategoryChanged(it) }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Auto-Generate Numbered Profiles", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(
                "Enter a Serial # or 17-char VIN to auto-fill specs, or match a Brand & Model rule.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = serialText,
                    onValueChange = {
                        val next = it.uppercase()
                        if (next != serialText) {
                            decodedResult = null
                            useDirectFromDecoded = false
                            decodeError = null
                        }
                        serialText = next
                    },
                    label = { Text("Serial # or VIN (auto-fill)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Search
                    ),
                    keyboardActions = KeyboardActions(onSearch = { triggerDecode() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_serial_input")
                )
                Button(
                    onClick = { triggerDecode() },
                    enabled = !isDecoding && serialText.trim().length >= 4,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(56.dp)
                        .testTag("admin_autofill_serial_button")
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

            decodeError?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            decodedResult?.let { decoded ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "${decoded.sourceLabel} · ${decoded.confidence}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${decoded.modelYear ?: ""} ${decoded.brand} ${decoded.model}".trim().ifBlank { "Partial match" },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        val specs = listOfNotNull(
                            decoded.engineSpec.takeIf { it.isNotBlank() }?.let { "Eng: $it" },
                            decoded.oilSpec.takeIf { it.isNotBlank() }?.let { "Oil: $it" },
                            decoded.fuelSpec.takeIf { it.isNotBlank() }?.let { "Fuel: $it" }
                        ).joinToString(" · ")
                        if (specs.isNotBlank()) {
                            Text(specs, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        if (decoded.notes.isNotBlank()) {
                            Text(decoded.notes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f))
                        }
                        if (decoded.brand.isNotBlank() && decoded.model.isNotBlank()) {
                            TextButton(
                                onClick = { useDirectFromDecoded = !useDirectFromDecoded },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    if (useDirectFromDecoded) "Using decoded details directly (tap to use Rule)" else "Use decoded details directly without Rule",
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = it }) {
                OutlinedTextField(
                    value = selectedCategory?.let { "${it.name} (${it.rangeStart}–${it.rangeEnd})" } ?: "No categories",
                    onValueChange = {}, readOnly = true, label = { Text("1. Category") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable), singleLine = true
                )
                ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                    categories.forEach { cat ->
                        DropdownMenuItem(text = { Text("${cat.name} (${cat.rangeStart}–${cat.rangeEnd})") }, onClick = {
                            selectedCategoryId = cat.id
                            catExpanded = false
                        })
                    }
                }
            }

            if (!useDirectFromDecoded) {
                ExposedDropdownMenuBox(expanded = ruleExpanded, onExpandedChange = { ruleExpanded = it }) {
                    OutlinedTextField(
                        value = selectedRule?.let { "${it.brand} ${it.model}" } ?: "No rule for this category",
                        onValueChange = {}, readOnly = true, label = { Text("2. Brand & Model Rule") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = ruleExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable), singleLine = true
                    )
                    ExposedDropdownMenu(expanded = ruleExpanded, onDismissRequest = { ruleExpanded = false }) {
                        matchingRules.forEach { rule ->
                            DropdownMenuItem(text = { Text("${rule.brand} ${rule.model}") }, onClick = {
                                selectedRuleId = rule.id
                                ruleExpanded = false
                            })
                        }
                    }
                }

                selectedRule?.let { rule ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Rule will auto-attach:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(
                                "${rule.parts.size} parts  ·  ${rule.pdfs.size} offline PDF(s)  ·  ${rule.schedules.size} service schedule(s)",
                                style = MonoStyles.Metric,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = startNumber, onValueChange = { startNumber = it.filter { c -> c.isDigit() } },
                    label = { Text("Start Unit #") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = countText, onValueChange = { countText = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("Qty (1–20)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.weight(1f),
                    enabled = !useDirectFromDecoded
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = meterText, onValueChange = { meterText = it },
                    label = { Text("Starting Meter") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = yearText, onValueChange = { yearText = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Year") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
            }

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
                        modifier = Modifier.testTag("admin_autofetch_switch")
                    )
                }
            }

            Button(
                onClick = {
                    val decoded = decodedResult
                    if (useDirectFromDecoded && decoded != null && selectedCategory != null) {
                        onCreateDirectFromSerial(
                            startNumber.trim(),
                            selectedCategory.id,
                            decoded.brand,
                            decoded.model,
                            yearText.toIntOrNull() ?: decoded.modelYear,
                            serialText.trim().uppercase(),
                            meterText.toDoubleOrNull() ?: 0.0,
                            decoded.meterUnit,
                            decoded.engineSpec,
                            decoded.oilSpec,
                            decoded.fuelSpec,
                            decoded.notes,
                            decoded.officialPortalUrl,
                            autoFetchPdf
                        )
                    } else {
                        val rule = selectedRule ?: return@Button
                        val start = startNumber.toIntOrNull() ?: return@Button
                        val qty = countText.toIntOrNull()?.coerceIn(1, 20) ?: 1
                        onGenerate(
                            rule.id,
                            start,
                            qty,
                            meterText.toDoubleOrNull() ?: 0.0,
                            yearText.toIntOrNull(),
                            autoFetchPdf,
                            serialText.trim().uppercase(),
                            decoded?.engineSpec.orEmpty(),
                            decoded?.oilSpec.orEmpty(),
                            decoded?.fuelSpec.orEmpty(),
                            decoded?.officialPortalUrl.orEmpty()
                        )
                    }
                },
                enabled = !isFetchingPdf && startNumber.isNotBlank() && (useDirectFromDecoded || selectedRule != null),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("admin_generate_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                if (isFetchingPdf) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Fetching Breakdown PDF…")
                } else {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (useDirectFromDecoded) "Create Profile From Serial" else "Generate Profile(s)")
                }
            }
        }
    }
}

@Composable
private fun RuleCard(
    rule: RuleTemplate,
    onEdit: () -> Unit,
    onAttachPdf: () -> Unit,
    onPreviewPdf: (PdfDocumentInfo) -> Unit,
    onUnlinkPdf: (Long) -> Unit,
    onSync: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CategoryAvatar(
                    iconKey = rule.categoryIconKey,
                    brand = rule.brand,
                    model = rule.model,
                    categoryName = rule.categoryName,
                    size = 42.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("${rule.brand} ${rule.model}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${rule.categoryName} · ${rule.matchingProfileCount} unit(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit rule", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete rule", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Text(
                "${rule.parts.size} parts · ${rule.pdfs.size} PDF(s) · ${rule.schedules.size} schedule(s)",
                style = MonoStyles.Metric,
                color = MaterialTheme.colorScheme.primary
            )

            rule.pdfs.forEach { pdf ->
                Surface(
                    onClick = { onPreviewPdf(pdf) },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${pdf.title} (${pdf.pageCount}p)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onUnlinkPdf(pdf.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove PDF", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onAttachPdf,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Attach PDF")
                }
                Button(
                    onClick = onSync,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sync Units")
                }
            }
        }
    }
}
