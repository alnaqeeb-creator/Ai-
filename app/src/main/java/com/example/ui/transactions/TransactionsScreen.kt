package com.example.ui.transactions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.currency.CurrencyEngine
import com.example.core.database.CategoryEntity
import com.example.core.database.CurrencyEntity
import com.example.core.database.TransactionEntity
import com.example.ui.components.AppDatePickerDialog
import com.example.ui.components.CategoryBadge
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.SmartDaftarColors
import java.math.BigDecimal

@Composable
fun TransactionsScreen(viewModel: TransactionsViewModel) {
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val expenseCats by viewModel.expenseCategories.collectAsStateWithLifecycle()
    val incomeCats by viewModel.incomeCategories.collectAsStateWithLifecycle()
    val currencies by viewModel.currencies.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = ALL, 1 = EXPENSE, 2 = INCOME
    var searchQuery by remember { mutableStateOf("") }
    var selectedCurrencyFilter by remember { mutableStateOf<String?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var deletingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }

    val allCatsMap = remember(expenseCats, incomeCats) {
        (expenseCats + incomeCats).associateBy { it.id }
    }

    val typeFilter = when (selectedTab) {
        1 -> "EXPENSE"
        2 -> "INCOME"
        else -> null
    }

    val filtered = remember(transactions, typeFilter, searchQuery, selectedCurrencyFilter, allCatsMap) {
        transactions.filter { tx ->
            val catName = allCatsMap[tx.categoryId]?.nameAr.orEmpty()
            (typeFilter == null || tx.type == typeFilter) &&
                (selectedCurrencyFilter == null || tx.currencyCode == selectedCurrencyFilter) &&
                (searchQuery.isBlank() ||
                    tx.description.contains(searchQuery, ignoreCase = true) ||
                    tx.notes.orEmpty().contains(searchQuery, ignoreCase = true) ||
                    catName.contains(searchQuery, ignoreCase = true))
        }
    }

    val fin = SmartDaftarColors.financial

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingTx = null
                    showEditor = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(if (selectedTab == 2) "إضافة إيراد" else "إضافة عملية") },
                modifier = Modifier.testTag("add_transaction_fab")
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
            ) {
                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("الكل") },
                        modifier = Modifier.testTag("tx_tab_all")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("المصاريف") },
                        modifier = Modifier.testTag("tx_tab_expense")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("الإيرادات") },
                        modifier = Modifier.testTag("tx_tab_income")
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp)
                ) {
                    // Search + Filter Row
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("ابحث بالوصف أو التصنيف أو الملاحظات...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = stringResource(R.string.cd_search)) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "مسح البحث")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tx_search_input")
                        )
                    }

                    // Currency filter chips + Custom category button
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = selectedCurrencyFilter == null,
                                onClick = { selectedCurrencyFilter = null },
                                label = { Text("كل العملات") }
                            )
                            currencies.forEach { cur ->
                                FilterChip(
                                    selected = selectedCurrencyFilter == cur.code,
                                    onClick = {
                                        selectedCurrencyFilter = if (selectedCurrencyFilter == cur.code) null else cur.code
                                    },
                                    label = { Text(cur.code) }
                                )
                            }
                            TextButton(
                                onClick = { showAddCategoryDialog = true },
                                modifier = Modifier.testTag("add_custom_category_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("تصنيف خاص")
                            }
                        }
                    }

                    // Period Summary Card for Income Tab or Expense Tab
                    if (selectedTab == 2) {
                        item {
                            IncomePeriodsCard(transactions = transactions)
                        }
                    } else if (filtered.isNotEmpty()) {
                        item {
                            val grouped = CurrencyEngine.sumByCurrency(
                                filtered.map { tx ->
                                    val signed = if (tx.type == "INCOME") tx.amount else tx.amount.negate()
                                    tx.currencyCode to if (selectedTab == 0) signed else tx.amount
                                }
                            )
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (selectedTab == 1) "إجمالي المصاريف (${filtered.size}):" else "الصافي (${filtered.size}):",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = grouped.entries.joinToString(" • ") {
                                            CurrencyEngine.formatAmount(it.value, it.key)
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selectedTab == 1) fin.expense else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.ReceiptLong,
                                title = "لا توجد معاملات مطابقة",
                                subtitle = "اضغط على زر الإضافة بالأسفل لتسجيل مصروف أو إيراد شخصي جديد.",
                                actionLabel = "إضافة عملية",
                                onAction = {
                                    editingTx = null
                                    showEditor = true
                                }
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { tx ->
                            val isIncome = tx.type == "INCOME"
                            val cat = allCatsMap[tx.categoryId]
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        editingTx = tx
                                        showEditor = true
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CategoryBadge(
                                        iconName = cat?.iconName ?: "label",
                                        colorHex = cat?.colorHex ?: if (isIncome) "#059669" else "#DC2626"
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = tx.description,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (tx.createdViaAi) {
                                                Icon(
                                                    imageVector = Icons.Default.AutoAwesome,
                                                    contentDescription = "أضيف عبر الذكاء الاصطناعي",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${cat?.nameAr ?: "تصنيف"} • ${CurrencyEngine.formatDateTimeArabic(tx.timestamp)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (!tx.notes.isNullOrBlank()) {
                                            Text(
                                                text = tx.notes,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = CurrencyEngine.formatSignedAmount(tx.amount, tx.currencyCode, isIncome),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isIncome) fin.income else fin.expense
                                        )
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    editingTx = tx
                                                    showEditor = true
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Default.Edit,
                                                    contentDescription = stringResource(R.string.cd_edit),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { deletingTx = tx }
                                            ) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = stringResource(R.string.cd_delete),
                                                    tint = fin.expense,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        TransactionEditorDialog(
            existing = editingTx,
            defaultType = if (selectedTab == 2) "INCOME" else "EXPENSE",
            expenseCats = expenseCats,
            incomeCats = incomeCats,
            currencies = currencies,
            onDismiss = { showEditor = false },
            onSave = { type, amount, currency, catId, desc, notes, timestamp ->
                viewModel.saveTransaction(editingTx, type, amount, currency, catId, desc, notes, timestamp)
                showEditor = false
            }
        )
    }

    deletingTx?.let { tx ->
        ConfirmDeleteDialog(
            title = "حذف العملية المالية",
            message = "هل أنت متأكد من حذف \"${tx.description}\" بقيمة ${CurrencyEngine.formatAmount(tx.amount, tx.currencyCode)}؟",
            onConfirm = {
                viewModel.deleteTransaction(tx)
                deletingTx = null
            },
            onDismiss = { deletingTx = null }
        )
    }

    if (showAddCategoryDialog) {
        AddCategoryDialog(
            defaultType = if (selectedTab == 2) "INCOME" else "EXPENSE",
            onDismiss = { showAddCategoryDialog = false },
            onSave = { name, type, color ->
                viewModel.addCustomCategory(name, type, color)
                showAddCategoryDialog = false
            }
        )
    }
}

@Composable
private fun IncomePeriodsCard(transactions: List<TransactionEntity>) {
    val fin = SmartDaftarColors.financial
    val incomes = remember(transactions) { transactions.filter { it.type == "INCOME" } }
    val (dStart, dEnd) = CurrencyEngine.dayBounds(0)
    val (mStart, mEnd) = CurrencyEngine.monthBounds(CurrencyEngine.currentMonthYear())
    val (yStart, yEnd) = CurrencyEngine.yearBounds(0)

    val dayTotal = incomes.filter { it.timestamp in dStart..dEnd }
        .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }
    val monthTotal = incomes.filter { it.timestamp in mStart..mEnd }
        .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }
    val yearTotal = incomes.filter { it.timestamp in yStart..yEnd }
        .fold(BigDecimal.ZERO) { acc, t -> acc.add(CurrencyEngine.convertToBase(t.amount, t.exchangeRateSnapshot)) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = fin.incomeContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PeriodStat("اليوم", CurrencyEngine.formatAmount(dayTotal, ""), fin.income)
            PeriodStat("هذا الشهر", CurrencyEngine.formatAmount(monthTotal, ""), fin.income)
            PeriodStat("هذا العام", CurrencyEngine.formatAmount(yearTotal, ""), fin.income)
        }
    }
}

@Composable
private fun PeriodStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = color.copy(alpha = 0.85f))
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = color)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransactionEditorDialog(
    existing: TransactionEntity?,
    defaultType: String,
    expenseCats: List<CategoryEntity>,
    incomeCats: List<CategoryEntity>,
    currencies: List<CurrencyEntity>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long, String, String?, Long) -> Unit
) {
    var type by remember { mutableStateOf(existing?.type ?: defaultType) }
    var amount by remember { mutableStateOf(existing?.amount?.stripTrailingZeros()?.toPlainString().orEmpty()) }
    var currency by remember {
        mutableStateOf(
            existing?.currencyCode ?: currencies.firstOrNull { it.isBase }?.code ?: "YER"
        )
    }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var timestamp by remember { mutableLongStateOf(existing?.timestamp ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val availableCats = if (type == "EXPENSE") expenseCats else incomeCats
    var selectedCatId by remember(type, availableCats) {
        mutableLongStateOf(
            if (existing != null && existing.type == type) existing.categoryId
            else availableCats.firstOrNull()?.id ?: 1L
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "تسجيل عملية مالية" else "تعديل العملية المالية") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == "EXPENSE",
                        onClick = { type = "EXPENSE" },
                        label = { Text("مصروف شخصي") },
                        modifier = Modifier.testTag("editor_type_expense")
                    )
                    FilterChip(
                        selected = type == "INCOME",
                        onClick = { type = "INCOME" },
                        label = { Text("إيراد شخصي") },
                        modifier = Modifier.testTag("editor_type_income")
                    )
                }

                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("المبلغ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor_amount_input")
                )

                Text("العملة:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    currencies.forEach { cur ->
                        FilterChip(
                            selected = currency == cur.code,
                            onClick = { currency = cur.code },
                            label = { Text("${cur.code} (${cur.symbol})") }
                        )
                    }
                }

                Text("التصنيف:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    availableCats.forEach { cat ->
                        FilterChip(
                            selected = selectedCatId == cat.id,
                            onClick = { selectedCatId = cat.id },
                            label = { Text(cat.nameAr) }
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف العملية") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor_desc_input")
                )

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("التاريخ: ${CurrencyEngine.formatDateArabic(timestamp)}")
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات (اختياري)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(type, amount, currency, selectedCatId, description, notes.ifBlank { null }, timestamp)
                },
                modifier = Modifier.testTag("editor_save_button")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )

    if (showDatePicker) {
        AppDatePickerDialog(
            initialMillis = timestamp,
            onDateSelected = { timestamp = it },
            onDismiss = { showDatePicker = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddCategoryDialog(
    defaultType: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(defaultType) }
    val palette = listOf("#0B6E5B", "#0284C7", "#E11D48", "#D97706", "#9333EA", "#4F46E5")
    var selectedColor by remember { mutableStateOf(palette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة تصنيف شخصي جديد") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == "EXPENSE", onClick = { type = "EXPENSE" }, label = { Text("مصروف") })
                    FilterChip(selected = type == "INCOME", onClick = { type = "INCOME" }, label = { Text("إيراد") })
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم التصنيف") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("اللون:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEach { hex ->
                        FilterChip(
                            selected = selectedColor == hex,
                            onClick = { selectedColor = hex },
                            label = { Text(if (selectedColor == hex) "✓" else "●", color = com.example.ui.components.parseColorHex(hex)) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onSave(name, type, selectedColor) }) {
                Text("إضافة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
