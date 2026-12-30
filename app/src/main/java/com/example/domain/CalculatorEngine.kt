package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.PI
import kotlin.math.E
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

sealed interface CalcResult {
    data class Value(val formatted: String, val raw: Double) : CalcResult
    data class Error(val message: String) : CalcResult
}

/**
 * Pure Kotlin recursive-descent arithmetic and scientific expression evaluator.
 * Supports +, -, ×, ÷, *, /, ^, %, !, parentheses, constants (π, e),
 * and scientific functions: sin, cos, tan, log, ln, sqrt (√), abs.
 */
object CalculatorEngine {

    fun evaluate(input: String, useDegrees: Boolean = true): CalcResult {
        val normalized = input
            .replace(" ", "")
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("√", "sqrt")
            .replace("π", "pi")
        if (normalized.isEmpty()) return CalcResult.Value("0", 0.0)

        val cleaned = normalized.trimEnd { it == '+' || it == '-' || it == '*' || it == '/' || it == '.' || it == '^' }
        if (cleaned.isEmpty()) return CalcResult.Value("0", 0.0)

        return try {
            val parser = Parser(cleaned, useDegrees)
            val result = parser.parseFully()
            if (result.isNaN() || result.isInfinite()) {
                CalcResult.Error("Math error (undefined result)")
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
                BigDecimal.valueOf(value)
                    .setScale(10, RoundingMode.HALF_UP)
                    .stripTrailingZeros()
                    .toPlainString()
            }
        } catch (_: Exception) {
            value.toString()
        }
    }

    private fun factorial(n: Double): Double {
        if (n < 0 || n != Math.floor(n) || n > 170.0) {
            throw ArithmeticException("Factorial requires integer 0–170")
        }
        var acc = 1.0
        for (i in 2..n.toInt()) acc *= i
        return acc
    }

    private class Parser(private val expr: String, private val useDegrees: Boolean) {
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
                    '+' -> { consume(); left += parseTerm() }
                    '-' -> { consume(); left -= parseTerm() }
                    else -> return left
                }
            }
        }

        private fun parseTerm(): Double {
            var left = parsePower()
            while (true) {
                when (peek()) {
                    '*' -> { consume(); left *= parsePower() }
                    '/' -> {
                        consume()
                        val right = parsePower()
                        if (right == 0.0) throw ArithmeticException("Cannot divide by zero")
                        left /= right
                    }
                    else -> return left
                }
            }
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            return if (peek() == '^') {
                consume()
                base.pow(parsePower())
            } else {
                base
            }
        }

        private fun parseUnary(): Double {
            return when (peek()) {
                '+' -> { consume(); parseUnary() }
                '-' -> { consume(); -parseUnary() }
                else -> parsePostfix()
            }
        }

        private fun parsePostfix(): Double {
            var value = parsePrimary()
            while (true) {
                when (peek()) {
                    '%' -> { consume(); value /= 100.0 }
                    '!' -> { consume(); value = factorial(value) }
                    else -> return value
                }
            }
        }

        private fun parsePrimary(): Double {
            val ch = peek() ?: throw IllegalArgumentException("Unexpected end")
            if (ch == '(') {
                consume()
                val inner = parseExpression()
                if (peek() == ')') consume()
                return inner
            }
            if (ch.isLetter()) {
                val start = pos
                while (pos < expr.length && expr[pos].isLetter()) pos++
                val ident = expr.substring(start, pos).lowercase()
                if (ident == "pi") return PI
                if (ident == "e") return E

                val arg = if (peek() == '(') {
                    consume()
                    val inner = parseExpression()
                    if (peek() == ')') consume()
                    inner
                } else {
                    parseUnary()
                }
                val rad = if (useDegrees) Math.toRadians(arg) else arg
                return when (ident) {
                    "sin" -> sin(rad)
                    "cos" -> cos(rad)
                    "tan" -> {
                        if (abs(cos(rad)) < 1e-12) throw ArithmeticException("Undefined tan")
                        tan(rad)
                    }
                    "sqrt" -> {
                        if (arg < 0) throw ArithmeticException("Negative square root")
                        sqrt(arg)
                    }
                    "log" -> {
                        if (arg <= 0) throw ArithmeticException("Log requires positive input")
                        log10(arg)
                    }
                    "ln" -> {
                        if (arg <= 0) throw ArithmeticException("ln requires positive input")
                        ln(arg)
                    }
                    "abs" -> abs(arg)
                    else -> throw IllegalArgumentException("Unknown function: $ident")
                }
            }
            return parseNumber()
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
