package com.example.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.currency.CurrencyEngine
import com.example.core.database.CategoryEntity
import com.example.core.database.TransactionEntity
import com.example.data.model.DashboardSummary
import com.example.ui.components.CategoryBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SixMonthFlowBarChart
import com.example.ui.theme.SmartDaftarColors
import java.math.BigDecimal

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onNavigateToAi: () -> Unit,
    onNavigateToTransactions: () -> Unit,
    onNavigateToDebts: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToBudgets: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val categoriesMap by viewModel.categoriesMap.collectAsStateWithLifecycle()
    val fin = SmartDaftarColors.financial

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
        ) {
            // Top Greeting Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "ملخص وضعك المالي الشخصي",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalIconButton(
                            onClick = onNavigateToAi,
                            modifier = Modifier.testTag("dashboard_ai_shortcut")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "المساعد الذكي",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onNavigateToSettings,
                            modifier = Modifier.testTag("dashboard_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(R.string.nav_settings),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Overdue Debts Alert Banner
            if (summary.overdueDebtsCount > 0) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onNavigateToDebts)
                            .testTag("overdue_debts_banner"),
                        color = fin.expenseContainer,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = fin.expense
                            )
                            Text(
                                text = "تنبيه: لديك ${summary.overdueDebtsCount} دين متأخر عن موعد الاستحقاق. اضغط للمراجعة.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = fin.expense,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Hero Balance Card with Generated Emerald Fintech Art
            item {
                HeroBalanceCard(summary = summary)
            }

            // Quick Actions Strip (Budgets, Reports, AI, Debts)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Default.AutoAwesome,
                        label = "اسأل الذكاء",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onNavigateToAi,
                        modifier = Modifier.weight(1f).testTag("quick_ai_button")
                    )
                    QuickActionTile(
                        icon = Icons.Default.Savings,
                        label = "الميزانية",
                        tint = fin.gold,
                        onClick = onNavigateToBudgets,
                        modifier = Modifier.weight(1f).testTag("quick_budget_button")
                    )
                    QuickActionTile(
                        icon = Icons.Default.BarChart,
                        label = "التقارير",
                        tint = fin.lent,
                        onClick = onNavigateToReports,
                        modifier = Modifier.weight(1f).testTag("quick_reports_button")
                    )
                }
            }

            // 2x2 Summary KPI Grid
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KpiMetricCard(
                        title = "إجمالي الدخل",
                        value = CurrencyEngine.formatAmount(summary.totalIncomeInBase, summary.baseCurrencySymbol),
                        subtitle = "اليوم: ${CurrencyEngine.formatAmount(summary.todayIncomeInBase, summary.baseCurrencySymbol)}",
                        accent = fin.income,
                        softBg = fin.incomeContainer,
                        icon = Icons.Default.ArrowDownward,
                        onClick = onNavigateToTransactions,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "إجمالي المصاريف",
                        value = CurrencyEngine.formatAmount(summary.totalExpenseInBase, summary.baseCurrencySymbol),
                        subtitle = "اليوم: ${CurrencyEngine.formatAmount(summary.todayExpenseInBase, summary.baseCurrencySymbol)}",
                        accent = fin.expense,
                        softBg = fin.expenseContainer,
                        icon = Icons.Default.ArrowUpward,
                        onClick = onNavigateToTransactions,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KpiMetricCard(
                        title = "ديون مستحقة لي",
                        value = CurrencyEngine.formatAmount(summary.totalReceivableInBase, summary.baseCurrencySymbol),
                        subtitle = "أموال أقرضتها للآخرين",
                        accent = fin.lent,
                        softBg = fin.lentContainer,
                        icon = Icons.AutoMirrored.Filled.CallMade,
                        onClick = onNavigateToDebts,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "ديون مستحقة عليّ",
                        value = CurrencyEngine.formatAmount(summary.totalPayableInBase, summary.baseCurrencySymbol),
                        subtitle = "أموال اقترضتها",
                        accent = fin.borrowed,
                        softBg = fin.borrowedContainer,
                        icon = Icons.AutoMirrored.Filled.CallReceived,
                        onClick = onNavigateToDebts,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Monthly Summary Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        SectionHeader(
                            title = "الملخص الشهري (${CurrencyEngine.formatShortMonthArabic(CurrencyEngine.currentMonthYear())})",
                            actionLabel = "التقارير",
                            onActionClick = onNavigateToReports
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("دخل الشهر", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    CurrencyEngine.formatAmount(summary.monthIncomeInBase, summary.baseCurrencySymbol),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = fin.income
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("مصاريف الشهر", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    CurrencyEngine.formatAmount(summary.monthExpenseInBase, summary.baseCurrencySymbol),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = fin.expense
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("الصافي", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                val net = summary.monthIncomeInBase.subtract(summary.monthExpenseInBase)
                                Text(
                                    CurrencyEngine.formatAmount(net, summary.baseCurrencySymbol),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (net >= BigDecimal.ZERO) fin.income else fin.expense
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "حركة الدخل والمصاريف (آخر 6 أشهر)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        SixMonthFlowBarChart(points = summary.monthlySeries)
                    }
                }
            }

            // Recent Transactions
            item {
                SectionHeader(
                    title = "آخر المعاملات",
                    actionLabel = "عرض الكل",
                    onActionClick = onNavigateToTransactions
                )
            }

            if (summary.recentTransactions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.ReceiptLong,
                        title = "لا توجد معاملات مسجلة بعد",
                        subtitle = "ابدأ بتسجيل مصروف أو إيراد يدوياً، أو تحدث مع المساعد الذكي ليقوم بذلك عنك.",
                        actionLabel = "افتح المساعد الذكي",
                        onAction = onNavigateToAi
                    )
                }
            } else {
                items(summary.recentTransactions, key = { it.id }) { tx ->
                    RecentTransactionRow(
                        tx = tx,
                        category = categoriesMap[tx.categoryId],
                        onClick = onNavigateToTransactions
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroBalanceCard(summary: DashboardSummary) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_dashboard_hero_1798670828194)
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
    ) {
        AsyncImage(
            model = R.drawable.img_dashboard_hero_1798670828194,
            contentDescription = stringResource(R.string.cd_hero_bg),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .aspectRatio(16f / 9f, matchHeightConstraintsFirst = false)
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = 0.22f))
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الرصيد الشخصي المتاح (الموحد)",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.88f)
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = summary.baseCurrencyCode,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = CurrencyEngine.formatAmount(summary.netCashFlowInBase, summary.baseCurrencySymbol),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )

            Spacer(Modifier.height(4.dp))
            Text(
                text = "صافي التدفق المالي المحسوب من العمليات المسجلة",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f)
            )

            if (summary.availableBalanceByCurrency.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "أرصدة العملات المستقلة:",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    summary.availableBalanceByCurrency.forEach { (code, balance) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = CurrencyEngine.formatAmount(balance, code),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun KpiMetricCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    softBg: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(softBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentTransactionRow(
    tx: TransactionEntity,
    category: CategoryEntity?,
    onClick: () -> Unit
) {
    val fin = SmartDaftarColors.financial
    val isIncome = tx.type == "INCOME"
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CategoryBadge(
                iconName = category?.iconName ?: "label",
                colorHex = category?.colorHex ?: if (isIncome) "#059669" else "#DC2626"
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.description,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${category?.nameAr ?: "تصنيف"} • ${CurrencyEngine.formatDateArabic(tx.timestamp)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = CurrencyEngine.formatSignedAmount(tx.amount, tx.currencyCode, isIncome),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (isIncome) fin.income else fin.expense
            )
        }
    }
}
