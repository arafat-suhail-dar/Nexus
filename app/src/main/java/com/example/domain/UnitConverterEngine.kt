package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

enum class UnitCategory(val title: String) {
    LENGTH("Length"),
    WEIGHT("Weight"),
    TEMPERATURE("Temperature"),
    SPEED("Speed"),
    DATA("Data"),
    TIME("Time")
}

data class UnitDefinition(
    val id: String,
    val name: String,
    val symbol: String,
    val category: UnitCategory,
    val toBaseFactor: Double = 1.0
)

object UnitConverterEngine {

    val unitsByCategory: Map<UnitCategory, List<UnitDefinition>> = mapOf(
        UnitCategory.LENGTH to listOf(
            UnitDefinition("mm", "Millimeter", "mm", UnitCategory.LENGTH, 0.001),
            UnitDefinition("cm", "Centimeter", "cm", UnitCategory.LENGTH, 0.01),
            UnitDefinition("m", "Meter", "m", UnitCategory.LENGTH, 1.0),
            UnitDefinition("km", "Kilometer", "km", UnitCategory.LENGTH, 1000.0),
            UnitDefinition("in", "Inch", "in", UnitCategory.LENGTH, 0.0254),
            UnitDefinition("ft", "Foot", "ft", UnitCategory.LENGTH, 0.3048),
            UnitDefinition("yd", "Yard", "yd", UnitCategory.LENGTH, 0.9144),
            UnitDefinition("mi", "Mile", "mi", UnitCategory.LENGTH, 1609.344)
        ),
        UnitCategory.WEIGHT to listOf(
            UnitDefinition("mg", "Milligram", "mg", UnitCategory.WEIGHT, 0.000001),
            UnitDefinition("g", "Gram", "g", UnitCategory.WEIGHT, 0.001),
            UnitDefinition("kg", "Kilogram", "kg", UnitCategory.WEIGHT, 1.0),
            UnitDefinition("t", "Metric Ton", "t", UnitCategory.WEIGHT, 1000.0),
            UnitDefinition("oz", "Ounce", "oz", UnitCategory.WEIGHT, 0.028349523125),
            UnitDefinition("lb", "Pound", "lb", UnitCategory.WEIGHT, 0.45359237),
            UnitDefinition("st", "Stone", "st", UnitCategory.WEIGHT, 6.35029318)
        ),
        UnitCategory.TEMPERATURE to listOf(
            UnitDefinition("c", "Celsius", "°C", UnitCategory.TEMPERATURE),
            UnitDefinition("f", "Fahrenheit", "°F", UnitCategory.TEMPERATURE),
            UnitDefinition("k", "Kelvin", "K", UnitCategory.TEMPERATURE)
        ),
        UnitCategory.SPEED to listOf(
            UnitDefinition("mps", "Meters / sec", "m/s", UnitCategory.SPEED, 1.0),
            UnitDefinition("kmh", "Kilometers / hr", "km/h", UnitCategory.SPEED, 1.0 / 3.6),
            UnitDefinition("mph", "Miles / hr", "mph", UnitCategory.SPEED, 0.44704),
            UnitDefinition("kn", "Knot", "kn", UnitCategory.SPEED, 0.5144444444)
        ),
        UnitCategory.DATA to listOf(
            UnitDefinition("bit", "Bit", "b", UnitCategory.DATA, 0.125),
            UnitDefinition("byte", "Byte", "B", UnitCategory.DATA, 1.0),
            UnitDefinition("kb", "Kilobyte (1024)", "KB", UnitCategory.DATA, 1024.0),
            UnitDefinition("mb", "Megabyte (1024)", "MB", UnitCategory.DATA, 1024.0 * 1024.0),
            UnitDefinition("gb", "Gigabyte (1024)", "GB", UnitCategory.DATA, 1024.0 * 1024.0 * 1024.0),
            UnitDefinition("tb", "Terabyte (1024)", "TB", UnitCategory.DATA, 1024.0 * 1024.0 * 1024.0 * 1024.0)
        ),
        UnitCategory.TIME to listOf(
            UnitDefinition("ms", "Millisecond", "ms", UnitCategory.TIME, 0.001),
            UnitDefinition("s", "Second", "s", UnitCategory.TIME, 1.0),
            UnitDefinition("min", "Minute", "min", UnitCategory.TIME, 60.0),
            UnitDefinition("hr", "Hour", "hr", UnitCategory.TIME, 3600.0),
            UnitDefinition("day", "Day", "d", UnitCategory.TIME, 86400.0),
            UnitDefinition("wk", "Week", "wk", UnitCategory.TIME, 604800.0),
            UnitDefinition("yr", "Year (365d)", "yr", UnitCategory.TIME, 31536000.0)
        )
    )

    fun unitsFor(category: UnitCategory): List<UnitDefinition> = unitsByCategory[category].orEmpty()

    fun convert(value: Double, from: UnitDefinition, to: UnitDefinition): Double {
        if (from.id == to.id) return value
        if (from.category == UnitCategory.TEMPERATURE && to.category == UnitCategory.TEMPERATURE) {
            val celsius = when (from.id) {
                "c" -> value
                "f" -> (value - 32.0) * 5.0 / 9.0
                "k" -> value - 273.15
                else -> value
            }
            return when (to.id) {
                "c" -> celsius
                "f" -> celsius * 9.0 / 5.0 + 32.0
                "k" -> celsius + 273.15
                else -> celsius
            }
        }
        val baseValue = value * from.toBaseFactor
        return baseValue / to.toBaseFactor
    }

    fun formatValue(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "—"
        if (value == 0.0 || abs(value) < 1e-15) return "0"
        return try {
            if (abs(value) >= 1e11 || abs(value) < 1e-6) {
                BigDecimal.valueOf(value)
                    .stripTrailingZeros()
                    .let { bd ->
                        String.format(java.util.Locale.US, "%.6g", bd.toDouble())
                            .replace(Regex("(\\.\\d*?[1-9])0+(e|$)"), "$1$2")
                            .replace(Regex("\\.0+(e|$)"), "$1")
                    }
            } else {
                BigDecimal.valueOf(value)
                    .setScale(6, RoundingMode.HALF_UP)
                    .stripTrailingZeros()
                    .toPlainString()
            }
        } catch (_: Exception) {
            value.toString()
        }
    }
}
