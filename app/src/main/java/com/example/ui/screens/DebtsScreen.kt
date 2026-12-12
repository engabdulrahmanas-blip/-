package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.DebtItem
import com.example.domain.model.DebtType
import com.example.domain.model.ToneLevel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IconBadge
import com.example.ui.components.LtrNumberText
import com.example.ui.components.MeezaniCard
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.SelectablePillChip
import com.example.ui.components.StatusPill
import com.example.ui.components.ToneProgressBar
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.MeezaniUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DebtsScreen(
    uiState: MeezaniUiState,
    onAddDebtClick: () -> Unit,
    onQuickAddDebtForPerson: (String) -> Unit = {},
    onPayDebtClick: (DebtItem) -> Unit,
    onDeleteDebt: (String) -> Unit
) {
    val state = uiState.financeState
    val settings = state.settings
    val sem = LocalSemanticColors.current

    val activeDebts = state.debts.filter { it.remaining > 0.0 }
    val settledDebts = state.debts.filter { it.remaining <= 0.0 }
    val receivableUsd = activeDebts
        .filter { it.type == DebtType.RECEIVABLE }
        .sumOf { FinanceEngine.toUsd(it.remaining, it.currency, settings) }
    val payableUsd = activeDebts
        .filter { it.type == DebtType.PAYABLE }
        .sumOf { FinanceEngine.toUsd(it.remaining, it.currency, settings) }

    var showSettled by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeaderRow(
                title = "الديون والسلف",
                icon = Icons.Rounded.Handshake,
                actionLabel = "+ دين جديد",
                actionTestTag = "debts_add_button",
                onActionClick = onAddDebtClick
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                MeezaniCard(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconBadge(
                            icon = Icons.Rounded.ArrowDownward,
                            tint = sem.good,
                            size = 28.dp,
                            iconSize = 15.dp,
                            cornerRadius = 8.dp
                        )
                        Text("لك عند الناس", style = MaterialTheme.typography.bodySmall, color = sem.muted)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LtrNumberText(
                        text = FinanceEngine.formatDisplayFromUsd(receivableUsd, settings),
                        color = sem.good,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                MeezaniCard(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconBadge(
                            icon = Icons.Rounded.ArrowUpward,
                            tint = sem.alert,
                            size = 28.dp,
                            iconSize = 15.dp,
                            cornerRadius = 8.dp
                        )
                        Text("عليك للناس", style = MaterialTheme.typography.bodySmall, color = sem.muted)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LtrNumberText(
                        text = FinanceEngine.formatDisplayFromUsd(payableUsd, settings),
                        color = sem.alert,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        val debtStats = uiState.debtStats
        if (debtStats.frequentPeople.isNotEmpty() || debtStats.settledCount > 0) {
            item {
                MeezaniCard(contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "سلفة سريعة وأداء التحصيل",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        debtStats.averageSettlementDays?.let { avgDays ->
                            StatusPill(
                                text = "متوسط السداد: $avgDays يوم",
                                color = sem.onGoodContainer,
                                containerColor = sem.goodContainer,
                                icon = Icons.Rounded.Schedule
                            )
                        }
                    }
                    if (debtStats.frequentPeople.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "أشخاص متكررون (اضغط لتسجيل سلفة سريعة):",
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.muted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            debtStats.frequentPeople.forEach { person ->
                                SelectablePillChip(
                                    text = person,
                                    selected = false,
                                    leadingIcon = Icons.Rounded.Person,
                                    onClick = { onQuickAddDebtForPerson(person) },
                                    modifier = Modifier.testTag("debt_quick_person_$person")
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeDebts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.CheckCircle,
                    title = "لا ديون نشطة حالياً",
                    subtitle = "سجلّك خالٍ من الديون المفتوحة، يمكنك إضافة سلفة أو دين جديد من الأعلى."
                )
            }
        } else {
            items(activeDebts, key = { it.id }) { debt ->
                DebtCard(
                    debt = debt,
                    onPayClick = { onPayDebtClick(debt) },
                    onDeleteClick = { onDeleteDebt(debt.id) }
                )
            }
        }

        if (settledDebts.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { showSettled = !showSettled }
                        .padding(vertical = 6.dp)
                        .testTag("debts_toggle_settled"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الديون المسددة ✓ (${settledDebts.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = sem.muted
                    )
                    Icon(
                        imageVector = if (showSettled) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (showSettled) "إخفاء المسددة" else "عرض المسددة",
                        tint = sem.muted
                    )
                }
                AnimatedVisibility(visible = showSettled) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        settledDebts.forEach { debt ->
                            DebtCard(
                                debt = debt,
                                onPayClick = {},
                                onDeleteClick = { onDeleteDebt(debt.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DebtCard(
    debt: DebtItem,
    onPayClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val sem = LocalSemanticColors.current
    val isPayable = debt.type == DebtType.PAYABLE
    val progress = if (debt.total > 0) (1.0 - debt.remaining / debt.total).toFloat().coerceIn(0f, 1f) else 1f
    val duePart = if (!debt.dueDate.isNullOrBlank()) " · استحقاق ${debt.dueDate}" else ""

    MeezaniCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(debt.person, style = MaterialTheme.typography.titleSmall)
            StatusPill(
                text = if (isPayable) "عليّ" else "لي",
                color = if (isPayable) sem.alert else sem.good
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LtrNumberText(
            text = FinanceEngine.formatCurrency(debt.remaining, debt.currency),
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(modifier = Modifier.height(8.dp))
        ToneProgressBar(
            progress = progress,
            tone = if (debt.remaining <= 0.0) ToneLevel.GOOD else null
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "من ${FinanceEngine.formatCurrency(debt.total, debt.currency)}$duePart · ${debt.date}",
                style = MaterialTheme.typography.bodySmall,
                color = sem.muted,
                modifier = Modifier.weight(1f)
            )
            if (debt.remaining > 0.0) {
                Button(
                    onClick = onPayClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("debt_pay_${debt.id}"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("تسجيل دفعة", style = MaterialTheme.typography.labelMedium)
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(text = "مسدد ✓", color = sem.good)
                    OutlinedButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("حذف", style = MaterialTheme.typography.labelSmall, color = sem.alert)
                    }
                }
            }
        }
    }
}
