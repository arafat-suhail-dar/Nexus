package com.example

import com.example.domain.AdvancedCalculatorsEngine
import com.example.domain.CalcResult
import com.example.domain.CalculatorEngine
import com.example.domain.QrAndDevUtils
import com.example.domain.UnitCategory
import com.example.domain.UnitConverterEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

    @Test
    fun advancedCalculators_emiAndInterestAndGst() {
        val zeroRateEmi = AdvancedCalculatorsEngine.calculateEmi(12000.0, 0.0, 12)
        assertNotNull(zeroRateEmi)
        assertEquals(1000.0, zeroRateEmi!!.monthlyEmi, 1e-4)

        val simple = AdvancedCalculatorsEngine.simpleInterest(1000.0, 5.0, 2.0)
        assertNotNull(simple)
        assertEquals(100.0, simple!!.interest, 1e-4)
        assertEquals(1100.0, simple.totalAmount, 1e-4)

        val compound = AdvancedCalculatorsEngine.compoundInterest(1000.0, 12.0, 1.0, 12)
        assertNotNull(compound)
        assertEquals(1126.825, compound!!.totalAmount, 1e-2)

        val excl = AdvancedCalculatorsEngine.gstExclusive(100.0, 18.0)
        assertEquals(118.0, excl!!.totalAmount, 1e-4)

        val incl = AdvancedCalculatorsEngine.gstInclusive(118.0, 18.0)
        assertEquals(100.0, incl!!.baseAmount, 1e-4)

        val disc = AdvancedCalculatorsEngine.discount(200.0, 25.0)
        assertEquals(150.0, disc!!.finalPrice, 1e-4)
    }

    @Test
    fun advancedCalculators_radixAndFuelAndUnitPrice() {
        val converted = AdvancedCalculatorsEngine.convertBase("0xFF", 16)
        assertNotNull(converted)
        assertEquals("255", converted!!.decimal)
        assertEquals("11111111", converted.binary)
        assertEquals("377", converted.octal)
        assertEquals("FF", converted.hex)

        val fuel = AdvancedCalculatorsEngine.fuelCost(150.0, 15.0, 2.0)
        assertNotNull(fuel)
        assertEquals(10.0, fuel!!.first, 1e-4)
        assertEquals(20.0, fuel.second, 1e-4)

        assertEquals(2.5, AdvancedCalculatorsEngine.unitPrice(10.0, 4.0)!!, 1e-4)
    }

    @Test
    fun qrAndDevUtils_passwordStrengthAndCaseConverters() {
        val weak = QrAndDevUtils.evaluatePasswordStrength("abc")
        assertEquals("Weak", weak.label)

        val strong = QrAndDevUtils.evaluatePasswordStrength("N3xus!Strong#Vault99")
        assertTrue(strong.score >= 4)

        val generated = QrAndDevUtils.generatePassword(20)
        assertEquals(20, generated.length)

        assertEquals("Hello World Test", QrAndDevUtils.toTitleCase("hello world test"))
        assertEquals("hello_world_test", QrAndDevUtils.toSnakeCase("Hello World Test!"))
        assertEquals("hello-world-test", QrAndDevUtils.toKebabCase("Hello World Test!"))
        assertEquals("helloWorldTest", QrAndDevUtils.toCamelCase("Hello World Test!"))
    }

    @Test
    fun scientificCalculator_evaluatesFunctionsPowersAndFactorials() {
        fun evalVal(expr: String, deg: Boolean = true): Double {
            val res = CalculatorEngine.evaluate(expr, useDegrees = deg)
            assertTrue("Expected Value for $expr but got $res", res is CalcResult.Value)
            return (res as CalcResult.Value).raw
        }

        assertEquals(1.0, evalVal("sin(90)", deg = true), 1e-6)
        assertEquals(1.0, evalVal("cos(0)", deg = true), 1e-6)
        assertEquals(1.0, evalVal("sin(π/2)", deg = false), 1e-6)
        assertEquals(4.0, evalVal("sqrt(16)"), 1e-6)
        assertEquals(2.0, evalVal("log(100)"), 1e-6)
        assertEquals(1.0, evalVal("ln(e)"), 1e-6)
        assertEquals(1024.0, evalVal("2^10"), 1e-6)
        assertEquals(120.0, evalVal("5!"), 1e-6)
        assertEquals(25.0, evalVal("(2+3)^2"), 1e-6)
    }

    @Test
    fun colorAndAsciiUtils_convertsHslAndRendersAscii() {
        assertEquals(Triple(0, 100, 50), com.example.domain.ColorAndAsciiUtils.rgbToHsl(255, 0, 0))
        assertEquals(Triple(0, 0, 100), com.example.domain.ColorAndAsciiUtils.rgbToHsl(255, 255, 255))
        assertEquals(Triple(0, 0, 0), com.example.domain.ColorAndAsciiUtils.rgbToHsl(0, 0, 0))
        val cobalt = com.example.domain.ColorAndAsciiUtils.rgbToHsl(37, 87, 214)
        assertTrue(cobalt.first in 220..226)
        assertTrue(cobalt.second in 65..75)
        assertNotNull(com.example.domain.ColorAndAsciiUtils.parseHexColor("#2557D6"))

        val block = com.example.domain.ColorAndAsciiUtils.renderBlockAscii("HI", "Block Font")
        assertEquals(5, block.lines().size)
        val banner = com.example.domain.ColorAndAsciiUtils.renderBlockAscii("NEXUS", "Banner Box")
        assertTrue(banner.contains("NEXUS"))
    }

    @Test
    fun aiMetadataCodec_extractsWeatherCity() {
        assertTrue(com.example.ui.screens.ai.AiMetadataCodec.isWeatherQuery("What's the weather in Tokyo today?"))
        assertTrue(com.example.ui.screens.ai.AiMetadataCodec.isWeatherQuery("Will it rain tomorrow?"))
        assertEquals(
            "Tokyo",
            com.example.ui.screens.ai.AiMetadataCodec.extractWeatherCity("What is the weather in Tokyo today?")
        )
        assertEquals(
            "New York",
            com.example.ui.screens.ai.AiMetadataCodec.extractWeatherCity("forecast for New York?")
        )
    }
}
