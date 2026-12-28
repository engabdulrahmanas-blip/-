package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyCode
import com.example.domain.model.DebtItem
import com.example.domain.model.DebtType
import com.example.domain.model.ExpenseCategories
import com.example.domain.model.FinanceState
import com.example.domain.model.PurchasePriority
import com.example.domain.model.SavingsGoalItem
import com.example.domain.model.TransactionItem
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletMethod
import com.example.ui.components.SelectablePillChip
import com.example.ui.theme.LocalSemanticColors
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionSheet(
    state: FinanceState,
    frequentNotes: List<String> = emptyList(),
    initialTabIndex: Int = 0,
    initialFromCurrency: CurrencyCode? = null,
    initialToCurrency: CurrencyCode? = null,
    initialAmount: Double? = null,
    onImportShamCashReceipt: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSaveExpenseOrIncome: (
        isExpense: Boolean,
        amount: Double,
        currency: CurrencyCode,
        method: WalletMethod,
        category: String,
        note: String,
        date: String,
        priceAmount: Double?,
        priceCurrency: CurrencyCode?
    ) -> Unit,
    onSaveTransfer: (
        amount: Double,
        fromCurrency: CurrencyCode,
        toCurrency: CurrencyCode,
        fromMethod: WalletMethod,
        toMethod: WalletMethod,
        feePercent: Double
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tabIndex by remember { mutableIntStateOf(initialTabIndex.coerceIn(0, 2)) } // 0=مصروف, 1=وارد, 2=صرافة
    val settings = state.settings
    val sem = LocalSemanticColors.current

    var quickText by remember { mutableStateOf("") }
    var amountText by remember {
        mutableStateOf(
            if (initialAmount != null && initialAmount > 0.0) {
                if (initialAmount % 1.0 == 0.0) initialAmount.toLong().toString() else initialAmount.toString()
            } else ""
        )
    }
    var currency by remember { mutableStateOf(initialFromCurrency ?: settings.displayCurrency) }
    var toCurrency by remember {
        mutableStateOf(
            initialToCurrency
                ?: if (settings.displayCurrency == CurrencyCode.USD) CurrencyCode.SYP else CurrencyCode.USD
        )
    }
    var method by remember {
        mutableStateOf(
            if (initialTabIndex == 2) WalletMethod.ELECTRONIC
            else FinanceEngine.pickMethod(initialFromCurrency ?: settings.displayCurrency, 0.0, initialTabIndex == 1, state) ?: WalletMethod.CASH
        )
    }
    var toMethod by remember { mutableStateOf(WalletMethod.CASH) }
    var feeText by remember { mutableStateOf("0") }
    var category by remember { mutableStateOf(ExpenseCategories.all.first()) }
    var note by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf(FinanceEngine.todayStr()) }
    var priceAmountText by remember { mutableStateOf("") }
    var priceCurrency by remember { mutableStateOf(settings.displayCurrency) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TabRow(selectedTabIndex = tabIndex) {
                listOf("مصروف", "وارد", "صرافة").forEachIndexed { idx, label ->
                    Tab(
                        selected = tabIndex == idx,
                        onClick = {
                            tabIndex = idx
                            if (idx == 2) {
                                method = WalletMethod.ELECTRONIC
                                toMethod = WalletMethod.CASH
                            } else {
                                method = FinanceEngine.pickMethod(currency, 0.0, idx == 1, state) ?: WalletMethod.CASH
                            }
                        },
                        text = { Text(label) }
                    )
                }
            }

            if (tabIndex != 2) {
                OutlinedTextField(
                    value = quickText,
                    onValueChange = { raw ->
                        quickText = raw
                        val parsed = FinanceEngine.parseQuickEntry(raw, settings.displayCurrency, state.transactions)
                        if (parsed != null) {
                            amountText = if (parsed.amount % 1.0 == 0.0) parsed.amount.toLong().toString() else parsed.amount.toString()
                            currency = parsed.currency
                            category = parsed.category
                            note = parsed.note
                            method = parsed.forcedMethod
                                ?: FinanceEngine.pickMethod(parsed.currency, parsed.amount, tabIndex == 1, state)
                                ?: WalletMethod.CASH
                        }
                    },
                    label = { Text("✨ إدخال ذكي (مثال: قهوة 5000 سوري)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sheet_quick_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp)
                )

                val quickAmounts = if (currency == CurrencyCode.SYP) {
                    listOf(5000, 10000, 25000, 50000, 100000)
                } else {
                    listOf(5, 10, 20, 50, 100)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickAmounts.forEach { preset ->
                        AssistChip(
                            onClick = {
                                val current = FinanceEngine.normalizeDigitsOnly(amountText).replace(',', '.').toDoubleOrNull() ?: 0.0
                                val next = current + preset
                                amountText = if (next % 1.0 == 0.0) next.toLong().toString() else next.toString()
                                method = FinanceEngine.pickMethod(currency, next, tabIndex == 1, state) ?: method
                            },
                            label = {
                                val formatted = if (currency == CurrencyCode.SYP && preset >= 1000) "${preset / 1000}k" else preset.toString()
                                Text("+$formatted", style = MaterialTheme.typography.labelSmall)
                            }
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_amount_input"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(13.dp)
                )
                CurrencyDropdown(
                    label = if (tabIndex == 2) "من عملة" else "العملة",
                    selected = currency,
                    onSelect = { c ->
                        currency = c
                        if (tabIndex != 2) {
                            val amt = FinanceEngine.normalizeDigitsOnly(amountText).replace(',', '.').toDoubleOrNull() ?: 0.0
                            method = FinanceEngine.pickMethod(c, amt, tabIndex == 1, state) ?: method
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            if (tabIndex == 2) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CurrencyDropdown(
                        label = "إلى عملة",
                        selected = toCurrency,
                        onSelect = { toCurrency = it },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = { feeText = it },
                        label = { Text("عمولة ٪") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(13.dp)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MethodDropdown(
                        label = "من محفظة",
                        selected = method,
                        onSelect = { method = it },
                        modifier = Modifier.weight(1f)
                    )
                    MethodDropdown(
                        label = "إلى محفظة",
                        selected = toMethod,
                        onSelect = { toMethod = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                val amt = FinanceEngine.normalizeDigitsOnly(amountText).replace(',', '.').toDoubleOrNull() ?: 0.0
                val fee = FinanceEngine.normalizeDigitsOnly(feeText).replace(',', '.').toDoubleOrNull() ?: 0.0
                val conv = FinanceEngine.convert(amt, currency, toCurrency, settings)
                val preview = when {
                    conv == null -> "حدّث أسعار الصرف من الإعدادات."
                    amt > 0 -> "سيُضاف ${FinanceEngine.formatCurrency(conv * (1.0 - fee / 100.0), toCurrency)}"
                    else -> ""
                }
                if (preview.isNotBlank()) {
                    Text(preview, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MethodDropdown(
                        label = "الوسيلة",
                        selected = method,
                        onSelect = { method = it },
                        modifier = Modifier.weight(1f)
                    )
                    if (tabIndex == 0) {
                        CategoryDropdown(
                            label = "الفئة",
                            selected = category,
                            categories = ExpenseCategories.all,
                            onSelect = { category = it },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { updated ->
                        note = updated
                        if (tabIndex == 0 && updated.trim().length >= 2) {
                            val guessed = FinanceEngine.guessCategory(updated, state.transactions, allowLearn = true)
                            if (guessed != "أخرى") category = guessed
                        }
                    },
                    label = { Text("ملاحظة") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sheet_note_input"),
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp)
                )
                if (tabIndex == 0 && frequentNotes.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(frequentNotes, key = { it }) { quickNote ->
                            SelectablePillChip(
                                text = quickNote,
                                selected = note.trim() == quickNote,
                                onClick = {
                                    note = quickNote
                                    val guessed = FinanceEngine.guessCategory(quickNote, state.transactions, allowLearn = true)
                                    if (guessed != "أخرى") category = guessed
                                },
                                tonalSelected = true
                            )
                        }
                    }
                }
                if (tabIndex == 0) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = priceAmountText,
                            onValueChange = { priceAmountText = it },
                            label = { Text("سعر التاجر (اختياري)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(13.dp)
                        )
                        CurrencyDropdown(
                            label = "عملة السعر",
                            selected = priceCurrency,
                            onSelect = { priceCurrency = it },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    val pa = FinanceEngine.normalizeDigitsOnly(priceAmountText).replace(',', '.').toDoubleOrNull() ?: 0.0
                    val amt = FinanceEngine.normalizeDigitsOnly(amountText).replace(',', '.').toDoubleOrNull() ?: 0.0
                    if (pa > 0 && amt > 0) {
                        val r = FinanceEngine.convert(pa, priceCurrency, currency, settings)
                        if (r != null) {
                            val diffWord = if (amt > r) "أكثر" else "أقل"
                            Text(
                                text = "سعر التاجر يعادل ${FinanceEngine.formatCurrency(r, currency)} بعملة الدفع، ودفعت $diffWord بـ ${FinanceEngine.formatCurrency(abs(amt - r), currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = sem.muted
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("التاريخ (YYYY-MM-DD)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize(),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Text("إلغاء")
                }
                Button(
                    onClick = {
                        val amt = FinanceEngine.normalizeDigitsOnly(amountText).replace(',', '.').toDoubleOrNull() ?: 0.0
                        if (tabIndex == 2) {
                            val fee = FinanceEngine.normalizeDigitsOnly(feeText).replace(',', '.').toDoubleOrNull() ?: 0.0
                            onSaveTransfer(amt, currency, toCurrency, method, toMethod, fee)
                        } else {
                            val pa = FinanceEngine.normalizeDigitsOnly(priceAmountText).replace(',', '.').toDoubleOrNull()
                            onSaveExpenseOrIncome(
                                tabIndex == 0,
                                amt,
                                currency,
                                method,
                                category,
                                note,
                                dateText,
                                pa,
                                priceCurrency
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("sheet_save_button"),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Text("حفظ")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditTransactionDialog(
    tx: TransactionItem,
    frequentNotes: List<String> = emptyList(),
    transactions: List<TransactionItem> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (Double, CurrencyCode, WalletMethod, String?, String, String) -> Unit
) {
    var amountText by remember { mutableStateOf(tx.amount.toString()) }
    var currency by remember { mutableStateOf(tx.currency) }
    var method by remember { mutableStateOf(tx.method) }
    var category by remember { mutableStateOf(tx.category ?: "أخرى") }
    var note by remember { mutableStateOf(tx.note) }
    var dateText by remember { mutableStateOf(tx.date) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل الحركة") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                CurrencyDropdown("العملة", currency, { currency = it })
                MethodDropdown("الوسيلة", method, { method = it })
                if (tx.type == TransactionType.EXPENSE) {
                    CategoryDropdown("الفئة", category, ExpenseCategories.all, { category = it })
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { updated ->
                        note = updated
                        if (tx.type == TransactionType.EXPENSE && updated.trim().length >= 2) {
                            val guessed = FinanceEngine.guessCategory(updated, transactions, allowLearn = true)
                            if (guessed != "أخرى") category = guessed
                        }
                    },
                    label = { Text("ملاحظة") },
                    singleLine = true
                )
                if (tx.type == TransactionType.EXPENSE && frequentNotes.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        frequentNotes.take(6).forEach { quickNote ->
                            SelectablePillChip(
                                text = quickNote,
                                selected = note.trim() == quickNote,
                                onClick = {
                                    note = quickNote
                                    val guessed = FinanceEngine.guessCategory(quickNote, transactions, allowLearn = true)
                                    if (guessed != "أخرى") category = guessed
                                },
                                tonalSelected = true
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("التاريخ") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = FinanceEngine.normalizeDigitsOnly(amountText).replace(',', '.').toDoubleOrNull() ?: 0.0
                onSave(amt, currency, method, if (tx.type == TransactionType.EXPENSE) category else null, note, dateText)
            }) {
                Text("حفظ التعديل")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickCategoryDialog(
    tx: TransactionItem,
    onDismiss: () -> Unit,
    onSelectCategory: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تصنيف «${tx.note.ifBlank { tx.category ?: "مصروف" }}»") },
        text = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ExpenseCategories.all.forEach { cat ->
                    SelectablePillChip(
                        text = cat,
                        selected = cat == (tx.category ?: "أخرى"),
                        onClick = { onSelectCategory(cat) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddDebtDialog(
    defaultCurrency: CurrencyCode,
    frequentPeople: List<String> = emptyList(),
    initialPerson: String = "",
    onDismiss: () -> Unit,
    onSave: (DebtType, String, Double, CurrencyCode, WalletMethod, String?, Boolean) -> Unit
) {
    var type by remember { mutableStateOf(DebtType.RECEIVABLE) }
    var person by remember { mutableStateOf(initialPerson) }
    var amountText by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(defaultCurrency) }
    var method by remember { mutableStateOf(WalletMethod.ELECTRONIC) }
    var dueDate by remember { mutableStateOf("") }
    var affectWallet by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("دين جديد") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectablePillChip(
                        text = DebtType.RECEIVABLE.arabicLabel,
                        selected = type == DebtType.RECEIVABLE,
                        onClick = { type = DebtType.RECEIVABLE }
                    )
                    SelectablePillChip(
                        text = DebtType.PAYABLE.arabicLabel,
                        selected = type == DebtType.PAYABLE,
                        onClick = { type = DebtType.PAYABLE }
                    )
                }
                OutlinedTextField(
                    value = person,
                    onValueChange = { person = it },
                    label = { Text("الشخص") },
                    singleLine = true
                )
                if (frequentPeople.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        frequentPeople.forEach { contact ->
                            SelectablePillChip(
                                text = contact,
                                selected = person.trim() == contact,
                                onClick = { person = contact },
                                tonalSelected = true
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                CurrencyDropdown("العملة", currency, { currency = it })
                MethodDropdown("المحفظة", method, { method = it })
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text("تاريخ الاستحقاق (YYYY-MM-DD اختياري)") },
                    singleLine = true
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = affectWallet, onCheckedChange = { affectWallet = it })
                    Text(
                        text = "أثّر على رصيد المحفظة (خصم عند السلفة / إضافة عند الاقتراض)",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = FinanceEngine.normalizeDigitsOnly(amountText).replace(',', '.').toDoubleOrNull() ?: 0.0
                onSave(type, person, amt, currency, method, dueDate.ifBlank { null }, affectWallet)
            }) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun PayDebtDialog(
    debt: DebtItem,
    onDismiss: () -> Unit,
    onSave: (Double, WalletMethod) -> Unit
) {
    var amountText by remember { mutableStateOf(debt.remaining.toString()) }
    var method by remember { mutableStateOf(debt.disbursementMethod) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("دفعة — ${debt.person}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ (المتبقي ${FinanceEngine.formatCurrency(debt.remaining, debt.currency)})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                MethodDropdown("المحفظة", method, { method = it })
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = FinanceEngine.normalizeDigitsOnly(amountText).replace(',', '.').toDoubleOrNull() ?: 0.0
                onSave(amt, method)
            }) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun BudgetDialog(
    editCategory: String?,
    existingAmount: Double?,
    existingCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onSave: (String, Double, CurrencyCode) -> Unit
) {
    var category by remember { mutableStateOf(editCategory ?: ExpenseCategories.budgetable.first()) }
    var amountText by remember {
        mutableStateOf(
            if (existingAmount != null && existingAmount > 0) {
                if (existingAmount % 1.0 == 0.0) existingAmount.toLong().toString() else existingAmount.toString()
            } else ""
        )
    }
    var currency by remember { mutableStateOf(existingCurrency) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editCategory != null) "تعديل ميزانية «$editCategory»" else "إضافة ميزانية فئة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (editCategory == null) {
                    CategoryDropdown("الفئة", category, ExpenseCategories.budgetable, { category = it })
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("السقف الشهري") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                CurrencyDropdown("العملة", currency, { currency = it })
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = FinanceEngine.normalizeDigitsOnly(amountText).replace(',', '.').toDoubleOrNull() ?: 0.0
                onSave(category, amt, currency)
            }) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun AddGoalDialog(
    defaultCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onSave: (String, Double, CurrencyCode, String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(defaultCurrency) }
    var deadline by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("هدف ادخار جديد") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("اسم الهدف (مثلاً: صندوق طوارئ)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text("المبلغ المستهدف") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                CurrencyDropdown("العملة", currency, { currency = it })
                OutlinedTextField(
                    value = deadline,
                    onValueChange = { deadline = it },
                    label = { Text("الموعد المرغوب (YYYY-MM-DD اختياري)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = FinanceEngine.normalizeDigitsOnly(targetText).replace(',', '.').toDoubleOrNull() ?: 0.0
                onSave(name, amt, currency, deadline.ifBlank { null })
            }) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun DepositGoalDialog(
    goal: SavingsGoalItem,
    onDismiss: () -> Unit,
    onSave: (Double, WalletMethod) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(WalletMethod.ELECTRONIC) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إيداع في «${goal.name}»") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ (${goal.currency.symbol})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                MethodDropdown(
                    label = "من محفظة",
                    selected = method,
                    onSelect = { method = it },
                    options = listOf(WalletMethod.CASH, WalletMethod.ELECTRONIC)
                )
                Text(
                    text = "يُنقل المبلغ إلى «المخبأ» فلا يُحسب ضمن المتاح للإنفاق.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalSemanticColors.current.muted
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = FinanceEngine.normalizeDigitsOnly(amountText).replace(',', '.').toDoubleOrNull() ?: 0.0
                onSave(amt, method)
            }) {
                Text("إيداع")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddPlanDialog(
    defaultCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onSave: (String, Double, CurrencyCode, PurchasePriority, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(defaultCurrency) }
    var priority by remember { mutableStateOf(PurchasePriority.NORMAL) }
    var category by remember { mutableStateOf("ملابس ومشتريات") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("شراء أو مشوار جديد") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("ماذا تنوي؟ (مثلاً: مكيف أو هاتف)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("التكلفة المتوقعة") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                CurrencyDropdown("العملة", currency, { currency = it })
                Text("الأهمية", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PurchasePriority.entries.forEach { p ->
                        SelectablePillChip(
                            text = p.arabicLabel,
                            selected = p == priority,
                            onClick = { priority = p }
                        )
                    }
                }
                CategoryDropdown(
                    label = "النوع",
                    selected = category,
                    categories = listOf("ملابس ومشتريات", "منزل وفواتير", "ترفيه", "أخرى"),
                    onSelect = { category = it }
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = FinanceEngine.normalizeDigitsOnly(amountText).replace(',', '.').toDoubleOrNull() ?: 0.0
                onSave(name, amt, currency, priority, category)
            }) {
                Text("إضافة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun CurrencyDropdown(
    label: String,
    selected: CurrencyCode,
    onSelect: (CurrencyCode) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize(),
            shape = RoundedCornerShape(13.dp)
        ) {
            Text("$label: ${selected.arabicName}", style = MaterialTheme.typography.bodySmall)
        }
        val pickerCurrencies = listOf(CurrencyCode.SYP, CurrencyCode.USD) +
            if (selected == CurrencyCode.TRY) listOf(CurrencyCode.TRY) else emptyList()
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            pickerCurrencies.forEach { c ->
                DropdownMenuItem(
                    text = { Text("${c.arabicName} (${c.symbol})") },
                    onClick = {
                        onSelect(c)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun MethodDropdown(
    label: String,
    selected: WalletMethod,
    onSelect: (WalletMethod) -> Unit,
    modifier: Modifier = Modifier,
    options: List<WalletMethod> = WalletMethod.entries
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize(),
            shape = RoundedCornerShape(13.dp)
        ) {
            Text("$label: ${selected.arabicLabel}", style = MaterialTheme.typography.bodySmall)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { m ->
                DropdownMenuItem(
                    text = { Text(m.arabicLabel) },
                    onClick = {
                        onSelect(m)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun CategoryDropdown(
    label: String,
    selected: String,
    categories: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize(),
            shape = RoundedCornerShape(13.dp)
        ) {
            Text("$label: $selected", style = MaterialTheme.typography.bodySmall)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            categories.forEach { cat ->
                DropdownMenuItem(
                    text = { Text(cat) },
                    onClick = {
                        onSelect(cat)
                        expanded = false
                    }
                )
            }
        }
    }
}
