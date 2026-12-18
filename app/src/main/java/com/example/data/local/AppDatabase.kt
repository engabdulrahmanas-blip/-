package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.util.concurrent.Executors

@Database(
    entities = [
        WalletEntity::class,
        TransactionEntity::class,
        ExpenseEntity::class,
        DebtEntity::class,
        PlannedPurchaseEntity::class,
        GoalEntity::class,
        BudgetEntity::class,
        FxLogEntity::class,
        AiCacheEntity::class,
        TelemetryEventEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun financeDao(): FinanceDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val queryPoolExecutor = Executors.newFixedThreadPool(4) { r ->
            Thread(r, "meezani-db-read").apply { isDaemon = true }
        }
        private val writePoolExecutor = Executors.newFixedThreadPool(2) { r ->
            Thread(r, "meezani-db-write").apply { isDaemon = true }
        }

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

        private fun createScaleIndexesAndAuxTables(db: SupportSQLiteDatabase) {
            // Indexes for transactions
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_seq` ON `transactions` (`seq`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_date_createdAt` ON `transactions` (`date`, `createdAt`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_type_date_createdAt` ON `transactions` (`type`, `date`, `createdAt`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_type_seq` ON `transactions` (`type`, `seq`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_currency` ON `transactions` (`currency`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_category` ON `transactions` (`category`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_debtId` ON `transactions` (`debtId`)")

            // Indexes for expenses
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_date_createdAt` ON `expenses` (`date`, `createdAt`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_category` ON `expenses` (`category`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_currency` ON `expenses` (`currency`)")

            // Indexes for debts, planned_purchases, goals
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_type_remaining` ON `debts` (`type`, `remaining`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_person` ON `debts` (`person`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_dueDate` ON `debts` (`dueDate`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_purchases_priority_currency` ON `planned_purchases` (`priority`, `currency`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_purchases_category` ON `planned_purchases` (`category`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_goals_deadline` ON `goals` (`deadline`)")

            // AI Response Cache & Telemetry tables
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `ai_cache` (
                    `cacheKey` TEXT NOT NULL,
                    `responseText` TEXT NOT NULL,
                    `createdAtMs` INTEGER NOT NULL,
                    `expiresAtMs` INTEGER NOT NULL,
                    PRIMARY KEY(`cacheKey`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_ai_cache_expiresAtMs` ON `ai_cache` (`expiresAtMs`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `telemetry_events` (
                    `id` TEXT NOT NULL,
                    `level` TEXT NOT NULL,
                    `tag` TEXT NOT NULL,
                    `message` TEXT NOT NULL,
                    `stackTrace` TEXT NOT NULL,
                    `timestampMs` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_telemetry_events_timestampMs` ON `telemetry_events` (`timestampMs`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_telemetry_events_level` ON `telemetry_events` (`level`)")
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

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                createScaleIndexesAndAuxTables(db)
            }
        }

        val MIGRATION_1_4 = object : Migration(1, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildExpensesTable(db)
                createScaleIndexesAndAuxTables(db)
            }
        }

        val MIGRATION_2_4 = object : Migration(2, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildExpensesTable(db)
                createScaleIndexesAndAuxTables(db)
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "meezani_finance.db"
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .setQueryExecutor(queryPoolExecutor)
                    .setTransactionExecutor(writePoolExecutor)
                    .addCallback(object : Callback() {
                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            runCatching {
                                db.query("PRAGMA busy_timeout = 5000;").close()
                                db.query("PRAGMA synchronous = NORMAL;").close()
                            }
                        }
                    })
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_1_3,
                        MIGRATION_3_4,
                        MIGRATION_1_4,
                        MIGRATION_2_4
                    )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
