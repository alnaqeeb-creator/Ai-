package com.example.ui.ai

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.currency.CurrencyEngine
import com.example.data.model.AiParsedCommand
import com.example.ui.theme.SmartDaftarColors
import kotlinx.coroutines.launch

@Composable
fun AiAssistantScreen(viewModel: AiAssistantViewModel) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val pending by viewModel.pendingCommand.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val quickPrompts = listOf(
        "صرفت اليوم 3000 ريال على الطعام",
        "أقرضت أحمد 20 ألف ريال",
        "استلمت راتبي 150 ألف ريال",
        "كم صرفت هذا الأسبوع؟",
        "كم إجمالي ديوني؟",
        "قارن مصاريف هذا الشهر بالشهر الماضي"
    )

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                inputText = spoken
                viewModel.sendUserMessage(spoken)
                inputText = ""
            }
        }
    }

    LaunchedEffect(messages.size, pending) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "المساعد المالي الذكي",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "يفهم العربية كتابةً وصوتاً ويحلل بياناتك الحقيقية",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (messages.isNotEmpty()) {
                        IconButton(onClick = { viewModel.clearConversation() }) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "مسح المحادثة")
                        }
                    }
                }

                // Chat area or Welcome screen
                if (messages.isEmpty()) {
                    AiWelcomeView(
                        quickPrompts = quickPrompts,
                        onPickPrompt = { viewModel.sendUserMessage(it) },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            ChatBubble(msg = msg)
                        }
                    }
                }

                // Confirmation Card before saving any DB record
                AnimatedVisibility(visible = pending != null) {
                    pending?.let { cmd ->
                        ConfirmAiActionCard(
                            command = cmd,
                            onConfirm = { viewModel.confirmPendingCommand() },
                            onCancel = { viewModel.cancelPendingCommand() },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }

                if (isLoading) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                // Quick chips row when chat is active
                if (messages.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickPrompts.take(4).forEach { prompt ->
                            SuggestionChip(
                                onClick = { viewModel.sendUserMessage(prompt) },
                                label = { Text(prompt, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                // Input Bar with Arabic Voice Input
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-YE")
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "تحدث بأمرك المالي الآن...")
                                }
                                try {
                                    voiceLauncher.launch(intent)
                                } catch (_: ActivityNotFoundException) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("الإدخال الصوتي غير متوفر على هذا الجهاز. يمكنك الكتابة مباشرة.")
                                    }
                                }
                            },
                            modifier = Modifier.testTag("ai_voice_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = stringResource(R.string.cd_voice_input),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("اكتب عمليتك أو سؤالك المالي...") },
                            shape = RoundedCornerShape(24.dp),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_text_input")
                        )

                        FilledIconButton(
                            onClick = {
                                if (inputText.isNotBlank()) {
                                    viewModel.sendUserMessage(inputText)
                                    inputText = ""
                                }
                            },
                            enabled = inputText.isNotBlank() && !isLoading,
                            modifier = Modifier.testTag("ai_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.cd_send_message)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiWelcomeView(
    quickPrompts: List<String>,
    onPickPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_ai_welcome_1798670829139)
    } else {
        null
    }

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            AsyncImage(
                model = R.drawable.img_ai_welcome_1798670829139,
                contentDescription = stringResource(R.string.cd_ai_emblem),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "كيف أساعدك اليوم في حساباتك؟",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "اكتب أو اضغط على الميكروفون، وسأقوم بتحليل العملية وعرضها لك للموافقة قبل الحفظ.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
        }

        items(quickPrompts) { prompt ->
            Surface(
                onClick = { onPickPrompt(prompt) },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun ChatBubble(msg: AiChatMessage) {
    val fin = SmartDaftarColors.financial
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (msg.isUser) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Surface(
            color = when {
                msg.isError -> fin.expenseContainer
                msg.isUser -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.surface
            },
            tonalElevation = if (msg.isUser || msg.isError) 0.dp else 1.dp,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomEnd = if (msg.isUser) 18.dp else 4.dp,
                bottomStart = if (msg.isUser) 4.dp else 18.dp
            ),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Text(
                text = msg.text,
                style = MaterialTheme.typography.bodyMedium,
                color = when {
                    msg.isError -> fin.expense
                    msg.isUser -> MaterialTheme.colorScheme.onPrimary
                    else -> MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

@Composable
private fun ConfirmAiActionCard(
    command: AiParsedCommand,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fin = SmartDaftarColors.financial
    val typeLabel = when (command.intent) {
        "RECORD_EXPENSE" -> "مصروف شخصي"
        "RECORD_INCOME" -> "إيراد شخصي"
        "RECORD_DEBT_LENT" -> "دين مستحق لي (إقراض)"
        "RECORD_DEBT_BORROWED" -> "دين مستحق عليّ (اقتراض)"
        "RECORD_DEBT_PAYMENT" -> "سداد دين لشخص"
        "RECORD_DEBT_COLLECTED" -> "تحصيل دين من شخص"
        else -> "عملية مالية"
    }
    val accent = when (command.intent) {
        "RECORD_EXPENSE" -> fin.expense
        "RECORD_INCOME", "RECORD_DEBT_COLLECTED" -> fin.income
        "RECORD_DEBT_LENT" -> fin.lent
        else -> fin.borrowed
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "معاينة العملية قبل الحفظ",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text("النوع: $typeLabel", fontWeight = FontWeight.SemiBold, color = accent)
            command.amount?.let { amt ->
                Text(
                    "المبلغ: ${CurrencyEngine.formatAmount(amt, command.currencyCode)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            command.categoryNameAr?.let { Text("التصنيف: $it", style = MaterialTheme.typography.bodySmall) }
            command.personName?.let { Text("الشخص: $it", style = MaterialTheme.typography.bodySmall) }
            if (command.description.isNotBlank()) {
                Text("الوصف: ${command.description}", style = MaterialTheme.typography.bodySmall)
            }
            val dateLabel = when (command.dateOffsetDays) {
                0 -> "اليوم"
                -1 -> "أمس"
                else -> CurrencyEngine.formatDateArabic(
                    System.currentTimeMillis() + (command.dateOffsetDays * 24L * 60L * 60L * 1000L)
                )
            }
            Text("التاريخ: $dateLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f).testTag("ai_confirm_save_button")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("موافقة وحفظ")
                }
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f).testTag("ai_cancel_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("إلغاء")
                }
            }
        }
    }
}
