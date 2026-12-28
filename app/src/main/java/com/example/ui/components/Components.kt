package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.DebtType
import com.example.domain.model.ToneLevel
import com.example.domain.model.TransactionItem
import com.example.domain.model.TransactionType
import com.example.ui.theme.DisplayNumericFamily
import com.example.ui.theme.LocalSemanticColors
import kotlinx.coroutines.delay

@Composable
fun AnimatedEntrance(
    delayMillis: Int = 0,
    content: @Composable () -> Unit
) {
    val progress = remember { androidx.compose.animation.core.Animatable(0f) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val slideOffsetPx = remember(density) { with(density) { 14.dp.toPx() } }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) delay(delayMillis.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 260,
                easing = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
            )
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = progress.value
                alpha = p
                translationY = (1f - p) * slideOffsetPx
            }
    ) {
        content()
    }
}

@Composable
fun MeezaniCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = LocalSemanticColors.current.cardBorder,
    elevationDp: Dp = 0.dp,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = elevationDp)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun IconBadge(
    icon: ImageVector,
    contentDescription: String? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = tint.copy(alpha = 0.12f),
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    cornerRadius: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    icon: ImageVector? = null,
    containerColor: Color = color.copy(alpha = 0.13f),
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(1.dp, color.copy(alpha = 0.18f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = text,
                color = color,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    MeezaniCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            IconBadge(
                icon = icon,
                tint = MaterialTheme.colorScheme.primary,
                size = 48.dp,
                iconSize = 24.dp,
                cornerRadius = 15.dp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = sem.muted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun categoryIconAndTint(
    category: String?,
    type: TransactionType = TransactionType.EXPENSE
): Pair<ImageVector, Color> {
    val sem = LocalSemanticColors.current
    return when (type) {
        TransactionType.INCOME -> Icons.Rounded.ArrowDownward to sem.good
        TransactionType.TRANSFER -> Icons.Rounded.SwapHoriz to MaterialTheme.colorScheme.tertiary
        TransactionType.LOAN_OUT, TransactionType.DEBT_PAYMENT -> Icons.Rounded.Handshake to MaterialTheme.colorScheme.secondary
        TransactionType.EXPENSE -> when (category) {
            "طعام وشراب" -> Icons.Rounded.Restaurant to Color(0xFF0E8F64)
            "ترفيه" -> Icons.Rounded.SportsEsports to Color(0xFF8A5CF0)
            "مواصلات" -> Icons.Rounded.DirectionsCar to Color(0xFF14688A)
            "منزل وفواتير" -> Icons.Rounded.Home to Color(0xFFC48629)
            "صحة ودواء" -> Icons.Rounded.LocalHospital to Color(0xFFD6455D)
            "عائلة ومصاريف شخصية" -> Icons.Rounded.FamilyRestroom to Color(0xFFE06C9F)
            "اتصالات وإنترنت" -> Icons.Rounded.Wifi to Color(0xFF1FA7C9)
            "ملابس ومشتريات" -> Icons.Rounded.ShoppingBag to Color(0xFFE07A38)
            "تعليم" -> Icons.Rounded.School to Color(0xFF3F6EE8)
            "معاملات وأوراق" -> Icons.Rounded.Description to Color(0xFF5C6BC0)
            "هدايا ومساعدات" -> Icons.Rounded.CardGiftcard to Color(0xFF1098AD)
            else -> Icons.Rounded.Category to sem.muted
        }
    }
}

@Composable
fun LtrNumberText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontSize: TextUnit = 15.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    maxLines: Int = 1
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text = text,
            modifier = modifier,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            fontFamily = DisplayNumericFamily,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ToneProgressBar(
    progress: Float,
    tone: ToneLevel? = null,
    modifier: Modifier = Modifier,
    heightDp: Int = 6
) {
    val sem = LocalSemanticColors.current
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(stiffness = 380f),
        label = "progress_anim"
    )
    val fillColor = when (tone) {
        ToneLevel.GOOD -> sem.good
        ToneLevel.WARN -> sem.warn
        ToneLevel.ALERT -> sem.alert
        null -> MaterialTheme.colorScheme.primary
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (animatedProgress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(fillColor)
            )
        }
    }
}

@Composable
fun GoalProgressRing(
    progress: Float,
    percentText: String,
    ringColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 80.dp,
    strokeWidth: Dp = 7.dp
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(stiffness = 320f),
        label = "goal_ring_anim"
    )
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        LtrNumberText(
            text = percentText,
            color = ringColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ToneColor(tone: ToneLevel): Color {
    val sem = LocalSemanticColors.current
    return when (tone) {
        ToneLevel.GOOD -> sem.good
        ToneLevel.WARN -> sem.warn
        ToneLevel.ALERT -> sem.alert
    }
}

@Composable
fun ToneContainerColor(tone: ToneLevel): Color {
    val sem = LocalSemanticColors.current
    return when (tone) {
        ToneLevel.GOOD -> sem.goodContainer
        ToneLevel.WARN -> sem.warnContainer
        ToneLevel.ALERT -> sem.alertContainer
    }
}

@Composable
fun ToneOnContainerColor(tone: ToneLevel): Color {
    val sem = LocalSemanticColors.current
    return when (tone) {
        ToneLevel.GOOD -> sem.onGoodContainer
        ToneLevel.WARN -> sem.onWarnContainer
        ToneLevel.ALERT -> sem.onAlertContainer
    }
}

@Composable
fun SelectablePillChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    tonalSelected: Boolean = false
) {
    val selectedBg = if (tonalSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary
    val selectedFg = if (tonalSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary
    val bg by animateColorAsState(
        targetValue = if (selected) selectedBg else MaterialTheme.colorScheme.background,
        animationSpec = tween(150),
        label = "pill_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) selectedFg else LocalSemanticColors.current.muted,
        animationSpec = tween(150),
        label = "pill_fg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else LocalSemanticColors.current.cardBorder,
        animationSpec = tween(150),
        label = "pill_border"
    )

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (selected && tonalSelected) MaterialTheme.colorScheme.primary else fg,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = text,
                color = fg,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionRow(
    tx: TransactionItem,
    onEdit: (() -> Unit)? = null,
    onUndo: () -> Unit,
    onQuickCategory: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val sem = LocalSemanticColors.current
    val sign = when {
        tx.type == TransactionType.INCOME -> "+"
        tx.type == TransactionType.DEBT_PAYMENT && tx.debtType == DebtType.RECEIVABLE -> "+"
        tx.type == TransactionType.TRANSFER -> "⇄"
        else -> "-"
    }
    val amountColor = when (sign) {
        "+" -> sem.good
        "-" -> sem.alert
        else -> MaterialTheme.colorScheme.onSurface
    }
    val title = tx.note.ifBlank { tx.category ?: tx.person ?: tx.type.arabicLabel }
    val amountFormatted = (if (sign == "⇄") "" else sign) + FinanceEngine.formatCurrency(tx.amount, tx.currency)
    val extraTarget = if (tx.type == TransactionType.TRANSFER && tx.targetCurrency != null && tx.targetAmount != null && tx.targetCurrency != tx.currency) {
        " ← ${FinanceEngine.formatCurrency(tx.targetAmount, tx.targetCurrency)}"
    } else ""
    val transferTargetMethod = if (tx.type == TransactionType.TRANSFER && tx.targetMethod != null && tx.targetMethod != tx.method) {
        " ← ${tx.targetMethod.arabicLabel}"
    } else ""

    val (badgeIcon, badgeTint) = categoryIconAndTint(tx.category, tx.type)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(
            icon = badgeIcon,
            tint = badgeTint,
            size = 40.dp,
            iconSize = 20.dp,
            cornerRadius = 13.dp
        )
        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (tx.type == TransactionType.EXPENSE && onQuickCategory != null) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onQuickCategory)
                            .testTag("tx_category_chip_${tx.id}"),
                        shape = RoundedCornerShape(8.dp),
                        color = badgeTint.copy(alpha = 0.11f),
                        border = BorderStroke(1.dp, badgeTint.copy(alpha = 0.22f))
                    ) {
                        Text(
                            text = tx.category?.ifBlank { "أخرى" } ?: "أخرى",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeTint,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "${tx.method.arabicLabel}$transferTargetMethod · ${tx.date}",
                style = MaterialTheme.typography.bodySmall,
                color = sem.muted
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            LtrNumberText(
                text = amountFormatted + extraTarget,
                color = amountColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onEdit != null && (tx.type == TransactionType.EXPENSE || tx.type == TransactionType.INCOME)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tx_edit_${tx.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "تعديل الحركة",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onUndo,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tx_undo_${tx.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Undo,
                        contentDescription = "تراجع عن الحركة",
                        tint = sem.muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SectionHeaderRow(
    title: String,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    actionLabel: String? = null,
    actionTestTag: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                IconBadge(
                    icon = icon,
                    tint = iconTint,
                    size = 32.dp,
                    iconSize = 18.dp,
                    cornerRadius = 10.dp
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (actionLabel != null && onActionClick != null) {
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onActionClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .let { if (actionTestTag != null) it.testTag(actionTestTag) else it },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.minimumInteractiveComponentSize(),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun DeleteIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Icon(
            imageVector = Icons.Outlined.DeleteOutline,
            contentDescription = contentDescription,
            tint = LocalSemanticColors.current.alert
        )
    }
}
