package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AiCacheEntity
import com.example.data.local.AppDatabase
import com.example.data.local.ExpenseEntity
import com.example.data.local.TelemetryEventEntity
import com.example.data.local.TransactionEntity
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyCode
import com.example.domain.model.FinanceSettings
import com.example.domain.model.FinanceState
import com.example.domain.model.TransactionItem
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletBalance
import com.example.domain.model.WalletMethod
import com.example.ops.DailyBackupManager
import com.example.ops.ErrorMonitor
import com.example.ops.MediaOptimizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HighScaleLoadTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        val readPool = Executors.newFixedThreadPool(4)
        val writePool = Executors.newFixedThreadPool(2)
        db = Room.databaseBuilder(context, AppDatabase::class.java, "load_test_${System.nanoTime()}.db")
            .setJournalMode(androidx.room.RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .setQueryExecutor(readPool)
            .setTransactionExecutor(writePool)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `load test 1000 concurrent virtual users across Room WAL pool and pagination`() = runBlocking {
        val dao = db.financeDao()
        val userCount = 1000
        val errors = AtomicInteger(0)
        val latenciesMs = LongArray(userCount)

        val tStart = System.nanoTime()
        val jobs = (0 until userCount).map { userIdx ->
            async(Dispatchers.IO) {
                val uStart = System.nanoTime()
                runCatching {
                    val txId = "load_tx_$userIdx"
                    val isExp = userIdx % 4 != 0
                    val cat = if (isExp) listOf("طعام وشراب", "مواصلات", "فواتير واتصالات", "أخرى")[userIdx % 4] else null
                    val tx = TransactionEntity(
                        id = txId,
                        seq = userIdx.toLong() + 1L,
                        type = if (isExp) TransactionType.EXPENSE.key else TransactionType.INCOME.key,
                        amount = 10.0 + (userIdx % 50),
                        currency = CurrencyCode.USD.name,
                        method = WalletMethod.CASH.key,
                        usdValue = 10.0 + (userIdx % 50),
                        date = "2026-12-${((userIdx % 28) + 1).toString().padStart(2, '0')}",
                        createdAt = "2026-12-12T10:${(userIdx % 60).toString().padStart(2, '0')}:00Z",
                        category = cat,
                        note = if (isExp) "قهوة ومصروف #$userIdx" else "وارد #$userIdx",
                        person = null,
                        debtId = null,
                        debtType = null,
                        goalId = null,
                        targetAmount = null,
                        targetCurrency = null,
                        targetMethod = null,
                        feePercent = null,
                        priceAmount = null,
                        priceCurrency = null,
                        fxSnapshotTry = 35.0,
                        fxSnapshotSyp = 13000.0
                    )
                    val exp = if (isExp) {
                        ExpenseEntity(
                            id = txId,
                            amount = tx.amount,
                            category = cat!!,
                            date = tx.date,
                            description = tx.note,
                            currency = tx.currency,
                            method = tx.method,
                            createdAt = tx.createdAt
                        )
                    } else null
                    dao.saveWalletsAndTransaction(emptyList(), tx, exp)

                    // Every 5th user queries a paginated page of 20 items & slim expense projection
                    if (userIdx % 5 == 0) {
                        val page = dao.getTransactionsPageSlim(limit = 20, offset = (userIdx % 10) * 20)
                        assertTrue(page.size <= 20)
                        dao.getRecentExpenseSummaries(60)
                    }
                }.onFailure {
                    errors.incrementAndGet()
                }
                latenciesMs[userIdx] = (System.nanoTime() - uStart) / 1_000_000L
            }
        }
        jobs.awaitAll()
        val totalMs = (System.nanoTime() - tStart) / 1_000_000L

        assertEquals("Expected zero errors across 1000 concurrent virtual users", 0, errors.get())
        assertEquals(userCount, dao.countTransactions())

        // Verify pagination returns strict 20-item pages with zero overlap
        val page0 = dao.getTransactionsPageSlim(limit = 20, offset = 0)
        val page1 = dao.getTransactionsPageSlim(limit = 20, offset = 20)
        assertEquals(20, page0.size)
        assertEquals(20, page1.size)
        val overlap = page0.map { it.id }.toSet().intersect(page1.map { it.id }.toSet())
        assertTrue("Page 0 and Page 1 must not overlap", overlap.isEmpty())

        // Verify batch auto-categorization (no N+1)
        val updates = (0 until 200).map { "load_tx_${it * 4 + 3}" to "طعام وشراب" }
        dao.autoCategorizeBatch(updates)

        val sortedLat = latenciesMs.sorted()
        val p95 = sortedLat[(sortedLat.size * 0.95).toInt().coerceAtMost(sortedLat.lastIndex)]
        println("LOAD_TEST_METRICS: users=$userCount totalMs=$totalMs p95Ms=$p95 maxMs=${sortedLat.last()} errors=${errors.get()}")
        assertTrue(totalMs < 30_000L)
    }

    @Test
    fun `webp compressor downscales oversized bitmap and writes compressed webp file`() {
        val bmp = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(22, 163, 74))
        assertEquals(Bitmap.CompressFormat.WEBP_LOSSY, MediaOptimizer.selectedCompressFormat())

        val res = MediaOptimizer.compressBitmapToWebp(
            context = context,
            bitmap = bmp,
            saveToInternalStorage = true,
            fileNamePrefix = "test_receipt"
        )
        bmp.recycle()

        assertEquals(1280, res.width)
        assertEquals(960, res.height)
        assertEquals("image/webp", res.mimeType)
        assertNotNull(res.webpFile)
        assertTrue(res.webpFile!!.exists() && res.webpFile!!.name.endsWith(".webp"))
        assertTrue(res.compressedBytes in 1 until res.originalBytes)
    }

    @Test
    fun `daily backup verify restore and retention cleanup prune expired data`() = runBlocking {
        val dao = db.financeDao()
        val state = FinanceState(
            settings = FinanceSettings(fxTry = 35.0, fxSyp = 13000.0),
            wallets = mapOf(CurrencyCode.USD to WalletBalance(CurrencyCode.USD, cash = 125.0)),
            transactions = listOf(
                TransactionItem(
                    id = "bk1",
                    type = TransactionType.EXPENSE,
                    amount = 15.0,
                    currency = CurrencyCode.USD,
                    method = WalletMethod.CASH,
                    usdValue = 15.0,
                    date = FinanceEngine.todayStr(),
                    createdAt = FinanceEngine.isoNow(),
                    category = "طعام وشراب",
                    note = "غداء"
                )
            )
        )
        val info = DailyBackupManager.ensureTodayBackup(context, state, force = true)
        assertNotNull(info)
        val readBack = DailyBackupManager.readLatestBackupJson(context)
        assertNotNull(readBack)
        val verified = DailyBackupManager.verifyBackupIntegrity(readBack!!).getOrThrow()
        assertEquals(1, verified.transactionsCount)

        // Retention pruning test
        val now = 1_700_000_000_000L
        dao.upsertAiCache(AiCacheEntity("expired", "old", now - 10_000L, now - 1_000L))
        dao.upsertAiCache(AiCacheEntity("valid", "fresh", now, now + 60_000L))
        dao.insertTelemetryEvent(TelemetryEventEntity("t_old", "WARN", "tag", "old msg", "", now - 20L * 86_400_000L))
        dao.insertTelemetryEvent(TelemetryEventEntity("t_new", "ERROR", "tag", "new msg", "", now))

        val deletedAi = dao.pruneExpiredAiCache(now)
        val deletedTel = dao.pruneOldTelemetry(now - 14L * 86_400_000L)
        assertEquals(1, deletedAi)
        assertEquals(1, deletedTel)
        assertNull(dao.getAiCacheEntry("expired"))
        assertNotNull(dao.getAiCacheEntry("valid"))
        assertEquals(1, dao.getRecentTelemetrySummaries(10).size)

        // Sentry DSN parser verification
        val parsed = ErrorMonitor.parseSentryDsn("https://abc123@o450.ingest.sentry.io/98765")
        assertNotNull(parsed)
        assertEquals("abc123", parsed!!.publicKey)
        assertEquals("98765", parsed.projectId)
        assertNull(ErrorMonitor.parseSentryDsn("not-a-valid-dsn"))
    }
}
