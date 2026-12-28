package com.example.domain.engine

import com.example.domain.model.CurrencyCode
import com.example.domain.model.ExpenseCategories
import com.example.domain.model.FinanceState
import com.example.domain.model.FrequentTemplate
import com.example.domain.model.RecurringPattern
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletMethod
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.math.roundToInt

enum class TimeBucket(val arabicLabel: String) {
    MORNING("الصباح"),
    AFTERNOON("الظهيرة"),
    EVENING("المساء"),
    NIGHT("الليل");

    companion object {
        fun fromHour(hour: Int): TimeBucket = when (hour) {
            in 5..11 -> MORNING
            in 12..17 -> AFTERNOON
            in 18..23 -> EVENING
            else -> NIGHT
        }
    }
}

data class AdaptiveProfile(
    val enabled: Boolean = true,
    val stageTitle: String = "بداية التعلّم",
    val masteryPercent: Int = 0,
    val learnedTxCount: Int = 0,
    val learnedKeywordsCount: Int = 0,
    val recurringHabitsCount: Int = 0,
    val currentTimeBucket: TimeBucket = TimeBucket.MORNING,
    val peakTimeBucket: TimeBucket? = null,
    val preferredCurrency: CurrencyCode? = null,
    val preferredMethod: WalletMethod? = null,
    val orderedCategories: List<String> = ExpenseCategories.all,
    val learnedAmountsByCurrency: Map<CurrencyCode, List<Double>> = emptyMap(),
    val timeMatchedTemplates: List<FrequentTemplate> = emptyList(),
    val hasTimeMatchedBoost: Boolean = false,
    val mostActiveDayArabic: String? = null,
    val personalizedInsight: String = "كل حركة تسجّلها تساعد التطبيق على فهم عاداتك وتخصيص الاختصارات لك تلقائياً.",
    val totalInteractions: Int = 0,
    val mostVisitedTabLabel: String? = null
)

object AdaptiveLearningEngine {

    private val hourRegex = Regex("T(\\d{2}):\\d{2}")

    fun extractHour(createdAt: String): Int? {
        val m = hourRegex.find(createdAt) ?: return null
        return m.groupValues[1].toIntOrNull()?.takeIf { it in 0..23 }
    }

    private fun dayOfWeekArabic(isoDate: String): String? = runCatching {
        when (LocalDate.parse(isoDate).dayOfWeek.value) {
            1 -> "الاثنين"
            2 -> "الثلاثاء"
            3 -> "الأربعاء"
            4 -> "الخميس"
            5 -> "الجمعة"
            6 -> "السبت"
            7 -> "الأحد"
            else -> null
        }
    }.getOrNull()

    fun buildProfile(
        state: FinanceState,
        frequentTemplates: List<FrequentTemplate>,
        recurringPatterns: List<RecurringPattern>,
        enabled: Boolean = true,
        totalInteractions: Int = 0,
        mostVisitedTabLabel: String? = null,
        currentHour: Int = LocalTime.now().hour
    ): AdaptiveProfile {
        val currentBucket = TimeBucket.fromHour(currentHour)
        val expenses = state.transactions.filter { it.type == TransactionType.EXPENSE }
        val learnedTxCount = state.transactions.size

        if (!enabled) {
            return AdaptiveProfile(
                enabled = false,
                stageTitle = "التكيّف متوقف",
                masteryPercent = 0,
                learnedTxCount = learnedTxCount,
                currentTimeBucket = currentBucket,
                orderedCategories = ExpenseCategories.all,
                timeMatchedTemplates = frequentTemplates,
                personalizedInsight = "فعّل التكيّف الذكي ليبدأ التطبيق بترتيب فئاتك وقوالبك ومبالغك المعتادة تلقائياً.",
                totalInteractions = totalInteractions,
                mostVisitedTabLabel = mostVisitedTabLabel
            )
        }

        // 1. Learned note keywords (personal auto-categorization vocabulary)
        val learnedKeywordsCount = expenses
            .filter { !it.category.isNullOrBlank() && it.category != "أخرى" && it.note.isNotBlank() }
            .map { FinanceEngine.canonicalNoteKey(it.note) }
            .filter { it.length >= 2 }
            .distinct()
            .size

        // 2. Category frequency ordering
        val catCounts = expenses
            .map { it.category?.ifBlank { "أخرى" } ?: "أخرى" }
            .groupingBy { it }
            .eachCount()
        val orderedCategories = ExpenseCategories.all.sortedWith(
            compareByDescending<String> { catCounts[it] ?: 0 }
                .thenBy { ExpenseCategories.all.indexOf(it) }
        )

        // 3. Preferred active currency (ignore retired TRY)
        val activeExpCurrencies = expenses
            .map { it.currency }
            .filter { it in CurrencyCode.activeCurrencies }
        val preferredCurrency = activeExpCurrencies
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
            ?.takeIf { activeExpCurrencies.size >= 3 }
            ?.key

        // 4. Preferred payment method
        val methodCounts = expenses
            .filter { it.method != WalletMethod.STASH }
            .groupingBy { it.method }
            .eachCount()
        val preferredMethod = methodCounts
            .maxByOrNull { it.value }
            ?.takeIf { expenses.size >= 3 }
            ?.key

        // 5. Frequent real amounts per active currency
        val learnedAmounts = mutableMapOf<CurrencyCode, List<Double>>()
        CurrencyCode.activeCurrencies.forEach { cur ->
            val topAmounts = expenses
                .filter { it.currency == cur && it.amount > 0.0 }
                .groupingBy { roundForGrouping(it.amount, cur) }
                .eachCount()
                .entries
                .filter { it.value >= 2 }
                .sortedWith(compareByDescending<Map.Entry<Double, Int>> { it.value }.thenBy { it.key })
                .map { it.key }
                .take(3)
            if (topAmounts.isNotEmpty()) {
                learnedAmounts[cur] = topAmounts
            }
        }

        // 6. Time-of-day buckets & peak spending period
        val bucketCounts = mutableMapOf<TimeBucket, Int>()
        val bucketNoteCounts = mutableMapOf<TimeBucket, MutableMap<String, Int>>()
        val dayCounts = mutableMapOf<String, Int>()

        expenses.forEach { tx ->
            val h = extractHour(tx.createdAt)
            if (h != null) {
                val b = TimeBucket.fromHour(h)
                bucketCounts[b] = (bucketCounts[b] ?: 0) + 1
                if (tx.note.isNotBlank()) {
                    val key = FinanceEngine.canonicalNoteKey(tx.note)
                    if (key.length >= 2) {
                        val noteMap = bucketNoteCounts.getOrPut(b) { mutableMapOf() }
                        noteMap[key] = (noteMap[key] ?: 0) + 1
                    }
                }
            }
            dayOfWeekArabic(tx.date)?.let { d ->
                dayCounts[d] = (dayCounts[d] ?: 0) + 1
            }
        }

        val peakTimeBucket = bucketCounts
            .maxByOrNull { it.value }
            ?.takeIf { it.value >= 3 }
            ?.key

        val mostActiveDay = dayCounts
            .maxByOrNull { it.value }
            ?.takeIf { it.value >= 3 }
            ?.key

        // Boost templates that the user typically logs during the current time bucket
        val currentBucketNotes = bucketNoteCounts[currentBucket].orEmpty()
        var hasTimeBoost = false
        val timeMatchedTemplates = frequentTemplates.sortedWith(
            compareByDescending<FrequentTemplate> { tpl ->
                val noteScore = currentBucketNotes[FinanceEngine.canonicalNoteKey(tpl.label)] ?: 0
                if (noteScore > 0) hasTimeBoost = true
                noteScore
            }.thenByDescending { it.count }
        )

        // 7. Compute smooth adaptation mastery score (0..100%)
        val txScore = (learnedTxCount.coerceAtMost(60) / 60.0) * 40.0
        val kwScore = (learnedKeywordsCount.coerceAtMost(20) / 20.0) * 25.0
        val habitScore = (recurringPatterns.size.coerceAtMost(6) / 6.0) * 20.0
        val interactionScore = (totalInteractions.coerceAtMost(30) / 30.0) * 15.0
        val mastery = (txScore + kwScore + habitScore + interactionScore).roundToInt().coerceIn(0, 100)

        val stageTitle = when {
            mastery >= 80 -> "مُخصّص بالكامل لك"
            mastery >= 50 -> "تعلّم متقدّم"
            mastery >= 20 -> "يتكيّف مع عاداتك"
            else -> "بداية التعلّم"
        }

        val insight = buildInsightText(
            learnedTxCount = learnedTxCount,
            peakTimeBucket = peakTimeBucket,
            currentBucket = currentBucket,
            hasTimeBoost = hasTimeBoost,
            preferredCurrency = preferredCurrency,
            preferredMethod = preferredMethod,
            learnedKeywordsCount = learnedKeywordsCount,
            mostActiveDay = mostActiveDay
        )

        return AdaptiveProfile(
            enabled = true,
            stageTitle = stageTitle,
            masteryPercent = mastery,
            learnedTxCount = learnedTxCount,
            learnedKeywordsCount = learnedKeywordsCount,
            recurringHabitsCount = recurringPatterns.size,
            currentTimeBucket = currentBucket,
            peakTimeBucket = peakTimeBucket,
            preferredCurrency = preferredCurrency,
            preferredMethod = preferredMethod,
            orderedCategories = orderedCategories,
            learnedAmountsByCurrency = learnedAmounts,
            timeMatchedTemplates = timeMatchedTemplates,
            hasTimeMatchedBoost = hasTimeBoost,
            mostActiveDayArabic = mostActiveDay,
            personalizedInsight = insight,
            totalInteractions = totalInteractions,
            mostVisitedTabLabel = mostVisitedTabLabel
        )
    }

    private fun roundForGrouping(amount: Double, currency: CurrencyCode): Double {
        return if (currency == CurrencyCode.SYP) {
            (amount / 100.0).roundToInt() * 100.0
        } else {
            (amount * 100.0).roundToInt() / 100.0
        }
    }

    private fun buildInsightText(
        learnedTxCount: Int,
        peakTimeBucket: TimeBucket?,
        currentBucket: TimeBucket,
        hasTimeBoost: Boolean,
        preferredCurrency: CurrencyCode?,
        preferredMethod: WalletMethod?,
        learnedKeywordsCount: Int,
        mostActiveDay: String?
    ): String {
        if (learnedTxCount < 3) {
            return "سجّل بضع حركات إضافية ليبدأ التطبيق بترتيب فئاتك واقتراح مبالغك المعتادة تلقائياً."
        }
        val parts = mutableListOf<String>()
        if (hasTimeBoost) {
            parts.add("رتّبنا قوالبك السريعة لتناسب عاداتك في ${currentBucket.arabicLabel}")
        } else if (peakTimeBucket != null) {
            parts.add("أكثر وقت تسجّل فيه مصاريفك هو ${peakTimeBucket.arabicLabel}")
        }
        if (preferredCurrency != null && preferredMethod != null) {
            parts.add("اختيارك المعتاد هو ${preferredCurrency.arabicName} (${preferredMethod.arabicLabel})")
        }
        if (mostActiveDay != null) {
            parts.add("وأكثر يوم تنفق فيه هو $mostActiveDay")
        }
        if (learnedKeywordsCount >= 3 && parts.size < 2) {
            parts.add("تعلّم التطبيق تصنيف $learnedKeywordsCount مفردة خاصة بك تلقائياً")
        }
        return if (parts.isEmpty()) {
            "التطبيق يراقب أنماطك ويُحسّن ترتيب الفئات والاختصارات مع كل حركة جديدة."
        } else {
            parts.joinToString(" · ") + "."
        }
    }

    fun formatCompactAmount(amount: Double, currency: CurrencyCode): String {
        return if (currency == CurrencyCode.SYP && amount >= 1000.0 && amount % 1000.0 == 0.0) {
            "${(amount / 1000.0).toInt()} ألف"
        } else if (amount % 1.0 == 0.0) {
            if (currency == CurrencyCode.USD) "$${amount.toLong()}" else amount.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", amount).trimEnd('0').trimEnd('.')
        }
    }
}
