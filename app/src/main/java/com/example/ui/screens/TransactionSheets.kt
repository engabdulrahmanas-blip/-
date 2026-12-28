package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.AdaptiveProfile
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyCode
import com.example.domain.model.DebtItem
import com.example.domain.model.DebtType
import com.example.domain.model.ExpenseCategories
import com.example.domain.model.FinanceState
import com.example.domain.model.FrequentTemplate
import com.example.domain.model.PurchasePriority
import com.example.domain.model.SavingsGoalItem
import com.example.domain.model.TransactionItem
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletBalance
import com.example.domain.model.WalletMethod
import com.example.ui.components.LtrNumberText
import com.example.ui.components.SelectablePillChip
import com.example.ui.theme.DisplayNumericFamily
import com.example.ui.theme.LocalSemanticColors
import kotlinx.coroutines.delay
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionSheet(
    state: FinanceState,
    frequentNotes: List<String> = emptyList(),
    frequentTemplates: List<FrequentTemplate> = emptyList(),
    adaptiveProfile: AdaptiveProfile = AdaptiveProfile(),
    initialTabIndex: Int = 0,
    initialFromCurrency: CurrencyCode? = null,
    initialToCurrency: CurrencyCode? = null,
    initialAmount: Double? = null,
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
    ) -> Unit,
    onSaveExpenseOrIncomeKeepOpen: ((
        isExpense: Boolean,
        amount: Double,
        currency: CurrencyCode,
        method: WalletMethod,
        category: String,
        note: String,
        date: String,
        priceAmount: Double?,
        priceCurrency: CurrencyCode?,
        onSaved: () -> Unit
    ) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    var tabIndex by remember { mutableIntStateOf(initialTabIndex.coerceIn(0, 2)) } // 0=مصروف, 1=وارد, 2=صرافة
    val settings = state.settings
    val sem = LocalSemanticColors.current
    val safeDefaultCurrency = remember(settings.displayCurrency, adaptiveProfile.enabled, adaptiveProfile.preferredCurrency) {
        if (adaptiveProfile.enabled && adaptiveProfile.preferredCurrency != null) {
            adaptiveProfile.preferredCurrency
        } else if (settings.displayCurrency == CurrencyCode.TRY) {
            CurrencyCode.SYP
        } else {
            settings.displayCurrency
        }
    }

    var quickText by remember { mutableStateOf("") }
    var amountText by remember {
        mutableStateOf(
            if (initialAmount != null && initialAmount > 0.0) formatEntryNumber(initialAmount) else ""
        )
    }
    var currency by remember {
        mutableStateOf(initialFromCurrency ?: safeDefaultCurrency)
    }
    var toCurrency by remember {
        mutableStateOf(
            initialToCurrency
                ?: if (currency == CurrencyCode.SYP) CurrencyCode.USD else CurrencyCode.SYP
        )
    }
    var method by remember {
        mutableStateOf(
            if (initialTabIndex == 2) WalletMethod.ELECTRONIC
            else FinanceEngine.pickMethod(initialFromCurrency ?: safeDefaultCurrency, 0.0, initialTabIndex == 1, state) ?: WalletMethod.CASH
        )
    }
    var methodAutoPredicted by remember { mutableStateOf(initialTabIndex != 2) }
    var toMethod by remember { mutableStateOf(WalletMethod.CASH) }
    var feeText by remember { mutableStateOf("0") }
    var category by remember { mutableStateOf(ExpenseCategories.all.first()) }
    var categoryAutoSuggested by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf(FinanceEngine.todayStr()) }
    var showMerchantPrice by remember { mutableStateOf(false) }
    var priceAmountText by remember { mutableStateOf("") }
    var priceCurrency by remember { mutableStateOf(safeDefaultCurrency) }
    var quickSavedBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(quickSavedBanner) {
        if (quickSavedBanner != null) {
            delay(1800)
            quickSavedBanner = null
        }
    }

    val templates = remember(frequentTemplates, adaptiveProfile, state.transactions) {
        when {
            adaptiveProfile.enabled && adaptiveProfile.timeMatchedTemplates.isNotEmpty() -> adaptiveProfile.timeMatchedTemplates
            frequentTemplates.isNotEmpty() -> frequentTemplates
            else -> FinanceEngine.frequentTemplates(state.transactions, state)
        }
    }

    val numericAmount = parsePositiveAmount(amountText)
    val selectedWallet = state.wallets[currency] ?: WalletBalance(currency)

    val parsedPreview = remember(quickText, safeDefaultCurrency, state.transactions) {
        if (quickText.isBlank()) null
        else FinanceEngine.parseQuickEntry(quickText, safeDefaultCurrency, state.transactions)
    }

    fun applyQuickText(raw: String) {
        quickText = raw
        val parsed = FinanceEngine.parseQuickEntry(raw, safeDefaultCurrency, state.transactions)
        if (parsed != null) {
            amountText = formatEntryNumber(parsed.amount)
            currency = parsed.currency
            category = parsed.category
            categoryAutoSuggested = parsed.category != "أخرى"
            note = parsed.note
            dateText = parsed.date
            if (parsed.isIncome && tabIndex == 0) {
                tabIndex = 1
            }
            val predicted = parsed.forcedMethod
                ?: FinanceEngine.predictMethod(
                    note = parsed.note,
                    category = parsed.category,
                    currency = parsed.currency,
                    amount = parsed.amount,
                    isIncome = parsed.isIncome,
                    state = state
                )
            if (predicted != null) {
                method = predicted
                methodAutoPredicted = parsed.forcedMethod == null
            }
        }
    }

    fun doSave(keepOpen: Boolean) {
        if (numericAmount <= 0.0) return
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (tabIndex == 2) {
            val fee = FinanceEngine.normalizeDigitsOnly(feeText).replace(',', '.').toDoubleOrNull() ?: 0.0
            onSaveTransfer(numericAmount, currency, toCurrency, method, toMethod, fee)
        } else {
            val pa = parsePositiveAmount(priceAmountText).takeIf { it > 0.0 }
            if (keepOpen && onSaveExpenseOrIncomeKeepOpen != null) {
                val savedSummary = "${if (tabIndex == 0) "مصروف" else "وارد"} ${FinanceEngine.formatCurrency(numericAmount, currency)}"
                onSaveExpenseOrIncomeKeepOpen(
                    tabIndex == 0,
                    numericAmount,
                    currency,
                    method,
                    category,
                    note,
                    dateText,
                    pa,
                    if (pa != null) priceCurrency else null
                ) {
                    quickText = ""
                    amountText = ""
                    note = ""
                    priceAmountText = ""
                    showMerchantPrice = false
                    categoryAutoSuggested = false
                    quickSavedBanner = "تم حفظ $savedSummary ✓"
                }
            } else {
                onSaveExpenseOrIncome(
                    tabIndex == 0,
                    numericAmount,
                    currency,
                    method,
                    category,
                    note,
                    dateText,
                    pa,
                    if (pa != null) priceCurrency else null
                )
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(top = 12.dp)
        ) {
            // Compact Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = when (tabIndex) {
                        0 -> "تسجيل مصروف"
                        1 -> "تسجيل وارد"
                        else -> "تحويل / صرافة"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "إغلاق"
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Smooth 1-tap Tab Switcher
                EntryTabSwitcher(
                    selectedIndex = tabIndex,
                    onSelect = { idx ->
                        tabIndex = idx
                        if (idx == 2) {
                            method = WalletMethod.ELECTRONIC
                            toMethod = WalletMethod.CASH
                            methodAutoPredicted = false
                        } else {
                            method = FinanceEngine.pickMethod(currency, numericAmount, idx == 1, state) ?: WalletMethod.CASH
                            methodAutoPredicted = true
                        }
                    }
                )

                // Saved feedback banner for continuous entry
                AnimatedVisibility(
                    visible = quickSavedBanner != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = sem.goodContainer,
                        border = BorderStroke(1.dp, sem.good.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = sem.good,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = quickSavedBanner.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = sem.good
                            )
                        }
                    }
                }

                // Smart One-Line Quick Entry (Expense / Income)
                if (tabIndex != 2) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = quickText,
                            onValueChange = { applyQuickText(it) },
                            placeholder = {
                                Text(
                                    "اكتب بجملة: فروج 25 الف امبارح",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = sem.muted
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            trailingIcon = {
                                if (quickText.isNotEmpty()) {
                                    IconButton(onClick = { quickText = "" }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "مسح النص",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sheet_quick_input"),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                                focusedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.16f),
                                unfocusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { doSave(keepOpen = false) })
                        )

                        AnimatedVisibility(visible = parsedPreview != null) {
                            parsedPreview?.let { p ->
                                val dateLbl = when (p.date) {
                                    FinanceEngine.todayStr() -> "اليوم"
                                    FinanceEngine.daysAgoStr(1) -> "أمس"
                                    FinanceEngine.daysAgoStr(2) -> "قبل أمس"
                                    else -> p.date
                                }
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(11.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "تم الفهم: ${FinanceEngine.formatCurrency(p.amount, p.currency)} · ${if (p.isIncome) "وارد" else p.category} · $dateLbl",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // 1-Tap Frequent Templates (prioritized for current time of day)
                        if (tabIndex == 0 && templates.isNotEmpty() && quickText.isBlank()) {
                            if (adaptiveProfile.enabled && adaptiveProfile.hasTimeMatchedBoost) {
                                Text(
                                    text = "✨ مرتّبة تلقائياً حسب عاداتك في ${adaptiveProfile.currentTimeBucket.arabicLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(templates, key = { it.label }) { tpl ->
                                    val t = tpl.lastTransaction
                                    val tplCurrency = if (t.currency == CurrencyCode.TRY) CurrencyCode.SYP else t.currency
                                    Surface(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .heightIn(min = 40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                amountText = formatEntryNumber(t.amount)
                                                currency = tplCurrency
                                                note = tpl.label
                                                category = t.category?.ifBlank { "أخرى" } ?: "أخرى"
                                                categoryAutoSuggested = true
                                                method = tpl.predictedMethod ?: t.method
                                                methodAutoPredicted = true
                                            },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        border = BorderStroke(1.dp, sem.cardBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = tpl.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "·",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = sem.muted
                                            )
                                            LtrNumberText(
                                                text = FinanceEngine.formatCurrency(t.amount, tplCurrency),
                                                color = MaterialTheme.colorScheme.primary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Hero Amount Card + Instant 1-Tap Currency Switcher
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.2.dp, sem.cardBorder),
                    tonalElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { amountText = it },
                                label = { Text("المبلغ") },
                                placeholder = { Text("0") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sheet_amount_input"),
                                textStyle = TextStyle(
                                    fontFamily = DisplayNumericFamily,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                trailingIcon = {
                                    if (amountText.isNotEmpty()) {
                                        IconButton(onClick = { amountText = "" }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "مسح المبلغ",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = if (tabIndex == 2) ImeAction.Done else ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { if (tabIndex == 2) doSave(keepOpen = false) }
                                ),
                                shape = RoundedCornerShape(14.dp)
                            )
                            CurrencyTogglePill(
                                selected = currency,
                                onSelect = { c ->
                                    currency = c
                                    if (tabIndex == 2) {
                                        if (toCurrency == c) {
                                            toCurrency = if (c == CurrencyCode.SYP) CurrencyCode.USD else CurrencyCode.SYP
                                        }
                                    } else {
                                        method = FinanceEngine.pickMethod(c, numericAmount, tabIndex == 1, state) ?: method
                                        methodAutoPredicted = true
                                    }
                                }
                            )
                        }

                        // Live equivalent currency readout
                        if (numericAmount > 0.0 && tabIndex != 2) {
                            val otherCur = if (currency == CurrencyCode.SYP) CurrencyCode.USD else CurrencyCode.SYP
                            val equiv = FinanceEngine.convert(numericAmount, currency, otherCur, settings)
                            if (equiv != null) {
                                Text(
                                    text = "≈ ${FinanceEngine.formatCurrency(equiv, otherCur)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = sem.muted,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        // Quick amount presets (+500 / +1000 / +5000... or % for transfer)
                        if (tabIndex != 2) {
                            AmountPresetChips(
                                currency = currency,
                                currentAmount = numericAmount,
                                onAddPreset = { step ->
                                    amountText = formatEntryNumber(numericAmount + step)
                                },
                                onReset = { amountText = "" },
                                learnedAmounts = if (adaptiveProfile.enabled) {
                                    adaptiveProfile.learnedAmountsByCurrency[currency].orEmpty()
                                } else emptyList(),
                                onSetExact = { exact ->
                                    amountText = formatEntryNumber(exact)
                                }
                            )
                        } else {
                            val sourceBal = selectedWallet.amountFor(method)
                            if (sourceBal > 0.0) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(0.25 to "25٪", 0.5 to "50٪", 1.0 to "الكل").forEach { (ratio, label) ->
                                        SelectablePillChip(
                                            text = label,
                                            selected = false,
                                            tonalSelected = true,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                amountText = formatEntryNumber(sourceBal * ratio)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (tabIndex == 2) {
                    // Transfer Destination + Swap
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, sem.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("إلى عملة", style = MaterialTheme.typography.labelMedium, color = sem.muted)
                                    CurrencyTogglePill(
                                        selected = toCurrency,
                                        onSelect = { toCurrency = it }
                                    )
                                }
                                FilledTonalButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val tmpC = currency
                                        currency = toCurrency
                                        toCurrency = tmpC
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapHoriz,
                                        contentDescription = "تبديل العملتين",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("تبديل")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = feeText,
                                    onValueChange = { feeText = it },
                                    label = { Text("العمولة ٪") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf("0", "0.5", "1", "2").forEach { pct ->
                                        SelectablePillChip(
                                            text = "$pct٪",
                                            selected = feeText.trim() == pct,
                                            tonalSelected = true,
                                            onClick = { feeText = pct }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    MethodWalletSelector(
                        selected = method,
                        walletBalance = selectedWallet,
                        currency = currency,
                        options = WalletMethod.entries,
                        onSelect = { method = it }
                    )
                    Text(
                        text = "إلى محفظة (${toCurrency.arabicName})",
                        style = MaterialTheme.typography.labelMedium,
                        color = sem.muted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WalletMethod.entries.forEach { m ->
                            SelectablePillChip(
                                text = "${m.arabicLabel}",
                                selected = toMethod == m,
                                tonalSelected = true,
                                onClick = { toMethod = m },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    val fee = FinanceEngine.normalizeDigitsOnly(feeText).replace(',', '.').toDoubleOrNull() ?: 0.0
                    val conv = FinanceEngine.convert(numericAmount, currency, toCurrency, settings)
                    if (conv == null || numericAmount > 0.0) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = if (conv == null) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                            else sem.goodContainer
                        ) {
                            Text(
                                text = when {
                                    conv == null -> "حدّث سعر صرف الليرة السورية من الإعدادات لحساب التحويل."
                                    else -> {
                                        val received = conv * (1.0 - fee / 100.0)
                                        "سيُضاف ${FinanceEngine.formatCurrency(received, toCurrency)} إلى ${toMethod.arabicLabel}"
                                    }
                                },
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (conv == null) MaterialTheme.colorScheme.onErrorContainer else sem.good
                            )
                        }
                    }
                    WalletImpactHint(
                        currentBalance = selectedWallet.amountFor(method),
                        deltaAmount = numericAmount,
                        isExpense = true,
                        currency = currency
                    )
                } else {
                    // 1-Tap Wallet Method Chips with Live Balances
                    MethodWalletSelector(
                        selected = method,
                        walletBalance = selectedWallet,
                        currency = currency,
                        options = if (tabIndex == 0) listOf(WalletMethod.CASH, WalletMethod.ELECTRONIC) else WalletMethod.entries,
                        onSelect = {
                            method = it
                            methodAutoPredicted = false
                        },
                        autoPredicted = methodAutoPredicted
                    )

                    // Category Visual Icon Chips (Expense only)
                    if (tabIndex == 0) {
                        CategoryChipPicker(
                            selected = category,
                            categories = if (adaptiveProfile.enabled) adaptiveProfile.orderedCategories else ExpenseCategories.all,
                            autoSuggested = categoryAutoSuggested,
                            onSelect = {
                                category = it
                                categoryAutoSuggested = false
                            }
                        )
                    }

                    // Note field + quick recent notes
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = note,
                            onValueChange = { updated ->
                                note = updated
                                if (tabIndex == 0 && updated.trim().length >= 2) {
                                    val guessed = FinanceEngine.guessCategory(updated, state.transactions, allowLearn = true)
                                    if (guessed != "أخرى") {
                                        category = guessed
                                        categoryAutoSuggested = true
                                    }
                                }
                            },
                            label = { Text("ملاحظة (اختياري)") },
                            trailingIcon = {
                                if (note.isNotEmpty()) {
                                    IconButton(onClick = { note = "" }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "مسح الملاحظة",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sheet_note_input"),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { doSave(keepOpen = false) })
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
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            note = quickNote
                                            val guessed = FinanceEngine.guessCategory(quickNote, state.transactions, allowLearn = true)
                                            if (guessed != "أخرى") {
                                                category = guessed
                                                categoryAutoSuggested = true
                                            }
                                            val predicted = FinanceEngine.predictMethod(
                                                note = quickNote,
                                                category = category,
                                                currency = currency,
                                                amount = numericAmount,
                                                isIncome = false,
                                                state = state
                                            )
                                            if (predicted != null) {
                                                method = predicted
                                                methodAutoPredicted = true
                                            }
                                        },
                                        tonalSelected = true
                                    )
                                }
                            }
                        }
                    }

                    // 1-Tap Date Selector + Native DatePickerDialog
                    SmartDatePickerRow(
                        dateText = dateText,
                        onDateChange = { dateText = it }
                    )

                    // Collapsible Merchant Price Comparison (keeps default form clean)
                    if (tabIndex == 0) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { showMerchantPrice = !showMerchantPrice },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CompareArrows,
                                            contentDescription = null,
                                            tint = sem.muted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "مقارنة سعر التاجر (اختياري)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = sem.muted
                                        )
                                    }
                                    Icon(
                                        imageVector = if (showMerchantPrice) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = sem.muted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            AnimatedVisibility(visible = showMerchantPrice) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = priceAmountText,
                                            onValueChange = { priceAmountText = it },
                                            label = { Text("سعر التاجر") },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            shape = RoundedCornerShape(13.dp)
                                        )
                                        CurrencyTogglePill(
                                            selected = priceCurrency,
                                            onSelect = { priceCurrency = it }
                                        )
                                    }
                                    val pa = parsePositiveAmount(priceAmountText)
                                    if (pa > 0 && numericAmount > 0) {
                                        val r = FinanceEngine.convert(pa, priceCurrency, currency, settings)
                                        if (r != null) {
                                            val diffWord = if (numericAmount > r) "أكثر" else "أقل"
                                            Text(
                                                text = "سعر التاجر يعادل ${FinanceEngine.formatCurrency(r, currency)}، ودفعت $diffWord بـ ${FinanceEngine.formatCurrency(abs(numericAmount - r), currency)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = sem.muted
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    WalletImpactHint(
                        currentBalance = selectedWallet.amountFor(method),
                        deltaAmount = numericAmount,
                        isExpense = tabIndex == 0,
                        currency = currency
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            // Sticky Action Bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                tonalElevation = 3.dp,
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (tabIndex != 2 && onSaveExpenseOrIncomeKeepOpen != null) {
                        OutlinedButton(
                            onClick = { doSave(keepOpen = true) },
                            enabled = numericAmount > 0.0,
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .testTag("sheet_save_another_button"),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("حفظ وأخرى", maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("إلغاء")
                        }
                    }
                    Button(
                        onClick = { doSave(keepOpen = false) },
                        enabled = numericAmount > 0.0,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("sheet_save_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = if (numericAmount > 0.0) {
                                "حفظ ${FinanceEngine.formatCurrency(numericAmount, currency)}"
                            } else {
                                "أدخل المبلغ"
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
    var amountText by remember { mutableStateOf(formatEntryNumber(tx.amount)) }
    var currency by remember { mutableStateOf(tx.currency) }
    var method by remember { mutableStateOf(tx.method) }
    var category by remember { mutableStateOf(tx.category ?: "أخرى") }
    var note by remember { mutableStateOf(tx.note) }
    var dateText by remember { mutableStateOf(tx.date) }

    val availableCurrencies = remember(tx.currency) {
        if (tx.currency == CurrencyCode.TRY) CurrencyCode.activeCurrencies + CurrencyCode.TRY
        else CurrencyCode.activeCurrencies
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل الحركة") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("المبلغ") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(13.dp)
                    )
                    CurrencyTogglePill(
                        selected = currency,
                        onSelect = { currency = it },
                        currencies = availableCurrencies
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WalletMethod.entries.forEach { m ->
                        SelectablePillChip(
                            text = m.arabicLabel,
                            selected = method == m,
                            onClick = { method = m },
                            tonalSelected = true
                        )
                    }
                }
                if (tx.type == TransactionType.EXPENSE) {
                    CategoryChipPicker(
                        selected = category,
                        categories = ExpenseCategories.all,
                        autoSuggested = false,
                        onSelect = { category = it }
                    )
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
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp)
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
                SmartDatePickerRow(
                    dateText = dateText,
                    onDateChange = { dateText = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = parsePositiveAmount(amountText)
                    onSave(amt, currency, method, if (tx.type == TransactionType.EXPENSE) category else null, note, dateText)
                },
                enabled = parsePositiveAmount(amountText) > 0.0
            ) {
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
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            CurrencyCode.activeCurrencies.forEach { c ->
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
