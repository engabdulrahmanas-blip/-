package com.example

import com.example.domain.engine.AdaptiveLearningEngine
import com.example.domain.engine.FinanceEngine
import com.example.domain.engine.TimeBucket
import com.example.domain.model.CurrencyCode
import com.example.domain.model.FinanceSettings
import com.example.domain.model.FinanceState
import com.example.domain.model.TransactionItem
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLearningEngineTest {

    @Test
    fun `adaptive engine learns time-of-day templates, category order, amounts, and preferred currency`() {
        val transactions = listOf(
            // Morning bread x3 (electronic, SYP, 1500)
            TransactionItem("m1", TransactionType.EXPENSE, 1500.0, CurrencyCode.SYP, WalletMethod.ELECTRONIC, 0.1, "2026-12-20", "2026-12-20T08:15:00Z", "طعام وشراب", "خبز"),
            TransactionItem("m2", TransactionType.EXPENSE, 1500.0, CurrencyCode.SYP, WalletMethod.ELECTRONIC, 0.1, "2026-12-21", "2026-12-21T08:30:00Z", "طعام وشراب", "خبز"),
            TransactionItem("m3", TransactionType.EXPENSE, 1500.0, CurrencyCode.SYP, WalletMethod.ELECTRONIC, 0.1, "2026-12-22", "2026-12-22T09:00:00Z", "طعام وشراب", "خبز"),
            // Evening taxi x4 (electronic, SYP, 10000)
            TransactionItem("e1", TransactionType.EXPENSE, 10000.0, CurrencyCode.SYP, WalletMethod.ELECTRONIC, 0.7, "2026-12-20", "2026-12-20T20:10:00Z", "مواصلات", "تاكسي"),
            TransactionItem("e2", TransactionType.EXPENSE, 10000.0, CurrencyCode.SYP, WalletMethod.ELECTRONIC, 0.7, "2026-12-21", "2026-12-21T20:30:00Z", "مواصلات", "تاكسي"),
            TransactionItem("e3", TransactionType.EXPENSE, 10000.0, CurrencyCode.SYP, WalletMethod.ELECTRONIC, 0.7, "2026-12-22", "2026-12-22T21:00:00Z", "مواصلات", "تاكسي"),
            TransactionItem("e4", TransactionType.EXPENSE, 10000.0, CurrencyCode.SYP, WalletMethod.ELECTRONIC, 0.7, "2026-12-23", "2026-12-23T19:45:00Z", "مواصلات", "تاكسي")
        )
        val state = FinanceState(
            settings = FinanceSettings(displayCurrency = CurrencyCode.SYP, fxSyp = 150.0),
            transactions = transactions
        )
        val templates = FinanceEngine.frequentTemplates(transactions, state)
        val recurring = FinanceEngine.detectRecurringPatterns(state)

        val morningProfile = AdaptiveLearningEngine.buildProfile(
            state = state,
            frequentTemplates = templates,
            recurringPatterns = recurring,
            enabled = true,
            totalInteractions = 12,
            mostVisitedTabLabel = "الرئيسية",
            currentHour = 8
        )

        assertTrue(morningProfile.enabled)
        assertEquals(TimeBucket.MORNING, morningProfile.currentTimeBucket)
        assertEquals(TimeBucket.EVENING, morningProfile.peakTimeBucket)
        assertEquals(CurrencyCode.SYP, morningProfile.preferredCurrency)
        assertEquals(WalletMethod.ELECTRONIC, morningProfile.preferredMethod)
        assertEquals("مواصلات", morningProfile.orderedCategories.first())
        assertEquals("طعام وشراب", morningProfile.orderedCategories[1])
        assertTrue(morningProfile.hasTimeMatchedBoost)
        assertEquals("خبز", morningProfile.timeMatchedTemplates.first().label)
        assertTrue(morningProfile.learnedAmountsByCurrency[CurrencyCode.SYP].orEmpty().contains(10000.0))
        assertTrue(morningProfile.masteryPercent > 15)
        assertTrue(morningProfile.personalizedInsight.isNotBlank())

        val eveningProfile = AdaptiveLearningEngine.buildProfile(
            state = state,
            frequentTemplates = templates,
            recurringPatterns = recurring,
            enabled = true,
            currentHour = 20
        )
        assertEquals("تاكسي", eveningProfile.timeMatchedTemplates.first().label)
    }

    @Test
    fun `disabled adaptive profile keeps defaults without boosting`() {
        val state = FinanceState()
        val profile = AdaptiveLearningEngine.buildProfile(
            state = state,
            frequentTemplates = emptyList(),
            recurringPatterns = emptyList(),
            enabled = false
        )
        assertEquals(false, profile.enabled)
        assertEquals(0, profile.masteryPercent)
        assertEquals("التكيّف متوقف", profile.stageTitle)
    }
}
