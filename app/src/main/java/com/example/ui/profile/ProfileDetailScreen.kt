package com.example.ui.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiLookupState
import com.example.data.ai.AiPartSuggestion
import com.example.data.model.EquipmentProfileDetail
import com.example.data.model.EquipmentStatus
import com.example.data.model.IntervalUnit
import com.example.data.model.PartPurchase
import com.example.data.model.PdfDocumentInfo
import com.example.data.model.PdfSource
import com.example.data.model.ProfilePartItem
import com.example.data.model.ProfileServiceSchedule
import com.example.data.model.ServiceLog
import com.example.data.model.ServiceScheduleStatus
import com.example.data.model.TempPurpose
import com.example.data.parts.BuyPartTarget
import com.example.data.pdf.DiscoveredWebSource
import com.example.data.pdf.ManufacturerPortals
import com.example.data.repository.ManualFetchOutcome
import com.example.ui.ai.AiPartsLookupSheet
import com.example.ui.components.CategoryAvatar
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.PendingDelete
import com.example.ui.components.ServiceAlertBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.components.formatDateShort
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatMeter
import com.example.ui.parts.PartBuySheet
import com.example.ui.theme.AlertRed
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ForestGreenContainer
import com.example.ui.theme.MonoStyles
import com.example.ui.theme.OnForestGreenContainer
import com.example.ui.theme.SageBorder
import com.example.ui.theme.SoftSageSurface
import com.example.ui.theme.TurfEmerald
import com.example.ui.theme.WorkshopAmber
import com.example.ui.theme.WorkshopAmberContainer

private enum class ProfileTab(val label: String) {
    PARTS("Parts"),
    PURCHASES("Purchases"),
    SERVICE("Service")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileDetailScreen(
    profile: EquipmentProfileDetail?,
    aiState: AiLookupState,
    onBack: () -> Unit,
    onOpenPdf: (PdfDocumentInfo) -> Unit,
    onShareText: (EquipmentProfileDetail) -> String,
    onStatusChange: (EquipmentStatus) -> Unit,
    onUpdateMeter: (Double) -> Unit,
    onSavePart: (Long, String, String, String, String, String, Double, Int, String) -> Unit,
    onDeletePart: (Long) -> Unit,
    onSavePurchase: (Long, Long?, String, String, Int, Double, String, String, Long, String) -> Unit,
    onDeletePurchase: (Long) -> Unit,
    onSaveSchedule: (String, Double, IntervalUnit, Double, Double?) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onLogService: (Long?, String, Double, String, String, Double, String, Boolean) -> Unit,
    onDeleteServiceLog: (Long) -> Unit,
    onAttachUnitPdf: (android.net.Uri) -> Unit,
    onUnlinkPdf: (Long) -> Unit,
    onGeneratePrintablePdf: ((PdfDocumentInfo) -> Unit) -> Unit,
    isFetchingPdf: Boolean = false,
    isCheckingSite: Boolean = false,
    pdfFetchStatus: ManualFetchOutcome? = null,
    onFetchFullBreakdownPdf: () -> Unit = {},
    onImportPdfUrl: (String) -> Unit = {},
    onRetryDownloadSource: (DiscoveredWebSource) -> Unit = {},
    onOpenManufacturerSite: ((String) -> Unit) -> Unit = {},
    onPromoteToFleet: () -> Unit = {},
    onAiSearch: (String) -> Unit,
    onAiReset: () -> Unit,
    onSaveAiSuggestion: (AiPartSuggestion) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(ProfileTab.PARTS) }
    var partTypeFilter by remember { mutableStateOf<String?>(null) }
    var partSearchQuery by remember { mutableStateOf("") }
    var buyPartTarget by remember { mutableStateOf<BuyPartTarget?>(null) }
    var showAiSheet by remember { mutableStateOf(false) }
    var showAddPartDialog by remember { mutableStateOf(false) }
    var editingPart by remember { mutableStateOf<ProfilePartItem?>(null) }
    var pendingDelete by remember { mutableStateOf<PendingDelete?>(null) }
    var showMeterDialog by remember { mutableStateOf(false) }
    var showStatusDialog by remember { mutableStateOf(false) }
    var purchaseDialogPart by remember { mutableStateOf<ProfilePartItem?>(null) }
    var showNewPurchaseDialog by remember { mutableStateOf(false) }
    var editingPurchase by remember { mutableStateOf<PartPurchase?>(null) }
    var showLogServiceDialog by remember { mutableStateOf(false) }
    var completingSchedule by remember { mutableStateOf<ProfileServiceSchedule?>(null) }
    var showAddScheduleDialog by remember { mutableStateOf(false) }
    var showImportUrlDialog by remember { mutableStateOf(false) }
    var importUrlInput by remember { mutableStateOf("") }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onAttachUnitPdf(uri)
    }

    if (profile == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Loading machine profile…", style = MaterialTheme.typography.bodyLarge)
        }
        return
    }

    val partTypes = remember(profile.parts) { profile.parts.map { it.partType }.distinct().sorted() }
    val filteredParts = remember(profile.parts, partTypeFilter, partSearchQuery) {
        val query = partSearchQuery.trim().lowercase()
        profile.parts.filter { part ->
            val matchesType = partTypeFilter == null || part.partType == partTypeFilter
            val matchesQuery = query.isEmpty() ||
                part.name.lowercase().contains(query) ||
                part.oemNumber.lowercase().contains(query) ||
                part.altNumber.lowercase().contains(query) ||
                part.supplier.lowercase().contains(query) ||
                part.partType.lowercase().contains(query) ||
                part.notes.lowercase().contains(query)
            matchesType && matchesQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = "#${profile.unitNumber}",
                            style = MonoStyles.UnitBadge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "${profile.brand} ${profile.model}",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = profile.categoryName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                IconButton(onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, onShareText(profile))
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share Parts List"))
                }) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share parts list", tint = MaterialTheme.colorScheme.primary)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Pinned Machine Summary + Meter Reading Strip
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                size = 48.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(onClick = { showStatusDialog = true }, shape = RoundedCornerShape(999.dp)) {
                                        StatusPill(status = profile.status)
                                    }
                                    if (profile.worstServiceStatus != ServiceScheduleStatus.ON_TRACK) {
                                        ServiceAlertBadge(status = profile.worstServiceStatus)
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = buildString {
                                        if (profile.modelYear != null) append("${profile.modelYear} · ")
                                        if (profile.serialNumber.isNotBlank()) append("S/N ${profile.serialNumber}")
                                        else append(if (profile.isAutoGenerated) "Auto-generated profile" else "Manual profile")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (profile.isTemporary) {
                            val purpose = TempPurpose.fromStored(profile.tempPurpose)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Temporary · ${purpose.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    if (profile.tempOwnerOrVendor.isNotBlank()) {
                                        Text(
                                            text = profile.tempOwnerOrVendor,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = onPromoteToFleet,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("profile_promote_to_fleet_button")
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("To Fleet")
                                }
                            }
                        }

                        // Compact Spec + Editable Meter Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("METER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    "${formatMeter(profile.currentMeterReading)} ${profile.meterUnit.shortLabel}",
                                    style = MonoStyles.UnitBadge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (profile.oilSpec.isNotBlank()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("OIL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(profile.oilSpec, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            OutlinedButton(
                                onClick = { showMeterDialog = true },
                                modifier = Modifier.heightIn(min = 40.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Update")
                            }
                        }
                    }
                }
            }

            // Pinned One-Click Full Parts Breakdown & Offline PDFs Hub
            item {
                val primaryBreakdownUrl = remember(profile.brand, profile.model, profile.modelYear) {
                    ManufacturerPortals.buildPrimaryBreakdownUrl(profile.brand, profile.model, profile.modelYear)
                }
                val primaryBreakdownLabel = remember(profile.brand, profile.model, profile.modelYear) {
                    ManufacturerPortals.primaryBreakdownLabel(profile.brand, profile.model, profile.modelYear)
                }
                val diagramsSearchUrl = remember(profile.brand, profile.model) {
                    ManufacturerPortals.buildPartsTreeSearchUrl(profile.brand, profile.model)
                }
                val pdfWebSearchUrl = remember(profile.brand, profile.model, profile.modelYear) {
                    ManufacturerPortals.buildDirectPdfSearchUrl(profile.brand, profile.model, profile.modelYear)
                }

                fun openExternalUrl(url: String) {
                    if (url.isBlank()) {
                        onShowMessage("No link available for this machine.")
                        return
                    }
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).apply {
                            addCategory(Intent.CATEGORY_BROWSABLE)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }.onFailure {
                        onShowMessage("No browser found to open $url")
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    text = "Full Parts Breakdown",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "One-click exploded diagrams & offline PDFs",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        // Primary One-Click Action: direct Google "<brand> <model> full parts breakdown" search
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Button(
                                onClick = { openExternalUrl(primaryBreakdownUrl) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("profile_open_full_breakdown_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Open Full Parts Breakdown",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = primaryBreakdownLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }

                        // Compact 1-click quick-links row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { openExternalUrl(diagramsSearchUrl) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_open_diagrams_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Text("Diagrams", color = MaterialTheme.colorScheme.primary, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = {
                                    onOpenManufacturerSite { liveUrl -> openExternalUrl(liveUrl) }
                                },
                                enabled = !isCheckingSite,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_open_mfr_site_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                if (isCheckingSite) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Text("Mfr Site", color = MaterialTheme.colorScheme.primary, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            OutlinedButton(
                                onClick = { openExternalUrl(pdfWebSearchUrl) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_web_pdf_search_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Text("PDF Web", color = MaterialTheme.colorScheme.primary, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        // Saved Offline PDFs
                        if (profile.pdfs.isNotEmpty()) {
                            Text(
                                text = "Saved Offline (${profile.pdfs.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            profile.pdfs.forEach { doc ->
                                Surface(
                                    onClick = { onOpenPdf(doc) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_pdf_item_${doc.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Rounded.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            val sourceBadge = when {
                                                doc.source == PdfSource.IMPORTED -> "Factory PDF"
                                                doc.title.contains("AI Parts Breakdown", ignoreCase = true) ||
                                                    doc.title.contains("Offline IPL", ignoreCase = true) ||
                                                    doc.title.contains("Local Fallback", ignoreCase = true) -> "AI Breakdown"
                                                doc.isCustomOverride -> "Unit Sheet"
                                                else -> "From Rule"
                                            }
                                            Text(doc.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${doc.pageCount} pg · ${formatFileSize(doc.fileSizeBytes)} · $sourceBadge",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (doc.source == PdfSource.IMPORTED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (doc.isCustomOverride) {
                                            IconButton(
                                                onClick = {
                                                    pendingDelete = PendingDelete(
                                                        "Remove this PDF?",
                                                        "${doc.title} will be removed from this unit. The saved file is deleted if nothing else uses it."
                                                    ) { onUnlinkPdf(doc.id) }
                                                }
                                            ) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove PDF", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Button(
                                            onClick = { onOpenPdf(doc) },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.heightIn(min = 40.dp)
                                        ) {
                                            Text("View")
                                        }
                                    }
                                }
                            }
                        }

                        // Compact offline PDF tools
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_attach_pdf_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Attach PDF", color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = {
                                    importUrlInput = ""
                                    showImportUrlDialog = true
                                },
                                enabled = !isFetchingPdf,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_import_pdf_url_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Icon(Icons.Rounded.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("From URL", color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onFetchFullBreakdownPdf,
                                enabled = !isFetchingPdf,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_fetch_full_pdf_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                            ) {
                                if (isFetchingPdf) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Saving…", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                                } else {
                                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save Offline PDF", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            OutlinedButton(
                                onClick = { onGeneratePrintablePdf { doc -> onOpenPdf(doc) } },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_generate_pdf_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Parts Sheet", color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        // Persistent inline fetch status (clean, no raw quota dumps)
                        pdfFetchStatus?.let { status ->
                            val isError = status is ManualFetchOutcome.Failed
                            val bannerBg = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface
                            val bannerFg = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                            val statusText = when (status) {
                                is ManualFetchOutcome.DownloadedOfficialPdf ->
                                    "Official manufacturer PDF downloaded (${status.pdf.pageCount} pg)."
                                is ManualFetchOutcome.GeneratedFullOfflinePdf ->
                                    "Saved ${status.pdf.pageCount}-page AI Breakdown (${status.partCount} parts across ${status.sectionCount} assemblies — not a factory PDF). ${status.fallbackReason}"
                                is ManualFetchOutcome.Failed ->
                                    "Fetch failed: ${status.message}"
                            }
                            val groundingNote = when (status) {
                                is ManualFetchOutcome.DownloadedOfficialPdf -> status.groundingNote
                                is ManualFetchOutcome.GeneratedFullOfflinePdf -> status.groundingNote
                                is ManualFetchOutcome.Failed -> status.groundingNote
                            }
                            val foundSources = when (status) {
                                is ManualFetchOutcome.DownloadedOfficialPdf -> emptyList()
                                is ManualFetchOutcome.GeneratedFullOfflinePdf -> status.discoveredSources
                                is ManualFetchOutcome.Failed -> status.discoveredSources
                            }
                            Surface(
                                color = bannerBg,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (isError) MaterialTheme.colorScheme.error.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth().testTag("profile_pdf_fetch_status")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = bannerFg
                                    )
                                    if (!groundingNote.isNullOrBlank()) {
                                        Text(
                                            text = "Search note: $groundingNote",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = bannerFg.copy(alpha = 0.8f)
                                        )
                                    }
                                    if (foundSources.isNotEmpty()) {
                                        Text(
                                            text = "Found Online Links (${foundSources.size})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        foundSources.take(5).forEachIndexed { idx, src ->
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = src.title.ifBlank { "Manufacturer Link" },
                                                            style = MaterialTheme.typography.labelMedium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = if (src.isDirectPdf) "Direct PDF · ${src.url}" else src.url,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { onRetryDownloadSource(src) },
                                                        enabled = !isFetchingPdf,
                                                        modifier = Modifier.testTag("profile_source_download_$idx")
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.Download,
                                                            contentDescription = "Try downloading PDF from ${src.title}",
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            runCatching {
                                                                val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(src.url))
                                                                context.startActivity(intent)
                                                            }.onFailure {
                                                                onShowMessage("Could not open link.")
                                                            }
                                                        },
                                                        modifier = Modifier.testTag("profile_source_open_$idx")
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.OpenInBrowser,
                                                            contentDescription = "Open ${src.title} in browser",
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Segmented Tabs: Parts | Purchases | Service
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ProfileTab.entries.forEachIndexed { idx, tab ->
                        val countLabel = when (tab) {
                            ProfileTab.PARTS -> "Parts (${profile.parts.size})"
                            ProfileTab.PURCHASES -> "Bought (${profile.purchases.size})"
                            ProfileTab.SERVICE -> "Service (${profile.serviceLogs.size})"
                        }
                        SegmentedButton(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = ProfileTab.entries.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("profile_tab_${tab.name.lowercase()}")
                        ) {
                            Text(countLabel, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // TAB 1: PARTS (+ Gemini AI Parts Search, Cost & Availability)
            if (selectedTab == ProfileTab.PARTS) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showAiSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("profile_ai_search_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("AI Part & Price")
                        }
                        OutlinedButton(
                            onClick = { showAddPartDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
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
                        value = partSearchQuery,
                        onValueChange = { partSearchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parts_search_input"),
                        placeholder = { Text("Search parts by name, part #, or supplier") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        trailingIcon = {
                            if (partSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { partSearchQuery = "" }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear part search")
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

                if (partTypes.size > 1) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = partTypeFilter == null,
                                    onClick = { partTypeFilter = null },
                                    label = { Text("All") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                            items(partTypes) { pt ->
                                FilterChip(
                                    selected = partTypeFilter == pt,
                                    onClick = { partTypeFilter = if (partTypeFilter == pt) null else pt },
                                    label = { Text(pt) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }
                    }
                }

                if (partSearchQuery.isNotBlank() || partTypeFilter != null) {
                    item {
                        Text(
                            text = "${filteredParts.size} of ${profile.parts.size} parts",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (filteredParts.isEmpty()) {
                    item {
                        EmptyHistoryCard(
                            icon = Icons.Rounded.Search,
                            title = if (partSearchQuery.isBlank()) "No parts match this filter" else "No parts match \"${partSearchQuery.trim()}\"",
                            subtitle = if (profile.parts.isEmpty()) {
                                "No parts are listed for this unit yet. Add a part or use AI Part & Price."
                            } else {
                                "Try a part name, OEM number, alternate number, or supplier."
                            }
                        )
                    }
                } else {
                    items(filteredParts, key = { it.id }) { part ->
                        PartCard(
                            part = part,
                            onCopyOem = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("OEM Part Number", part.oemNumber))
                                onShowMessage("Copied ${part.oemNumber}")
                            },
                            onLogPurchase = { purchaseDialogPart = part },
                            onBuy = {
                                buyPartTarget = BuyPartTarget(
                                    partName = part.name,
                                    oemNumber = part.oemNumber,
                                    altNumber = part.altNumber,
                                    brand = profile.brand,
                                    model = profile.model,
                                    supplier = part.supplier
                                )
                            },
                            onEdit = { editingPart = part },
                            onDelete = {
                                pendingDelete = PendingDelete("Delete part?", "${part.name} will be removed from this unit.") {
                                    onDeletePart(part.id)
                                }
                            }
                        )
                    }
                }
            }

            // TAB 2: PARTS PURCHASE HISTORY
            if (selectedTab == ProfileTab.PURCHASES) {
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
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("TOTAL SPENT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatCurrency(profile.totalPurchaseSpend), style = MonoStyles.UnitBadge, color = MaterialTheme.colorScheme.primary)
                            }
                            Column {
                                Text("ITEMS BOUGHT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${profile.totalPartsBoughtQty}", style = MonoStyles.UnitBadge)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("LAST ORDER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatDateShort(profile.lastPurchaseDate), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = { showNewPurchaseDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_log_purchase_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Rounded.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Log Part Purchase")
                    }
                }

                if (profile.purchases.isEmpty()) {
                    item {
                        EmptyHistoryCard(
                            icon = Icons.Rounded.ReceiptLong,
                            title = "No parts bought yet",
                            subtitle = "Track invoices, quantities, and spend whenever you order parts for Unit #${profile.unitNumber}."
                        )
                    }
                } else {
                    items(profile.purchases, key = { it.id }) { purchase ->
                        PurchaseHistoryCard(
                            purchase = purchase,
                            onEdit = { editingPurchase = purchase },
                            onDelete = {
                                pendingDelete = PendingDelete("Delete purchase?", "The purchase record for ${purchase.partName} will be removed.") {
                                    onDeletePurchase(purchase.id)
                                }
                            }
                        )
                    }
                }
            }

            // TAB 3: SERVICE SCHEDULES & PREVIOUS SERVICING LOG
            if (selectedTab == ProfileTab.SERVICE) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showLogServiceDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("profile_log_service_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Log Service")
                        }
                        OutlinedButton(
                            onClick = { showAddScheduleDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Schedule")
                        }
                    }
                }

                if (profile.schedules.isNotEmpty()) {
                    item {
                        Text(
                            text = "SERVICING SCHEDULES",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(profile.schedules, key = { it.id }) { sched ->
                        ServiceScheduleCard(
                            schedule = sched,
                            onComplete = { completingSchedule = sched },
                            onDelete = {
                                pendingDelete = PendingDelete("Delete schedule?", "${sched.serviceName} reminders will stop for this unit. Past service logs are kept.") {
                                    onDeleteSchedule(sched.id)
                                }
                            }
                        )
                    }
                }

                item {
                    Text(
                        text = "PREVIOUS SERVICING HISTORY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                if (profile.serviceLogs.isEmpty()) {
                    item {
                        EmptyHistoryCard(
                            icon = Icons.Rounded.History,
                            title = "No service events recorded",
                            subtitle = "Log oil changes, blade sharpening, and repairs to keep automatic due alerts accurate."
                        )
                    }
                } else {
                    items(profile.serviceLogs, key = { it.id }) { log ->
                        ServiceLogCard(
                            log = log,
                            meterShort = profile.meterUnit.shortLabel,
                            onDelete = {
                                pendingDelete = PendingDelete("Delete service log?", "If this was the latest ${log.serviceName}, its schedule goes back to the service before it.") {
                                    onDeleteServiceLog(log.id)
                                }
                            }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    // --- Dialogs & Sheets ---
    pendingDelete?.let { ConfirmDeleteDialog(it, onDismiss = { pendingDelete = null }) }

    editingPart?.let { part ->
        EditPartDialog(
            title = "Edit Unit Part",
            initial = part,
            onDismiss = { editingPart = null },
            onSave = { oem, alt, name, type, supplier, cost, qty, notes ->
                onSavePart(part.id, oem, alt, name, type, supplier, cost, qty, notes)
                editingPart = null
            }
        )
    }

    if (showAiSheet) {
        AiPartsLookupSheet(
            title = "AI Part Search & Cost Check",
            equipmentContext = "Unit #${profile.unitNumber} · ${profile.brand} ${profile.model}",
            brand = profile.brand,
            model = profile.model,
            aiState = aiState,
            saveButtonLabel = "Save to Unit Parts",
            onSearch = onAiSearch,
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

    if (showAddPartDialog) {
        EditPartDialog(
            title = "Add Custom Unit Part",
            onDismiss = { showAddPartDialog = false },
            onSave = { oem, alt, name, type, supplier, cost, qty, notes ->
                onSavePart(0L, oem, alt, name, type, supplier, cost, qty, notes)
                showAddPartDialog = false
            }
        )
    }

    if (purchaseDialogPart != null || showNewPurchaseDialog || editingPurchase != null) {
        LogPurchaseDialog(
            initialPart = purchaseDialogPart,
            existingPurchase = editingPurchase,
            unitParts = profile.parts,
            onDismiss = {
                purchaseDialogPart = null
                showNewPurchaseDialog = false
                editingPurchase = null
            },
            onSave = { id, catId, oem, name, qty, cost, supplier, po, date, notes ->
                onSavePurchase(id, catId, oem, name, qty, cost, supplier, po, date, notes)
                purchaseDialogPart = null
                showNewPurchaseDialog = false
                editingPurchase = null
            }
        )
    }

    if (showLogServiceDialog || completingSchedule != null) {
        LogServiceDialog(
            currentMeter = profile.currentMeterReading,
            meterUnit = profile.meterUnit,
            schedules = profile.schedules,
            initialSchedule = completingSchedule,
            onDismiss = {
                showLogServiceDialog = false
                completingSchedule = null
            },
            onSave = { schedId, name, meter, tech, partsUsed, cost, notes, updateMeter ->
                onLogService(schedId, name, meter, tech, partsUsed, cost, notes, updateMeter)
                showLogServiceDialog = false
                completingSchedule = null
            }
        )
    }

    if (showAddScheduleDialog) {
        AddScheduleDialog(
            currentMeter = profile.currentMeterReading,
            onDismiss = { showAddScheduleDialog = false },
            onSave = { name, interval, unit, warn, lastMeter ->
                onSaveSchedule(name, interval, unit, warn, lastMeter)
                showAddScheduleDialog = false
            }
        )
    }

    if (showImportUrlDialog) {
        AlertDialog(
            onDismissRequest = { showImportUrlDialog = false },
            title = { Text("Save PDF from URL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste a direct link to a manufacturer parts manual (.pdf) or manuals page. TurfParts will download and store it offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = importUrlInput,
                        onValueChange = { importUrlInput = it },
                        label = { Text("HTTPS PDF or manual page URL") },
                        placeholder = { Text("https://…/parts-manual.pdf") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_pdf_url_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = importUrlInput.trim()
                        if (trimmed.isNotBlank()) {
                            onImportPdfUrl(trimmed)
                        }
                        showImportUrlDialog = false
                    },
                    enabled = importUrlInput.trim().startsWith("http", ignoreCase = true),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("profile_pdf_url_confirm_button")
                ) { Text("Download PDF") }
            },
            dismissButton = {
                TextButton(onClick = { showImportUrlDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showMeterDialog) {
        var meterInput by remember { mutableStateOf(profile.currentMeterReading.toInt().toString()) }
        AlertDialog(
            onDismissRequest = { showMeterDialog = false },
            title = { Text("Update Meter Reading") },
            text = {
                OutlinedTextField(
                    value = meterInput,
                    onValueChange = { meterInput = it },
                    label = { Text("Current ${profile.meterUnit.label}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        meterInput.toDoubleOrNull()?.let { onUpdateMeter(it) }
                        showMeterDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) { Text("Update") }
            },
            dismissButton = { TextButton(onClick = { showMeterDialog = false }) { Text("Cancel") } }
        )
    }

    if (showStatusDialog) {
        AlertDialog(
            onDismissRequest = { showStatusDialog = false },
            title = { Text("Equipment Status") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EquipmentStatus.entries.forEach { st ->
                        Surface(
                            onClick = {
                                onStatusChange(st)
                                showStatusDialog = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (profile.status == st) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(st.label, style = MaterialTheme.typography.titleSmall)
                                if (profile.status == st) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showStatusDialog = false }) { Text("Close") } }
        )
    }

    buyPartTarget?.let { target ->
        PartBuySheet(target = target, onDismiss = { buyPartTarget = null })
    }
}

@Composable
private fun PartCard(
    part: ProfilePartItem,
    onCopyOem: () -> Unit,
    onLogPurchase: () -> Unit,
    onBuy: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(part.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
                        if (part.isCustomOverride) {
                            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    "Custom",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "Part #: ${part.oemNumber}",
                        style = MonoStyles.PartNumber,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    if (part.altNumber.isNotBlank()) {
                        Text(
                            text = "Alt: ${part.altNumber}",
                            style = MonoStyles.Metric,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onCopyOem) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy OEM number", tint = MaterialTheme.colorScheme.primary)
                }
            }

            Text(
                text = "Qty x${part.quantity} · ${formatCurrency(part.unitCost)} · ${part.supplier.ifBlank { part.partType }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (part.notes.isNotBlank()) {
                Text(part.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (part.isCustomOverride) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit custom part", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete custom part", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                TextButton(onClick = onLogPurchase, modifier = Modifier.heightIn(min = 44.dp)) {
                    Icon(Icons.Rounded.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Bought")
                }
                Spacer(Modifier.width(4.dp))
                Button(
                    onClick = onBuy,
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("part_buy_button_${part.id}"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Buy Online")
                }
            }
        }
    }
}

@Composable
private fun PurchaseHistoryCard(
    purchase: PartPurchase,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(purchase.partName, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "OEM: ${purchase.oemNumber}  ·  ${formatDateShort(purchase.purchaseDate)}",
                        style = MonoStyles.Metric,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = formatCurrency(purchase.totalCost),
                    style = MonoStyles.UnitBadge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = "Qty x${purchase.quantity} @ ${formatCurrency(purchase.unitCost)}" +
                    (if (purchase.supplier.isNotBlank()) " · ${purchase.supplier}" else "") +
                    (if (purchase.invoiceOrPoNumber.isNotBlank()) " · PO ${purchase.invoiceOrPoNumber}" else ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (purchase.notes.isNotBlank()) {
                Text(purchase.notes, style = MaterialTheme.typography.bodySmall)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit purchase", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete purchase", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ServiceScheduleCard(
    schedule: ProfileServiceSchedule,
    onComplete: () -> Unit,
    onDelete: () -> Unit
) {
    val barColor = when (schedule.status) {
        ServiceScheduleStatus.ON_TRACK -> MaterialTheme.colorScheme.secondary
        ServiceScheduleStatus.DUE_SOON -> MaterialTheme.colorScheme.tertiary
        ServiceScheduleStatus.OVERDUE -> MaterialTheme.colorScheme.error
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (schedule.status == ServiceScheduleStatus.OVERDUE) MaterialTheme.colorScheme.error.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(schedule.serviceName, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Every ${schedule.intervalValue.toInt()} ${schedule.intervalUnit.shortLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ServiceAlertBadge(status = schedule.status)
            }
            LinearProgressIndicator(
                progress = { schedule.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                val statusDetail = if (schedule.intervalUnit == IntervalUnit.DAYS) {
                    val rem = schedule.remainingValue?.toInt() ?: 0
                    if (rem <= 0) "Overdue by ${-rem} days" else "Due in $rem days"
                } else {
                    val rem = schedule.remainingValue?.toInt() ?: 0
                    val next = schedule.nextDueValue?.toInt() ?: 0
                    if (rem <= 0) "Overdue by ${-rem} ${schedule.intervalUnit.shortLabel} (due @ $next)"
                    else "Due in $rem ${schedule.intervalUnit.shortLabel} (@ $next)"
                }
                Text(
                    text = statusDetail,
                    style = MonoStyles.Metric,
                    color = barColor,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onComplete, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Complete")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete schedule", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceLogCard(
    log: ServiceLog,
    meterShort: String,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(log.serviceName, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${formatDateShort(log.serviceDate)} · ${formatMeter(log.meterReading)} $meterShort" +
                            if (log.technician.isNotBlank()) " · ${log.technician}" else "",
                        style = MonoStyles.Metric,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (log.laborAndPartsCost > 0) {
                    Text(formatCurrency(log.laborAndPartsCost), style = MonoStyles.Metric, color = MaterialTheme.colorScheme.primary)
                }
            }
            if (log.partsUsedSummary.isNotBlank()) {
                Text("Parts: ${log.partsUsedSummary}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            if (log.notes.isNotBlank()) {
                Text(log.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete service log", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun EmptyHistoryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
