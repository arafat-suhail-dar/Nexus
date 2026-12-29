package com.example

import com.example.domain.CalcResult
import com.example.domain.CalculatorEngine
import com.example.domain.UnitCategory
import com.example.domain.UnitConverterEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexusDomainTest {

    @Test
    fun calculator_respectsOperatorPrecedence() {
        val result = CalculatorEngine.evaluate("2+3×4")
        assertTrue(result is CalcResult.Value)
        assertEquals("14", (result as CalcResult.Value).formatted)
    }

    @Test
    fun calculator_handlesPercentagesAndDecimals() {
        val result = CalculatorEngine.evaluate("200×15%")
        assertTrue(result is CalcResult.Value)
        assertEquals("30", (result as CalcResult.Value).formatted)

        val decimal = CalculatorEngine.evaluate("10.5÷2")
        assertTrue(decimal is CalcResult.Value)
        assertEquals("5.25", (decimal as CalcResult.Value).formatted)
    }

    @Test
    fun calculator_divisionByZeroReturnsError() {
        val result = CalculatorEngine.evaluate("42÷0")
        assertTrue(result is CalcResult.Error)
    }

    @Test
    fun unitConverter_convertsLengthTemperatureAndData() {
        val lengthUnits = UnitConverterEngine.unitsFor(UnitCategory.LENGTH)
        val meter = lengthUnits.first { it.id == "m" }
        val km = lengthUnits.first { it.id == "km" }
        assertEquals(1.5, UnitConverterEngine.convert(1500.0, meter, km), 1e-6)

        val tempUnits = UnitConverterEngine.unitsFor(UnitCategory.TEMPERATURE)
        val c = tempUnits.first { it.id == "c" }
        val f = tempUnits.first { it.id == "f" }
        assertEquals(212.0, UnitConverterEngine.convert(100.0, c, f), 1e-6)

        val dataUnits = UnitConverterEngine.unitsFor(UnitCategory.DATA)
        val gb = dataUnits.first { it.id == "gb" }
        val mb = dataUnits.first { it.id == "mb" }
        assertEquals(1024.0, UnitConverterEngine.convert(1.0, gb, mb), 1e-6)

        assertEquals(-40.0, UnitConverterEngine.convert(-40.0, c, f), 1e-6)

        val byteUnit = dataUnits.first { it.id == "byte" }
        val tb = dataUnits.first { it.id == "tb" }
        val formattedTiny = UnitConverterEngine.formatValue(UnitConverterEngine.convert(1.0, byteUnit, tb))
        assertTrue(formattedTiny != "0" && formattedTiny != "—")
    }

    @Test
    fun calculator_rejectsMalformedTrailingTokens() {
        val result = CalculatorEngine.evaluate("1.2.3")
        assertTrue(result is CalcResult.Error)
    }
}
