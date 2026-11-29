package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.domain.model.ChatMessage
import com.example.domain.model.PurchaseActionPayload
import com.example.ui.components.MeezaniCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SelectablePillChip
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
    onBuyNow: (PurchaseActionPayload) -> Unit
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
            contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SectionHeaderRow(
                    title = "🤖 مساعدك المالي",
                    actionLabel = if (uiState.chatMessages.isNotEmpty()) "مسح المحادثة" else null,
                    actionTestTag = "assistant_clear_button",
                    onActionClick = if (uiState.chatMessages.isNotEmpty()) onClearChat else null
                )
                Spacer(modifier = Modifier.height(8.dp))
                MeezaniCard {
                    val modeDesc = if (aiEnabled) {
                        "🧠 وضع المحلل الاقتصادي الذكي مفعّل (Gemini): يُرسل ملخص بياناتك المسجلة لتحليل أعمق عند توفر الإنترنت، ويعمل التحليل المحلي دائماً دون اتصال."
                    } else {
                        "🧠 المحلل المحلي يعمل دون إنترنت على أرقامك المسجلة. اكتب «مساعدة» لترى قدراته، أو فعّل الذكاء الاصطناعي من الإعدادات."
                    }
                    Text(
                        text = "اسألني قبل أي شراء، مثل «بدي اشتري حذاء 40 دولار» أو «مكيف 400 دولار». أحلل سيولتك وميزانياتك ومعدل إنفاقك وتعرّضك للعملات وأرد عليك.\n$modeDesc",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
                }
            }

            items(uiState.chatMessages, key = { it.id }) { msg ->
                ChatMessageItem(
                    msg = msg,
                    onAddToPlans = onAddToPlans,
                    onBuyNow = onBuyNow
                )
            }

            item {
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
            }
        }

        // Bottom input bar
        MeezaniCard(modifier = Modifier.padding(bottom = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        Text("اكتب سؤالك أو الشيء الذي تنوي شراءه", style = MaterialTheme.typography.bodySmall)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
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
                        .testTag("assistant_send_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("اسأل")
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
        MeezaniCard(borderColor = MaterialTheme.colorScheme.primary) {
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
        MeezaniCard(borderColor = sem.good) {
            Text(
                text = formatSimpleMarkdown(msg.aiText),
                style = MaterialTheme.typography.bodyMedium
            )
            if (msg.isStreaming) {
                Spacer(modifier = Modifier.height(6.dp))
                Text("⏳ يكتب...", style = MaterialTheme.typography.labelSmall, color = sem.muted)
            }
            if (actionPayload != null && !msg.isStreaming) {
                PurchaseActionButtons(actionPayload, onAddToPlans, onBuyNow)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "تحليل بالذكاء الاصطناعي من أرقامك المسجلة.",
                style = MaterialTheme.typography.labelSmall,
                color = sem.muted
            )
        }
        return
    }

    val local = msg.localReply ?: return
    val accent = ToneColor(local.level)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, accent)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = local.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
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
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "⚠️ تعذر المحلل الذكي (${msg.aiError})؛ هذا رد التحليل المحلي.",
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.warn
                )
            }
            if (local.suggestions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text("💡 اقتراحات", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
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
