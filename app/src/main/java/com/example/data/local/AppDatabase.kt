package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        WalletEntity::class,
        TransactionEntity::class,
        ExpenseEntity::class,
        DebtEntity::class,
        PlannedPurchaseEntity::class,
        GoalEntity::class,
        BudgetEntity::class,
        FxLogEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private fun rebuildExpensesTable(db: SupportSQLiteDatabase) {
            db.execSQL("DROP TABLE IF EXISTS `expenses`")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `expenses` (
                    `id` TEXT NOT NULL,
                    `amount` REAL NOT NULL,
                    `category` TEXT NOT NULL,
                    `date` TEXT NOT NULL,
                    `description` TEXT NOT NULL,
                    `currency` TEXT NOT NULL,
                    `method` TEXT NOT NULL,
                    `createdAt` TEXT NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT OR REPLACE INTO `expenses` (`id`, `amount`, `category`, `date`, `description`, `currency`, `method`, `createdAt`)
                SELECT `id`, `amount`, COALESCE(`category`, 'أخرى'), `date`, `note`, `currency`, `method`, `createdAt`
                FROM `transactions` WHERE `type` = 'expense'
                """.trimIndent()
            )
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildExpensesTable(db)
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildExpensesTable(db)
            }
        }

        val MIGRATION_1_3 = object : Migration(1, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildExpensesTable(db)
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "meezani_finance.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_1_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
