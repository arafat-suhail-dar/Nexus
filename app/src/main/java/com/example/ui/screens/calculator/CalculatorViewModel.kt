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
    val justEvaluated: Boolean = false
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

    private val operators = setOf('+', '−', '×', '÷')

    fun onKeyPress(key: String) {
        when (key) {
            "AC" -> _uiState.value = CalculatorUiState()
            "⌫" -> {
                _uiState.update { current ->
                    val next = if (current.justEvaluated) "" else current.expression.dropLast(1)
                    computePreview(next, justEvaluated = false)
                }
            }
            "=" -> evaluateAndSave()
            "±" -> toggleSign()
            else -> appendToken(key)
        }
    }

    private fun appendToken(token: String) {
        _uiState.update { current ->
            val base = if (current.justEvaluated && token.first() !in operators && token != "%") {
                ""
            } else {
                current.expression
            }

            val next = when {
                token.length == 1 && token[0] in operators -> {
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
                        base.isEmpty() || base.last() in operators -> "${base}0."
                        else -> "$base."
                    }
                }
                token == "%" -> {
                    if (base.isEmpty() || base.last() in operators || base.last() == '%') base
                    else "$base%"
                }
                else -> base + token
            }
            computePreview(next, justEvaluated = false)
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
            computePreview(next, justEvaluated = false)
        }
    }

    private fun evaluateAndSave() {
        val rawExpr = _uiState.value.expression
        val expr = rawExpr.trimEnd { it in operators || it == '.' }
        if (expr.isBlank()) return

        when (val result = CalculatorEngine.evaluate(expr)) {
            is CalcResult.Value -> {
                val formatted = result.formatted
                _uiState.value = CalculatorUiState(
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
        _uiState.value = computePreview(item.result, justEvaluated = false)
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { container.calculatorRepository.deleteById(id) }
    }

    fun clearHistory() {
        viewModelScope.launch { container.calculatorRepository.clearAll() }
    }

    private fun computePreview(expression: String, justEvaluated: Boolean): CalculatorUiState {
        if (expression.isBlank()) return CalculatorUiState()
        val hasOperator = expression.any { it in operators || it == '%' }
        if (!hasOperator) {
            return CalculatorUiState(expression = expression, preview = "", error = null, justEvaluated = justEvaluated)
        }
        return when (val eval = CalculatorEngine.evaluate(expression)) {
            is CalcResult.Value -> CalculatorUiState(
                expression = expression,
                preview = eval.formatted,
                error = null,
                justEvaluated = justEvaluated
            )
            is CalcResult.Error -> CalculatorUiState(
                expression = expression,
                preview = "",
                error = null,
                justEvaluated = justEvaluated
            )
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
