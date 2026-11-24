package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.AppLanguage
import com.example.ui.DashboardMetrics
import com.example.ui.PosMainState
import com.example.util.FormatUtils
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "AiAssistantVM"

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

data class AiChatEntry(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val hasAttachment: Boolean = false
)

class AiAssistantViewModel : ViewModel() {

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(
                    "You are ElectroPOS Smart Shop Advisor for an electronics, mobile phones, " +
                        "and motorcycles retail & installment store. Provide concise, practical, " +
                        "bullet-pointed business advice, WhatsApp recovery drafts, or product/bill analysis. " +
                        "If the user prefers Urdu or writes in Urdu, respond in clear natural Urdu. " +
                        "Never invent financial numbers not present in the provided shop snapshot."
                )
            }
        )
    }

    private val _uiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val uiState: StateFlow<AiUiState> = _uiState.asStateFlow()

    private val _messages = MutableStateFlow<List<AiChatEntry>>(emptyList())
    val messages: StateFlow<List<AiChatEntry>> = _messages.asStateFlow()

    fun clearConversation() {
        _messages.value = emptyList()
        _uiState.value = AiUiState.Idle
    }

    fun analyzePrompt(
        prompt: String,
        state: PosMainState,
        metrics: DashboardMetrics,
        imageBitmap: Bitmap? = null,
        isFirebaseConfigured: Boolean = true
    ) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty() && imageBitmap == null) return

        val effectivePrompt = trimmed.ifBlank { "Analyze this product or bill image for my electronics shop." }
        _messages.value = _messages.value + AiChatEntry(
            isUser = true,
            text = effectivePrompt,
            hasAttachment = imageBitmap != null
        )

        if (!isFirebaseConfigured) {
            val msg = if (state.settings.language == AppLanguage.URDU) {
                "اس APK بلڈ میں Firebase کنفیگریشن موجود نہیں۔ Gemini AI چلانے کے لیے GitHub Secret GOOGLE_SERVICES_JSON شامل کریں۔"
            } else {
                "Firebase is not configured in this APK build. Add GOOGLE_SERVICES_JSON in GitHub Secrets and rebuild to use Gemini AI."
            }
            _uiState.value = AiUiState.Error(msg)
            return
        }

        val shopContext = buildShopSnapshot(state, metrics)
        val langHint = if (state.settings.language == AppLanguage.URDU) {
            "Respond in clear, polite Urdu (اردو)."
        } else {
            "Respond clearly and concisely in English (or match the user's language)."
        }

        viewModelScope.launch {
            _uiState.value = AiUiState.Loading
            val accumulated = StringBuilder()
            try {
                withTimeout(60_000L) {
                    val inputContent = content {
                        if (imageBitmap != null) {
                            image(imageBitmap)
                        }
                        text("$langHint\n\nShop Snapshot:\n$shopContext\n\nOwner Request:\n$effectivePrompt")
                    }
                    model.generateContentStream(inputContent).collect { chunk ->
                        val part = chunk.text.orEmpty()
                        if (part.isNotEmpty()) {
                            accumulated.append(part)
                            _uiState.value = AiUiState.Streaming(accumulated.toString())
                        }
                    }
                }
                val finalReply = accumulated.toString().trim()
                if (finalReply.isNotEmpty()) {
                    _messages.value = _messages.value + AiChatEntry(isUser = false, text = finalReply)
                    _uiState.value = AiUiState.Success(finalReply)
                } else {
                    _uiState.value = AiUiState.Error("Gemini returned an empty response. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini request timed out", e)
                _uiState.value = AiUiState.Error("Request timed out after 60 seconds. Please check internet connection and retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI Logic inference failed", e)
                _uiState.value = AiUiState.Error(
                    e.localizedMessage ?: "Failed to connect to Gemini AI."
                )
            }
        }
    }

    private fun buildShopSnapshot(state: PosMainState, metrics: DashboardMetrics): String {
        val cur = state.settings.currencySymbol
        val lowStock = state.products
            .filter { it.stockQty <= it.minStockAlert }
            .take(8)
            .joinToString("; ") { "${it.name} (${it.stockQty} left, min ${it.minStockAlert})" }
            .ifBlank { "None" }

        val overduePreview = state.contracts
            .filter { it.currentOutstanding > 0 && it.status != com.example.data.local.ContractStatus.COMPLETED }
            .take(5)
            .joinToString("; ") {
                "${it.customerName}: ${it.productName}, remaining ${FormatUtils.formatCurrency(it.currentOutstanding, cur)}"
            }
            .ifBlank { "None" }

        return buildString {
            appendLine("Business: ${state.settings.businessName}")
            appendLine("Period (${state.dashboardPeriod.label}): Net Profit=${FormatUtils.formatCurrency(metrics.periodNetProfit, cur)}, Expenses=${FormatUtils.formatCurrency(metrics.periodExpenses, cur)}, Purchases=${FormatUtils.formatCurrency(metrics.periodPurchases, cur)}")
            appendLine("Today's Sales: ${FormatUtils.formatCurrency(metrics.todayTotalSales, cur)} (Cash=${FormatUtils.formatCurrency(metrics.todayCashSales, cur)}, Installments=${FormatUtils.formatCurrency(metrics.todayInstallmentSales, cur)})")
            appendLine("Cash Balance: ${FormatUtils.formatCurrency(metrics.availableCashBalance, cur)}")
            appendLine("Receivables: ${FormatUtils.formatCurrency(metrics.totalCustomerReceivables, cur)} | Supplier Payables: ${FormatUtils.formatCurrency(metrics.totalSupplierPayables, cur)}")
            appendLine("Pending Installments: ${metrics.pendingInstallmentsCount} (${FormatUtils.formatCurrency(metrics.pendingInstallmentsAmount, cur)}) | Overdue: ${metrics.overdueInstallmentsCount} (${FormatUtils.formatCurrency(metrics.overdueInstallmentsAmount, cur)})")
            appendLine("Total Products: ${metrics.totalProducts}, Units on hand: ${metrics.totalStockQty}")
            appendLine("Low Stock Items: $lowStock")
            appendLine("Active Installment Accounts Sample: $overduePreview")
        }
    }
}

suspend fun loadScaledBitmapUnderLimit(context: Context, uri: Uri, maxDim: Int = 1024): Bitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val src = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
            val w = raw.width
            val h = raw.height
            if (w <= maxDim && h <= maxDim) {
                raw
            } else {
                val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
                Bitmap.createScaledBitmap(raw, (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), true)
            }
        }.getOrNull()
    }
