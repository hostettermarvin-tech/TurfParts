package com.example.ui.fleet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.EquipmentCategory
import com.example.data.model.EquipmentProfileSummary
import com.example.data.model.ProfilePartItem
import com.example.data.model.ServiceScheduleStatus
import com.example.data.repository.EquipmentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FleetMatchedPart(
    val oemNumber: String,
    val name: String,
    val altNumber: String
)

data class FleetUiState(
    val searchQuery: String = "",
    val selectedCategoryId: Long? = null,
    val onlyServiceDue: Boolean = false,
    val categories: List<EquipmentCategory> = emptyList(),
    val profiles: List<EquipmentProfileSummary> = emptyList(),
    val matchedPartsByProfile: Map<Long, List<FleetMatchedPart>> = emptyMap(),
    val totalCount: Int = 0,
    val dueOrOverdueCount: Int = 0
)

class FleetViewModel(
    private val repository: EquipmentRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedCategoryId = MutableStateFlow<Long?>(null)
    private val onlyServiceDue = MutableStateFlow(false)

    val uiState: StateFlow<FleetUiState> = combine(
        searchQuery,
        selectedCategoryId,
        onlyServiceDue,
        repository.categoriesFlow,
        repository.profileSummariesFlow,
        repository.profileSearchIndexFlow,
        repository.profilePartsByProfileFlow
    ) { values ->
        val query = (values[0] as String).trim().lowercase()
        val catId = values[1] as Long?
        val dueOnly = values[2] as Boolean
        @Suppress("UNCHECKED_CAST")
        val categories = values[3] as List<EquipmentCategory>
        @Suppress("UNCHECKED_CAST")
        val allProfiles = (values[4] as List<EquipmentProfileSummary>).filter { !it.isTemporary }
        @Suppress("UNCHECKED_CAST")
        val searchIndex = values[5] as Map<Long, String>
        @Suppress("UNCHECKED_CAST")
        val partsByProfile = values[6] as Map<Long, List<ProfilePartItem>>

        val dueCount = allProfiles.count { it.worstServiceStatus != ServiceScheduleStatus.ON_TRACK }

        val filtered = allProfiles.filter { profile ->
            val catOk = catId == null || profile.categoryId == catId
            val dueOk = !dueOnly || profile.worstServiceStatus != ServiceScheduleStatus.ON_TRACK
            val queryOk = if (query.isEmpty()) true else {
                profile.unitNumber.lowercase().contains(query) ||
                    profile.brand.lowercase().contains(query) ||
                    profile.model.lowercase().contains(query) ||
                    profile.categoryName.lowercase().contains(query) ||
                    profile.serialNumber.lowercase().contains(query) ||
                    (searchIndex[profile.id]?.contains(query) == true)
            }
            catOk && dueOk && queryOk
        }

        val matchedPartsByProfile: Map<Long, List<FleetMatchedPart>> = if (query.isEmpty()) {
            emptyMap()
        } else {
            partsByProfile.mapValues { (_, parts) ->
                parts.filter { part ->
                    part.oemNumber.lowercase().contains(query) ||
                        part.altNumber.lowercase().contains(query) ||
                        part.name.lowercase().contains(query) ||
                        part.supplier.lowercase().contains(query) ||
                        part.partType.lowercase().contains(query)
                }.map { part ->
                    FleetMatchedPart(
                        oemNumber = part.oemNumber,
                        name = part.name,
                        altNumber = part.altNumber
                    )
                }
            }.filterValues { it.isNotEmpty() }
        }

        FleetUiState(
            searchQuery = values[0] as String,
            selectedCategoryId = catId,
            onlyServiceDue = dueOnly,
            categories = categories,
            profiles = filtered,
            matchedPartsByProfile = matchedPartsByProfile,
            totalCount = allProfiles.size,
            dueOrOverdueCount = dueCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = FleetUiState()
    )

    fun onSearchChange(value: String) {
        searchQuery.value = value
    }

    fun onSelectCategory(categoryId: Long?) {
        selectedCategoryId.value = if (selectedCategoryId.value == categoryId) null else categoryId
    }

    fun onToggleServiceDue() {
        onlyServiceDue.value = !onlyServiceDue.value
    }

    fun recordLookup(profile: EquipmentProfileSummary) {
        viewModelScope.launch { repository.recordUnitLookup(profile) }
    }
}
