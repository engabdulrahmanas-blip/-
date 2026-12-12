package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.ui.components.StatusPill
import com.example.ui.components.ToneColor
import com.example.ui.components.ToneContainerColor
import com.example.ui.components.ToneOnContainerColor
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.MeezaniUiState

private data class QuickPromptChip(
    val text: String,
    val icon: ImageVector
)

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
    val coach = uiState.coachSummary

    val quickPrompts = remember(aiEnabled) {
        if (aiEnabled) {
            listOf(
                QuickPromptChip("حلل وضعي المالي وقل لي أين أتحسن", Icons.Rounded.Analytics),
                QuickPromptChip("ما هي مصاريفي المتكررة؟", Icons.Rounded.Repeat),
                QuickPromptChip("هل أحوّل جزءاً من الليرة للدولار؟", Icons.Rounded.CurrencyExchange),
                QuickPromptChip("هل أشتري المكيف بـ 400 دولار؟", Icons.Rounded.ShoppingBag)
            )
        } else {
            listOf(
                QuickPromptChip("حلل وضعي المالي", Icons.Rounded.Analytics),
                QuickPromptChip("ما هي مصاريفي المتكررة؟", Icons.Rounded.Repeat),
                QuickPromptChip("هل أحوّل جزءاً من الليرة للدولار؟", Icons.Rounded.CurrencyExchange),
                QuickPromptChip("بدي اشتري مكيف 400 دولار", Icons.Rounded.ShoppingBag),
                QuickPromptChip("اقترح ميزانيات لي", Icons.Rounded.Lightbulb),
                QuickPromptChip("كم تكفيني أموالي؟", Icons.Rounded.Shield)
            )
        }
    }

    LaunchedEffect(uiState.chatMessages.size, uiState.chatMessages.lastOrNull()?.aiText) {
        if (uiState.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.chatMessages.lastIndex + 3)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Stitch Top Smart AI Insights Card ("رؤى اليوم الذكية")
            item {
                val coachBg = ToneContainerColor(coach.tone)
                val coachFg = ToneOnContainerColor(coach.tone)
                MeezaniCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconBadge(
                                icon = Icons.Rounded.Lightbulb,
                                tint = MaterialTheme.colorScheme.secondary,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                size = 38.dp,
                                iconSize = 20.dp,
                                cornerRadius = 13.dp
                            )
                            Column {
                                Text(
                                    text = "رؤى اليوم الذكية",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "محدّث الآن",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sem.muted
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            StatusPill(
                                text = if (aiEnabled) "متصل" else "محلي",
                                color = if (aiEnabled) MaterialTheme.colorScheme.onPrimaryContainer else sem.muted,
                                containerColor = if (aiEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                icon = if (aiEnabled) Icons.Outlined.AutoAwesome else Icons.Rounded.Shield
                            )
                            if (uiState.chatMessages.isNotEmpty()) {
                                IconButton(
                                    onClick = onClearChat,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("assistant_clear_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteSweep,
                                        contentDescription = "مسح المحادثة",
                                        tint = sem.muted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Live Coach Summary Strip
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = coachBg
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = coach.status,
                                style = MaterialTheme.typography.labelMedium,
                                color = coachFg,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = coach.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = coachFg.copy(alpha = 0.92f)
                            )
                        }
                    }

                    // Top 2 live rule-based insights
                    val topInsights = uiState.insights.take(2)
                    if (topInsights.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            topInsights.forEach { insight ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.background,
                                    border = BorderStroke(1.dp, sem.cardBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                        Text(
                                            text = insight.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Gemini Structured Advice Card
            item {
                GeminiExpenseAdviceCard(
                    storedExpenseCount = uiState.storedExpenseCount,
                    adviceState = uiState.aiAdviceState,
                    aiEnabled = aiEnabled,
                    onRequestAiAdvice = onRequestAiAdvice
                )
            }

            // 3. Quick Question Suggestion Chips ("اسألني بسرعة")
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "اسألني بسرعة",
                        style = MaterialTheme.typography.labelMedium,
                        color = sem.muted,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickPrompts) { chip ->
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onSendQuery(chip.text) },
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, sem.cardBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = chip.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = chip.text,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Chat Thread
            items(uiState.chatMessages, key = { it.id }) { msg ->
                ChatMessageItem(
                    msg = msg,
                    onAddToPlans = onAddToPlans,
                    onBuyNow = onBuyNow
                )
            }
        }

        // 5. Stitch Sticky Bottom Chat Composer (Full-width white footer + circular emerald Send)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = sem.cardBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("assistant_input"),
                        placeholder = {
                            Text(
                                text = "اكتب سؤالك أو ما تنوي شراءه...",
                                style = MaterialTheme.typography.bodySmall,
                                color = sem.muted
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = sem.cardBorder,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background,
                            focusedContainerColor = MaterialTheme.colorScheme.background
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

                    val sendEnabled = !uiState.isAssistantBusy && inputText.isNotBlank()
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(enabled = sendEnabled) {
                                val q = inputText
                                inputText = ""
                                onSendQuery(q)
                            }
                            .testTag("assistant_send_button"),
                        shape = CircleShape,
                        color = if (sendEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "إرسال",
                                tint = if (sendEnabled) MaterialTheme.colorScheme.onPrimary else sem.muted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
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
    MeezaniCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconBadge(
                    icon = Icons.Outlined.AutoAwesome,
                    tint = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    size = 38.dp,
                    iconSize = 19.dp,
                    cornerRadius = 13.dp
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
                            text = "مرتبط بـ $storedExpenseCount مصروفاً مسجلاً",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.muted
                        )
                    }
                }
            }
            if (adviceState is AiAdviceUiState.Success) {
                StatusPill(
                    text = adviceState.advice.statusLabel,
                    color = sem.onGoodContainer,
                    containerColor = sem.goodContainer,
                    icon = Icons.Rounded.Lightbulb
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (adviceState) {
            is AiAdviceUiState.Idle -> {
                Text(
                    text = "احصل على تقرير ذكي منظم من Gemini مبني مباشرة على سجل مصاريفك المخزن والميزانيات الحالية.",
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.muted
                )
                Spacer(modifier = Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = onRequestAiAdvice,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("assistant_ai_advice_button"),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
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
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "أكثر فئة استنزافاً: ${advice.topLeakCategory}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (advice.tips.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    advice.tips.forEach { tip ->
                        Text(
                            text = "• $tip",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
                if (advice.budgetRecommendation.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = sem.goodContainer
                    ) {
                        Text(
                            text = "توصية الميزانية: ${advice.budgetRecommendation}",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.onGoodContainer,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onRequestAiAdvice,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("assistant_ai_advice_button"),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, sem.cardBorder)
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
                    shape = RoundedCornerShape(14.dp),
                    color = sem.warnContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = sem.onWarnContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = adviceState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.onWarnContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = onRequestAiAdvice,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("assistant_ai_advice_button"),
                    shape = RoundedCornerShape(50)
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

    // User Bubble (Deep Emerald Teal, asymmetric rounded corners)
    if (msg.isUser) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterStart
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 300.dp),
                shape = RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 6.dp,
                    bottomStart = 20.dp,
                    bottomEnd = 20.dp
                ),
                color = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = msg.userText,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
        return
    }

    val assistantBubbleShape = RoundedCornerShape(
        topStart = 6.dp,
        topEnd = 20.dp,
        bottomStart = 20.dp,
        bottomEnd = 20.dp
    )

    if (msg.isLoading) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = assistantBubbleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, sem.cardBorder)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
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
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = assistantBubbleShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, sem.cardBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconBadge(
                        icon = Icons.Outlined.AutoAwesome,
                        tint = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        size = 28.dp,
                        iconSize = 15.dp,
                        cornerRadius = 9.dp
                    )
                    Text(
                        text = if (msg.isStreaming) "يكتب التحليل..." else "تحليل ذكي من أرقامك",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = formatSimpleMarkdown(msg.aiText),
                    style = MaterialTheme.typography.bodyMedium
                )
                if (actionPayload != null && !msg.isStreaming) {
                    PurchaseActionButtons(actionPayload, onAddToPlans, onBuyNow)
                }
            }
        }
        return
    }

    val local = msg.localReply ?: return
    val accent = ToneColor(local.level)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = assistantBubbleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, sem.cardBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconBadge(
                    icon = Icons.Outlined.AutoAwesome,
                    tint = ToneOnContainerColor(local.level),
                    containerColor = ToneContainerColor(local.level),
                    size = 28.dp,
                    iconSize = 15.dp,
                    cornerRadius = 9.dp
                )
                Text(
                    text = local.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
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
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = sem.warnContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = sem.onWarnContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "تعذر المحلل الذكي (${msg.aiError})؛ هذا رد التحليل المحلي.",
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.onWarnContainer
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
    val sem = LocalSemanticColors.current
    Spacer(modifier = Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { onAddToPlans(payload) },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("assistant_add_plan_button"),
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text("أضفها لخطط الشراء", style = MaterialTheme.typography.labelMedium)
        }
        OutlinedButton(
            onClick = { onBuyNow(payload) },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("assistant_buy_now_button"),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, sem.cardBorder),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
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
