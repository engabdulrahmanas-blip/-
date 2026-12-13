package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyCode
import com.example.domain.model.ExpenseCategories
import com.example.domain.model.TransactionItem
import com.example.shamcash.ShamCashTransferDraft
import com.example.ui.components.IconBadge
import com.example.ui.components.MeezaniCard
import com.example.ui.components.SelectablePillChip
import com.example.ui.theme.LocalSemanticColors

@Composable
fun ShamCashParsingDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("جارٍ قراءة إيصال شام كاش") },
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                Text(
                    text = "يتم استخراج المبلغ والعملة والطرف الآخر ورقم العملية تلقائياً...",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
fun ShamCashErrorDialog(
    message: String,
    onDismiss: () -> Unit,
    onManualEntry: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعذر قراءة إيصال شام كاش") },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(onClick = onManualEntry) {
                Text("إدخال يدوي")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShamCashConfirmSheet(
    draft: ShamCashTransferDraft,
    duplicateTx: TransactionItem?,
    onDismiss: () -> Unit,
    onConfirmSave: (
        isExpense: Boolean,
        amount: Double,
        currency: CurrencyCode,
        category: String,
        note: String,
        date: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sem = LocalSemanticColors.current

    var isExpense by remember(draft.id) { mutableStateOf(draft.isExpense) }
    var amountText by remember(draft.id) {
        mutableStateOf(
            if (draft.amount % 1.0 == 0.0) draft.amount.toLong().toString() else draft.amount.toString()
        )
    }
    var currency by remember(draft.id) { mutableStateOf(draft.currency) }
    var category by remember(draft.id) {
        mutableStateOf(
            if (draft.suggestedCategory in ExpenseCategories.all) draft.suggestedCategory
            else ExpenseCategories.all.first()
        )
    }
    var note by remember(draft.id) { mutableStateOf(draft.buildDefaultNote()) }
    var dateText by remember(draft.id) { mutableStateOf(draft.date) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                    IconBadge(
                        icon = Icons.Rounded.ReceiptLong,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = draft.source,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "المحفظة: إلكتروني (شام كاش) تلقائياً",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.good
                        )
                    }
                }
                if (draft.referenceNumber.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "#${draft.referenceNumber}",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (duplicateTx != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(13.dp),
                    color = sem.warnContainer,
                    border = BorderStroke(1.dp, sem.warn.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "تحذير تكرار",
                            tint = sem.warn
                        )
                        Text(
                            text = "تنبيه: رقم العملية (#${draft.referenceNumber}) مسجّل مسبقاً بتاريخ ${duplicateTx.date}. تأكد قبل الحفظ حتى لا تتكرر الحركة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.onWarnContainer
                        )
                    }
                }
            }

            // Direction toggle (إرسال / استلام)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectablePillChip(
                    text = "إرسال (مصروف)",
                    selected = isExpense,
                    onClick = { isExpense = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shamcash_type_expense")
                )
                SelectablePillChip(
                    text = "استلام (وارد)",
                    selected = !isExpense,
                    onClick = { isExpense = false },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shamcash_type_income")
                )
            }

            // Amount + Date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("shamcash_amount_input"),
                    shape = RoundedCornerShape(13.dp)
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("التاريخ") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shamcash_date_input"),
                    shape = RoundedCornerShape(13.dp)
                )
            }

            // Currency pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CurrencyCode.entries.forEach { c ->
                    SelectablePillChip(
                        text = "${c.arabicName} (${c.symbol})",
                        selected = currency == c,
                        onClick = { currency = c },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("shamcash_cur_${c.name.lowercase()}")
                    )
                }
            }

            // Category picker for expenses
            if (isExpense) {
                Text(
                    text = "التصنيف (اختيار سريع)",
                    style = MaterialTheme.typography.labelMedium,
                    color = sem.muted
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExpenseCategories.all.forEach { cat ->
                        SelectablePillChip(
                            text = cat,
                            selected = category == cat,
                            onClick = { category = cat },
                            modifier = Modifier.testTag("shamcash_cat_$cat")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("البيان / اسم الطرف ورقم العملية") },
                singleLine = false,
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shamcash_note_input"),
                shape = RoundedCornerShape(13.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(0.8f)
                        .minimumInteractiveComponentSize()
                        .testTag("shamcash_cancel_btn"),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Text("إلغاء")
                }
                Button(
                    onClick = {
                        val parsedAmount = FinanceEngine.normalizeDigitsOnly(amountText)
                            .replace(",", "")
                            .trim()
                            .toDoubleOrNull() ?: 0.0
                        if (parsedAmount > 0.0) {
                            onConfirmSave(
                                isExpense,
                                parsedAmount,
                                currency,
                                if (isExpense) category else "وارد",
                                note.trim(),
                                dateText.trim().ifBlank { FinanceEngine.todayStr() }
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .minimumInteractiveComponentSize()
                        .testTag("shamcash_save_btn"),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("حفظ في شام كاش")
                }
            }
        }
    }
}

@Composable
fun PendingShamCashBanner(
    pending: List<ShamCashTransferDraft>,
    onQuickConfirm: (ShamCashTransferDraft) -> Unit,
    onReview: (ShamCashTransferDraft) -> Unit,
    onDismissItem: (String) -> Unit
) {
    if (pending.isEmpty()) return
    val sem = LocalSemanticColors.current

    MeezaniCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconBadge(
                icon = Icons.Rounded.AccountBalanceWallet,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "تم التقاط ${pending.size} حوالة شام كاش تلقائياً",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "بضغطة واحدة تُسجَّل في المحفظة الإلكترونية",
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.muted
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            pending.take(3).forEach { item ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(13.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, sem.cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${if (item.isExpense) "إرسال" else "وارد"} ${FinanceEngine.formatCurrency(item.amount, item.currency)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (item.isExpense) sem.alert else sem.good
                                )
                                Text(
                                    text = item.buildDefaultNote(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sem.muted,
                                    maxLines = 2
                                )
                            }
                            IconButton(
                                onClick = { onDismissItem(item.id) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pending_shamcash_dismiss_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "تجاهل",
                                    tint = sem.muted
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { onQuickConfirm(item) },
                                modifier = Modifier
                                    .weight(1.2f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("pending_shamcash_confirm_${item.id}"),
                                shape = RoundedCornerShape(11.dp)
                            ) {
                                Text("حفظ فوري")
                            }
                            OutlinedButton(
                                onClick = { onReview(item) },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("pending_shamcash_review_${item.id}"),
                                shape = RoundedCornerShape(11.dp)
                            ) {
                                Text("تعديل")
                            }
                        }
                    }
                }
            }
        }
    }
}
