package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionItem
import com.example.domain.model.TransactionType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LtrNumberText
import com.example.ui.components.MeezaniCard
import com.example.ui.components.SelectablePillChip
import com.example.ui.components.StatusPill
import com.example.ui.components.TransactionRow
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.HistoryTypeFilter
import com.example.ui.viewmodel.MeezaniUiState
import java.time.LocalDate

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
    onExportCsvClick: () -> Unit,
    onShareMonthlyReport: () -> Unit,
    onLoadMorePage: () -> Unit = {}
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
        FinanceEngine.sortTransactionsChronologically(state.transactions).filter { t ->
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

    val pagedFiltered = remember(filtered, uiState.historyVisibleLimit) {
        filtered.take(uiState.historyVisibleLimit)
    }

    val groupedByDate = remember(pagedFiltered) {
        val map = LinkedHashMap<String, MutableList<TransactionItem>>()
        pagedFiltered.forEach { tx ->
            map.getOrPut(tx.date) { mutableListOf() }.add(tx)
        }
        map.entries.map { it.key to it.value.toList() }
    }

    val todayStr = remember { FinanceEngine.todayStr() }
    val yesterdayStr = remember { LocalDate.now().minusDays(1).toString() }

    val sumExp = remember(filtered, settings) {
        filtered.filter { it.type == TransactionType.EXPENSE }.sumOf { FinanceEngine.txUsd(it, settings) }
    }
    val sumInc = remember(filtered, settings) {
        filtered.filter { it.type == TransactionType.INCOME }.sumOf { FinanceEngine.txUsd(it, settings) }
    }
    val netPeriodUsd = sumInc - sumExp

    var catMenuExpanded by remember { mutableStateOf(false) }
    var curMenuExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Stitch Full-Pill Search Bar
        item {
            OutlinedTextField(
                value = uiState.historyQuery,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input"),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "بحث",
                        tint = sem.muted
                    )
                },
                trailingIcon = {
                    if (uiState.historyQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "مسح البحث")
                        }
                    }
                },
                placeholder = {
                    Text(
                        text = "ابحث في الحركات أو الفئات أو الملاحظات...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = sem.muted
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(50),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = sem.cardBorder,
                    focusedBorderColor = MaterialTheme.colorScheme.primary
                )
            )
        }

        // Scrollable Type Filter Pills
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(HistoryTypeFilter.entries) { f ->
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
                    item {
                        SelectablePillChip(
                            text = "بدون وصف (${uiState.undocumentedExpenseCount})",
                            selected = uiState.historyOnlyUndocumented,
                            onClick = { onOnlyUndocumentedChange(!uiState.historyOnlyUndocumented) },
                            modifier = Modifier.testTag("history_filter_undocumented")
                        )
                    }
                }
            }
        }

        // Compact Dropdown Pill Filters (Category & Currency)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    val isCatActive = uiState.historyCategoryFilter.isNotBlank()
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable { catMenuExpanded = true }
                            .testTag("history_category_filter"),
                        shape = RoundedCornerShape(50),
                        color = if (isCatActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isCatActive) MaterialTheme.colorScheme.primary else sem.cardBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Category,
                                    contentDescription = null,
                                    tint = if (isCatActive) MaterialTheme.colorScheme.primary else sem.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = uiState.historyCategoryFilter.ifBlank { "كل الفئات" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isCatActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "اختيار الفئة",
                                tint = sem.muted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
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
                    val isCurActive = uiState.historyCurrencyFilter != null
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable { curMenuExpanded = true }
                            .testTag("history_currency_filter"),
                        shape = RoundedCornerShape(50),
                        color = if (isCurActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isCurActive) MaterialTheme.colorScheme.primary else sem.cardBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CurrencyExchange,
                                    contentDescription = null,
                                    tint = if (isCurActive) MaterialTheme.colorScheme.primary else sem.muted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = uiState.historyCurrencyFilter?.arabicName ?: "كل العملات",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isCurActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "اختيار العملة",
                                tint = sem.muted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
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
                        val filterCurrencies = remember(state.transactions) {
                            if (state.transactions.any { it.currency == CurrencyCode.TRY }) {
                                CurrencyCode.activeCurrencies + CurrencyCode.TRY
                            } else {
                                CurrencyCode.activeCurrencies
                            }
                        }
                        filterCurrencies.forEach { c ->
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

        // Stitch Net Period Summary & Share/CSV Action Card
        item {
            MeezaniCard(contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (filtered.size > pagedFiltered.size) {
                                "صافي الفترة (${pagedFiltered.size} من ${filtered.size} · 20/صفحة)"
                            } else {
                                "صافي الفترة (${filtered.size} حركة)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = sem.muted
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val signPrefix = if (netPeriodUsd > 0.005) "+" else if (netPeriodUsd < -0.005) "-" else ""
                        LtrNumberText(
                            text = signPrefix + FinanceEngine.formatDisplayFromUsd(kotlin.math.abs(netPeriodUsd), settings),
                            color = if (netPeriodUsd >= 0) sem.good else sem.alert,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (sumInc > 0) {
                            StatusPill(
                                text = "+ ${FinanceEngine.formatDisplayFromUsd(sumInc, settings)}",
                                color = sem.onGoodContainer,
                                containerColor = sem.goodContainer
                            )
                        }
                        if (sumExp > 0) {
                            StatusPill(
                                text = "- ${FinanceEngine.formatDisplayFromUsd(sumExp, settings)}",
                                color = sem.onAlertContainer,
                                containerColor = sem.alertContainer
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = sem.cardBorder.copy(alpha = 0.7f))
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onShareMonthlyReport,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("history_share_report_button"),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "مشاركة التقرير الشهري",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("مشاركة التقرير", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onExportCsvClick,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("history_export_csv_button"),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, sem.cardBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = "تصدير CSV",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تصدير CSV", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Date-Grouped Transactions
        if (groupedByDate.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.SearchOff,
                    title = "لا نتائج مطابقة",
                    subtitle = "جرّب تغيير كلمة البحث أو تصفية الفئة والعملة."
                )
            }
        } else {
            items(groupedByDate, key = { (date, _) -> "day_$date" }) { (date, dayTxs) ->
                val dateHeader = when (date) {
                    todayStr -> "اليوم · $date"
                    yesterdayStr -> "أمس · $date"
                    else -> date
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dateHeader,
                            style = MaterialTheme.typography.labelMedium,
                            color = sem.muted,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${dayTxs.size} حركات",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.muted
                        )
                    }
                    MeezaniCard(contentPadding = 0.dp) {
                        dayTxs.forEachIndexed { idx, tx ->
                            TransactionRow(
                                tx = tx,
                                onEdit = { onEditTransaction(tx) },
                                onUndo = { onUndoTransaction(tx.id) },
                                onQuickCategory = { onQuickCategory(tx) },
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                            if (idx < dayTxs.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    color = sem.cardBorder.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }
                }
            }
            if (filtered.size > pagedFiltered.size) {
                item {
                    val remaining = filtered.size - pagedFiltered.size
                    val nextBatch = minOf(20, remaining)
                    FilledTonalButton(
                        onClick = onLoadMorePage,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("history_load_more_button"),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("عرض $nextBatch حركة إضافية (المتبقي $remaining)")
                    }
                }
            }
        }
    }
}
