package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

sealed interface CalcResult {
    data class Value(val formatted: String, val raw: Double) : CalcResult
    data class Error(val message: String) : CalcResult
}

/**
 * Pure Kotlin recursive-descent arithmetic expression evaluator.
 * Supports +, -, ×, ÷, *, /, %, parentheses, decimals, and unary minus.
 */
object CalculatorEngine {

    fun evaluate(input: String): CalcResult {
        val normalized = input
            .replace(" ", "")
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
        if (normalized.isEmpty()) return CalcResult.Value("0", 0.0)

        // Trim trailing binary operators for live preview safety
        val cleaned = normalized.trimEnd { it == '+' || it == '-' || it == '*' || it == '/' || it == '.' }
        if (cleaned.isEmpty()) return CalcResult.Value("0", 0.0)

        return try {
            val parser = Parser(cleaned)
            val result = parser.parseFully()
            if (result.isNaN() || result.isInfinite()) {
                CalcResult.Error("Cannot divide by zero")
            } else {
                CalcResult.Value(formatNumber(result), result)
            }
        } catch (e: ArithmeticException) {
            CalcResult.Error(e.message ?: "Math error")
        } catch (_: Exception) {
            CalcResult.Error("Invalid expression")
        }
    }

    fun formatNumber(value: Double): String {
        if (value == 0.0 || abs(value) < 1e-12) return "0"
        return try {
            if (abs(value) >= 1e12 || (abs(value) < 1e-7 && abs(value) > 0.0)) {
                BigDecimal.valueOf(value)
                    .setScale(6, RoundingMode.HALF_UP)
                    .stripTrailingZeros()
                    .toEngineeringString()
            } else {
                val bd = BigDecimal.valueOf(value)
                    .setScale(10, RoundingMode.HALF_UP)
                    .stripTrailingZeros()
                bd.toPlainString()
            }
        } catch (_: Exception) {
            value.toString()
        }
    }

    private class Parser(private val expr: String) {
        private var pos = 0

        private fun peek(): Char? = if (pos < expr.length) expr[pos] else null

        private fun consume(): Char = expr[pos++]

        fun parseFully(): Double {
            val result = parseExpression()
            if (pos != expr.length) {
                throw IllegalArgumentException("Unexpected token at $pos")
            }
            return result
        }

        fun parseExpression(): Double {
            var left = parseTerm()
            while (true) {
                when (peek()) {
                    '+' -> {
                        consume()
                        val right = parseTerm()
                        left += right
                    }
                    '-' -> {
                        consume()
                        val right = parseTerm()
                        left -= right
                    }
                    else -> return left
                }
            }
        }

        private fun parseTerm(): Double {
            var left = parseFactor()
            while (true) {
                when (peek()) {
                    '*' -> {
                        consume()
                        left *= parseFactor()
                    }
                    '/' -> {
                        consume()
                        val right = parseFactor()
                        if (right == 0.0) throw ArithmeticException("Cannot divide by zero")
                        left /= right
                    }
                    else -> return left
                }
            }
        }

        private fun parseFactor(): Double {
            var value = when (peek()) {
                '+' -> {
                    consume()
                    parseFactor()
                }
                '-' -> {
                    consume()
                    -parseFactor()
                }
                '(' -> {
                    consume()
                    val inner = parseExpression()
                    if (peek() == ')') consume()
                    inner
                }
                else -> parseNumber()
            }

            // Support postfix percentage operator (e.g., 50% -> 0.5, 200*15% -> 200*0.15)
            while (peek() == '%') {
                consume()
                value /= 100.0
            }
            return value
        }

        private fun parseNumber(): Double {
            val start = pos
            var hasDot = false
            while (pos < expr.length) {
                val c = expr[pos]
                if (c.isDigit()) {
                    pos++
                } else if (c == '.' && !hasDot) {
                    hasDot = true
                    pos++
                } else {
                    break
                }
            }
            if (start == pos) throw IllegalArgumentException("Expected number at $pos")
            return expr.substring(start, pos).toDouble()
        }
    }
}
