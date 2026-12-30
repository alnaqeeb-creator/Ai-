package com.example.ui.debts

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.currency.CurrencyEngine
import com.example.core.database.CurrencyEntity
import com.example.core.database.DebtEntity
import com.example.core.database.DebtPaymentEntity
import com.example.core.database.PersonEntity
import com.example.ui.components.AppDatePickerDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.SmartDaftarColors
import java.io.File
import java.math.BigDecimal

@Composable
fun DebtsScreen(viewModel: DebtsViewModel) {
    val context = LocalContext.current
    val persons by viewModel.persons.collectAsStateWithLifecycle()
    val debts by viewModel.debts.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val currencies by viewModel.currencies.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = LENT (مستحقة لي), 1 = BORROWED (مستحقة عليّ)
    var searchQuery by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var editingDebt by remember { mutableStateOf<DebtEntity?>(null) }
    var debtToPay by remember { mutableStateOf<DebtEntity?>(null) }
    var deletingDebt by remember { mutableStateOf<DebtEntity?>(null) }
    var selectedDebtHistory by remember { mutableStateOf<DebtEntity?>(null) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }

    val direction = if (selectedTab == 0) "LENT" else "BORROWED"
    val personMap = remember(persons) { persons.associateBy { it.id } }
    val paymentsByDebt = remember(payments) { payments.groupBy { it.debtId } }
    val fin = SmartDaftarColors.financial

    val directionDebts = remember(debts, direction) {
        debts.filter { it.direction == direction }
    }

    val openTotalsByCurrency = remember(directionDebts) {
        CurrencyEngine.sumByCurrency(
            directionDebts.filter { it.status != "SETTLED" }.map { it.currencyCode to it.remainingAmount }
        )
    }

    val filteredDebts = remember(directionDebts, searchQuery, personMap) {
        directionDebts.filter { d ->
            val p = personMap[d.personId]
            searchQuery.isBlank() ||
                p?.name.orEmpty().contains(searchQuery, ignoreCase = true) ||
                p?.phone.orEmpty().contains(searchQuery, ignoreCase = true) ||
                d.notes.orEmpty().contains(searchQuery, ignoreCase = true)
        }
    }

    val accent = if (direction == "LENT") fin.lent else fin.borrowed
    val softBg = if (direction == "LENT") fin.lentContainer else fin.borrowedContainer

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingDebt = null
                    showEditor = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(if (direction == "LENT") "إضافة (أقرضت)" else "إضافة (اقترضت)") },
                modifier = Modifier.testTag("add_debt_fab")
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
                        text = { Text("مستحقة لي (أقرضت)") },
                        modifier = Modifier.testTag("debts_tab_lent")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("مستحقة عليّ (اقترضت)") },
                        modifier = Modifier.testTag("debts_tab_borrowed")
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp)
                ) {
                    // Summary banner for current tab
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = softBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    text = if (direction == "LENT") "إجمالي الأموال المستحقة لي:" else "إجمالي الأموال المستحقة عليّ:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accent
                                )
                                Spacer(Modifier.height(4.dp))
                                if (openTotalsByCurrency.isEmpty()) {
                                    Text(
                                        text = "لا توجد مبالغ متبقية",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = accent
                                    )
                                } else {
                                    Text(
                                        text = openTotalsByCurrency.entries.joinToString("  •  ") {
                                            CurrencyEngine.formatAmount(it.value, it.key)
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accent
                                    )
                                }
                            }
                        }
                    }

                    // Search
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("ابحث باسم الشخص أو الهاتف أو الملاحظة...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = stringResource(R.string.cd_search)) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "مسح")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("debts_search_input")
                        )
                    }

                    if (filteredDebts.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.AccountBalanceWallet,
                                title = if (direction == "LENT") "لا توجد ديون مستحقة لك" else "لا توجد ديون مستحقة عليك",
                                subtitle = "أضف شخصاً جديداً وسجل المبلغ وتاريخ الاستحقاق والمرفقات إن وجدت.",
                                actionLabel = "إضافة دين",
                                onAction = {
                                    editingDebt = null
                                    showEditor = true
                                }
                            )
                        }
                    } else {
                        items(filteredDebts, key = { it.id }) { debt ->
                            val person = personMap[debt.personId]
                            val debtPayments = paymentsByDebt[debt.id].orEmpty()
                            val isOverdue = debt.dueDate != null &&
                                debt.dueDate < System.currentTimeMillis() &&
                                debt.status != "SETTLED"

                            DebtCard(
                                debt = debt,
                                person = person,
                                paymentsCount = debtPayments.size,
                                isOverdue = isOverdue,
                                accent = accent,
                                onPayClick = { debtToPay = debt },
                                onHistoryClick = { selectedDebtHistory = debt },
                                onEditClick = {
                                    editingDebt = debt
                                    showEditor = true
                                },
                                onDeleteClick = { deletingDebt = debt },
                                onPreviewAttachment = { path -> previewImagePath = path }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        DebtEditorDialog(
            existing = editingDebt,
            person = editingDebt?.let { personMap[it.personId] },
            direction = direction,
            currencies = currencies,
            existingPersons = persons,
            onDismiss = { showEditor = false },
            onSave = { name, phone, amt, cur, date, dueDate, notes, uri, keepExisting ->
                viewModel.saveDebt(
                    context = context,
                    existing = editingDebt,
                    personName = name,
                    phone = phone,
                    direction = direction,
                    amountRaw = amt,
                    currencyCode = cur,
                    date = date,
                    dueDate = dueDate,
                    notes = notes,
                    pickedImageUri = uri,
                    keepExistingAttachment = keepExisting
                )
                showEditor = false
            }
        )
    }

    debtToPay?.let { debt ->
        PayDebtDialog(
            debt = debt,
            personName = personMap[debt.personId]?.name ?: "شخص",
            onDismiss = { debtToPay = null },
            onConfirm = { amt, notes ->
                viewModel.recordPayment(debt.id, amt, notes)
                debtToPay = null
            }
        )
    }

    selectedDebtHistory?.let { debt ->
        DebtHistoryDialog(
            debt = debt,
            person = personMap[debt.personId],
            payments = paymentsByDebt[debt.id].orEmpty(),
            onDeletePayment = { viewModel.deletePayment(it) },
            onDismiss = { selectedDebtHistory = null }
        )
    }

    deletingDebt?.let { debt ->
        ConfirmDeleteDialog(
            title = "حذف سجل الدين",
            message = "سيتم حذف هذا الدين وكافة دفعات السداد المرتبطة به (${CurrencyEngine.formatAmount(debt.principalAmount, debt.currencyCode)}).",
            onConfirm = {
                viewModel.deleteDebt(debt)
                deletingDebt = null
            },
            onDismiss = { deletingDebt = null }
        )
    }

    previewImagePath?.let { path ->
        AlertDialog(
            onDismissRequest = { previewImagePath = null },
            title = { Text("مرفق الدين") },
            text = {
                AsyncImage(
                    model = File(path),
                    contentDescription = stringResource(R.string.cd_receipt_image),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            },
            confirmButton = {
                TextButton(onClick = { previewImagePath = null }) { Text("إغلاق") }
            }
        )
    }
}

@Composable
private fun DebtCard(
    debt: DebtEntity,
    person: PersonEntity?,
    paymentsCount: Int,
    isOverdue: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    onPayClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onPreviewAttachment: (String) -> Unit
) {
    val fin = SmartDaftarColors.financial
    val paid = debt.principalAmount.subtract(debt.remainingAmount).coerceAtLeast(BigDecimal.ZERO)
    val progress = if (debt.principalAmount > BigDecimal.ZERO) {
        (paid.toFloat() / debt.principalAmount.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val statusLabel = when {
        debt.status == "SETTLED" -> "مسدد بالكامل"
        isOverdue -> "متأخر عن السداد"
        debt.status == "PARTIAL" -> "سداد جزئي"
        else -> "مفتوح"
    }
    val statusColor = when {
        debt.status == "SETTLED" -> fin.income
        isOverdue -> fin.expense
        else -> accent
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (isOverdue) Icons.Default.WarningAmber else Icons.Default.Person,
                        contentDescription = null,
                        tint = if (isOverdue) fin.expense else accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = person?.name ?: "شخص",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!person?.phone.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(4.dp))
                                Text(person!!.phone!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("المتبقي", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        CurrencyEngine.formatAmount(debt.remainingAmount, debt.currencyCode),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = statusColor
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("المبلغ الأصلي", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        CurrencyEngine.formatAmount(debt.principalAmount, debt.currencyCode),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = if (debt.status == "SETTLED") fin.income else accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            Spacer(Modifier.height(8.dp))
            Text(
                text = "التاريخ: ${CurrencyEngine.formatDateArabic(debt.date)}" +
                    (debt.dueDate?.let { " • الاستحقاق: ${CurrencyEngine.formatDateArabic(it)}" } ?: ""),
                style = MaterialTheme.typography.labelSmall,
                color = if (isOverdue) fin.expense else MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!debt.notes.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = debt.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!debt.attachmentPath.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onPreviewAttachment(debt.attachmentPath) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("عرض المرفق / المستند", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onHistoryClick) {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("السجل ($paymentsCount)")
                    }
                    IconButton(onClick = onEditClick) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.cd_edit), modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDeleteClick) {
                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.cd_delete), tint = fin.expense, modifier = Modifier.size(18.dp))
                    }
                }

                if (debt.status != "SETTLED") {
                    Button(
                        onClick = onPayClick,
                        modifier = Modifier.testTag("pay_debt_button")
                    ) {
                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("سداد")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DebtEditorDialog(
    existing: DebtEntity?,
    person: PersonEntity?,
    direction: String,
    currencies: List<CurrencyEntity>,
    existingPersons: List<PersonEntity>,
    onDismiss: () -> Unit,
    onSave: (String, String?, String, String, Long, Long?, String?, Uri?, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(person?.name.orEmpty()) }
    var phone by remember { mutableStateOf(person?.phone.orEmpty()) }
    var amount by remember { mutableStateOf(existing?.principalAmount?.stripTrailingZeros()?.toPlainString().orEmpty()) }
    var currency by remember {
        mutableStateOf(existing?.currencyCode ?: currencies.firstOrNull { it.isBase }?.code ?: "YER")
    }
    var date by remember { mutableLongStateOf(existing?.date ?: System.currentTimeMillis()) }
    var dueDate by remember { mutableStateOf(existing?.dueDate) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var keepExistingAttachment by remember { mutableStateOf(!existing?.attachmentPath.isNullOrBlank()) }
    var showDatePickerFor by remember { mutableStateOf<String?>(null) } // "date" or "due"

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            keepExistingAttachment = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    existing != null -> "تعديل الدين"
                    direction == "LENT" -> "إضافة دين (أقرضت)"
                    else -> "إضافة دين (اقترضت)"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existing == null) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم الشخص") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("debt_person_input")
                    )
                    if (existingPersons.isNotEmpty() && name.isBlank()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            existingPersons.take(4).forEach { p ->
                                FilterChip(selected = false, onClick = {
                                    name = p.name
                                    phone = p.phone.orEmpty()
                                }, label = { Text(p.name) })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("رقم الهاتف (اختياري)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("المبلغ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("debt_amount_input")
                )

                if (existing == null) {
                    Text("العملة:", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        currencies.forEach { cur ->
                            FilterChip(
                                selected = currency == cur.code,
                                onClick = { currency = cur.code },
                                label = { Text(cur.code) }
                            )
                        }
                    }
                }

                OutlinedButton(onClick = { showDatePickerFor = "date" }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تاريخ الدين: ${CurrencyEngine.formatDateArabic(date)}")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { showDatePickerFor = "due" },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(dueDate?.let { "الاستحقاق: ${CurrencyEngine.formatDateArabic(it)}" } ?: "تحديد موعد الاستحقاق")
                    }
                    if (dueDate != null) {
                        IconButton(onClick = { dueDate = null }) {
                            Icon(Icons.Default.Close, contentDescription = "مسح موعد الاستحقاق")
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات (اختياري)") },
                    modifier = Modifier.fillMaxWidth()
                )

                // Zero-permission Android Photo Picker attachment
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth().testTag("attach_receipt_button")
                ) {
                    Icon(Icons.Default.AttachFile, contentDescription = stringResource(R.string.cd_attach_photo), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            pickedUri != null -> "تم اختيار صورة مرفقة ✓"
                            keepExistingAttachment -> "تغيير المرفق الحالي"
                            else -> "إرفاق صورة سند أو مستند"
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(name, phone.ifBlank { null }, amount, currency, date, dueDate, notes.ifBlank { null }, pickedUri, keepExistingAttachment)
                },
                modifier = Modifier.testTag("debt_save_button")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )

    if (showDatePickerFor != null) {
        AppDatePickerDialog(
            initialMillis = if (showDatePickerFor == "due") dueDate else date,
            onDateSelected = { selected ->
                if (showDatePickerFor == "due") dueDate = selected else date = selected
            },
            onDismiss = { showDatePickerFor = null }
        )
    }
}

@Composable
private fun PayDebtDialog(
    debt: DebtEntity,
    personName: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String?) -> Unit
) {
    var amount by remember { mutableStateOf(debt.remainingAmount.stripTrailingZeros().toPlainString()) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تسجيل سداد — $personName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "المبلغ المتبقي: ${CurrencyEngine.formatAmount(debt.remainingAmount, debt.currencyCode)}",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = false,
                        onClick = { amount = debt.remainingAmount.stripTrailingZeros().toPlainString() },
                        label = { Text("سداد كامل") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            amount = debt.remainingAmount.divide(BigDecimal(2)).stripTrailingZeros().toPlainString()
                        },
                        label = { Text("نصف المبلغ") }
                    )
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("مبلغ السداد (${debt.currencyCode})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("payment_amount_input")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات السداد (اختياري)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(amount, notes.ifBlank { null }) },
                modifier = Modifier.testTag("confirm_payment_button")
            ) {
                Text("تأكيد السداد")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun DebtHistoryDialog(
    debt: DebtEntity,
    person: PersonEntity?,
    payments: List<DebtPaymentEntity>,
    onDeletePayment: (DebtPaymentEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val fin = SmartDaftarColors.financial
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("سجل الدفعات — ${person?.name ?: "شخص"}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("الأصل: ${CurrencyEngine.formatAmount(debt.principalAmount, debt.currencyCode)}")
                Text("المتبقي: ${CurrencyEngine.formatAmount(debt.remainingAmount, debt.currencyCode)}", fontWeight = FontWeight.Bold)
                HorizontalDivider()
                if (payments.isEmpty()) {
                    Text("لا توجد دفعات سداد مسجلة لهذا الدين بعد.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    payments.forEach { p ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        CurrencyEngine.formatAmount(p.amount, debt.currencyCode),
                                        fontWeight = FontWeight.Bold,
                                        color = fin.income
                                    )
                                    Text(
                                        CurrencyEngine.formatDateTimeArabic(p.paymentDate),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    if (!p.notes.isNullOrBlank()) {
                                        Text(p.notes, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                IconButton(onClick = { onDeletePayment(p) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "تراجع عن الدفعة", tint = fin.expense)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}
