package com.example.ui.reports

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.currency.CurrencyEngine
import com.example.ui.components.BalanceTrendLineChart
import com.example.ui.components.CategoryDonutChart
import com.example.ui.theme.SmartDaftarColors
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val debts by viewModel.debts.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val currencies by viewModel.currencies.collectAsStateWithLifecycle()
    val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    val fin = SmartDaftarColors.financial
    val baseCurrency = currencies.firstOrNull { it.isBase }
    val sym = baseCurrency?.symbol ?: "ر.ي"
    val catMap = remember(categories) { categories.associateBy { it.id } }

    val periodTxs = remember(transactions, selectedPeriod) {
        viewModel.filterByPeriod(transactions, selectedPeriod)
    }

    val totalInc = remember(periodTxs) {
        periodTxs.filter { it.type == "INCOME" }
            .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }
    }
    val totalExp = remember(periodTxs) {
        periodTxs.filter { it.type == "EXPENSE" }
            .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }
    }

    val breakdown = remember(periodTxs, catMap) {
        viewModel.computeExpenseBreakdown(periodTxs, catMap)
    }

    // Current vs Previous Month comparison
    val curMonthKey = CurrencyEngine.currentMonthYear()
    val prevMonthKey = CurrencyEngine.previousMonthYear(curMonthKey)
    val (cStart, cEnd) = CurrencyEngine.monthBounds(curMonthKey)
    val (pStart, pEnd) = CurrencyEngine.monthBounds(prevMonthKey)
    val curMonthExp = remember(transactions) {
        transactions.filter { it.type == "EXPENSE" && it.timestamp in cStart..cEnd }
            .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }
    }
    val prevMonthExp = remember(transactions) {
        transactions.filter { it.type == "EXPENSE" && it.timestamp in pStart..pEnd }
            .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }
    }

    // Balance trend over last 6 months
    val (trendLabels, trendValues) = remember(transactions) {
        val monthFormat = SimpleDateFormat("yyyy-MM", Locale.US)
        val labelFormat = SimpleDateFormat("MMM", Locale("ar"))
        val cal = Calendar.getInstance()
        val labels = mutableListOf<String>()
        val vals = mutableListOf<BigDecimal>()
        var running = BigDecimal.ZERO
        for (i in 5 downTo 0) {
            val c = (cal.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -i)
            }
            val key = monthFormat.format(c.time)
            val (s, e) = CurrencyEngine.monthBounds(key)
            val net = transactions.filter { it.timestamp in s..e }.fold(BigDecimal.ZERO) { acc, t ->
                val v = CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)
                if (t.type == "INCOME") acc.add(v) else acc.subtract(v)
            }
            running = running.add(net)
            labels.add(labelFormat.format(c.time))
            vals.add(running)
        }
        labels to vals
    }

    // Debt & collection report
    val totalLentOpen = debts.filter { it.direction == "LENT" && it.status != "SETTLED" }
        .fold(BigDecimal.ZERO) { acc, d -> acc.add(CurrencyEngine.convertToBase(d.remainingAmount, d.exchangeRateSnapshot)) }
    val totalBorrowedOpen = debts.filter { it.direction == "BORROWED" && it.status != "SETTLED" }
        .fold(BigDecimal.ZERO) { acc, d -> acc.add(CurrencyEngine.convertToBase(d.remainingAmount, d.exchangeRateSnapshot)) }
    val totalCollected = remember(payments, debts) {
        val debtMap = debts.associateBy { it.id }
        payments.filter { debtMap[it.debtId]?.direction == "LENT" }
            .fold(BigDecimal.ZERO) { acc, p ->
                val rate = debtMap[p.debtId]?.exchangeRateSnapshot ?: BigDecimal.ONE
                acc.add(CurrencyEngine.convertToBase(p.amount, rate))
            }
    }
    val totalPaidBack = remember(payments, debts) {
        val debtMap = debts.associateBy { it.id }
        payments.filter { debtMap[it.debtId]?.direction == "BORROWED" }
            .fold(BigDecimal.ZERO) { acc, p ->
                val rate = debtMap[p.debtId]?.exchangeRateSnapshot ?: BigDecimal.ONE
                acc.add(CurrencyEngine.convertToBase(p.amount, rate))
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("التقارير والتحليلات المالية") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
            ) {
                // Export Actions
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { viewModel.exportPdf(context, selectedPeriod) },
                            modifier = Modifier.weight(1f).testTag("export_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تصدير PDF")
                        }
                        OutlinedButton(
                            onClick = { viewModel.exportExcel(context, selectedPeriod) },
                            modifier = Modifier.weight(1f).testTag("export_excel_button")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تصدير Excel")
                        }
                    }
                }

                // Period Filter Chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReportPeriod.entries.forEach { period ->
                            FilterChip(
                                selected = selectedPeriod == period,
                                onClick = { viewModel.setPeriod(period) },
                                label = { Text(period.labelAr) }
                            )
                        }
                    }
                }

                // Period Financial Summary
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "ملخص الفترة (${selectedPeriod.labelAr}) — بالعملة الموحدة (${baseCurrency?.code ?: "YER"})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("إجمالي الإيرادات", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(CurrencyEngine.formatAmount(totalInc, sym), color = fin.income, fontWeight = FontWeight.Bold)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("إجمالي المصاريف", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(CurrencyEngine.formatAmount(totalExp, sym), color = fin.expense, fontWeight = FontWeight.Bold)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            val net = totalInc.subtract(totalExp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("صافي التدفق المالي", fontWeight = FontWeight.Bold)
                                Text(
                                    CurrencyEngine.formatAmount(net, sym),
                                    color = if (net >= BigDecimal.ZERO) fin.income else fin.expense,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }

                // Top Spending Categories Donut Chart
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                "أكثر التصنيفات استهلاكاً للمال",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(14.dp))
                            CategoryDonutChart(items = breakdown, baseSymbol = sym)
                        }
                    }
                }

                // Compare Current Month vs Previous Month
                item {
                    val diff = curMonthExp.subtract(prevMonthExp)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("مقارنة المصاريف بين الفترات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("هذا الشهر (${CurrencyEngine.formatShortMonthArabic(curMonthKey)})")
                                Text(CurrencyEngine.formatAmount(curMonthExp, sym), fontWeight = FontWeight.Bold, color = fin.expense)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("الشهر الماضي (${CurrencyEngine.formatShortMonthArabic(prevMonthKey)})")
                                Text(CurrencyEngine.formatAmount(prevMonthExp, sym), fontWeight = FontWeight.SemiBold)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("الفرق:", fontWeight = FontWeight.Bold)
                                Text(
                                    when {
                                        diff > BigDecimal.ZERO -> "زيادة ${CurrencyEngine.formatAmount(diff, sym)}"
                                        diff < BigDecimal.ZERO -> "توفير ${CurrencyEngine.formatAmount(diff.abs(), sym)}"
                                        else -> "متساوية"
                                    },
                                    color = if (diff > BigDecimal.ZERO) fin.expense else fin.income,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Personal Balance Evolution Chart
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("تطور الرصيد الشخصي (آخر 6 أشهر)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            BalanceTrendLineChart(values = trendValues, labels = trendLabels)
                        }
                    }
                }

                // Debts & Collections Report
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("تقرير الديون والسداد والتحصيل", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("المتبقي لي عند الآخرين")
                                Text(CurrencyEngine.formatAmount(totalLentOpen, sym), color = fin.lent, fontWeight = FontWeight.Bold)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("إجمالي ما تم تحصيله")
                                Text(CurrencyEngine.formatAmount(totalCollected, sym), color = fin.income, fontWeight = FontWeight.Bold)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("المتبقي عليّ للآخرين")
                                Text(CurrencyEngine.formatAmount(totalBorrowedOpen, sym), color = fin.borrowed, fontWeight = FontWeight.Bold)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("إجمالي ما قمت بسداده")
                                Text(CurrencyEngine.formatAmount(totalPaidBack, sym), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
