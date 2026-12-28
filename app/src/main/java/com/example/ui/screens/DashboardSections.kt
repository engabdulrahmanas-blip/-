package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.BudgetAlert
import com.example.domain.model.BudgetSuggestion
import com.example.domain.model.CurrencyCode
import com.example.domain.model.FinanceMetrics
import com.example.domain.model.FinanceSettings
import com.example.domain.model.FxProtectionAlert
import com.example.domain.model.ToneLevel
import com.example.domain.model.TransactionItem
import com.example.domain.model.WalletBalance
import com.example.domain.model.WalletMethod
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IconBadge
import com.example.ui.components.LtrNumberText
import com.example.ui.components.MeezaniCard
import com.example.ui.components.StatusPill
import com.example.ui.components.ToneContainerColor
import com.example.ui.components.ToneOnContainerColor
import com.example.ui.components.ToneProgressBar
import com.example.ui.components.TransactionRow
import com.example.ui.components.categoryIconAndTint
import com.example.ui.theme.HeroEnd
import com.example.ui.theme.HeroGoldGlow
import com.example.ui.theme.HeroMid
import com.example.ui.theme.HeroStart
import com.example.ui.theme.LocalSemanticColors
import kotlin.math.max

@Composable
internal fun TotalBalanceHeroCard(
    metrics: FinanceMetrics,
    wallets: Map<CurrencyCode, WalletBalance>,
    settings: FinanceSettings,
    modifier: Modifier = Modifier
) {
    val heroBrush = Brush.linearGradient(listOf(HeroStart, HeroMid, HeroEnd))
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(heroBrush)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(HeroGoldGlow.copy(alpha = 0.25f), Color.Transparent),
                        center = Offset(size.width * 0.14f, size.height * 0.18f),
                        radius = size.width * 0.55f
                    ),
                    center = Offset(size.width * 0.14f, size.height * 0.18f),
                    radius = size.width * 0.55f
                )
            }
            .padding(20.dp)
            .testTag("dashboard_total_balance_hero")
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "إجمالي الرصيد (${settings.displayCurrency.arabicName})",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.90f)
                )

                Surface(
                    shape = RoundedCornerShape(50),
                    color = HeroEnd.copy(alpha = 0.80f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = Color(0xFFFFEEDA),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${metrics.daysLeft} يوم متبقي",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LtrNumberText(
                text = FinanceEngine.formatDisplayFromUsd(metrics.liquidUsd + metrics.stashUsd, settings),
                color = Color.White,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Multi-currency quick summary pills (USD / TRY / SYP)
            val heroCurrencies = listOf(CurrencyCode.SYP, CurrencyCode.USD) +
                if ((wallets[CurrencyCode.TRY]?.total ?: 0.0) > 0.0) listOf(CurrencyCode.TRY) else emptyList()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                heroCurrencies.forEach { currency ->
                    val total = wallets[currency]?.total ?: 0.0
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_currency_pill_${currency.name.lowercase()}"),
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(
                                text = currency.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFFEEDA).copy(alpha = 0.92f),
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            LtrNumberText(
                                text = FinanceEngine.formatCurrency(total, currency),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HeroSubStatTile(
                    label = "سيولة متاحة",
                    value = FinanceEngine.formatDisplayFromUsd(metrics.liquidUsd, settings),
                    icon = Icons.Rounded.Payments,
                    isGoldAccent = false,
                    modifier = Modifier.weight(1f)
                )
                HeroSubStatTile(
                    label = "المخبأ والادخار",
                    value = FinanceEngine.formatDisplayFromUsd(metrics.stashUsd, settings),
                    icon = Icons.Rounded.Savings,
                    isGoldAccent = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
internal fun MonthlyBudgetProgressCard(
    budgetAlerts: List<BudgetAlert>,
    budgetSuggestions: List<BudgetSuggestion> = emptyList(),
    metrics: FinanceMetrics,
    settings: FinanceSettings,
    onAddBudgetClick: () -> Unit,
    onAcceptBudgetSuggestion: (BudgetSuggestion) -> Unit = {},
    onViewAllPlansClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    val totalBudgetLimitUsd = budgetAlerts.sumOf { it.limitUsd }
    val totalBudgetSpentUsd = budgetAlerts.sumOf { it.spentUsd }
    val hasBudgets = totalBudgetLimitUsd > 0.0

    val overallPct = if (hasBudgets) {
        ((totalBudgetSpentUsd / totalBudgetLimitUsd) * 100.0).toInt().coerceAtLeast(0)
    } else if (metrics.incomeUsd > 0.0) {
        ((metrics.spentUsd / metrics.incomeUsd) * 100.0).toInt().coerceAtLeast(0)
    } else if (metrics.spentUsd + metrics.liquidUsd > 0.0) {
        ((metrics.spentUsd / (metrics.spentUsd + metrics.liquidUsd)) * 100.0).toInt().coerceAtLeast(0)
    } else {
        0
    }

    val overallTone = when {
        overallPct >= 100 -> ToneLevel.ALERT
        overallPct >= 80 -> ToneLevel.WARN
        else -> ToneLevel.GOOD
    }

    MeezaniCard(modifier = modifier.testTag("dashboard_monthly_budgets_card")) {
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
                    icon = Icons.Rounded.TrackChanges,
                    tint = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    size = 36.dp,
                    iconSize = 18.dp,
                    cornerRadius = 12.dp
                )
                Column {
                    Text(
                        text = "تقدّم الميزانية الشهرية",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (hasBudgets) "${budgetAlerts.size} ميزانيات نشطة هذا الشهر" else "متابعة الإنفاق الشهري",
                        style = MaterialTheme.typography.labelSmall,
                        color = sem.muted
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onAddBudgetClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("home_add_budget_button"),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, sem.cardBorder),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("+ ميزانية", style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Overall monthly budget progress summary strip
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, sem.cardBorder)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasBudgets) "إجمالي الميزانيات المحددة" else "إجمالي إنفاق الشهر",
                            style = MaterialTheme.typography.labelMedium,
                            color = sem.muted
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        val totalRefUsd = when {
                            hasBudgets -> totalBudgetLimitUsd
                            metrics.incomeUsd > 0.0 -> metrics.incomeUsd
                            else -> metrics.spentUsd + metrics.liquidUsd
                        }
                        val spentValUsd = if (hasBudgets) totalBudgetSpentUsd else metrics.spentUsd
                        LtrNumberText(
                            text = "${FinanceEngine.formatDisplayFromUsd(spentValUsd, settings)} / ${FinanceEngine.formatDisplayFromUsd(totalRefUsd, settings)}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    StatusPill(
                        text = if (overallPct >= 100) "تجاوز ${overallPct - 100}٪" else "$overallPct٪ مستخدم",
                        color = ToneOnContainerColor(overallTone),
                        containerColor = ToneContainerColor(overallTone)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                ToneProgressBar(
                    progress = (overallPct / 100f).coerceIn(0f, 1f),
                    tone = overallTone,
                    heightDp = 8
                )
            }
        }

        if (budgetAlerts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            budgetAlerts.forEachIndexed { idx, alert ->
                val tone = when {
                    alert.isOver -> ToneLevel.ALERT
                    alert.isWarning -> ToneLevel.WARN
                    else -> ToneLevel.GOOD
                }
                val (catIcon, _) = categoryIconAndTint(alert.category)
                val dailyLeftUsd = (alert.limitUsd - alert.spentUsd) / max(1, metrics.daysLeft)
                val remPct = (100 - alert.percent).coerceAtLeast(0)
                val overPct = (alert.percent - 100).coerceAtLeast(1)

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            IconBadge(
                                icon = catIcon,
                                tint = ToneOnContainerColor(tone),
                                containerColor = ToneContainerColor(tone),
                                size = 34.dp,
                                iconSize = 17.dp,
                                cornerRadius = 11.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = alert.category,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (alert.isOver) {
                                        "تجاوز بـ ${FinanceEngine.formatDisplayFromUsd(alert.spentUsd - alert.limitUsd, settings)}"
                                    } else {
                                        "متبقي ${FinanceEngine.formatDisplayFromUsd(dailyLeftUsd, settings)}/يوم"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (alert.isOver) sem.alert else sem.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            LtrNumberText(
                                text = "${FinanceEngine.formatDisplayFromUsd(alert.spentUsd, settings)} / ${FinanceEngine.formatCurrency(alert.budget.amount, alert.budget.currency)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            StatusPill(
                                text = if (alert.isOver) "تجاوز $overPct٪" else "متبقي $remPct٪",
                                color = ToneOnContainerColor(tone),
                                containerColor = ToneContainerColor(tone)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    ToneProgressBar(
                        progress = (alert.percent / 100f).coerceIn(0f, 1f),
                        tone = tone,
                        heightDp = 6
                    )
                }

                if (idx < budgetAlerts.lastIndex) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = sem.cardBorder.copy(alpha = 0.65f))
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            TextButton(
                onClick = onViewAllPlansClick,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .minimumInteractiveComponentSize()
                    .testTag("dashboard_view_all_budgets_button")
            ) {
                Text(
                    text = "إدارة الميزانيات والخطط",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "حدّد سقفاً شهرياً لكل فئة لمتابعة التقدّم وتلقي تنبيهات مبكرة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.muted,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Button(
                    onClick = onAddBudgetClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dashboard_empty_add_budget_button"),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("إضافة", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (budgetSuggestions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = sem.cardBorder.copy(alpha = 0.7f))
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "ميزانيات مقترحة بناءً على مصاريفك:",
                style = MaterialTheme.typography.labelMedium,
                color = sem.muted
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                budgetSuggestions.take(3).forEach { suggestion ->
                    val (catIcon, catTint) = categoryIconAndTint(suggestion.category)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, sem.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconBadge(
                                    icon = catIcon,
                                    tint = catTint,
                                    size = 32.dp,
                                    iconSize = 16.dp,
                                    cornerRadius = 10.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = suggestion.category,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "مقترح: ${FinanceEngine.formatCurrency(suggestion.suggestedAmount, suggestion.currency)} (${suggestion.txCount} حركات)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = sem.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { onAcceptBudgetSuggestion(suggestion) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("home_accept_budget_${suggestion.category}"),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text("اعتماد", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FxProtectionBannerCard(
    alert: FxProtectionAlert,
    onOpenTransferClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    MeezaniCard(
        modifier = modifier.testTag("dashboard_fx_protection_card"),
        containerColor = sem.warnContainer.copy(alpha = 0.55f),
        borderColor = sem.warn.copy(alpha = 0.50f),
        contentPadding = 16.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            IconBadge(
                icon = Icons.Rounded.Shield,
                tint = sem.onWarnContainer,
                containerColor = sem.warnContainer,
                size = 38.dp,
                iconSize = 20.dp,
                cornerRadius = 12.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "حماية القوة الشرائية",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    StatusPill(
                        text = "${alert.sharePercent}٪ ${alert.currency.name}",
                        color = sem.onWarnContainer,
                        containerColor = sem.warnContainer
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = alert.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onOpenTransferClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("fx_protection_transfer_button"),
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Rounded.CurrencyExchange, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تحويل للدولار", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
internal fun UndocumentedExpensesBannerCard(
    count: Int,
    onReviewClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    MeezaniCard(
        modifier = modifier.testTag("dashboard_undocumented_card"),
        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.40f),
        contentPadding = 14.dp
    ) {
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
                    icon = Icons.Rounded.EditNote,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    size = 38.dp,
                    iconSize = 20.dp,
                    cornerRadius = 12.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$count مصاريف بدون وصف",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "أضف كلمة قصيرة لرفع دقة التصنيف واكتشاف الأنماط.",
                        style = MaterialTheme.typography.bodySmall,
                        color = sem.muted
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onReviewClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dashboard_fix_undocumented_button"),
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("توثيق", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MultiCurrencyWalletsCard(
    wallets: Map<CurrencyCode, WalletBalance>,
    settings: FinanceSettings,
    onEditWalletsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    MeezaniCard(modifier = modifier.testTag("dashboard_wallets_card")) {
        val activeCurrencies = listOf(CurrencyCode.SYP, CurrencyCode.USD) +
            if ((wallets[CurrencyCode.TRY]?.total ?: 0.0) > 0.0) listOf(CurrencyCode.TRY) else emptyList()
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
                    icon = Icons.Rounded.CurrencyExchange,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    size = 36.dp,
                    iconSize = 18.dp,
                    cornerRadius = 12.dp
                )
                Column {
                    Text("ملخص العملات والمحافظ", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (activeCurrencies.size == 2) "عملتان نشطتان" else "${activeCurrencies.size} عملات نشطة",
                        style = MaterialTheme.typography.labelSmall,
                        color = sem.muted
                    )
                }
            }
            TextButton(
                onClick = onEditWalletsClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dashboard_edit_wallets_button")
            ) {
                Text("تعديل الأرصدة", style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        activeCurrencies.forEachIndexed { idx, c ->
            val wb = wallets[c] ?: WalletBalance(c)
            val symbolBg = when (c) {
                CurrencyCode.USD -> sem.goodContainer
                CurrencyCode.TRY -> MaterialTheme.colorScheme.primaryContainer
                CurrencyCode.SYP -> MaterialTheme.colorScheme.surfaceVariant
            }
            val symbolFg = when (c) {
                CurrencyCode.USD -> MaterialTheme.colorScheme.primary
                CurrencyCode.TRY -> MaterialTheme.colorScheme.primary
                CurrencyCode.SYP -> MaterialTheme.colorScheme.onSurface
            }
            val showEquivalent = c != settings.displayCurrency && wb.total > 0.0 && settings.rate(c) > 0.0
            val equivUsd = FinanceEngine.toUsd(wb.total, c, settings)

            Column(modifier = Modifier.padding(vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(36.dp),
                            shape = RoundedCornerShape(11.dp),
                            color = symbolBg
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = c.symbol,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = symbolFg
                                )
                            }
                        }
                        Column {
                            Text(c.arabicName, style = MaterialTheme.typography.titleSmall)
                            Text(c.name, style = MaterialTheme.typography.labelSmall, color = sem.muted)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        LtrNumberText(
                            text = FinanceEngine.formatCurrency(wb.total, c),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (showEquivalent) {
                            LtrNumberText(
                                text = "≈ ${FinanceEngine.formatDisplayFromUsd(equivUsd, settings)}",
                                color = sem.muted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WalletMethodMiniChip(
                        label = WalletMethod.CASH.arabicLabel,
                        value = FinanceEngine.formatCurrency(wb.cash, c),
                        isGoldAccent = false
                    )
                    WalletMethodMiniChip(
                        label = WalletMethod.ELECTRONIC.arabicLabel,
                        value = FinanceEngine.formatCurrency(wb.electronic, c),
                        isGoldAccent = false
                    )
                    WalletMethodMiniChip(
                        label = WalletMethod.STASH.arabicLabel,
                        value = FinanceEngine.formatCurrency(wb.stash, c),
                        isGoldAccent = true
                    )
                }
            }
            if (idx < activeCurrencies.lastIndex) {
                HorizontalDivider(color = sem.cardBorder)
            }
        }
    }
}

@Composable
internal fun RecentTransactionsCard(
    transactions: List<TransactionItem>,
    onNavigateToHistory: () -> Unit,
    onOpenAddModal: () -> Unit,
    onEditTransaction: (TransactionItem) -> Unit,
    onUndoTransaction: (String) -> Unit,
    onQuickCategory: (TransactionItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    val recent = remember(transactions) {
        FinanceEngine.sortTransactionsChronologically(transactions).take(5)
    }

    if (recent.isEmpty()) {
        MeezaniCard(modifier = modifier.testTag("dashboard_recent_transactions_card")) {
            EmptyStateCard(
                icon = Icons.Rounded.ReceiptLong,
                title = "لا حركات مسجلة بعد",
                subtitle = "سجّل أول مصروف أو دخل ليظهر هنا فوراً مع تحديث الأرصدة والميزانيات."
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onOpenAddModal,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("dashboard_empty_add_tx_button"),
                shape = RoundedCornerShape(50)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("تسجيل أول حركة", style = MaterialTheme.typography.labelLarge)
            }
        }
    } else {
        MeezaniCard(modifier = modifier.testTag("dashboard_recent_transactions_card")) {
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
                        icon = Icons.Rounded.ReceiptLong,
                        tint = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        size = 36.dp,
                        iconSize = 18.dp,
                        cornerRadius = 12.dp
                    )
                    Column {
                        Text(
                            text = "آخر الحركات",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "عرض أحدث ${recent.size} من ${transactions.size} حركة",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.muted
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onNavigateToHistory,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("home_all_history_button"),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, sem.cardBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("كل السجل", style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            recent.forEachIndexed { idx, tx ->
                TransactionRow(
                    tx = tx,
                    onEdit = { onEditTransaction(tx) },
                    onUndo = { onUndoTransaction(tx.id) },
                    onQuickCategory = { onQuickCategory(tx) }
                )
                if (idx < recent.lastIndex) {
                    HorizontalDivider(color = sem.cardBorder.copy(alpha = 0.65f))
                }
            }
        }
    }
}

@Composable
internal fun HeroSubStatTile(
    label: String,
    value: String,
    icon: ImageVector,
    isGoldAccent: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isGoldAccent) HeroGoldGlow.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.15f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isGoldAccent) Color(0xFFFFEEDA) else Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LtrNumberText(
                text = value,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
internal fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalSemanticColors.current.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            IconBadge(
                icon = icon,
                tint = tint,
                size = 34.dp,
                iconSize = 18.dp,
                cornerRadius = 11.dp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun SimpleSummaryStatCard(
    title: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    containerColor: Color,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    MeezaniCard(modifier = modifier, contentPadding = 16.dp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconBadge(
                icon = icon,
                tint = tint,
                containerColor = containerColor,
                size = 36.dp,
                iconSize = 18.dp,
                cornerRadius = 12.dp
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        LtrNumberText(
            text = value,
            color = valueColor,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
internal fun WalletMethodMiniChip(
    label: String,
    value: String,
    isGoldAccent: Boolean = false,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = if (isGoldAccent) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.background,
        border = if (isGoldAccent) null else BorderStroke(1.dp, sem.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isGoldAccent) MaterialTheme.colorScheme.onSecondaryContainer else sem.muted,
                maxLines = 1
            )
            LtrNumberText(
                text = value,
                color = if (isGoldAccent) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
