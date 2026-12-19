package com.example.ui.temp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.SerialDecodeResult
import com.example.data.model.EquipmentCategory
import com.example.data.model.EquipmentProfileSummary
import com.example.data.model.MeterUnit
import com.example.data.model.TempPurpose
import com.example.data.repository.EquipmentRepository
import com.example.data.repository.ManualFetchOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TempMachinesUiState(
    val selectedPurpose: TempPurpose? = null,
    val profiles: List<EquipmentProfileSummary> = emptyList(),
    val allTempCount: Int = 0,
    val categories: List<EquipmentCategory> = emptyList(),
    val suggestedUnitNumber: String = "903",
    val isCreating: Boolean = false,
    val isFetchingPdf: Boolean = false,
    val statusBanner: String? = null
)

class TempMachinesViewModel(
    private val repository: EquipmentRepository
) : ViewModel() {

    private val selectedPurpose = MutableStateFlow<TempPurpose?>(null)
    private val suggestedUnit = MutableStateFlow("903")
    private val isCreating = MutableStateFlow(false)
    private val isFetchingPdf = MutableStateFlow(false)
    private val statusBanner = MutableStateFlow<String?>(null)

    init {
        refreshSuggestedUnit()
    }

    val uiState: StateFlow<TempMachinesUiState> = combine(
        selectedPurpose,
        repository.profileSummariesFlow,
        repository.categoriesFlow,
        suggestedUnit,
        isCreating,
        isFetchingPdf,
        statusBanner
    ) { values ->
        val purpose = values[0] as TempPurpose?
        @Suppress("UNCHECKED_CAST")
        val allProfiles = values[1] as List<EquipmentProfileSummary>
        @Suppress("UNCHECKED_CAST")
        val categories = values[2] as List<EquipmentCategory>
        val nextUnit = values[3] as String
        val creating = values[4] as Boolean
        val fetching = values[5] as Boolean
        val banner = values[6] as String?

        val tempOnly = allProfiles.filter { it.isTemporary }
        val filtered = if (purpose == null) tempOnly else tempOnly.filter {
            TempPurpose.fromStored(it.tempPurpose) == purpose
        }

        TempMachinesUiState(
            selectedPurpose = purpose,
            profiles = filtered,
            allTempCount = tempOnly.size,
            categories = categories,
            suggestedUnitNumber = nextUnit,
            isCreating = creating,
            isFetchingPdf = fetching,
            statusBanner = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TempMachinesUiState()
    )

    fun selectPurpose(purpose: TempPurpose?) {
        selectedPurpose.value = if (selectedPurpose.value == purpose) null else purpose
    }

    fun dismissBanner() {
        statusBanner.value = null
    }

    fun refreshSuggestedUnit() {
        viewModelScope.launch {
            suggestedUnit.value = repository.suggestNextTempUnitNumber().toString()
        }
    }

    fun recordLookup(profile: EquipmentProfileSummary) {
        viewModelScope.launch { repository.recordUnitLookup(profile) }
    }

    fun decodeSerial(
        serial: String,
        hintBrand: String,
        hintModel: String,
        onResult: (Result<SerialDecodeResult>) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.decodeSerialNumber(
                rawSerial = serial,
                hintBrand = hintBrand,
                hintModel = hintModel
            )
            onResult(result)
        }
    }

    fun createTempMachine(
        unitNumber: String,
        categoryId: Long?,
        brand: String,
        model: String,
        modelYear: Int?,
        serialNumber: String,
        meterReading: Double,
        meterUnit: MeterUnit,
        purpose: TempPurpose,
        ownerOrVendor: String,
        notes: String,
        engineSpec: String,
        oilSpec: String,
        fuelSpec: String,
        sourceManualUrl: String,
        autoFetchPdf: Boolean,
        onCreated: (Long) -> Unit
    ) {
        viewModelScope.launch {
            isCreating.value = true
            statusBanner.value = null
            try {
                val id = repository.createTempMachine(
                    unitNumber = unitNumber,
                    categoryId = categoryId,
                    brand = brand,
                    model = model,
                    modelYear = modelYear,
                    serialNumber = serialNumber,
                    meterReading = meterReading,
                    meterUnit = meterUnit,
                    purpose = purpose,
                    ownerOrVendor = ownerOrVendor,
                    returnOrDueDate = null,
                    notes = notes,
                    engineSpec = engineSpec,
                    oilSpec = oilSpec,
                    fuelSpec = fuelSpec,
                    sourceManualUrl = sourceManualUrl
                )
                refreshSuggestedUnit()
                if (autoFetchPdf) {
                    isFetchingPdf.value = true
                    statusBanner.value = "Unit #$unitNumber created. Fetching full parts breakdown PDF…"
                    val outcome = repository.fetchAndAttachFullBreakdownPdf(id)
                    statusBanner.value = when (outcome) {
                        is ManualFetchOutcome.DownloadedOfficialPdf ->
                            "Attached official manufacturer PDF (${outcome.pdf.pageCount} pages) to Unit #$unitNumber."
                        is ManualFetchOutcome.GeneratedFullOfflinePdf ->
                            "Saved full ${outcome.pdf.pageCount}-page offline breakdown (${outcome.partCount} parts across ${outcome.sectionCount} assemblies) for Unit #$unitNumber."
                        is ManualFetchOutcome.Failed ->
                            "Unit #$unitNumber created. PDF fetch failed: ${outcome.message}"
                    }
                    isFetchingPdf.value = false
                } else {
                    statusBanner.value = "Added temporary Unit #$unitNumber."
                }
                onCreated(id)
            } catch (e: Exception) {
                statusBanner.value = e.message ?: "Unable to create temporary machine."
            } finally {
                isCreating.value = false
                isFetchingPdf.value = false
            }
        }
    }

    fun promoteToFleet(profile: EquipmentProfileSummary) {
        viewModelScope.launch {
            repository.promoteTempToFleet(profile.id)
            statusBanner.value = "Moved Unit #${profile.unitNumber} to permanent Fleet."
        }
    }

    fun deleteTempMachine(profile: EquipmentProfileSummary) {
        viewModelScope.launch {
            repository.deleteProfile(profile.id)
            refreshSuggestedUnit()
            statusBanner.value = "Removed temporary Unit #${profile.unitNumber}."
        }
    }
}
