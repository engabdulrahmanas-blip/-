package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.data.repository.AiAdviceUiState
import com.example.domain.model.ChatMessage
import com.example.domain.model.PurchaseActionPayload
import com.example.ui.components.IconBadge
import com.example.ui.components.MeezaniCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SelectablePillChip
import com.example.ui.components.StatusPill
import com.example.ui.components.ToneColor
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.MeezaniUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(
    uiState: MeezaniUiState,
    onSendQuery: (String) -> Unit,
    onClearChat: () -> Unit,
    onAddToPlans: (PurchaseActionPayload) -> Unit,
    onBuyNow: (PurchaseActionPayload) -> Unit,
    onRequestAiAdvice: () -> Unit = {}
) {
    var inputText by remember { mutableStateOf("") }
    val aiEnabled = uiState.financeState.settings.aiEnabled
    val sem = LocalSemanticColors.current
    val listState = rememberLazyListState()

    val quickPrompts = if (aiEnabled) {
        listOf(
            "حلل وضعي المالي وقل لي أين أتحسن",
            "ما هي مصاريفي المتكررة؟",
            "هل أحوّل جزءاً من الليرة للدولار؟",
            "هل أشتري المكيف بـ 400 دولار؟"
        )
    } else {
        listOf(
            "حلل وضعي المالي",
            "ما هي مصاريفي المتكررة؟",
            "اقترح ميزانيات لي",
            "هل أحوّل جزءاً من الليرة للدولار؟",
            "كم صرفت على الطعام؟",
            "كم تكفيني أموالي؟",
            "توقع نهاية الشهر",
            "بدي اشتري مكيف 400 دولار"
        )
    }

    LaunchedEffect(uiState.chatMessages.size, uiState.chatMessages.lastOrNull()?.aiText) {
        if (uiState.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.chatMessages.lastIndex + 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(top = 10.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeaderRow(
                    title = "المساعد المالي",
                    icon = Icons.Outlined.AutoAwesome,
                    actionLabel = if (uiState.chatMessages.isNotEmpty()) "مسح المحادثة" else null,
                    actionTestTag = "assistant_clear_button",
                    onActionClick = if (uiState.chatMessages.isNotEmpty()) onClearChat else null
                )
                Spacer(modifier = Modifier.height(10.dp))
                MeezaniCard(
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary,
                                                MaterialTheme.colorScheme.secondary
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Psychology,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Text("مستشارك المالي", style = MaterialTheme.typography.titleSmall)
                        }
                        StatusPill(
                            text = if (aiEnabled) "تحليل ذكي متصل" else "محلي دون اتصال",
                            color = if (aiEnabled) MaterialTheme.colorScheme.primary else sem.muted,
                            icon = if (aiEnabled) Icons.Outlined.AutoAwesome else Icons.Rounded.Shield
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (aiEnabled) {
                            "اسألني قبل أي شراء أو اطلب تحليلاً لميزانياتك وتعرضك للعملات؛ أستعين بأرقامك المسجلة والذكاء الاصطناعي مع بقاء التحليل المحلي متاحاً دائماً."
                        } else {
                            "اسألني قبل أي شراء مثل «مكيف 400 دولار» أو «كم تكفيني أموالي؟». أعمل محلياً دون إنترنت على أرقامك المسجلة."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
                }
            }

            item {
                GeminiExpenseAdviceCard(
                    storedExpenseCount = uiState.storedExpenseCount,
                    adviceState = uiState.aiAdviceState,
                    aiEnabled = aiEnabled,
                    onRequestAiAdvice = onRequestAiAdvice
                )
            }

            items(uiState.chatMessages, key = { it.id }) { msg ->
                ChatMessageItem(
                    msg = msg,
                    onAddToPlans = onAddToPlans,
                    onBuyNow = onBuyNow
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "أسئلة مقترحة:",
                        style = MaterialTheme.typography.labelSmall,
                        color = sem.muted
                    )
                    if (uiState.chatMessages.isEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            quickPrompts.forEach { prompt ->
                                SelectablePillChip(
                                    text = prompt,
                                    selected = false,
                                    onClick = { onSendQuery(prompt) }
                                )
                            }
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(quickPrompts) { prompt ->
                                SelectablePillChip(
                                    text = prompt,
                                    selected = false,
                                    onClick = { onSendQuery(prompt) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom floating pill composer bar
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp, top = 4.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, sem.cardBorder),
            tonalElevation = 2.dp,
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("assistant_input"),
                    placeholder = {
                        Text("اكتب سؤالك أو ما تنوي شراءه...", style = MaterialTheme.typography.bodySmall)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank() && !uiState.isAssistantBusy) {
                                val q = inputText
                                inputText = ""
                                onSendQuery(q)
                            }
                        }
                    )
                )
                Button(
                    onClick = {
                        if (inputText.isNotBlank() && !uiState.isAssistantBusy) {
                            val q = inputText
                            inputText = ""
                            onSendQuery(q)
                        }
                    },
                    enabled = !uiState.isAssistantBusy && inputText.isNotBlank(),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .testTag("assistant_send_button"),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "إرسال",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("اسأل", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun GeminiExpenseAdviceCard(
    storedExpenseCount: Int,
    adviceState: AiAdviceUiState,
    aiEnabled: Boolean,
    onRequestAiAdvice: () -> Unit
) {
    val sem = LocalSemanticColors.current
    val isLoading = adviceState is AiAdviceUiState.Loading
    MeezaniCard(
        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconBadge(
                    icon = Icons.Outlined.AutoAwesome,
                    tint = MaterialTheme.colorScheme.secondary,
                    size = 32.dp,
                    iconSize = 18.dp,
                    cornerRadius = 10.dp
                )
                Column {
                    Text(
                        text = "تحليل ونصائح Gemini لمصاريفك",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = sem.muted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "مرتبط بـ $storedExpenseCount مصروفاً في قاعدة البيانات",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.muted
                        )
                    }
                }
            }
            if (adviceState is AiAdviceUiState.Success) {
                StatusPill(
                    text = adviceState.advice.statusLabel,
                    color = sem.good,
                    icon = Icons.Rounded.Lightbulb
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (adviceState) {
            is AiAdviceUiState.Idle -> {
                Text(
                    text = "احصل على تقرير ذكي منظم من Gemini مبني مباشرة على سجل مصاريفك المخزن في قاعدة البيانات والميزانيات الحالية.",
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.muted
                )
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = onRequestAiAdvice,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("assistant_ai_advice_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (aiEnabled) "اطلب نصائح Gemini الآن" else "تفعيل وطلب نصائح Gemini",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            is AiAdviceUiState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.2.dp)
                    Text(
                        text = "جاري قراءة قاعدة البيانات واستشارة Gemini...",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
                }
            }

            is AiAdviceUiState.Success -> {
                val advice = adviceState.advice
                Text(
                    text = advice.summary,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f)
                ) {
                    Text(
                        text = "أكثر فئة استنزافاً: ${advice.topLeakCategory}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (advice.tips.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    advice.tips.forEach { tip ->
                        Text(
                            text = "• $tip",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
                if (advice.budgetRecommendation.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = sem.good.copy(alpha = 0.10f)
                    ) {
                        Text(
                            text = "توصية الميزانية: ${advice.budgetRecommendation}",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.good,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRequestAiAdvice,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("assistant_ai_advice_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تحديث التحليل", style = MaterialTheme.typography.labelMedium)
                }
            }

            is AiAdviceUiState.Error -> {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = sem.warn.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = sem.warn,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = adviceState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.warn
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = onRequestAiAdvice,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("assistant_ai_advice_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("إعادة المحاولة", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ChatMessageItem(
    msg: ChatMessage,
    onAddToPlans: (PurchaseActionPayload) -> Unit,
    onBuyNow: (PurchaseActionPayload) -> Unit
) {
    val sem = LocalSemanticColors.current
    if (msg.isUser) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterStart
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 300.dp),
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp),
                color = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = msg.userText,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
        return
    }

    if (msg.isLoading) {
        MeezaniCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("المحلل يدرس بياناتك…", style = MaterialTheme.typography.bodySmall, color = sem.muted)
            }
        }
        return
    }

    if (!msg.aiText.isNullOrBlank()) {
        val actionPayload = msg.localReply?.actionPayload
        MeezaniCard(borderColor = sem.good.copy(alpha = 0.6f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconBadge(
                    icon = Icons.Outlined.AutoAwesome,
                    tint = sem.good,
                    size = 28.dp,
                    iconSize = 15.dp,
                    cornerRadius = 8.dp
                )
                Text(
                    text = if (msg.isStreaming) "يكتب التحليل..." else "تحليل ذكي من أرقامك",
                    style = MaterialTheme.typography.labelMedium,
                    color = sem.good,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = formatSimpleMarkdown(msg.aiText),
                style = MaterialTheme.typography.bodyMedium
            )
            if (actionPayload != null && !msg.isStreaming) {
                PurchaseActionButtons(actionPayload, onAddToPlans, onBuyNow)
            }
        }
        return
    }

    val local = msg.localReply ?: return
    val accent = ToneColor(local.level)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.65f)),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = local.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            if (local.lines.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                local.lines.forEach { line ->
                    Text(
                        text = "• $line",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
            }
            if (!msg.aiError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = sem.warn.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = sem.warn,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "تعذر المحلل الذكي (${msg.aiError})؛ هذا رد التحليل المحلي.",
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.warn
                        )
                    }
                }
            }
            if (local.suggestions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("اقتراحات", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(4.dp))
                local.suggestions.forEach { sug ->
                    Text(
                        text = "• $sug",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
            }
            local.actionPayload?.let { payload ->
                PurchaseActionButtons(payload, onAddToPlans, onBuyNow)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "نصيحة تقديرية مبنية على بياناتك المسجلة، والقرار لك.",
                style = MaterialTheme.typography.labelSmall,
                color = sem.muted
            )
        }
    }
}

@Composable
private fun PurchaseActionButtons(
    payload: PurchaseActionPayload,
    onAddToPlans: (PurchaseActionPayload) -> Unit,
    onBuyNow: (PurchaseActionPayload) -> Unit
) {
    Spacer(modifier = Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { onAddToPlans(payload) },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("assistant_add_plan_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("أضفها لخطط الشراء", style = MaterialTheme.typography.labelMedium)
        }
        OutlinedButton(
            onClick = { onBuyNow(payload) },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("assistant_buy_now_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("اشتريتها الآن", style = MaterialTheme.typography.labelMedium)
        }
    }
}

private fun formatSimpleMarkdown(raw: String): AnnotatedString {
    return buildAnnotatedString {
        val lines = raw.lines()
        lines.forEachIndexed { idx, line ->
            val cleaned = line.replace(Regex("^#+\\s*"), "")
                .replace(Regex("^\\s*[-•*]\\s+"), "• ")
            var cursor = 0
            val boldRegex = Regex("\\*\\*(.+?)\\*\\*")
            for (m in boldRegex.findAll(cleaned)) {
                if (m.range.first > cursor) {
                    append(cleaned.substring(cursor, m.range.first))
                }
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(m.groupValues[1])
                }
                cursor = m.range.last + 1
            }
            if (cursor < cleaned.length) {
                append(cleaned.substring(cursor))
            }
            if (idx < lines.lastIndex) append("\n")
        }
    }
}
