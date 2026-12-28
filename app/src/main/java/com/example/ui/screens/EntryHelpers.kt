package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.engine.AdaptiveLearningEngine
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyCode
import com.example.domain.model.WalletBalance
import com.example.domain.model.WalletMethod
import com.example.ui.components.LtrNumberText
import com.example.ui.components.categoryIconAndTint
import com.example.ui.theme.LocalSemanticColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

internal fun formatEntryNumber(value: Double): String {
    if (value <= 0.0) return ""
    return if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}

internal fun parsePositiveAmount(text: String): Double {
    return FinanceEngine.normalizeDigitsOnly(text)
        .replace(',', '.')
        .trim()
        .toDoubleOrNull()
        ?.takeIf { it > 0.0 }
        ?: 0.0
}

@Composable
internal fun EntryTabSwitcher(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    val items = listOf(
        Triple(0, "مصروف", Icons.Rounded.ArrowUpward),
        Triple(1, "وارد", Icons.Rounded.ArrowDownward),
        Triple(2, "صرافة", Icons.Rounded.SwapHoriz)
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, sem.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items.forEach { (idx, label, icon) ->
                val selected = selectedIndex == idx
                val activeBg = when (idx) {
                    0 -> MaterialTheme.colorScheme.errorContainer
                    1 -> sem.goodContainer
                    else -> MaterialTheme.colorScheme.primaryContainer
                }
                val activeFg = when (idx) {
                    0 -> MaterialTheme.colorScheme.onErrorContainer
                    1 -> sem.good
                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                }
                val bg by animateColorAsState(
                    targetValue = if (selected) activeBg else Color.Transparent,
                    animationSpec = spring(),
                    label = "tabBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) activeFg else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = spring(),
                    label = "tabFg"
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(idx) }
                        .testTag("entry_tab_$idx"),
                    shape = RoundedCornerShape(14.dp),
                    color = bg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = fg,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CurrencyTogglePill(
    selected: CurrencyCode,
    onSelect: (CurrencyCode) -> Unit,
    modifier: Modifier = Modifier,
    currencies: List<CurrencyCode> = CurrencyCode.activeCurrencies
) {
    val sem = LocalSemanticColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, sem.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            currencies.forEach { c ->
                val isSelected = selected == c
                val bg by animateColorAsState(
                    if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = spring(),
                    label = "curBg"
                )
                val fg by animateColorAsState(
                    if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = spring(),
                    label = "curFg"
                )
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .clickable { onSelect(c) }
                        .testTag("currency_toggle_${c.name.lowercase()}"),
                    shape = RoundedCornerShape(11.dp),
                    color = bg
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = c.symbol,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MethodWalletSelector(
    selected: WalletMethod,
    walletBalance: WalletBalance,
    currency: CurrencyCode,
    options: List<WalletMethod>,
    onSelect: (WalletMethod) -> Unit,
    modifier: Modifier = Modifier,
    autoPredicted: Boolean = false
) {
    val sem = LocalSemanticColors.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "المحفظة",
                style = MaterialTheme.typography.labelMedium,
                color = sem.muted
            )
            if (autoPredicted) {
                Text(
                    text = "✨ اختيار تلقائي من عادتك",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { m ->
                val isSelected = selected == m
                val icon: ImageVector = when (m) {
                    WalletMethod.CASH -> Icons.Rounded.Payments
                    WalletMethod.ELECTRONIC -> Icons.Rounded.CreditCard
                    WalletMethod.STASH -> Icons.Rounded.Savings
                }
                val bal = walletBalance.amountFor(m)
                val bg by animateColorAsState(
                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    animationSpec = spring(),
                    label = "metBg"
                )
                val border = if (isSelected) MaterialTheme.colorScheme.primary else sem.cardBorder
                val fg = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(m) }
                        .testTag("method_chip_${m.key}"),
                    shape = RoundedCornerShape(14.dp),
                    color = bg,
                    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, border)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = m.arabicLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        LtrNumberText(
                            text = FinanceEngine.formatCurrency(bal, currency),
                            color = if (isSelected) fg.copy(alpha = 0.85f) else sem.muted,
                            fontSize = MaterialTheme.typography.labelSmall.fontSize,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AmountPresetChips(
    currency: CurrencyCode,
    currentAmount: Double,
    onAddPreset: (Double) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    learnedAmounts: List<Double> = emptyList(),
    onSetExact: ((Double) -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val presets = remember(currency) {
        when (currency) {
            CurrencyCode.SYP -> listOf(500.0, 1000.0, 5000.0, 10000.0, 25000.0)
            else -> listOf(1.0, 5.0, 10.0, 20.0, 50.0)
        }
    }
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(vertical = 2.dp)
    ) {
        if (onSetExact != null && learnedAmounts.isNotEmpty()) {
            items(learnedAmounts, key = { "learned_$it" }) { exact ->
                val label = "★ ${AdaptiveLearningEngine.formatCompactAmount(exact, currency)}"
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSetExact(exact)
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        items(presets, key = { it }) { step ->
            val label = if (currency == CurrencyCode.SYP && step >= 1000.0) {
                "+${(step / 1000.0).toInt()} ألف"
            } else {
                "+${step.toInt()}"
            }
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAddPreset(step)
                    },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1
                    )
                }
            }
        }
        if (currentAmount > 0.0) {
            item(key = "reset") {
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onReset()
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "تصفير المبلغ",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "تصفير",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryChipPicker(
    selected: String,
    categories: List<String>,
    autoSuggested: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "الفئة",
                    style = MaterialTheme.typography.labelMedium,
                    color = sem.muted
                )
                if (autoSuggested) {
                    Text(
                        text = "✨ مقترحة",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            TextButton(
                onClick = { expanded = !expanded },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = if (expanded) "إخفاء" else "عرض الكل",
                    style = MaterialTheme.typography.labelSmall
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        val ordered = remember(selected, categories) {
            listOf(selected) + categories.filter { it != selected }
        }

        if (!expanded) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(ordered, key = { it }) { cat ->
                    CategoryPillItem(
                        category = cat,
                        selected = cat == selected,
                        onClick = { onSelect(cat) }
                    )
                }
            }
        } else {
            AnimatedVisibility(visible = true) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        CategoryPillItem(
                            category = cat,
                            selected = cat == selected,
                            onClick = {
                                onSelect(cat)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryPillItem(
    category: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val sem = LocalSemanticColors.current
    val (icon, tint) = categoryIconAndTint(category)
    val bg by animateColorAsState(
        if (selected) tint.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        animationSpec = spring(),
        label = "catBg"
    )
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(13.dp),
        color = bg,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) tint else sem.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = category,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) tint else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SmartDatePickerRow(
    dateText: String,
    onDateChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    val today = remember { FinanceEngine.todayStr() }
    val yesterday = remember { FinanceEngine.daysAgoStr(1) }
    val twoDaysAgo = remember { FinanceEngine.daysAgoStr(2) }
    var showPicker by remember { mutableStateOf(false) }

    val isCustom = dateText != today && dateText != yesterday && dateText != twoDaysAgo

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "التاريخ",
            style = MaterialTheme.typography.labelMedium,
            color = sem.muted
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DateQuickChip("اليوم", dateText == today) { onDateChange(today) }
            DateQuickChip("أمس", dateText == yesterday) { onDateChange(yesterday) }
            DateQuickChip("قبل أمس", dateText == twoDaysAgo) { onDateChange(twoDaysAgo) }
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .clickable { showPicker = true }
                    .testTag("entry_date_custom_button"),
                shape = RoundedCornerShape(13.dp),
                color = if (isCustom) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(
                    if (isCustom) 1.5.dp else 1.dp,
                    if (isCustom) MaterialTheme.colorScheme.primary else sem.cardBorder
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = "اختيار تاريخ",
                        tint = if (isCustom) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isCustom) dateText else "تقويم",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isCustom) FontWeight.Bold else FontWeight.Medium,
                        color = if (isCustom) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    if (showPicker) {
        val initialMillis = remember(dateText) {
            runCatching {
                LocalDate.parse(dateText)
                    .atStartOfDay(ZoneOffset.UTC)
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toString()
                            onDateChange(picked)
                        }
                        showPicker = false
                    }
                ) {
                    Text("اختيار")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("إلغاء") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun DateQuickChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val sem = LocalSemanticColors.current
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(13.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else sem.cardBorder
        )
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
internal fun WalletImpactHint(
    currentBalance: Double,
    deltaAmount: Double,
    isExpense: Boolean,
    currency: CurrencyCode
) {
    val sem = LocalSemanticColors.current
    if (deltaAmount <= 0.0) return
    val after = if (isExpense) currentBalance - deltaAmount else currentBalance + deltaAmount
    val insufficient = isExpense && deltaAmount > currentBalance
    val color = if (insufficient) MaterialTheme.colorScheme.error else sem.muted
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (insufficient) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AccountBalanceWallet,
                contentDescription = null,
                tint = if (insufficient) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (insufficient) {
                    "تنبيه: المبلغ أكبر من رصيد المحفظة (${FinanceEngine.formatCurrency(currentBalance, currency)})"
                } else {
                    "الرصيد بعد العملية: ${FinanceEngine.formatCurrency(after, currency)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = color,
                fontWeight = if (insufficient) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}
