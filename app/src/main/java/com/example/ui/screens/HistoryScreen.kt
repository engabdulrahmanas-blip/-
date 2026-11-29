package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionItem
import com.example.domain.model.TransactionType
import com.example.ui.components.MeezaniCard
import com.example.ui.components.SelectablePillChip
import com.example.ui.components.TransactionRow
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.HistoryTypeFilter
import com.example.ui.viewmodel.MeezaniUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    uiState: MeezaniUiState,
    onQueryChange: (String) -> Unit,
    onTypeFilterChange: (HistoryTypeFilter) -> Unit,
    onCategoryFilterChange: (String) -> Unit,
    onCurrencyFilterChange: (CurrencyCode?) -> Unit,
    onOnlyUndocumentedChange: (Boolean) -> Unit,
    onEditTransaction: (TransactionItem) -> Unit,
    onUndoTransaction: (String) -> Unit,
    onQuickCategory: (TransactionItem) -> Unit,
    onExportCsvClick: () -> Unit
) {
    val state = uiState.financeState
    val settings = state.settings
    val sem = LocalSemanticColors.current

    val qNorm = remember(uiState.historyQuery) {
        FinanceEngine.normalizeArabic(uiState.historyQuery.trim())
    }
    val catsUsed = remember(state.transactions) {
        state.transactions
            .filter { it.type == TransactionType.EXPENSE }
            .map { it.category?.ifBlank { "أخرى" } ?: "أخرى" }
            .distinct()
    }

    val filtered = remember(
        state.transactions,
        qNorm,
        uiState.historyTypeFilter,
        uiState.historyCategoryFilter,
        uiState.historyCurrencyFilter,
        uiState.historyOnlyUndocumented
    ) {
        state.transactions.asReversed().filter { t ->
            if (uiState.historyOnlyUndocumented && (t.type != TransactionType.EXPENSE || t.note.isNotBlank())) {
                return@filter false
            }
            val desc = t.note.ifBlank { t.category ?: t.person ?: t.type.arabicLabel }
            val searchable = FinanceEngine.normalizeArabic("$desc ${t.type.arabicLabel} ${t.category.orEmpty()}")
            if (qNorm.isNotBlank() && !searchable.contains(qNorm)) return@filter false
            when (uiState.historyTypeFilter) {
                HistoryTypeFilter.ALL -> Unit
                HistoryTypeFilter.EXPENSE -> if (t.type != TransactionType.EXPENSE) return@filter false
                HistoryTypeFilter.INCOME -> if (t.type != TransactionType.INCOME) return@filter false
                HistoryTypeFilter.TRANSFER -> if (t.type != TransactionType.TRANSFER) return@filter false
                HistoryTypeFilter.DEBT -> if (t.type != TransactionType.LOAN_OUT && t.type != TransactionType.DEBT_PAYMENT) return@filter false
            }
            if (uiState.historyCategoryFilter.isNotBlank()) {
                if (t.type != TransactionType.EXPENSE || (t.category?.ifBlank { "أخرى" } ?: "أخرى") != uiState.historyCategoryFilter) {
                    return@filter false
                }
            }
            if (uiState.historyCurrencyFilter != null && t.currency != uiState.historyCurrencyFilter) {
                return@filter false
            }
            true
        }
    }

    val sumExp = filtered.filter { it.type == TransactionType.EXPENSE }.sumOf { FinanceEngine.txUsd(it, settings) }
    val sumInc = filtered.filter { it.type == TransactionType.INCOME }.sumOf { FinanceEngine.txUsd(it, settings) }

    var catMenuExpanded by remember { mutableStateOf(false) }
    var curMenuExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        item {
            OutlinedTextField(
                value = uiState.historyQuery,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input"),
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = "بحث")
                },
                placeholder = { Text("ابحث في الملاحظات أو الفئات") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HistoryTypeFilter.entries.forEach { f ->
                    SelectablePillChip(
                        text = f.label,
                        selected = uiState.historyTypeFilter == f && !uiState.historyOnlyUndocumented,
                        onClick = {
                            onOnlyUndocumentedChange(false)
                            onTypeFilterChange(f)
                        },
                        modifier = Modifier.testTag("history_filter_${f.name.lowercase()}")
                    )
                }
                if (uiState.undocumentedExpenseCount > 0) {
                    SelectablePillChip(
                        text = "بدون وصف (${uiState.undocumentedExpenseCount})",
                        selected = uiState.historyOnlyUndocumented,
                        onClick = { onOnlyUndocumentedChange(!uiState.historyOnlyUndocumented) },
                        modifier = Modifier.testTag("history_filter_undocumented")
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { catMenuExpanded = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("history_category_filter"),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Text(
                            text = uiState.historyCategoryFilter.ifBlank { "كل الفئات" },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    DropdownMenu(
                        expanded = catMenuExpanded,
                        onDismissRequest = { catMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("كل الفئات") },
                            onClick = {
                                onCategoryFilterChange("")
                                catMenuExpanded = false
                            }
                        )
                        catsUsed.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    onCategoryFilterChange(cat)
                                    catMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { curMenuExpanded = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("history_currency_filter"),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Text(
                            text = uiState.historyCurrencyFilter?.arabicName ?: "كل العملات",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    DropdownMenu(
                        expanded = curMenuExpanded,
                        onDismissRequest = { curMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("كل العملات") },
                            onClick = {
                                onCurrencyFilterChange(null)
                                curMenuExpanded = false
                            }
                        )
                        CurrencyCode.entries.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.arabicName) },
                                onClick = {
                                    onCurrencyFilterChange(c)
                                    curMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        item {
            val summaryText = buildString {
                append("النتائج: ${filtered.size}")
                if (sumExp > 0) append(" · مصاريف: ${FinanceEngine.formatDisplayFromUsd(sumExp, settings)}")
                if (sumInc > 0) append(" · وارد: ${FinanceEngine.formatDisplayFromUsd(sumInc, settings)}")
            }
            Text(
                text = summaryText,
                style = MaterialTheme.typography.bodySmall,
                color = sem.muted
            )
        }

        item {
            MeezaniCard {
                if (filtered.isEmpty()) {
                    Text(
                        text = "لا نتائج مطابقة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
                } else {
                    filtered.forEachIndexed { idx, tx ->
                        TransactionRow(
                            tx = tx,
                            onEdit = { onEditTransaction(tx) },
                            onUndo = { onUndoTransaction(tx.id) },
                            onQuickCategory = { onQuickCategory(tx) }
                        )
                        if (idx < filtered.lastIndex) {
                            HorizontalDivider(color = sem.cardBorder)
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onExportCsvClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("history_export_csv_button"),
                shape = RoundedCornerShape(13.dp)
            ) {
                Icon(Icons.Outlined.Download, contentDescription = "تصدير CSV")
                Spacer(modifier = Modifier.padding(4.dp))
                Text("تصدير CSV")
            }
        }
    }
}
