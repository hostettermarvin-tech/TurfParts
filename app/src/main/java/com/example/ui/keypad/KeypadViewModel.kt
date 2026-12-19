package com.example.ui.keypad

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.EquipmentProfileSummary
import com.example.data.repository.EquipmentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface KeypadLookupMatch {
    data object Idle : KeypadLookupMatch
    data class ExactMatch(val profile: EquipmentProfileSummary) : KeypadLookupMatch
    data class PrefixMatches(val matches: List<EquipmentProfileSummary>) : KeypadLookupMatch
    data class NoMatch(val enteredNumber: String) : KeypadLookupMatch
}

data class KeypadUiState(
    val enteredNumber: String = "",
    val lookupMatch: KeypadLookupMatch = KeypadLookupMatch.Idle,
    val recentProfiles: List<EquipmentProfileSummary> = emptyList(),
    val totalUnits: Int = 0
)

class KeypadViewModel(
    private val repository: EquipmentRepository
) : ViewModel() {

    private val enteredNumber = MutableStateFlow("")

    val uiState: StateFlow<KeypadUiState> = combine(
        enteredNumber,
        repository.profileSummariesFlow,
        repository.adminPreferences.recentUnitsFlow
    ) { digits, allProfiles, recentNumbers ->
        val byUnit = allProfiles.associateBy { it.unitNumber }
        val recents = if (recentNumbers.isNotEmpty()) {
            recentNumbers.mapNotNull { byUnit[it] }
        } else {
            allProfiles.take(4)
        }

        val match = when {
            digits.isEmpty() -> KeypadLookupMatch.Idle
            else -> {
                val exact = byUnit[digits]
                if (exact != null) {
                    KeypadLookupMatch.ExactMatch(exact)
                } else {
                    val prefixes = allProfiles.filter { it.unitNumber.startsWith(digits) }.take(3)
                    if (prefixes.isNotEmpty()) {
                        KeypadLookupMatch.PrefixMatches(prefixes)
                    } else {
                        KeypadLookupMatch.NoMatch(digits)
                    }
                }
            }
        }

        KeypadUiState(
            enteredNumber = digits,
            lookupMatch = match,
            recentProfiles = recents,
            totalUnits = allProfiles.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = KeypadUiState()
    )

    fun onDigit(digit: String) {
        if (enteredNumber.value.length < 6) {
            enteredNumber.value += digit
        }
    }

    fun onBackspace() {
        val current = enteredNumber.value
        if (current.isNotEmpty()) {
            enteredNumber.value = current.dropLast(1)
        }
    }

    fun onClear() {
        enteredNumber.value = ""
    }

    fun setUnitNumber(unitNumber: String) {
        enteredNumber.value = unitNumber.filter { it.isDigit() }.take(6)
    }

    fun recordLookup(profile: EquipmentProfileSummary) {
        viewModelScope.launch {
            repository.recordUnitLookup(profile)
        }
    }
}
