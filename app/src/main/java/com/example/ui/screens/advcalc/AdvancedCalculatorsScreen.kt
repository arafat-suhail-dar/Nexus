package com.example.ui.screens.advcalc

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.AdvancedCalculatorsEngine
import com.example.ui.components.NexusCard
import com.example.ui.components.NexusFilterPill
import com.example.ui.components.NexusSubTopBar
import com.example.ui.theme.JetBrainsMono
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class AdvCalcMode(val label: String) {
    EMI("Loan EMI"),
    INTEREST("Interest"),
    GST("GST"),
    DISCOUNT("Discount"),
    PERCENT("Percentage"),
    DATE_AGE("Date & Age"),
    TIME("Time"),
    FUEL("Fuel Cost"),
    UNIT_PRICE("Unit Price"),
    BASES("Bin/Dec/Hex")
}

@Composable
fun AdvancedCalculatorsScreen(onBack: () -> Unit) {
    var mode by remember { mutableStateOf(AdvCalcMode.EMI) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NexusSubTopBar(
            title = "Smart Calculators",
            subtitle = "Finance, dates, fuel, pricing & number bases",
            onBack = onBack
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AdvCalcMode.entries) { m ->
                NexusFilterPill(
                    label = m.label,
                    selected = mode == m,
                    onClick = { mode = m },
                    testTag = "advcalc_mode_${m.name.lowercase()}"
                )
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                when (mode) {
                    AdvCalcMode.EMI -> EmiCard()
                    AdvCalcMode.INTEREST -> InterestCard()
                    AdvCalcMode.GST -> GstCard()
                    AdvCalcMode.DISCOUNT -> DiscountCard()
                    AdvCalcMode.PERCENT -> PercentageCard()
                    AdvCalcMode.DATE_AGE -> DateAgeCard()
                    AdvCalcMode.TIME -> TimeCard()
                    AdvCalcMode.FUEL -> FuelCostCard()
                    AdvCalcMode.UNIT_PRICE -> UnitPriceCard()
                    AdvCalcMode.BASES -> BaseConverterCard()
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

@Composable
private fun ResultMetric(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun NumericField(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { s -> onValueChange(s.filter { it.isDigit() || it == '.' || it == '-' }.take(18)) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
private fun EmiCard() {
    var principal by remember { mutableStateOf("500000") }
    var rate by remember { mutableStateOf("8.5") }
    var months by remember { mutableStateOf("60") }
    val res = AdvancedCalculatorsEngine.calculateEmi(
        principal.toDoubleOrNull() ?: 0.0,
        rate.toDoubleOrNull() ?: 0.0,
        months.toIntOrNull() ?: 0
    )
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NumericField("Loan Principal", principal, { principal = it })
            NumericField("Annual Interest Rate (%)", rate, { rate = it })
            NumericField("Tenure (Months)", months, { months = it })
            Spacer(Modifier.height(4.dp))
            if (res != null) {
                ResultMetric("Monthly EMI", AdvancedCalculatorsEngine.fmt(res.monthlyEmi))
                ResultMetric("Total Interest", AdvancedCalculatorsEngine.fmt(res.totalInterest))
                ResultMetric("Total Payment", AdvancedCalculatorsEngine.fmt(res.totalPayment))
            } else {
                Text("Enter positive loan amount and tenure.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun InterestCard() {
    var compound by remember { mutableStateOf(true) }
    var principal by remember { mutableStateOf("10000") }
    var rate by remember { mutableStateOf("7") }
    var years by remember { mutableStateOf("5") }
    var freq by remember { mutableStateOf("12") }
    val p = principal.toDoubleOrNull() ?: 0.0
    val r = rate.toDoubleOrNull() ?: 0.0
    val y = years.toDoubleOrNull() ?: 0.0
    val res = if (compound) AdvancedCalculatorsEngine.compoundInterest(p, r, y, freq.toIntOrNull() ?: 12)
    else AdvancedCalculatorsEngine.simpleInterest(p, r, y)

    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexusFilterPill("Compound", compound, { compound = true })
                NexusFilterPill("Simple", !compound, { compound = false })
            }
            NumericField("Principal", principal, { principal = it })
            NumericField("Annual Rate (%)", rate, { rate = it })
            NumericField("Time (Years)", years, { years = it })
            if (compound) NumericField("Compounds / Year (e.g. 1, 4, 12)", freq, { freq = it })
            if (res != null) {
                ResultMetric("Total Interest", AdvancedCalculatorsEngine.fmt(res.interest))
                ResultMetric("Final Amount", AdvancedCalculatorsEngine.fmt(res.totalAmount))
            }
        }
    }
}

@Composable
private fun GstCard() {
    var exclusive by remember { mutableStateOf(true) }
    var amount by remember { mutableStateOf("1000") }
    var gstRate by remember { mutableStateOf("18") }
    val res = if (exclusive) AdvancedCalculatorsEngine.gstExclusive(amount.toDoubleOrNull() ?: 0.0, gstRate.toDoubleOrNull() ?: 0.0)
    else AdvancedCalculatorsEngine.gstInclusive(amount.toDoubleOrNull() ?: 0.0, gstRate.toDoubleOrNull() ?: 0.0)

    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexusFilterPill("Add GST", exclusive, { exclusive = true })
                NexusFilterPill("Remove GST", !exclusive, { exclusive = false })
            }
            NumericField(if (exclusive) "Net Amount" else "Gross Amount (incl. GST)", amount, { amount = it })
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("5", "12", "18", "28").forEach { p ->
                    NexusFilterPill("$p%", gstRate == p, { gstRate = p })
                }
            }
            NumericField("Custom GST (%)", gstRate, { gstRate = it })
            if (res != null) {
                ResultMetric("Base Amount", AdvancedCalculatorsEngine.fmt(res.baseAmount))
                ResultMetric("GST Amount", AdvancedCalculatorsEngine.fmt(res.gstAmount))
                ResultMetric("Total Amount", AdvancedCalculatorsEngine.fmt(res.totalAmount))
            }
        }
    }
}

@Composable
private fun DiscountCard() {
    var price by remember { mutableStateOf("2499") }
    var disc by remember { mutableStateOf("20") }
    val res = AdvancedCalculatorsEngine.discount(price.toDoubleOrNull() ?: 0.0, disc.toDoubleOrNull() ?: 0.0)
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NumericField("Original Price", price, { price = it })
            NumericField("Discount (%)", disc, { disc = it })
            if (res != null) {
                ResultMetric("You Save", AdvancedCalculatorsEngine.fmt(res.savings))
                ResultMetric("Final Price", AdvancedCalculatorsEngine.fmt(res.finalPrice))
            } else {
                Text("Discount must be between 0% and 100%.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun PercentageCard() {
    var a by remember { mutableStateOf("25") }
    var b by remember { mutableStateOf("200") }
    val av = a.toDoubleOrNull() ?: 0.0
    val bv = b.toDoubleOrNull() ?: 0.0
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NumericField("Value A", a, { a = it })
            NumericField("Value B", b, { b = it })
            ResultMetric("A% of B", AdvancedCalculatorsEngine.fmt(av * bv / 100.0))
            ResultMetric("A is what % of B", if (bv == 0.0) "—" else "${AdvancedCalculatorsEngine.fmt(av / bv * 100.0)}%")
            ResultMetric("% Change (A → B)", if (av == 0.0) "—" else "${AdvancedCalculatorsEngine.fmt((bv - av) / av * 100.0)}%")
        }
    }
}

@Composable
private fun DateAgeCard() {
    val context = LocalContext.current
    val fmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    var startMillis by remember {
        mutableLongStateOf(Calendar.getInstance().apply { set(2000, 0, 1) }.timeInMillis)
    }
    var endMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val diff = AdvancedCalculatorsEngine.dateDiff(startMillis, endMillis)

    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Use Birth Date as Start for Age Calculator", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val c = Calendar.getInstance().apply { timeInMillis = startMillis }
                        DatePickerDialog(context, { _, y, m, d ->
                            c.set(y, m, d); startMillis = c.timeInMillis
                        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(fmt.format(Date(startMillis))) }
                OutlinedButton(
                    onClick = {
                        val c = Calendar.getInstance().apply { timeInMillis = endMillis }
                        DatePickerDialog(context, { _, y, m, d ->
                            c.set(y, m, d); endMillis = c.timeInMillis
                        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(fmt.format(Date(endMillis))) }
            }
            ResultMetric("Years / Months / Days", "${diff.years}y ${diff.months}m ${diff.days}d")
            ResultMetric("Total Days", "${diff.totalDays} days")
            ResultMetric("Total Weeks", "${diff.weeks} weeks")
        }
    }
}

@Composable
private fun TimeCard() {
    var h1 by remember { mutableStateOf("2") }
    var m1 by remember { mutableStateOf("45") }
    var h2 by remember { mutableStateOf("1") }
    var m2 by remember { mutableStateOf("30") }
    val total1 = (h1.toLongOrNull() ?: 0L) * 60 + (m1.toLongOrNull() ?: 0L)
    val total2 = (h2.toLongOrNull() ?: 0L) * 60 + (m2.toLongOrNull() ?: 0L)
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumericField("Hours 1", h1, { h1 = it }, Modifier.weight(1f))
                NumericField("Min 1", m1, { m1 = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumericField("Hours 2", h2, { h2 = it }, Modifier.weight(1f))
                NumericField("Min 2", m2, { m2 = it }, Modifier.weight(1f))
            }
            ResultMetric("Sum (T1 + T2)", AdvancedCalculatorsEngine.formatDurationMinutes(total1 + total2))
            ResultMetric("Diff (T1 - T2)", AdvancedCalculatorsEngine.formatDurationMinutes(total1 - total2))
        }
    }
}

@Composable
private fun FuelCostCard() {
    var distance by remember { mutableStateOf("250") }
    var efficiency by remember { mutableStateOf("16") }
    var price by remember { mutableStateOf("105") }
    val res = AdvancedCalculatorsEngine.fuelCost(
        distance.toDoubleOrNull() ?: 0.0,
        efficiency.toDoubleOrNull() ?: 0.0,
        price.toDoubleOrNull() ?: 0.0
    )
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NumericField("Distance (km)", distance, { distance = it })
            NumericField("Efficiency (km / L)", efficiency, { efficiency = it })
            NumericField("Fuel Price (per L)", price, { price = it })
            if (res != null) {
                ResultMetric("Fuel Needed", "${AdvancedCalculatorsEngine.fmt(res.first)} L")
                ResultMetric("Estimated Cost", AdvancedCalculatorsEngine.fmt(res.second))
            }
        }
    }
}

@Composable
private fun UnitPriceCard() {
    var p1 by remember { mutableStateOf("120") }
    var q1 by remember { mutableStateOf("500") }
    var p2 by remember { mutableStateOf("210") }
    var q2 by remember { mutableStateOf("1000") }
    val u1 = AdvancedCalculatorsEngine.unitPrice(p1.toDoubleOrNull() ?: 0.0, q1.toDoubleOrNull() ?: 0.0)
    val u2 = AdvancedCalculatorsEngine.unitPrice(p2.toDoubleOrNull() ?: 0.0, q2.toDoubleOrNull() ?: 0.0)
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumericField("Item A Price", p1, { p1 = it }, Modifier.weight(1f))
                NumericField("Qty A", q1, { q1 = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumericField("Item B Price", p2, { p2 = it }, Modifier.weight(1f))
                NumericField("Qty B", q2, { q2 = it }, Modifier.weight(1f))
            }
            ResultMetric("Item A / unit", u1?.let { AdvancedCalculatorsEngine.fmt(it, 4) } ?: "—")
            ResultMetric("Item B / unit", u2?.let { AdvancedCalculatorsEngine.fmt(it, 4) } ?: "—")
            if (u1 != null && u2 != null) {
                val winner = when {
                    u1 < u2 -> "Item A is better value"
                    u2 < u1 -> "Item B is better value"
                    else -> "Equal unit value"
                }
                ResultMetric("Comparison", winner)
            }
        }
    }
}

@Composable
private fun BaseConverterCard() {
    var radix by remember { mutableIntStateOf(10) }
    var input by remember { mutableStateOf("255") }
    val res = AdvancedCalculatorsEngine.convertBase(input, radix)
    NexusCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(2 to "BIN", 8 to "OCT", 10 to "DEC", 16 to "HEX").forEach { (r, l) ->
                    NexusFilterPill(l, radix == r, { radix = r })
                }
            }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.take(32) },
                label = { Text("Enter base-$radix number") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (res != null) {
                ResultMetric("Binary (2)", res.binary)
                ResultMetric("Octal (8)", res.octal)
                ResultMetric("Decimal (10)", res.decimal)
                ResultMetric("Hex (16)", res.hex)
            } else {
                Text("Invalid digits for selected base.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
