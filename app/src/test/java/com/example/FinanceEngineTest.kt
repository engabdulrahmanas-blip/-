package com.example

import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyCode
import com.example.domain.model.FinanceSettings
import com.example.domain.model.FinanceState
import com.example.domain.model.PlannedPurchaseItem
import com.example.domain.model.PurchasePriority
import com.example.domain.model.ToneLevel
import com.example.domain.model.TransactionItem
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletBalance
import com.example.domain.model.WalletMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceEngineTest {

    @Test
    fun `quick parser parses Arabic expense with units and Syrian pounds`() {
        val parsed = FinanceEngine.parseQuickEntry(
            raw = "فروج 2 كيلو 1080 سوري",
            displayCurrency = CurrencyCode.USD,
            transactions = emptyList()
        )
        assertNotNull(parsed)
        assertEquals(1080.0, parsed!!.amount, 0.01)
        assertEquals(CurrencyCode.SYP, parsed.currency)
        assertEquals("طعام وشراب", parsed.category)
        assertEquals(false, parsed.isIncome)
    }

    @Test
    fun `quick parser detects income and Arabic numerals`() {
        val parsed = FinanceEngine.parseQuickEntry(
            raw = "قبضت ٢٠٠ دولار كاش",
            displayCurrency = CurrencyCode.USD,
            transactions = emptyList()
        )
        assertNotNull(parsed)
        assertEquals(200.0, parsed!!.amount, 0.01)
        assertEquals(CurrencyCode.USD, parsed.currency)
        assertEquals(true, parsed.isIncome)
        assertEquals(WalletMethod.CASH, parsed.forcedMethod)
    }

    @Test
    fun `metrics and planned purchase advisor compute realistic advice`() {
        val state = FinanceState(
            settings = FinanceSettings(displayCurrency = CurrencyCode.USD, fxTry = 35.0, fxSyp = 13000.0),
            wallets = mapOf(
                CurrencyCode.USD to WalletBalance(CurrencyCode.USD, cash = 200.0, electronic = 1000.0, stash = 300.0),
                CurrencyCode.TRY to WalletBalance(CurrencyCode.TRY),
                CurrencyCode.SYP to WalletBalance(CurrencyCode.SYP)
            ),
            transactions = listOf(
                TransactionItem(
                    id = "inc1",
                    type = TransactionType.INCOME,
                    amount = 1500.0,
                    currency = CurrencyCode.USD,
                    method = WalletMethod.ELECTRONIC,
                    usdValue = 1500.0,
                    date = FinanceEngine.todayStr(),
                    createdAt = "2026-11-29T08:00:00Z",
                    note = "راتب"
                )
            )
        )
        val metrics = FinanceEngine.computeMetrics(state)
        assertEquals(1200.0, metrics.liquidUsd, 0.01)
        assertEquals(300.0, metrics.stashUsd, 0.01)

        val advice = FinanceEngine.advisePlan(
            plan = PlannedPurchaseItem("p1", "هاتف", 250.0, CurrencyCode.USD, PurchasePriority.NORMAL),
            priorUsd = 0.0,
            whatIfDailyDisplay = 0.0,
            state = state,
            metrics = metrics
        )
        assertEquals(ToneLevel.GOOD, advice.level)
    }

    @Test
    fun `local assistant evaluates purchase request including air conditioner`() {
        val state = FinanceState(
            settings = FinanceSettings(displayCurrency = CurrencyCode.USD, fxTry = 35.0, fxSyp = 13000.0),
            wallets = mapOf(
                CurrencyCode.USD to WalletBalance(CurrencyCode.USD, cash = 100.0, electronic = 800.0, stash = 200.0),
                CurrencyCode.TRY to WalletBalance(CurrencyCode.TRY),
                CurrencyCode.SYP to WalletBalance(CurrencyCode.SYP)
            )
        )
        val reply = FinanceEngine.answerLocally("بدي اشتري مكيف 400 دولار", state)
        assertNotNull(reply.actionPayload)
        assertEquals(400.0, reply.actionPayload!!.amount, 0.01)
        assertTrue(reply.lines.isNotEmpty())
    }

    @Test
    fun `smart prediction detects recurring patterns, method preference, and budget suggestions`() {
        val d1 = FinanceEngine.daysAgoStr(12)
        val d2 = FinanceEngine.daysAgoStr(1)
        val state = FinanceState(
            settings = FinanceSettings(displayCurrency = CurrencyCode.USD, fxTry = 50.0, fxSyp = 150.0),
            wallets = mapOf(
                CurrencyCode.USD to WalletBalance(CurrencyCode.USD, cash = 150.0, electronic = 6.0, stash = 0.0),
                CurrencyCode.TRY to WalletBalance(CurrencyCode.TRY, cash = 20.0),
                CurrencyCode.SYP to WalletBalance(CurrencyCode.SYP, cash = 5520.0, electronic = 56098.0)
            ),
            transactions = listOf(
                TransactionItem(
                    id = "t1",
                    type = TransactionType.EXPENSE,
                    amount = 1850.0,
                    currency = CurrencyCode.SYP,
                    method = WalletMethod.ELECTRONIC,
                    usdValue = 12.75,
                    date = d1,
                    createdAt = "2026-11-16T10:00:00Z",
                    category = "مواصلات",
                    note = "بنزين"
                ),
                TransactionItem(
                    id = "t2",
                    type = TransactionType.EXPENSE,
                    amount = 1850.0,
                    currency = CurrencyCode.SYP,
                    method = WalletMethod.ELECTRONIC,
                    usdValue = 12.75,
                    date = d2,
                    createdAt = "2026-11-28T10:00:00Z",
                    category = "مواصلات",
                    note = "بانزين"
                ),
                TransactionItem(
                    id = "t3",
                    type = TransactionType.EXPENSE,
                    amount = 1000.0,
                    currency = CurrencyCode.SYP,
                    method = WalletMethod.ELECTRONIC,
                    usdValue = 6.67,
                    date = d2,
                    createdAt = "2026-11-28T12:00:00Z",
                    category = "منزل وفواتير",
                    note = "كهربا"
                )
            )
        )

        assertEquals("بنزين", FinanceEngine.canonicalNoteKey("بانزين"))
        assertEquals("كهربا", FinanceEngine.canonicalNoteKey("كهرباء"))

        val predicted = FinanceEngine.predictMethod(
            note = "بانزين",
            category = "مواصلات",
            currency = CurrencyCode.SYP,
            amount = 1850.0,
            isIncome = false,
            state = state
        )
        assertEquals(WalletMethod.ELECTRONIC, predicted)

        val patterns = FinanceEngine.detectRecurringPatterns(state)
        assertEquals(1, patterns.size)
        assertEquals(2, patterns.first().count)
        assertEquals(11, patterns.first().averageIntervalDays)

        val metrics = FinanceEngine.computeMetrics(state)
        val suggestions = FinanceEngine.suggestBudgets(state, metrics)
        assertTrue(suggestions.any { it.category == "مواصلات" })

        val recurringReply = FinanceEngine.answerLocally("ما هي مصاريفي المتكررة؟", state)
        assertTrue(recurringReply.lines.isNotEmpty())
    }

    @Test
    fun `monthly comparison computes category and currency deltas and builds shareable reports`() {
        val curMonth = "2026-11"
        val prevMonth = "2026-10"
        val state = FinanceState(
            settings = FinanceSettings(displayCurrency = CurrencyCode.USD, fxTry = 35.0, fxSyp = 13000.0),
            wallets = mapOf(
                CurrencyCode.USD to WalletBalance(CurrencyCode.USD, cash = 300.0, electronic = 500.0),
                CurrencyCode.TRY to WalletBalance(CurrencyCode.TRY, cash = 1750.0),
                CurrencyCode.SYP to WalletBalance(CurrencyCode.SYP)
            ),
            transactions = listOf(
                TransactionItem(
                    id = "p1",
                    type = TransactionType.EXPENSE,
                    amount = 100.0,
                    currency = CurrencyCode.USD,
                    method = WalletMethod.CASH,
                    usdValue = 100.0,
                    date = "$prevMonth-10",
                    createdAt = "2026-10-10T10:00:00Z",
                    category = "طعام وشراب",
                    note = "مطعم"
                ),
                TransactionItem(
                    id = "p2",
                    type = TransactionType.EXPENSE,
                    amount = 700.0,
                    currency = CurrencyCode.TRY,
                    method = WalletMethod.ELECTRONIC,
                    usdValue = 20.0,
                    date = "$prevMonth-15",
                    createdAt = "2026-10-15T10:00:00Z",
                    category = "مواصلات",
                    note = "بنزين"
                ),
                TransactionItem(
                    id = "c1",
                    type = TransactionType.EXPENSE,
                    amount = 150.0,
                    currency = CurrencyCode.USD,
                    method = WalletMethod.CASH,
                    usdValue = 150.0,
                    date = "$curMonth-05",
                    createdAt = "2026-11-05T10:00:00Z",
                    category = "طعام وشراب",
                    note = "سوبرماركت"
                ),
                TransactionItem(
                    id = "c2",
                    type = TransactionType.EXPENSE,
                    amount = 350.0,
                    currency = CurrencyCode.TRY,
                    method = WalletMethod.ELECTRONIC,
                    usdValue = 10.0,
                    date = "$curMonth-12",
                    createdAt = "2026-11-12T10:00:00Z",
                    category = "مواصلات",
                    note = "تكسي"
                ),
                TransactionItem(
                    id = "c3",
                    type = TransactionType.INCOME,
                    amount = 500.0,
                    currency = CurrencyCode.USD,
                    method = WalletMethod.ELECTRONIC,
                    usdValue = 500.0,
                    date = "$curMonth-01",
                    createdAt = "2026-11-01T08:00:00Z",
                    note = "دفعة عمل"
                )
            )
        )

        val report = FinanceEngine.computeMonthlyComparison(state, curMonth, prevMonth)
        assertEquals(160.0, report.currentSpentUsd, 0.01)
        assertEquals(120.0, report.previousSpentUsd, 0.01)
        assertEquals(40.0, report.spentDeltaUsd, 0.01)
        assertEquals(33, report.spentDeltaPercent)
        assertEquals(500.0, report.currentIncomeUsd, 0.01)

        val food = report.categoryComparisons.first { it.category == "طعام وشراب" }
        assertEquals(150.0, food.currentMonthUsd, 0.01)
        assertEquals(100.0, food.previousMonthUsd, 0.01)
        assertEquals(50, food.deltaPercent)

        val tryCmp = report.currencyComparisons.first { it.currency == CurrencyCode.TRY }
        assertEquals(350.0, tryCmp.currentAmount, 0.01)
        assertEquals(700.0, tryCmp.previousAmount, 0.01)
        assertEquals(-50, tryCmp.deltaPercent)

        val shareText = FinanceEngine.buildMonthlyReportText(state, report)
        assertTrue(shareText.contains("نوفمبر 2026"))
        assertTrue(shareText.contains("طعام وشراب"))
        assertTrue(shareText.contains("ليرة تركية"))

        val csv = FinanceEngine.exportMonthlyReportCsv(state, report)
        assertTrue(csv.contains("المقارنة حسب الفئة"))
        assertTrue(csv.contains("المقارنة حسب العملة"))
        assertTrue(csv.contains("طعام وشراب"))
    }
}
