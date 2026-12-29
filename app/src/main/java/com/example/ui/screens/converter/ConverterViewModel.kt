package com.example.ui.screens.converter

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.domain.UnitCategory
import com.example.domain.UnitConverterEngine
import com.example.domain.UnitDefinition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ConverterUiState(
    val category: UnitCategory = UnitCategory.LENGTH,
    val fromUnit: UnitDefinition = UnitConverterEngine.unitsFor(UnitCategory.LENGTH)[2], // m
    val toUnit: UnitDefinition = UnitConverterEngine.unitsFor(UnitCategory.LENGTH)[3],   // km
    val inputText: String = "1",
    val convertedText: String = "0.001",
    val quickTable: List<Pair<UnitDefinition, String>> = emptyList()
)

class ConverterViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(compute(ConverterUiState()))
    val uiState: StateFlow<ConverterUiState> = _uiState.asStateFlow()

    fun selectCategory(category: UnitCategory) {
        val units = UnitConverterEngine.unitsFor(category)
        val from = units.firstOrNull() ?: return
        val to = units.getOrNull(1) ?: from
        _uiState.update { state ->
            compute(state.copy(category = category, fromUnit = from, toUnit = to))
        }
    }

    fun selectFromUnit(unit: UnitDefinition) {
        _uiState.update { compute(it.copy(fromUnit = unit)) }
    }

    fun selectToUnit(unit: UnitDefinition) {
        _uiState.update { compute(it.copy(toUnit = unit)) }
    }

    fun updateInput(raw: String) {
        val sanitized = sanitizeNumericInput(raw)
        _uiState.update { compute(it.copy(inputText = sanitized)) }
    }

    fun toggleSign() {
        _uiState.update { state ->
            val current = state.inputText
            val toggled = if (current.startsWith("-")) current.drop(1) else "-$current"
            compute(state.copy(inputText = toggled))
        }
    }

    fun clearInput() {
        _uiState.update { compute(it.copy(inputText = "")) }
    }

    fun swapUnits() {
        _uiState.update { state ->
            compute(state.copy(fromUnit = state.toUnit, toUnit = state.fromUnit))
        }
    }

    private fun sanitizeNumericInput(raw: String): String {
        val normalized = raw.replace(',', '.')
        val sb = StringBuilder()
        var hasDot = false
        for ((index, ch) in normalized.withIndex()) {
            when {
                ch.isDigit() -> sb.append(ch)
                ch == '-' && index == 0 && sb.isEmpty() -> sb.append(ch)
                ch == '.' && !hasDot -> {
                    hasDot = true
                    if (sb.isEmpty() || sb.toString() == "-") sb.append('0')
                    sb.append(ch)
                }
            }
        }
        return sb.toString().take(18)
    }

    private fun compute(state: ConverterUiState): ConverterUiState {
        val raw = state.inputText
        val value = when {
            raw.isEmpty() || raw == "-" || raw == "." || raw == "-." -> null
            else -> raw.toDoubleOrNull()?.takeIf { it.isFinite() }
        }
        if (value == null) {
            return state.copy(convertedText = "—", quickTable = emptyList())
        }
        val converted = UnitConverterEngine.convert(value, state.fromUnit, state.toUnit)
        val table = UnitConverterEngine.unitsFor(state.category).map { target ->
            target to UnitConverterEngine.formatValue(
                UnitConverterEngine.convert(value, state.fromUnit, target)
            )
        }
        return state.copy(
            convertedText = UnitConverterEngine.formatValue(converted),
            quickTable = table
        )
    }

    companion object {
        fun factory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ConverterViewModel() as T
            }
        }
    }
}
