package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.AiAssistantViewModel
import com.example.ai.AiUiState
import com.example.ai.loadScaledBitmapUnderLimit
import com.example.data.preferences.AppLanguage
import com.example.ui.DashboardMetrics
import com.example.ui.PosMainState
import com.example.ui.components.EmptyStateBanner
import com.example.ui.i18n.LocalAppStrings
import kotlinx.coroutines.launch

@Composable
fun AiAssistantScreen(
    state: PosMainState,
    metrics: DashboardMetrics,
    isFirebaseConfigured: Boolean = true,
    aiViewModel: AiAssistantViewModel = viewModel()
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by aiViewModel.uiState.collectAsStateWithLifecycle()
    val messages by aiViewModel.messages.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    var inputPrompt by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                attachedBitmap = loadScaledBitmapUnderLimit(context, uri)
            }
        }
    }

    LaunchedEffect(messages.size, uiState) {
        val targetIndex = (messages.size - 1).coerceAtLeast(0)
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    val isBusy = uiState is AiUiState.Loading || uiState is AiUiState.Streaming

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Quick Action Prompt Chips
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                AssistChip(
                    onClick = {
                        val p = if (state.settings.language == AppLanguage.URDU) {
                            "میری دکان کی آج کی فروخت، منافع، اخراجات اور کیش فلو کا مختصر تجزیہ کریں اور بہتری کے 3 مشورے دیں۔"
                        } else {
                            "Analyze my shop's sales, net profit, expenses, and cash flow from the snapshot and give 3 actionable tips."
                        }
                        aiViewModel.analyzePrompt(p, state, metrics, isFirebaseConfigured = isFirebaseConfigured)
                    },
                    enabled = !isBusy,
                    leadingIcon = { Icon(Icons.Filled.Analytics, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text(s.aiQuickInsights) },
                    modifier = Modifier.height(48.dp).testTag("ai_quick_insights_chip")
                )
            }
            item {
                AssistChip(
                    onClick = {
                        val p = if (state.settings.language == AppLanguage.URDU) {
                            "تاخیر شدہ اقساط والے کسٹمرز کے لیے واٹس ایپ پر بھیجنے کے لیے 2 مہذب اور پیشہ ورانہ یاددہانی پیغامات لکھیں۔"
                        } else {
                            "Write 2 polite, professional WhatsApp installment payment reminder messages based on our active overdue accounts."
                        }
                        aiViewModel.analyzePrompt(p, state, metrics, isFirebaseConfigured = isFirebaseConfigured)
                    },
                    enabled = !isBusy,
                    leadingIcon = { Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text(s.aiQuickRecovery) },
                    modifier = Modifier.height(48.dp).testTag("ai_quick_recovery_chip")
                )
            }
            item {
                AssistChip(
                    onClick = {
                        val p = if (state.settings.language == AppLanguage.URDU) {
                            "کم اسٹاک آئٹمز اور سپلائر واجبات کو دیکھتے ہوئے بتائیں کہ کون سا اسٹاک پہلے منگوانا چاہیے۔"
                        } else {
                            "Review our low stock items and supplier payables and suggest reorder priorities."
                        }
                        aiViewModel.analyzePrompt(p, state, metrics, isFirebaseConfigured = isFirebaseConfigured)
                    },
                    enabled = !isBusy,
                    leadingIcon = { Icon(Icons.Filled.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text(s.aiQuickStock) },
                    modifier = Modifier.height(48.dp).testTag("ai_quick_stock_chip")
                )
            }
            if (messages.isNotEmpty()) {
                item {
                    AssistChip(
                        onClick = { aiViewModel.clearConversation() },
                        enabled = !isBusy,
                        leadingIcon = { Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text(s.aiClearChat) },
                        modifier = Modifier.height(48.dp).testTag("ai_clear_chat_chip")
                    )
                }
            }
        }

        // Chat / Response List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty() && uiState is AiUiState.Idle) {
                item {
                    EmptyStateBanner(
                        icon = Icons.Filled.Calculate,
                        title = s.aiAssistantEmptyTitle,
                        description = s.aiAssistantEmptyDesc
                    )
                }
            }

            items(messages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (msg.isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = if (msg.isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.widthIn(max = 520.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (msg.hasAttachment) {
                                Text(
                                    text = s.aiPhotoAttached,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (msg.isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!msg.isUser) {
                                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                    TextButton(
                                        onClick = {
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, msg.text)
                                            }
                                            context.startActivity(Intent.createChooser(sendIntent, s.aiShareReply))
                                        }
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = s.aiShareReply, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.aiShareReply)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            when (val current = uiState) {
                is AiUiState.Loading -> {
                    item {
                        ElevatedCard(shape = RoundedCornerShape(16.dp)) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text(s.aiThinking, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                is AiUiState.Streaming -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.widthIn(max = 520.dp)
                        ) {
                            Text(
                                text = current.text,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
                is AiUiState.Error -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text(
                                    text = current.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
                else -> {}
            }
        }

        // Composer Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = attachedBitmap != null,
                        onClick = {
                            if (attachedBitmap != null) {
                                attachedBitmap = null
                            } else {
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        },
                        leadingIcon = { Icon(Icons.Filled.AddAPhoto, contentDescription = s.aiAttachPhoto, modifier = Modifier.size(18.dp)) },
                        label = { Text(if (attachedBitmap != null) s.aiPhotoAttached else s.aiAttachPhoto) },
                        modifier = Modifier.height(48.dp).testTag("ai_attach_photo_chip")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = inputPrompt,
                        onValueChange = { inputPrompt = it },
                        placeholder = { Text(s.aiAskHint) },
                        modifier = Modifier.weight(1f).testTag("ai_prompt_input"),
                        maxLines = 3
                    )
                    FilledIconButton(
                        onClick = {
                            val bmp = attachedBitmap
                            val textToSend = inputPrompt
                            inputPrompt = ""
                            attachedBitmap = null
                            aiViewModel.analyzePrompt(
                                prompt = textToSend,
                                state = state,
                                metrics = metrics,
                                imageBitmap = bmp,
                                isFirebaseConfigured = isFirebaseConfigured
                            )
                        },
                        enabled = !isBusy && (inputPrompt.isNotBlank() || attachedBitmap != null),
                        modifier = Modifier.size(48.dp).testTag("ai_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = s.aiSend)
                    }
                }
            }
            }
        }
    }
}
