package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionItem
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletMethod

@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["date", "createdAt"]),
        Index(value = ["category"]),
        Index(value = ["currency"])
    ]
)
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val amount: Double,
    val category: String,
    val date: String,
    val description: String,
    val currency: String = CurrencyCode.USD.name,
    val method: String = WalletMethod.CASH.key,
    val createdAt: String = ""
) {
    companion object {
        fun fromTransaction(tx: TransactionItem): ExpenseEntity? {
            if (tx.type != TransactionType.EXPENSE) return null
            return ExpenseEntity(
                id = tx.id,
                amount = tx.amount,
                category = tx.category?.takeIf { it.isNotBlank() } ?: "أخرى",
                date = tx.date,
                description = tx.note,
                currency = tx.currency.name,
                method = tx.method.key,
                createdAt = tx.createdAt
            )
        }
    }
}
