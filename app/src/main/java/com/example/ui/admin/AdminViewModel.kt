package com.example.ui.admin

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiLookupState
import com.example.data.ai.AiPartSuggestion
import com.example.data.ai.PartsAiService
import com.example.data.ai.SerialDecodeResult
import com.example.data.model.DataModeStatus
import com.example.data.model.EquipmentCategory
import com.example.data.model.IntervalUnit
import com.example.data.model.MeterUnit
import com.example.data.model.PartCatalogItem
import com.example.data.model.RuleTemplate
import com.example.data.repository.EquipmentRepository
import com.example.data.repository.ManualFetchOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "AdminViewModel"

enum class AdminSubTab(val label: String) {
    GENERATE("Generate"),
    RULES("Rules"),
    PARTS("Parts"),
    SETTINGS("Settings")
}

class AdminViewModel(
    private val repository: EquipmentRepository,
    private val partsAiService: PartsAiService
) : ViewModel() {

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _pinError = MutableStateFlow<String?>(null)
    val pinError: StateFlow<String?> = _pinError.asStateFlow()

    private val _activeSubTab = MutableStateFlow(AdminSubTab.GENERATE)
    val activeSubTab: StateFlow<AdminSubTab> = _activeSubTab.asStateFlow()

    private val _suggestedStartNumber = MutableStateFlow("101")
    val suggestedStartNumber: StateFlow<String> = _suggestedStartNumber.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _aiState = MutableStateFlow<AiLookupState>(AiLookupState.Idle)
    val aiState: StateFlow<AiLookupState> = _aiState.asStateFlow()

    private val _isFetchingPdf = MutableStateFlow(false)
    val isFetchingPdf: StateFlow<Boolean> = _isFetchingPdf.asStateFlow()

    val isDefaultPin: StateFlow<Boolean> = repository.adminPreferences.isDefaultPinFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val categories: StateFlow<List<EquipmentCategory>> = repository.categoriesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ruleTemplates: StateFlow<List<RuleTemplate>> = repository.ruleTemplatesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val partsCatalog: StateFlow<List<PartCatalogItem>> = repository.partsCatalogFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dataModeStatus: StateFlow<DataModeStatus> = repository.dataModeStatusFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DataModeStatus())

    fun consumeMessage() {
        _message.value = null
    }

    fun selectSubTab(tab: AdminSubTab) {
        _activeSubTab.value = tab
    }

    fun unlockWithPin(pin: String) {
        viewModelScope.launch {
            val ok = repository.adminPreferences.verifyPin(pin)
            if (ok) {
                _isUnlocked.value = true
                _pinError.value = null
            } else {
                _pinError.value = "Incorrect PIN. Try again."
            }
        }
    }

    fun clearPinError() {
        _pinError.value = null
    }

    fun lockAdmin() {
        _isUnlocked.value = false
        _pinError.value = null
    }

    fun changePin(currentPin: String, newPin: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            if (!repository.adminPreferences.verifyPin(currentPin)) {
                _message.value = "Current PIN is incorrect."
                onDone(false)
                return@launch
            }
            if (newPin.length !in 4..6 || !newPin.all { it.isDigit() }) {
                _message.value = "New PIN must be 4 to 6 digits."
                onDone(false)
                return@launch
            }
            repository.adminPreferences.updatePin(newPin)
            _message.value = "Admin PIN updated"
            onDone(true)
        }
    }

    private var createJob: Job? = null
    private var suggestedForCategory: EquipmentCategory? = null

    /** Runs one create at a time so a double tap cannot make extra units. */
    private fun launchCreate(block: suspend () -> Unit) {
        if (createJob?.isActive == true) return
        createJob = viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Creating profiles failed", e)
                _message.value = e.message ?: "Unable to finish creating profiles."
            } finally {
                suggestedForCategory?.let { refreshSuggestedNumber(it) }
            }
        }
    }

    fun refreshSuggestedNumber(category: EquipmentCategory) {
        suggestedForCategory = category
        viewModelScope.launch {
            _suggestedStartNumber.value = repository.suggestNextUnitNumber(category).toString()
        }
    }

    fun decodeSerial(
        serial: String,
        hintBrand: String = "",
        hintModel: String = "",
        onResult: (Result<SerialDecodeResult>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(repository.decodeSerialNumber(serial, hintBrand, hintModel))
        }
    }

    fun generateProfiles(
        ruleId: Long,
        startUnitNumber: Int,
        count: Int,
        initialMeter: Double,
        modelYear: Int?,
        autoFetchPdf: Boolean = true,
        serialNumber: String = "",
        engineSpecOverride: String = "",
        oilSpecOverride: String = "",
        fuelSpecOverride: String = "",
        sourceManualUrlOverride: String = "",
        onGenerated: (List<String>) -> Unit
    ) {
        launchCreate {
            val created = repository.generateProfilesWithIdsFromRule(
                ruleId = ruleId,
                startUnitNumber = startUnitNumber,
                count = count,
                initialMeterReading = initialMeter,
                modelYear = modelYear,
                serialNumber = serialNumber,
                engineSpecOverride = engineSpecOverride,
                oilSpecOverride = oilSpecOverride,
                fuelSpecOverride = fuelSpecOverride,
                sourceManualUrlOverride = sourceManualUrlOverride
            )
            val labels = created.map { it.second }
            if (created.isEmpty()) {
                _message.value = "No profiles were created."
                onGenerated(emptyList())
                return@launchCreate
            }
            if (!autoFetchPdf) {
                _message.value = "Generated ${labels.size} profile(s): ${labels.joinToString(", ") { "#$it" }}"
                onGenerated(labels)
                return@launchCreate
            }
            fetchPdfsForCreatedProfiles(created, labels, onGenerated)
        }
    }

    fun createDirectProfileFromSerial(
        unitNumber: String,
        categoryId: Long,
        brand: String,
        model: String,
        modelYear: Int?,
        serialNumber: String,
        initialMeter: Double,
        meterUnit: MeterUnit,
        engineSpec: String,
        oilSpec: String,
        fuelSpec: String,
        notes: String,
        sourceManualUrl: String,
        autoFetchPdf: Boolean,
        onGenerated: (List<String>) -> Unit
    ) {
        launchCreate {
            val id = repository.createDirectFleetProfile(
                unitNumber = unitNumber,
                categoryId = categoryId,
                brand = brand,
                model = model,
                modelYear = modelYear,
                serialNumber = serialNumber,
                meterReading = initialMeter,
                meterUnit = meterUnit,
                engineSpec = engineSpec,
                oilSpec = oilSpec,
                fuelSpec = fuelSpec,
                notes = notes,
                sourceManualUrl = sourceManualUrl
            )
            val labels = listOf(unitNumber.trim())
            if (!autoFetchPdf) {
                _message.value = "Created Unit #$unitNumber from serial decode."
                onGenerated(labels)
            } else {
                fetchPdfsForCreatedProfiles(listOf(id to unitNumber.trim()), labels, onGenerated)
            }
        }
    }

    private suspend fun fetchPdfsForCreatedProfiles(
        created: List<Pair<Long, String>>,
        labels: List<String>,
        onGenerated: (List<String>) -> Unit
    ) {
        _isFetchingPdf.value = true
        _message.value = "Created ${labels.joinToString(", ") { "#$it" }}. Fetching full parts breakdown PDF…"
        var downloadedCount = 0
        var fallbackCount = 0
        var failedCount = 0
        var lastError = ""
        try {
            // Limit batch auto-fetch to first 3 units to avoid hammering manufacturer sites / AI quota
            created.take(3).forEach { (profileId, _) ->
                when (val outcome = repository.fetchAndAttachFullBreakdownPdf(profileId)) {
                    is ManualFetchOutcome.DownloadedOfficialPdf -> downloadedCount++
                    is ManualFetchOutcome.GeneratedFullOfflinePdf -> fallbackCount++
                    is ManualFetchOutcome.Failed -> {
                        failedCount++
                        lastError = outcome.message
                    }
                }
            }
            val summary = buildString {
                append("Created ${labels.size} profile(s)")
                if (downloadedCount > 0) append(" · $downloadedCount official PDF(s)")
                if (fallbackCount > 0) append(" · $fallbackCount full offline IPL PDF(s)")
                if (failedCount > 0) append(" · $failedCount PDF failed ($lastError)")
                if (created.size > 3) append(" · PDFs fetched for the first 3 only")
            }
            _message.value = summary
        } finally {
            _isFetchingPdf.value = false
        }
        onGenerated(labels)
    }

    fun saveCategory(id: Long = 0L, name: String, iconKey: String, rangeStart: Int, rangeEnd: Int) {
        viewModelScope.launch {
            repository.saveCategory(id, name, iconKey, rangeStart, rangeEnd)
            _message.value = "Category saved"
        }
    }

    fun saveCatalogPart(
        id: Long = 0L,
        oemNumber: String,
        altNumber: String,
        name: String,
        partType: String,
        supplier: String,
        unitCost: Double,
        notes: String
    ) {
        viewModelScope.launch {
            repository.saveCatalogPart(id, oemNumber, altNumber, name, partType, supplier, unitCost, notes)
            _message.value = if (id == 0L) "Added to Parts Catalog" else "Part updated"
        }
    }

    fun deleteCatalogPart(id: Long) {
        viewModelScope.launch {
            repository.deleteCatalogPart(id)
            _message.value = "Part removed from catalog"
        }
    }

    fun saveRuleTemplate(
        id: Long = 0L,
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
    ) {
        viewModelScope.launch {
            repository.saveRuleTemplate(
                id = id,
                categoryId = categoryId,
                brand = brand,
                model = model,
                engineSpec = engineSpec,
                oilSpec = oilSpec,
                fuelSpec = fuelSpec,
                defaultMeterUnit = meterUnit,
                notes = notes,
                partsWithQty = partsWithQty,
                schedules = schedules
            )
            _message.value = if (id == 0L) "Rule template created" else "Rule template updated"
        }
    }

    fun deleteRule(ruleId: Long) {
        viewModelScope.launch {
            repository.deleteRuleTemplate(ruleId)
            _message.value = "Rule deleted"
        }
    }

    fun syncRule(ruleId: Long) {
        viewModelScope.launch {
            val count = repository.syncRuleToMatchingProfiles(ruleId)
            _message.value = if (count > 0) {
                "Synced parts, PDFs & schedules to $count matching unit(s)"
            } else {
                "No existing units match this rule yet"
            }
        }
    }

    fun attachPdfToRule(ruleId: Long, uri: Uri, title: String? = null) {
        viewModelScope.launch {
            repository.importPdfToRule(ruleId, uri, title)
                .onSuccess { doc ->
                    _message.value = "Attached offline PDF: ${doc.title} (${doc.pageCount} pg). Tap Sync to push to units."
                }
                .onFailure { err ->
                    _message.value = err.message ?: "Failed to import PDF"
                }
        }
    }

    fun unlinkPdfFromRule(ruleId: Long, pdfId: Long) {
        viewModelScope.launch {
            repository.unlinkPdfFromRule(ruleId, pdfId)
            _message.value = "PDF removed from rule"
        }
    }

    // --- Gemini AI Parts Lookup for Admin Catalog ---

    fun searchCatalogPartsWithAi(
        categoryName: String,
        brand: String,
        modelName: String,
        query: String
    ) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _aiState.value = AiLookupState.Loading
            try {
                val result = partsAiService.searchParts(
                    categoryName = categoryName,
                    brand = brand,
                    modelName = modelName,
                    query = query
                )
                _aiState.value = AiLookupState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Admin AI lookup timed out", e)
                _aiState.value = AiLookupState.Error("Lookup timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Admin AI lookup failed", e)
                _aiState.value = AiLookupState.Error(e.localizedMessage ?: "Parts lookup failed.")
            }
        }
    }

    fun resetAiState() {
        _aiState.value = AiLookupState.Idle
    }

    fun saveAiSuggestionToCatalog(suggestion: AiPartSuggestion) {
        val notes = buildString {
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
        saveCatalogPart(
            oemNumber = suggestion.oemNumber,
            altNumber = suggestion.altNumber,
            name = suggestion.partName,
            partType = suggestion.partType,
            supplier = suggestion.recommendedSuppliers.firstOrNull().orEmpty(),
            unitCost = suggestion.typicalUnitCostUsd,
            notes = notes
        )
    }

    // --- v2 Backup Snapshot, Reset & Clear ---

    fun exportJsonSnapshot(onIntentReady: (Intent) -> Unit) {
        viewModelScope.launch {
            runCatching { repository.createJsonSnapshotIntent() }
                .onSuccess { intent -> onIntentReady(intent) }
                .onFailure { err -> _message.value = err.message ?: "Export failed" }
        }
    }

    fun resetToSampleFleet() {
        viewModelScope.launch {
            repository.resetToSampleFleet()
            _message.value = "Sample fleet, PDFs & history restored"
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            _message.value = "All local data cleared"
        }
    }
}
