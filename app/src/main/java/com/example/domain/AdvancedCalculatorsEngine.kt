package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar
import java.util.Locale
import kotlin.math.pow

/**
 * Pure, unit-testable computation engines for financial, date, everyday, and radix calculators.
 */
object AdvancedCalculatorsEngine {

    fun fmt(value: Double, decimals: Int = 2): String {
        if (value.isNaN() || value.isInfinite()) return "Invalid"
        return BigDecimal.valueOf(value)
            .setScale(decimals, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }

    data class EmiResult(val monthlyEmi: Double, val totalInterest: Double, val totalPayment: Double)

    fun calculateEmi(principal: Double, annualRatePercent: Double, months: Int): EmiResult? {
        if (principal <= 0 || months <= 0 || annualRatePercent < 0) return null
        val r = annualRatePercent / 12.0 / 100.0
        val emi = if (r == 0.0) {
            principal / months
        } else {
            val factor = (1.0 + r).pow(months)
            principal * r * factor / (factor - 1.0)
        }
        val total = emi * months
        return EmiResult(emi, total - principal, total)
    }

    data class InterestResult(val interest: Double, val totalAmount: Double)

    fun simpleInterest(principal: Double, ratePercent: Double, years: Double): InterestResult? {
        if (principal < 0 || ratePercent < 0 || years < 0) return null
        val interest = principal * ratePercent * years / 100.0
        return InterestResult(interest, principal + interest)
    }

    fun compoundInterest(
        principal: Double,
        ratePercent: Double,
        years: Double,
        compoundsPerYear: Int = 12
    ): InterestResult? {
        if (principal < 0 || ratePercent < 0 || years < 0 || compoundsPerYear <= 0) return null
        val amount = principal * (1.0 + (ratePercent / 100.0) / compoundsPerYear).pow(compoundsPerYear * years)
        return InterestResult(amount - principal, amount)
    }

    data class GstResult(val baseAmount: Double, val gstAmount: Double, val totalAmount: Double)

    fun gstExclusive(amount: Double, gstPercent: Double): GstResult? {
        if (amount < 0 || gstPercent < 0) return null
        val gst = amount * gstPercent / 100.0
        return GstResult(amount, gst, amount + gst)
    }

    fun gstInclusive(totalWithGst: Double, gstPercent: Double): GstResult? {
        if (totalWithGst < 0 || gstPercent < 0) return null
        val base = totalWithGst / (1.0 + gstPercent / 100.0)
        return GstResult(base, totalWithGst - base, totalWithGst)
    }

    data class DiscountResult(val savings: Double, val finalPrice: Double)

    fun discount(originalPrice: Double, discountPercent: Double): DiscountResult? {
        if (originalPrice < 0 || discountPercent < 0 || discountPercent > 100) return null
        val savings = originalPrice * discountPercent / 100.0
        return DiscountResult(savings, originalPrice - savings)
    }

    data class DateDiffResult(val years: Int, val months: Int, val days: Int, val totalDays: Long, val weeks: Long)

    fun dateDiff(startMillis: Long, endMillis: Long): DateDiffResult {
        val (from, to) = if (startMillis <= endMillis) startMillis to endMillis else endMillis to startMillis
        val totalDays = (to - from) / 86_400_000L
        val c1 = Calendar.getInstance().apply { timeInMillis = from }
        val c2 = Calendar.getInstance().apply { timeInMillis = to }
        var years = c2.get(Calendar.YEAR) - c1.get(Calendar.YEAR)
        var months = c2.get(Calendar.MONTH) - c1.get(Calendar.MONTH)
        var days = c2.get(Calendar.DAY_OF_MONTH) - c1.get(Calendar.DAY_OF_MONTH)
        if (days < 0) {
            months -= 1
            val prev = (c2.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
            days += prev.getActualMaximum(Calendar.DAY_OF_MONTH)
        }
        if (months < 0) {
            years -= 1
            months += 12
        }
        return DateDiffResult(years.coerceAtLeast(0), months.coerceAtLeast(0), days.coerceAtLeast(0), totalDays, totalDays / 7L)
    }

    fun fuelCost(distanceKm: Double, efficiencyKmPerL: Double, pricePerL: Double): Pair<Double, Double>? {
        if (distanceKm < 0 || efficiencyKmPerL <= 0 || pricePerL < 0) return null
        val liters = distanceKm / efficiencyKmPerL
        return liters to (liters * pricePerL)
    }

    fun unitPrice(price: Double, quantity: Double): Double? {
        if (price < 0 || quantity <= 0) return null
        return price / quantity
    }

    data class BaseConversionResult(val binary: String, val octal: String, val decimal: String, val hex: String)

    fun convertBase(raw: String, sourceRadix: Int): BaseConversionResult? {
        val cleaned = raw.trim().removePrefix("0x").removePrefix("0X").removePrefix("0b").removePrefix("0B")
        if (cleaned.isEmpty()) return null
        val value = cleaned.toLongOrNull(sourceRadix) ?: return null
        return BaseConversionResult(
            binary = value.toString(2),
            octal = value.toString(8),
            decimal = value.toString(10),
            hex = value.toString(16).uppercase(Locale.US)
        )
    }

    fun formatDurationMinutes(totalMinutes: Long): String {
        val abs = kotlin.math.abs(totalMinutes)
        val sign = if (totalMinutes < 0) "-" else ""
        val h = abs / 60
        val m = abs % 60
        return "$sign${h}h ${m}m ($abs min)"
    }
}
