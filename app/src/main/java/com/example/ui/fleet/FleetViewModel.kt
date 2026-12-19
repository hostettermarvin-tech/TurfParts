package com.example.ui.fleet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.EquipmentCategory
import com.example.data.model.EquipmentProfileSummary
import com.example.data.model.ServiceScheduleStatus
import com.example.data.repository.EquipmentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FleetUiState(
    val searchQuery: String = "",
    val selectedCategoryId: Long? = null,
    val onlyServiceDue: Boolean = false,
    val categories: List<EquipmentCategory> = emptyList(),
    val profiles: List<EquipmentProfileSummary> = emptyList(),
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
        repository.profileSearchIndexFlow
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

        FleetUiState(
            searchQuery = values[0] as String,
            selectedCategoryId = catId,
            onlyServiceDue = dueOnly,
            categories = categories,
            profiles = filtered,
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
