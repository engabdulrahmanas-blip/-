package com.example

import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyCode
import com.example.domain.model.DebtItem
import com.example.domain.model.DebtType
import com.example.domain.model.FinanceSettings
import com.example.domain.model.FinanceState
import com.example.domain.model.FxLogEntry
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

    @Test
    fun `real backup patterns classify paperwork and Levantine items, clean dust, sort backdated entries, and detect FX & debt stats`() {
        // 1. Official paperwork & Levantine auto-categorization
        assertEquals("معاملات وأوراق", FinanceEngine.guessCategory("تصديق شهادة", emptyList()))
        assertEquals("معاملات وأوراق", FinanceEngine.guessCategory("لا حكم عليه", emptyList()))
        assertEquals("معاملات وأوراق", FinanceEngine.guessCategory("عدلية", emptyList()))
        assertEquals("معاملات وأوراق", FinanceEngine.guessCategory("مصنف", emptyList()))
        assertEquals("طعام وشراب", FinanceEngine.guessCategory("فطاير", emptyList()))
        assertEquals("طعام وشراب", FinanceEngine.guessCategory("سحلب", emptyList()))
        assertEquals("صحة ودواء", FinanceEngine.guessCategory("شاش", emptyList()))
        assertEquals("صحة ودواء", FinanceEngine.guessCategory("جهاز ضغط", emptyList()))
        assertEquals("تعليم", FinanceEngine.guessCategory("تعليم عالي", emptyList()))

        // 2. Dialect normalization merges recurring variants
        assertEquals("فطاير", FinanceEngine.canonicalNoteKey("فطيرة"))
        assertEquals("زبيب", FinanceEngine.canonicalNoteKey("ذبيب"))
        assertEquals("مصروف حلا", FinanceEngine.canonicalNoteKey("مصروف لحلا"))
        assertEquals("جهاز ضغط", FinanceEngine.canonicalNoteKey("جهاز الضغط"))

        // 3. Wallet arithmetic eliminates floating-point dust
        val cleanedWallet = WalletBalance(CurrencyCode.USD, electronic = 0.08999999999999986)
            .updated(WalletMethod.ELECTRONIC, 0.08999999999999986)
        assertEquals(0.09, cleanedWallet.electronic, 0.000001)
        assertEquals(0.09, FinanceEngine.round2(0.08999999999999986), 0.000001)

        // 4. Chronological sorting puts backdated entries on their true date
        val txDec07 = TransactionItem(
            id = "a",
            type = TransactionType.EXPENSE,
            amount = 500.0,
            currency = CurrencyCode.SYP,
            method = WalletMethod.ELECTRONIC,
            usdValue = 3.33,
            date = "2026-12-07",
            createdAt = "2026-12-07T18:00:00Z",
            note = "خبز"
        )
        val txBackdatedDec05 = TransactionItem(
            id = "b",
            type = TransactionType.EXPENSE,
            amount = 1000.0,
            currency = CurrencyCode.SYP,
            method = WalletMethod.ELECTRONIC,
            usdValue = 6.67,
            date = "2026-12-05",
            createdAt = "2026-12-08T08:23:01Z",
            note = "تصديق شهادة"
        )
        val sorted = FinanceEngine.sortTransactionsChronologically(listOf(txDec07, txBackdatedDec05))
        assertEquals(listOf("a", "b"), sorted.map { it.id })

        // 5. FX Protection Alert triggers for heavy SYP concentration with devaluation
        val d20 = FinanceEngine.daysAgoStr(20)
        val today = FinanceEngine.todayStr()
        val state = FinanceState(
            settings = FinanceSettings(displayCurrency = CurrencyCode.USD, fxTry = 50.0, fxSyp = 150.0),
            wallets = mapOf(
                CurrencyCode.USD to WalletBalance(CurrencyCode.USD, cash = 150.0, electronic = 0.09),
                CurrencyCode.TRY to WalletBalance(CurrencyCode.TRY, cash = 5.0),
                CurrencyCode.SYP to WalletBalance(CurrencyCode.SYP, cash = 635.0, electronic = 91598.75)
            ),
            fxLog = listOf(
                FxLogEntry(d20, 50.0, 142.0),
                FxLogEntry(today, 50.0, 150.0)
            ),
            debts = listOf(
                DebtItem("d1", DebtType.RECEIVABLE, "ابو عمر بكري", 100.0, 0.0, CurrencyCode.USD, "2026-11-10"),
                DebtItem("d2", DebtType.RECEIVABLE, "ابو عمر بكري", 50.0, 0.0, CurrencyCode.USD, "2026-11-20"),
                DebtItem("d3", DebtType.RECEIVABLE, "عبدالله", 1000.0, 0.0, CurrencyCode.SYP, "2026-12-01")
            ),
            transactions = listOf(
                TransactionItem("p1", TransactionType.DEBT_PAYMENT, 100.0, CurrencyCode.USD, WalletMethod.CASH, 100.0, "2026-11-14", "2026-11-14T10:00:00Z", debtId = "d1", debtType = DebtType.RECEIVABLE),
                TransactionItem("p2", TransactionType.DEBT_PAYMENT, 50.0, CurrencyCode.USD, WalletMethod.CASH, 50.0, "2026-11-26", "2026-11-26T10:00:00Z", debtId = "d2", debtType = DebtType.RECEIVABLE),
                TransactionItem("p3", TransactionType.DEBT_PAYMENT, 1000.0, CurrencyCode.SYP, WalletMethod.CASH, 6.67, "2026-12-02", "2026-12-02T10:00:00Z", debtId = "d3", debtType = DebtType.RECEIVABLE)
            )
        )

        val fxAlert = FinanceEngine.computeFxProtectionAlert(state)
        assertNotNull(fxAlert)
        assertEquals(CurrencyCode.SYP, fxAlert!!.currency)
        assertTrue(fxAlert.sharePercent >= 75)
        assertTrue(fxAlert.estimatedLossUsd > 25.0)

        // 6. Debt repayment stats compute settled count, average days ((4+6+1)/3 ≈ 4), and frequent people
        val debtStats = FinanceEngine.computeDebtStats(state)
        assertEquals(3, debtStats.settledCount)
        assertEquals(4, debtStats.averageSettlementDays)
        assertEquals("ابو عمر بكري", debtStats.frequentPeople.first())
    }

    @Test
    fun `quick parser understands Levantine multipliers and relative dates`() {
        val yesterdayEntry = FinanceEngine.parseQuickEntry(
            raw = "فروج 25 الف سوري امبارح",
            displayCurrency = CurrencyCode.SYP,
            transactions = emptyList()
        )
        assertNotNull(yesterdayEntry)
        assertEquals(25000.0, yesterdayEntry!!.amount, 0.01)
        assertEquals(CurrencyCode.SYP, yesterdayEntry.currency)
        assertEquals("طعام وشراب", yesterdayEntry.category)
        assertEquals(FinanceEngine.daysAgoStr(1), yesterdayEntry.date)
        assertEquals("فروج", yesterdayEntry.note)

        val kEntry = FinanceEngine.parseQuickEntry(
            raw = "بنزين 10k اول امبارح",
            displayCurrency = CurrencyCode.SYP,
            transactions = emptyList()
        )
        assertNotNull(kEntry)
        assertEquals(10000.0, kEntry!!.amount, 0.01)
        assertEquals("مواصلات", kEntry.category)
        assertEquals(FinanceEngine.daysAgoStr(2), kEntry.date)

        val halfEntry = FinanceEngine.parseQuickEntry(
            raw = "خبز نص الف كاش",
            displayCurrency = CurrencyCode.SYP,
            transactions = emptyList()
        )
        assertNotNull(halfEntry)
        assertEquals(500.0, halfEntry!!.amount, 0.01)
        assertEquals(WalletMethod.CASH, halfEntry.forcedMethod)
        assertEquals("طعام وشراب", halfEntry.category)

        val incomeEntry = FinanceEngine.parseQuickEntry(
            raw = "وصلني 100 دولار",
            displayCurrency = CurrencyCode.SYP,
            transactions = emptyList()
        )
        assertNotNull(incomeEntry)
        assertEquals(100.0, incomeEntry!!.amount, 0.01)
        assertEquals(CurrencyCode.USD, incomeEntry.currency)
        assertEquals(true, incomeEntry.isIncome)
    }
}
