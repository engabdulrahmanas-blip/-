package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.CategoryBudgetItem
import com.example.domain.model.CurrencyCode
import com.example.domain.model.DebtItem
import com.example.domain.model.DebtType
import com.example.domain.model.FxLogEntry
import com.example.domain.model.PlannedPurchaseItem
import com.example.domain.model.PurchasePriority
import com.example.domain.model.SavingsGoalItem
import com.example.domain.model.TransactionItem
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletBalance
import com.example.domain.model.WalletMethod

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey val currency: String,
    val cash: Double,
    val electronic: Double,
    val stash: Double
) {
    fun toDomain(): WalletBalance = WalletBalance(
        currency = CurrencyCode.fromNameOrDefault(currency),
        cash = cash,
        electronic = electronic,
        stash = stash
    )

    companion object {
        fun fromDomain(w: WalletBalance) = WalletEntity(w.currency.name, w.cash, w.electronic, w.stash)
    }
}

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["seq"]),
        Index(value = ["date", "createdAt"]),
        Index(value = ["type", "date", "createdAt"]),
        Index(value = ["type", "seq"]),
        Index(value = ["currency"]),
        Index(value = ["category"]),
        Index(value = ["debtId"])
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val seq: Long,
    val type: String,
    val amount: Double,
    val currency: String,
    val method: String,
    val usdValue: Double,
    val date: String,
    val createdAt: String,
    val category: String?,
    val note: String,
    val person: String?,
    val debtId: String?,
    val debtType: String?,
    val goalId: String?,
    val targetAmount: Double?,
    val targetCurrency: String?,
    val targetMethod: String?,
    val feePercent: Double?,
    val priceAmount: Double?,
    val priceCurrency: String?,
    val fxSnapshotTry: Double,
    val fxSnapshotSyp: Double
) {
    fun toDomain(): TransactionItem = TransactionItem(
        id = id,
        type = TransactionType.fromKey(type),
        amount = amount,
        currency = CurrencyCode.fromNameOrDefault(currency),
        method = WalletMethod.fromKeyOrDefault(method),
        usdValue = usdValue,
        date = date,
        createdAt = createdAt,
        category = category,
        note = note,
        person = person,
        debtId = debtId,
        debtType = debtType?.let { DebtType.fromKey(it) },
        goalId = goalId,
        targetAmount = targetAmount,
        targetCurrency = targetCurrency?.let { CurrencyCode.fromNameOrDefault(it) },
        targetMethod = targetMethod?.let { WalletMethod.fromKeyOrDefault(it) },
        feePercent = feePercent,
        priceAmount = priceAmount,
        priceCurrency = priceCurrency?.let { CurrencyCode.fromNameOrDefault(it) },
        fxSnapshotTry = fxSnapshotTry,
        fxSnapshotSyp = fxSnapshotSyp
    )

    companion object {
        fun fromDomain(t: TransactionItem, seq: Long) = TransactionEntity(
            id = t.id,
            seq = seq,
            type = t.type.key,
            amount = t.amount,
            currency = t.currency.name,
            method = t.method.key,
            usdValue = t.usdValue,
            date = t.date,
            createdAt = t.createdAt,
            category = t.category,
            note = t.note,
            person = t.person,
            debtId = t.debtId,
            debtType = t.debtType?.key,
            goalId = t.goalId,
            targetAmount = t.targetAmount,
            targetCurrency = t.targetCurrency?.name,
            targetMethod = t.targetMethod?.key,
            feePercent = t.feePercent,
            priceAmount = t.priceAmount,
            priceCurrency = t.priceCurrency?.name,
            fxSnapshotTry = t.fxSnapshotTry,
            fxSnapshotSyp = t.fxSnapshotSyp
        )
    }
}

@Entity(
    tableName = "debts",
    indices = [
        Index(value = ["type", "remaining"]),
        Index(value = ["person"]),
        Index(value = ["dueDate"])
    ]
)
data class DebtEntity(
    @PrimaryKey val id: String,
    val type: String,
    val person: String,
    val total: Double,
    val remaining: Double,
    val currency: String,
    val date: String,
    val dueDate: String?,
    val disbursed: Boolean,
    val disbursementMethod: String,
    val createdAt: String
) {
    fun toDomain(): DebtItem = DebtItem(
        id = id,
        type = DebtType.fromKey(type),
        person = person,
        total = total,
        remaining = remaining,
        currency = CurrencyCode.fromNameOrDefault(currency),
        date = date,
        dueDate = dueDate,
        disbursed = disbursed,
        disbursementMethod = WalletMethod.fromKeyOrDefault(disbursementMethod),
        createdAt = createdAt
    )

    companion object {
        fun fromDomain(d: DebtItem) = DebtEntity(
            id = d.id,
            type = d.type.key,
            person = d.person,
            total = d.total,
            remaining = d.remaining,
            currency = d.currency.name,
            date = d.date,
            dueDate = d.dueDate,
            disbursed = d.disbursed,
            disbursementMethod = d.disbursementMethod.key,
            createdAt = d.createdAt
        )
    }
}

@Entity(
    tableName = "planned_purchases",
    indices = [
        Index(value = ["priority", "currency"]),
        Index(value = ["category"])
    ]
)
data class PlannedPurchaseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val amount: Double,
    val currency: String,
    val priority: String,
    val category: String
) {
    fun toDomain(): PlannedPurchaseItem = PlannedPurchaseItem(
        id = id,
        name = name,
        amount = amount,
        currency = CurrencyCode.fromNameOrDefault(currency),
        priority = PurchasePriority.fromKey(priority),
        category = category
    )

    companion object {
        fun fromDomain(p: PlannedPurchaseItem) = PlannedPurchaseEntity(
            id = p.id,
            name = p.name,
            amount = p.amount,
            currency = p.currency.name,
            priority = p.priority.key,
            category = p.category
        )
    }
}

@Entity(
    tableName = "goals",
    indices = [Index(value = ["deadline"])]
)
data class GoalEntity(
    @PrimaryKey val id: String,
    val name: String,
    val target: Double,
    val currency: String,
    val saved: Double,
    val deadline: String?
) {
    fun toDomain(): SavingsGoalItem = SavingsGoalItem(
        id = id,
        name = name,
        target = target,
        currency = CurrencyCode.fromNameOrDefault(currency),
        saved = saved,
        deadline = deadline
    )

    companion object {
        fun fromDomain(g: SavingsGoalItem) = GoalEntity(
            id = g.id,
            name = g.name,
            target = g.target,
            currency = g.currency.name,
            saved = g.saved,
            deadline = g.deadline
        )
    }
}

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val category: String,
    val amount: Double,
    val currency: String
) {
    fun toDomain(): CategoryBudgetItem = CategoryBudgetItem(
        category = category,
        amount = amount,
        currency = CurrencyCode.fromNameOrDefault(currency)
    )

    companion object {
        fun fromDomain(b: CategoryBudgetItem) = BudgetEntity(b.category, b.amount, b.currency.name)
    }
}

@Entity(tableName = "fx_log")
data class FxLogEntity(
    @PrimaryKey val date: String,
    val fxTry: Double,
    val fxSyp: Double
) {
    fun toDomain(): FxLogEntry = FxLogEntry(date, fxTry, fxSyp)

    companion object {
        fun fromDomain(f: FxLogEntry) = FxLogEntity(f.date, f.fxTry, f.fxSyp)
    }
}

@Entity(
    tableName = "ai_cache",
    indices = [Index(value = ["expiresAtMs"])]
)
data class AiCacheEntity(
    @PrimaryKey val cacheKey: String,
    val responseText: String,
    val createdAtMs: Long,
    val expiresAtMs: Long
)

@Entity(
    tableName = "telemetry_events",
    indices = [Index(value = ["timestampMs"]), Index(value = ["level"])]
)
data class TelemetryEventEntity(
    @PrimaryKey val id: String,
    val level: String,
    val tag: String,
    val message: String,
    val stackTrace: String,
    val timestampMs: Long
)
