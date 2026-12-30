package com.example.ui.budgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.currency.CurrencyEngine
import com.example.core.database.CategoryEntity
import com.example.core.database.CurrencyEntity
import com.example.data.model.BudgetStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.parseColorHex
import com.example.ui.theme.SmartDaftarColors
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsScreen(
    viewModel: BudgetsViewModel,
    onBack: () -> Unit
) {
    val budgets by viewModel.budgets.collectAsStateWithLifecycle()
    val categories by viewModel.expenseCategories.collectAsStateWithLifecycle()
    val currencies by viewModel.currencies.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    var showAddDialog by remember { mutableStateOf(false) }
    val fin = SmartDaftarColors.financial

    val realTips = remember(budgets) {
        buildList {
            budgets.filter { it.percentUsed >= 100 }.forEach {
                add("تجاوزت ميزانية \"${it.categoryName}\" بنسبة ${it.percentUsed}% (${CurrencyEngine.formatAmount(it.remainingAmount.abs(), it.currencySymbol)} فوق الحد). راجع عمليات هذا التصنيف.")
            }
            budgets.filter { it.percentUsed in 80..99 }.forEach {
                add("اقتربت من استنفاد ميزانية \"${it.categoryName}\" (${it.percentUsed}%). المتبقي: ${CurrencyEngine.formatAmount(it.remainingAmount, it.currencySymbol)}.")
            }
            if (isEmpty() && budgets.isNotEmpty()) {
                add("ممتاز! جميع ميزانياتك لهذا الشهر ضمن الحدود الآمنة.")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الميزانية الشخصية (${CurrencyEngine.formatShortMonthArabic(viewModel.currentMonth)})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("إضافة ميزانية") },
                modifier = Modifier.testTag("add_budget_fab")
            )
        }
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp)
            ) {
                if (realTips.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (budgets.any { it.percentUsed >= 80 }) fin.borrowedContainer else fin.incomeContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (budgets.any { it.percentUsed >= 80 }) Icons.Default.WarningAmber else Icons.Default.Lightbulb,
                                        contentDescription = null,
                                        tint = if (budgets.any { it.percentUsed >= 80 }) fin.borrowed else fin.income
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("ملاحظات واقتراحات مبنية على بياناتك:", fontWeight = FontWeight.Bold)
                                }
                                realTips.forEach { tip ->
                                    Text("• $tip", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }

                if (budgets.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Savings,
                            title = "لم تحدد ميزانية لهذا الشهر بعد",
                            subtitle = "ضع سقفاً شهرياً إجمالياً أو لكل تصنيف مصاريف لتتلقى تنبيهات ذكية قبل التجاوز.",
                            actionLabel = "إضافة ميزانية",
                            onAction = { showAddDialog = true }
                        )
                    }
                } else {
                    items(budgets, key = { it.budget.id }) { status ->
                        BudgetCard(
                            status = status,
                            onDelete = { viewModel.deleteBudget(status.budget) }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddBudgetDialog(
            categories = categories,
            currencies = currencies,
            onDismiss = { showAddDialog = false },
            onSave = { catId, limit, cur ->
                viewModel.saveBudget(catId, limit, cur)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun BudgetCard(
    status: BudgetStatus,
    onDelete: () -> Unit
) {
    val fin = SmartDaftarColors.financial
    val progressColor = when {
        status.percentUsed >= 100 -> fin.expense
        status.percentUsed >= 80 -> fin.borrowed
        else -> parseColorHex(status.categoryColorHex)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(status.categoryName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "المستهلك: ${CurrencyEngine.formatAmount(status.spentAmount, status.currencySymbol)} من ${CurrencyEngine.formatAmount(status.budget.limitAmount, status.currencySymbol)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${status.percentUsed}%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = progressColor
                    )
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.cd_delete), tint = fin.expense, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (status.percentUsed / 100f).coerceIn(0f, 1f) },
                color = progressColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(6.dp))
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (status.remainingAmount >= BigDecimal.ZERO) {
                    "المتبقي: ${CurrencyEngine.formatAmount(status.remainingAmount, status.currencySymbol)}"
                } else {
                    "تجاوزت الحد بمقدار: ${CurrencyEngine.formatAmount(status.remainingAmount.abs(), status.currencySymbol)}"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (status.remainingAmount >= BigDecimal.ZERO) fin.income else fin.expense,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddBudgetDialog(
    categories: List<CategoryEntity>,
    currencies: List<CurrencyEntity>,
    onDismiss: () -> Unit,
    onSave: (Long?, String, String) -> Unit
) {
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var limit by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(currencies.firstOrNull { it.isBase }?.code ?: "YER") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تحديد ميزانية شهرية") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = limit,
                    onValueChange = { limit = it },
                    label = { Text("الحد الأقصى للميزانية") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("budget_limit_input")
                )
                Text("العملة:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    currencies.forEach { cur ->
                        FilterChip(selected = currency == cur.code, onClick = { currency = cur.code }, label = { Text(cur.code) })
                    }
                }
                Text("النطاق:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null },
                        label = { Text("الميزانية الشهرية الكلية") }
                    )
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text(cat.nameAr) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (limit.isNotBlank()) onSave(selectedCategoryId, limit, currency) },
                modifier = Modifier.testTag("budget_save_button")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
