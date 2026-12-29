package com.example.ui.profile

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiLookupState
import com.example.data.ai.AiPartSuggestion
import com.example.data.ai.PartsAiService
import com.example.data.model.EquipmentProfileDetail
import com.example.data.model.EquipmentStatus
import com.example.data.model.IntervalUnit
import com.example.data.model.PdfDocumentInfo
import com.example.data.pdf.DiscoveredWebSource
import com.example.data.repository.EquipmentRepository
import com.example.data.repository.ManualFetchOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ProfileDetailVM"

class ProfileDetailViewModel(
    private val profileId: Long,
    private val repository: EquipmentRepository,
    private val partsAiService: PartsAiService
) : ViewModel() {

    val profileFlow: StateFlow<EquipmentProfileDetail?> = repository.observeProfileDetail(profileId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val _aiState = MutableStateFlow<AiLookupState>(AiLookupState.Idle)
    val aiState: StateFlow<AiLookupState> = _aiState.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _isFetchingPdf = MutableStateFlow(false)
    val isFetchingPdf: StateFlow<Boolean> = _isFetchingPdf.asStateFlow()

    private val _pdfFetchStatus = MutableStateFlow<ManualFetchOutcome?>(null)
    val pdfFetchStatus: StateFlow<ManualFetchOutcome?> = _pdfFetchStatus.asStateFlow()

    private val _isCheckingSite = MutableStateFlow(false)
    val isCheckingSite: StateFlow<Boolean> = _isCheckingSite.asStateFlow()

    fun consumeMessage() {
        _message.value = null
    }

    fun clearPdfFetchStatus() {
        _pdfFetchStatus.value = null
    }

    fun updateStatus(status: EquipmentStatus) {
        viewModelScope.launch {
            repository.updateProfileStatus(profileId, status)
            _message.value = "Status updated to ${status.label}"
        }
    }

    fun updateMeterReading(newReading: Double) {
        viewModelScope.launch {
            repository.updateProfileMeter(profileId, newReading)
            _message.value = "Meter reading updated"
        }
    }

    fun updateNotes(notes: String, serial: String) {
        viewModelScope.launch {
            repository.updateProfileNotes(profileId, notes, serial)
            _message.value = "Machine notes saved"
        }
    }

    fun saveCustomPart(
        partId: Long = 0L,
        oemNumber: String,
        altNumber: String,
        name: String,
        partType: String,
        supplier: String,
        unitCost: Double,
        quantity: Int,
        notes: String
    ) {
        viewModelScope.launch {
            repository.saveCustomProfilePart(
                profileId = profileId,
                partId = partId,
                oemNumber = oemNumber,
                altNumber = altNumber,
                name = name,
                partType = partType,
                supplier = supplier,
                unitCost = unitCost,
                quantity = quantity,
                notes = notes
            )
            _message.value = if (partId == 0L) "Part added to unit" else "Part updated"
        }
    }

    fun deletePart(partId: Long) {
        viewModelScope.launch {
            repository.deleteProfilePart(partId)
            _message.value = "Part removed"
        }
    }

    fun savePurchase(
        id: Long = 0L,
        catalogPartId: Long?,
        oemNumber: String,
        partName: String,
        quantity: Int,
        unitCost: Double,
        supplier: String,
        invoiceOrPoNumber: String,
        purchaseDate: Long,
        notes: String
    ) {
        viewModelScope.launch {
            repository.savePurchase(
                id = id,
                profileId = profileId,
                catalogPartId = catalogPartId,
                oemNumber = oemNumber,
                partName = partName,
                quantity = quantity,
                unitCost = unitCost,
                supplier = supplier,
                invoiceOrPoNumber = invoiceOrPoNumber,
                purchaseDate = purchaseDate,
                notes = notes
            )
            _message.value = if (id == 0L) "Purchase logged" else "Purchase updated"
        }
    }

    fun deletePurchase(id: Long) {
        viewModelScope.launch {
            repository.deletePurchase(id)
            _message.value = "Purchase deleted"
        }
    }

    fun saveSchedule(
        id: Long = 0L,
        serviceName: String,
        intervalValue: Double,
        intervalUnit: IntervalUnit,
        warningThreshold: Double,
        lastCompletedMeter: Double?,
        lastCompletedAt: Long?
    ) {
        viewModelScope.launch {
            repository.saveProfileSchedule(
                id = id,
                profileId = profileId,
                serviceName = serviceName,
                intervalValue = intervalValue,
                intervalUnit = intervalUnit,
                warningThreshold = warningThreshold,
                lastCompletedMeter = lastCompletedMeter,
                lastCompletedAt = lastCompletedAt
            )
            _message.value = "Service schedule saved"
        }
    }

    fun deleteSchedule(id: Long) {
        viewModelScope.launch {
            repository.deleteProfileSchedule(id)
            _message.value = "Service schedule deleted"
        }
    }

    fun logServiceEvent(
        scheduleId: Long?,
        serviceName: String,
        serviceDate: Long,
        meterReading: Double,
        technician: String,
        partsUsedSummary: String,
        cost: Double,
        notes: String,
        updateUnitMeter: Boolean
    ) {
        viewModelScope.launch {
            repository.logServiceEvent(
                profileId = profileId,
                scheduleId = scheduleId,
                serviceName = serviceName,
                serviceDate = serviceDate,
                meterReading = meterReading,
                technician = technician,
                partsUsedSummary = partsUsedSummary,
                cost = cost,
                notes = notes,
                updateUnitMeter = updateUnitMeter
            )
            _message.value = "Service logged & schedule updated"
        }
    }

    fun deleteServiceLog(id: Long) {
        viewModelScope.launch {
            repository.deleteServiceLog(profileId, id)
            _message.value = "Service log deleted"
        }
    }

    fun attachUnitPdf(uri: Uri, title: String? = null) {
        viewModelScope.launch {
            repository.importPdfToProfile(profileId, uri, title)
                .onSuccess { doc -> _message.value = "Saved offline PDF: ${doc.title} (${doc.pageCount} pg)" }
                .onFailure { err -> _message.value = err.message ?: "Failed to import PDF" }
        }
    }

    fun unlinkUnitPdf(pdfId: Long) {
        viewModelScope.launch {
            repository.unlinkPdfFromProfile(profileId, pdfId)
            _message.value = "PDF detached from unit"
        }
    }

    fun generatePrintableSheet(onCreated: (PdfDocumentInfo) -> Unit) {
        val current = profileFlow.value ?: return
        viewModelScope.launch {
            runCatching { repository.generatePrintableUnitPdf(current) }
                .onSuccess { doc ->
                    _message.value = "Generated offline PDF sheet (${doc.pageCount} pg)"
                    onCreated(doc)
                }
                .onFailure { err ->
                    _message.value = err.message ?: "Could not generate PDF sheet"
                }
        }
    }

    fun fetchFullBreakdownPdf() {
        if (_isFetchingPdf.value) return
        viewModelScope.launch {
            _isFetchingPdf.value = true
            _pdfFetchStatus.value = null
            try {
                val outcome = repository.fetchAndAttachFullBreakdownPdf(profileId)
                _pdfFetchStatus.value = outcome
                when (outcome) {
                    is ManualFetchOutcome.DownloadedOfficialPdf -> {
                        _message.value = "Downloaded official manufacturer PDF (${outcome.pdf.pageCount} pg)."
                    }
                    is ManualFetchOutcome.GeneratedFullOfflinePdf -> {
                        _message.value = "Saved full ${outcome.pdf.pageCount}-page offline breakdown (${outcome.partCount} parts, ${outcome.sectionCount} assemblies)."
                    }
                    is ManualFetchOutcome.Failed -> {
                        _message.value = outcome.message
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Saving the parts breakdown PDF failed", e)
                _message.value = e.message ?: "Could not save the parts breakdown PDF."
            } finally {
                _isFetchingPdf.value = false
            }
        }
    }

    fun importPdfFromUrl(rawUrl: String, customTitle: String? = null) {
        val clean = rawUrl.trim()
        if (clean.isBlank()) {
            _message.value = "Paste a direct PDF URL starting with https://"
            return
        }
        if (_isFetchingPdf.value) return
        viewModelScope.launch {
            _isFetchingPdf.value = true
            try {
                repository.importPdfFromDirectUrl(profileId, clean, customTitle)
                    .onSuccess { doc ->
                        _message.value = "Saved offline Factory PDF: ${doc.title} (${doc.pageCount} pg)."
                    }
                    .onFailure { err ->
                        _message.value = err.message ?: "Could not download PDF from that URL."
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Importing PDF from URL failed", e)
                _message.value = e.message ?: "Could not save PDF from that URL."
            } finally {
                _isFetchingPdf.value = false
            }
        }
    }

    fun retryDownloadSource(source: DiscoveredWebSource) {
        importPdfFromUrl(
            rawUrl = source.url,
            customTitle = source.title.takeIf { it.isNotBlank() && it != "Listed Source" }
        )
    }

    fun resolveManufacturerSiteUrl(onReady: (String) -> Unit) {
        if (_isCheckingSite.value) return
        viewModelScope.launch {
            _isCheckingSite.value = true
            try {
                val url = repository.resolveAndSaveWorkingManufacturerUrl(profileId)
                if (url.isNotBlank()) {
                    if (url.contains("google.com/search", ignoreCase = true)) {
                        _message.value = "Manufacturer page moved — opened official parts search instead."
                    }
                    onReady(url)
                } else {
                    _message.value = "No manufacturer website URL available for this machine."
                }
            } finally {
                _isCheckingSite.value = false
            }
        }
    }

    fun promoteToFleet() {
        viewModelScope.launch {
            repository.promoteTempToFleet(profileId)
            _message.value = "Moved to permanent Fleet."
        }
    }

    // --- Gemini AI Parts Search, Cost Estimate & Availability ---

    fun searchPartsWithAi(query: String) {
        val profile = profileFlow.value ?: return
        if (query.isBlank()) return
        viewModelScope.launch {
            _aiState.value = AiLookupState.Loading
            try {
                val result = partsAiService.searchParts(
                    categoryName = profile.categoryName,
                    brand = profile.brand,
                    modelName = profile.model,
                    query = query,
                    modelYear = profile.modelYear
                )
                _aiState.value = AiLookupState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI parts search timed out", e)
                _aiState.value = AiLookupState.Error("Lookup timed out. Check your connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI parts search failed", e)
                _aiState.value = AiLookupState.Error(
                    e.localizedMessage ?: "Parts lookup failed. Check connection and try again."
                )
            }
        }
    }

    fun resetAiState() {
        _aiState.value = AiLookupState.Idle
    }

    fun saveAiSuggestionToProfile(suggestion: AiPartSuggestion) {
        val notesCombined = buildString {
            if (suggestion.availabilityStatus.isNotBlank()) append("Stock: ${suggestion.availabilityStatus}")
            if (suggestion.availabilityNotes.isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(suggestion.availabilityNotes)
            }
            if (suggestion.fitmentNotes.isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(suggestion.fitmentNotes)
            }
        }
        saveCustomPart(
            oemNumber = suggestion.oemNumber,
            altNumber = suggestion.altNumber,
            name = suggestion.partName,
            partType = suggestion.partType,
            supplier = suggestion.recommendedSuppliers.firstOrNull().orEmpty(),
            unitCost = suggestion.typicalUnitCostUsd,
            quantity = 1,
            notes = notesCombined
        )
    }

    fun deleteProfile(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteProfile(profileId)
            onDeleted()
        }
    }

    fun buildShareSummaryText(profile: EquipmentProfileDetail): String = buildString {
        appendLine("TurfParts — Unit #${profile.unitNumber}")
        appendLine("${profile.brand} ${profile.model} (${profile.categoryName})")
        if (profile.serialNumber.isNotBlank()) appendLine("Serial: ${profile.serialNumber}")
        appendLine("Meter: ${profile.currentMeterReading.toInt()} ${profile.meterUnit.shortLabel} · Status: ${profile.status.label}")
        appendLine()
        appendLine("PARTS LIST (${profile.parts.size}):")
        profile.parts.forEach { p ->
            append("• ${p.name} — OEM: ${p.oemNumber}")
            if (p.altNumber.isNotBlank()) append(" (Alt: ${p.altNumber})")
            appendLine(" · Qty x${p.quantity}")
        }
    }
}
