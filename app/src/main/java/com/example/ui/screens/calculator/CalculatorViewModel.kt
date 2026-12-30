package com.example.ui.screens.calculator

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.CalculationEntity
import com.example.domain.CalcResult
import com.example.domain.CalculatorEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CalculatorUiState(
    val expression: String = "",
    val preview: String = "",
    val error: String? = null,
    val justEvaluated: Boolean = false,
    val scientificMode: Boolean = false,
    val useDegrees: Boolean = true
)

class CalculatorViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(CalculatorUiState())
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()

    val history: StateFlow<List<CalculationEntity>> = container.calculatorRepository.history
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val operators = setOf('+', '−', '×', '÷', '^')
    private val sciFunctionKeys = setOf("sin", "cos", "tan", "log", "ln", "√")

    fun toggleScientificMode() {
        _uiState.update { it.copy(scientificMode = !it.scientificMode) }
    }

    fun toggleAngleUnit() {
        _uiState.update { current ->
            val nextDeg = !current.useDegrees
            computePreview(current.expression, justEvaluated = current.justEvaluated, scientificMode = current.scientificMode, useDegrees = nextDeg)
        }
    }

    fun onKeyPress(key: String) {
        when (key) {
            "AC" -> _uiState.update { CalculatorUiState(scientificMode = it.scientificMode, useDegrees = it.useDegrees) }
            "⌫" -> {
                _uiState.update { current ->
                    val next = if (current.justEvaluated) "" else current.expression.dropLast(1)
                    computePreview(next, false, current.scientificMode, current.useDegrees)
                }
            }
            "=" -> evaluateAndSave()
            "±" -> toggleSign()
            "x²" -> appendRaw("^2")
            "n!" -> appendRaw("!")
            in sciFunctionKeys -> appendFunction("$key(")
            else -> appendToken(key)
        }
    }

    private fun appendFunction(func: String) {
        _uiState.update { current ->
            val base = if (current.justEvaluated) "" else current.expression
            computePreview(base + func, false, current.scientificMode, current.useDegrees)
        }
    }

    private fun appendRaw(raw: String) {
        _uiState.update { current ->
            val base = current.expression
            if (base.isEmpty()) current
            else computePreview(base + raw, false, current.scientificMode, current.useDegrees)
        }
    }

    private fun appendToken(token: String) {
        _uiState.update { current ->
            val isBinaryOp = token.length == 1 && token[0] in operators
            val base = if (current.justEvaluated && !isBinaryOp && token != "%" && token != "!") {
                ""
            } else {
                current.expression
            }

            val next = when {
                isBinaryOp -> {
                    if (base.isEmpty()) {
                        if (token == "−") "−" else ""
                    } else if (base.last() in operators) {
                        base.dropLast(1) + token
                    } else {
                        base + token
                    }
                }
                token == "." -> {
                    val lastSegment = base.takeLastWhile { it.isDigit() || it == '.' }
                    when {
                        lastSegment.contains('.') -> base
                        base.isEmpty() || base.last() in operators || base.last() == '(' -> "${base}0."
                        else -> "$base."
                    }
                }
                token == "%" -> {
                    if (base.isEmpty() || base.last() in operators || base.last() == '%') base
                    else "$base%"
                }
                else -> base + token
            }
            computePreview(next, false, current.scientificMode, current.useDegrees)
        }
    }

    private fun toggleSign() {
        _uiState.update { current ->
            val expr = current.expression
            val next = when {
                expr.isEmpty() -> "−"
                expr.startsWith("−") && expr.drop(1).none { it in operators } -> expr.drop(1)
                expr.none { it in operators } -> "−$expr"
                else -> expr
            }
            computePreview(next, false, current.scientificMode, current.useDegrees)
        }
    }

    private fun evaluateAndSave() {
        val current = _uiState.value
        val expr = current.expression.trimEnd { it in operators || it == '.' }
        if (expr.isBlank()) return

        when (val result = CalculatorEngine.evaluate(expr, useDegrees = current.useDegrees)) {
            is CalcResult.Value -> {
                val formatted = result.formatted
                _uiState.value = current.copy(
                    expression = formatted,
                    preview = "",
                    error = null,
                    justEvaluated = true
                )
                if (expr != formatted) {
                    viewModelScope.launch {
                        container.calculatorRepository.addEntry(expression = expr, result = formatted)
                    }
                }
            }
            is CalcResult.Error -> {
                _uiState.update { it.copy(error = result.message, preview = "") }
            }
        }
    }

    fun reuseHistoryItem(item: CalculationEntity) {
        _uiState.update { current ->
            computePreview(item.result, false, current.scientificMode, current.useDegrees)
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { container.calculatorRepository.deleteById(id) }
    }

    fun clearHistory() {
        viewModelScope.launch { container.calculatorRepository.clearAll() }
    }

    private fun computePreview(
        expression: String,
        justEvaluated: Boolean,
        scientificMode: Boolean,
        useDegrees: Boolean
    ): CalculatorUiState {
        if (expression.isBlank()) {
            return CalculatorUiState(scientificMode = scientificMode, useDegrees = useDegrees)
        }
        val hasComputable = expression.any { it in operators || it == '%' || it == '!' || it == '√' || it == 'π' || it == 'e' || it.isLetter() }
        if (!hasComputable) {
            return CalculatorUiState(expression, "", null, justEvaluated, scientificMode, useDegrees)
        }
        return when (val eval = CalculatorEngine.evaluate(expression, useDegrees = useDegrees)) {
            is CalcResult.Value -> CalculatorUiState(expression, eval.formatted, null, justEvaluated, scientificMode, useDegrees)
            is CalcResult.Error -> CalculatorUiState(expression, "", null, justEvaluated, scientificMode, useDegrees)
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CalculatorViewModel(container) as T
                }
            }
    }
}
