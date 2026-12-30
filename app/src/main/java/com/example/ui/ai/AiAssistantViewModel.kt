package com.example.ui.ai

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AiParsedCommand
import com.example.data.repository.AiRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "AiAssistantViewModel"

data class AiChatMessage(
    val id: Long,
    val text: String,
    val isUser: Boolean,
    val isError: Boolean = false
)

class AiAssistantViewModel(
    private val aiRepository: AiRepository
) : ViewModel() {

    private var nextId = 1L

    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _pendingCommand = MutableStateFlow<AiParsedCommand?>(null)
    val pendingCommand: StateFlow<AiParsedCommand?> = _pendingCommand.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun sendUserMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isBlank() || _isLoading.value) return

        appendMessage(text, isUser = true)
        _pendingCommand.value = null
        _isLoading.value = true

        viewModelScope.launch {
            try {
                val parsed = aiRepository.analyzeCommand(text)
                if (parsed.isRecordAction && parsed.amount != null) {
                    _pendingCommand.value = parsed
                    if (parsed.replyMessage.isNotBlank()) {
                        appendMessage(parsed.replyMessage, isUser = false)
                    }
                } else if (parsed.isRecordAction && parsed.amount == null) {
                    appendMessage(
                        parsed.replyMessage.ifBlank { "لم أتمكن من تحديد المبلغ بدقة. يرجى ذكر المبلغ والعملة بوضوح." },
                        isUser = false
                    )
                } else {
                    appendMessage(
                        parsed.replyMessage.ifBlank { "لا توجد بيانات كافية للإجابة على هذا السؤال." },
                        isUser = false
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI analysis timed out", e)
                appendMessage(
                    "انتهت مهلة الاتصال بالمساعد الذكي. يرجى التحقق من اتصال الإنترنت والمحاولة مرة أخرى.",
                    isUser = false,
                    isError = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI analysis failed", e)
                appendMessage(
                    "تعذر تحليل الأمر عبر المساعد الذكي (${e.localizedMessage ?: "خطأ في الاتصال"}). يمكنك التسجيل يدوياً دون إنترنت.",
                    isUser = false,
                    isError = true
                )
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun confirmPendingCommand() {
        val cmd = _pendingCommand.value ?: return
        _pendingCommand.value = null
        viewModelScope.launch {
            aiRepository.executeConfirmedCommand(cmd)
                .onSuccess { msg -> appendMessage("✓ $msg", isUser = false) }
                .onFailure { err ->
                    appendMessage(
                        "تعذر حفظ العملية: ${err.message ?: "خطأ غير متوقع"}",
                        isUser = false,
                        isError = true
                    )
                }
        }
    }

    fun cancelPendingCommand() {
        _pendingCommand.value = null
        appendMessage("تم إلغاء العملية ولم يتم حفظ أي شيء.", isUser = false)
    }

    fun clearConversation() {
        _messages.value = emptyList()
        _pendingCommand.value = null
    }

    private fun appendMessage(text: String, isUser: Boolean, isError: Boolean = false) {
        val id = nextId++
        _messages.value = _messages.value + AiChatMessage(id, text, isUser, isError)
    }
}
