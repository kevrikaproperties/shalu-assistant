package com.shalu.assistant.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.pow

private data class LoanLender(val name: String, val website: String, val note: String, val category: String)

private val loanLenders = listOf(
    LoanLender("State Bank of India", "https://sbi.co.in/web/personal-banking/loans/home-loans", "Official home-loan information", "Public"),
    LoanLender("Indian Bank", "https://www.indianbank.in", "Official loan products and branch support", "Public"),
    LoanLender("HDFC Bank", "https://www.hdfcbank.com/personal/borrow/popular-loans/home-loan", "Official home-loan information", "Private"),
    LoanLender("ICICI Bank", "https://www.icicibank.com/personal-banking/loans/home-loan", "Official home-loan information", "Private"),
    LoanLender("Axis Bank", "https://www.axisbank.com/retail/loans/home-loan", "Official home-loan information", "Private"),
    LoanLender("Canara Bank", "https://canarabank.com", "Official loan products and branch support", "Public"),
    LoanLender("Bank of Baroda", "https://www.bankofbaroda.in/personal-banking/loans/home-loan", "Official home-loan information", "Public"),
    LoanLender("Union Bank of India", "https://www.unionbankofindia.co.in", "Official loan products and branch support", "Public"),
    LoanLender("LIC Housing Finance", "https://www.lichousing.com", "Official housing-finance information", "Housing")
)

private fun inr(value: Double): String =
    NumberFormat.getCurrencyInstance(Locale("en", "IN")).format(value)

@Composable
fun BankLoanDirectory() {
    val context = LocalContext.current
    var plotPrice by remember { mutableStateOf("") }
    var monthlyIncome by remember { mutableStateOf("") }
    var existingEmis by remember { mutableStateOf("") }
    var annualRate by remember { mutableStateOf("9.0") }
    var tenureYears by remember { mutableStateOf("20") }
    var lenderFilter by remember { mutableStateOf("All") }

    val price = plotPrice.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val income = monthlyIncome.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val obligations = existingEmis.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val rate = (annualRate.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 40.0) / 1200.0
    val months = ((tenureYears.toIntOrNull() ?: 0).coerceIn(1, 30) * 12)
    val affordableEmi = (income * 0.5 - obligations).coerceAtLeast(0.0)
    val affordabilityLoan = if (rate == 0.0) affordableEmi * months else
        affordableEmi * (1.0 - (1.0 + rate).pow(-months)) / rate
    val eligibleLoan = minOf(price, affordabilityLoan).coerceAtLeast(0.0)
    val estimatedEmi = if (eligibleLoan == 0.0) 0.0 else if (rate == 0.0) eligibleLoan / months else
        eligibleLoan * rate / (1.0 - (1.0 + rate).pow(-months))

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Text("Bank Loan Directory & Eligibility", style = MaterialTheme.typography.titleLarge)
        Text("Compare official lender information and estimate affordability for a plot purchase.",
            style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("All", "Public", "Private", "Housing").forEach { filter ->
                androidx.compose.material3.FilterChip(
                    selected = lenderFilter == filter,
                    onClick = { lenderFilter = filter },
                    label = { Text(filter) }
                )
            }
        }
        Text("Current rates, maximum LTV and fees are not hard-coded; confirm the latest quote on each lender's official page.",
            style = MaterialTheme.typography.bodySmall)
        loanLenders.filter { lenderFilter == "All" || it.category == lenderFilter }.forEach { lender ->
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(lender.name, style = MaterialTheme.typography.titleMedium)
                        Text(lender.note, style = MaterialTheme.typography.bodySmall)
                        Text("Rates, LTV, fees and eligibility: confirm directly with lender.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    }
                    OutlinedButton(onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(lender.website)))
                    }) { Text("Official site") }
                }
            }
        }

        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Common document checklist", style = MaterialTheme.typography.titleMedium)
                listOf(
                    "PAN and identity/address proof",
                    "Income proof: salary slips or ITR / business income records",
                    "Recent bank statements and existing loan details",
                    "Plot sale agreement / allotment and payment receipts",
                    "DTCP / layout approval and title documents",
                    "Encumbrance certificate and property tax records, where applicable"
                ).forEach { Text("☐ $it", style = MaterialTheme.typography.bodySmall) }
            }
        }

        Text("Plot loan estimate", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(plotPrice, { plotPrice = it.filter { ch -> ch.isDigit() || ch == '.' } },
            label = { Text("Plot price (₹)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(monthlyIncome, { monthlyIncome = it.filter { ch -> ch.isDigit() || ch == '.' } },
            label = { Text("Monthly income (₹)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(existingEmis, { existingEmis = it.filter { ch -> ch.isDigit() || ch == '.' } },
            label = { Text("Existing monthly EMIs (₹)") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(annualRate, { annualRate = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("Annual interest %") }, modifier = Modifier.weight(1f))
            OutlinedTextField(tenureYears, { tenureYears = it.filter(Char::isDigit).take(2) },
                label = { Text("Years") }, modifier = Modifier.weight(1f))
        }
        Card {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Estimated eligible loan: ${inr(eligibleLoan)}", style = MaterialTheme.typography.titleMedium)
                Text("Estimated EMI: ${inr(estimatedEmi)} / month")
                Text("Affordability assumes total EMIs up to 50% of stated monthly income. Actual lender FOIR, LTV, property valuation, credit profile, fees and approval may differ.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        Button(enabled = eligibleLoan > 0.0, onClick = {
            val summary = "KEVRIKA PROPERTIES • Indicative plot-loan estimate\nPlot price: ${inr(price)}\nMonthly income: ${inr(income)}\nExisting EMIs: ${inr(obligations)}\nAssumed rate: ${annualRate}%\nTenure: $tenureYears years\nEstimated eligible loan: ${inr(eligibleLoan)}\nEstimated EMI: ${inr(estimatedEmi)}\nThis is an estimate only, not a loan sanction or guarantee."
            val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, summary) }
            context.startActivity(Intent.createChooser(send, "Share loan estimate"))
        }, modifier = Modifier.fillMaxWidth()) { Text("Share estimate") }
        Text("Indicative calculator only. Enter the interest rate quoted by your chosen lender. Confirm current rates, processing fees, tenure, LTV and property eligibility with the bank before making a commitment.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
    }
}
