package com.example.domain.engine

import com.example.domain.model.AnomalyKind
import com.example.domain.model.AssistantReply
import com.example.domain.model.BudgetAlert
import com.example.domain.model.BudgetSuggestion
import com.example.domain.model.CategoryBudgetItem
import com.example.domain.model.CategoryMonthComparison
import com.example.domain.model.CoachSummary
import com.example.domain.model.CurrencyCode
import com.example.domain.model.CurrencyMonthComparison
import com.example.domain.model.CurrencyShare
import com.example.domain.model.DebtItem
import com.example.domain.model.DebtRepaymentStats
import com.example.domain.model.DebtType
import com.example.domain.model.ExpenseCategories
import com.example.domain.model.FinanceMetrics
import com.example.domain.model.FinanceSettings
import com.example.domain.model.FinanceState
import com.example.domain.model.FinancialHealthScore
import com.example.domain.model.FrequentTemplate
import com.example.domain.model.FxExposureReport
import com.example.domain.model.FxLogEntry
import com.example.domain.model.FxProtectionAlert
import com.example.domain.model.HealthFactor
import com.example.domain.model.InsightItem
import com.example.domain.model.MonthlyComparisonReport
import com.example.domain.model.PlannedPurchaseItem
import com.example.domain.model.PurchaseActionPayload
import com.example.domain.model.PurchaseAdvice
import com.example.domain.model.PurchasePriority
import com.example.domain.model.QuickParsedEntry
import com.example.domain.model.RecurringPattern
import com.example.domain.model.SavingsGoalItem
import com.example.domain.model.SpendingAnomaly
import com.example.domain.model.ThemeMode
import com.example.domain.model.ToneLevel
import com.example.domain.model.TransactionItem
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletBalance
import com.example.domain.model.WalletMethod
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object FinanceEngine {

    private const val ONE_DAY_MS = 86_400_000L

    fun uid(): String =
        System.currentTimeMillis().toString(36) + UUID.randomUUID().toString().take(6)

    fun todayStr(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    fun isoNow(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        return sdf.format(Date())
    }

    fun daysAgoStr(days: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -days)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(cal.time)
    }

    fun monthKey(date: String = todayStr()): String = date.take(7)

    fun monthAgoKey(monthsAgo: Int): String {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, -monthsAgo)
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        return sdf.format(cal.time)
    }

    fun daysInMonth(year: Int, month1Based: Int): Int {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month1Based - 1)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun currentDayAndMonthLength(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.DAY_OF_MONTH) to cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun dayOfWeekIndex(dateStr: String): Int {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = sdf.parse(dateStr) ?: return 0
            val cal = Calendar.getInstance()
            cal.time = date
            cal.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sunday .. 6 = Saturday
        } catch (_: Exception) {
            0
        }
    }

    fun daysBetween(startDateStr: String, endDateStr: String): Int {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val d1 = sdf.parse(startDateStr)?.time ?: return 0
            val d2 = sdf.parse(endDateStr)?.time ?: return 0
            ((d2 - d1).toDouble() / ONE_DAY_MS).roundToInt()
        } catch (_: Exception) {
            0
        }
    }

    fun ceilDaysUntil(targetDateStr: String, fromDateStr: String = todayStr()): Int {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val d1 = sdf.parse(fromDateStr)?.time ?: return 0
            val d2 = sdf.parse(targetDateStr)?.time ?: return 0
            ceil((d2 - d1).toDouble() / ONE_DAY_MS).toInt()
        } catch (_: Exception) {
            0
        }
    }

    fun normalizeArabic(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in '\u064B'..'\u065F', '\u0670', '\u0640' -> Unit
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ى' -> sb.append('ي')
                'ة' -> sb.append('ه')
                in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                '؟', '?', '!', '،', ',' -> sb.append(' ')
                else -> sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString()
    }

    fun normalizeDigitsOnly(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            if (ch in '٠'..'٩') {
                sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toUsd(amount: Double, currency: CurrencyCode, settings: FinanceSettings): Double {
        val r = settings.rate(currency)
        return if (r > 0.0) amount / r else 0.0
    }

    fun convert(amount: Double, from: CurrencyCode, to: CurrencyCode, settings: FinanceSettings): Double? {
        if (from == to) return amount
        val rf = settings.rate(from)
        val rt = settings.rate(to)
        return if (rf > 0.0 && rt > 0.0) amount / rf * rt else null
    }

    fun txUsd(tx: TransactionItem, settings: FinanceSettings): Double {
        return if (tx.usdValue > 0.0) tx.usdValue else toUsd(tx.amount, tx.currency, settings)
    }

    fun formatCurrency(amount: Double, currency: CurrencyCode): String {
        val isInt = abs(amount - amount.roundToInt()) < 0.005
        val nf = NumberFormat.getNumberInstance(Locale.US)
        nf.minimumFractionDigits = currency.decimals
        nf.maximumFractionDigits = if (currency.decimals == 0) {
            if (isInt) 0 else 2
        } else {
            currency.decimals
        }
        val sign = if (amount < 0) "-" else ""
        return "$sign${nf.format(abs(amount))} ${currency.symbol}"
    }

    fun formatDisplayFromUsd(usdAmount: Double, settings: FinanceSettings): String {
        val dc = settings.displayCurrency
        val converted = usdAmount * settings.rate(dc)
        return formatCurrency(converted, dc)
    }

    fun inDisplayAmount(usdAmount: Double, settings: FinanceSettings): Double {
        return usdAmount * settings.rate(settings.displayCurrency)
    }

    fun walletTotalUsd(
        wallets: Map<CurrencyCode, WalletBalance>,
        methods: List<WalletMethod>,
        settings: FinanceSettings
    ): Double {
        return CurrencyCode.entries.sumOf { c ->
            val wb = wallets[c] ?: WalletBalance(c)
            methods.sumOf { m -> toUsd(wb.amountFor(m), c, settings) }
        }
    }

    fun round2(value: Double): Double {
        val rounded = kotlin.math.round(value * 100.0) / 100.0
        return if (rounded == -0.0) 0.0 else rounded
    }

    fun sortTransactionsChronologically(transactions: List<TransactionItem>): List<TransactionItem> {
        return transactions.sortedWith(
            compareByDescending<TransactionItem> { it.date }
                .thenByDescending { it.createdAt }
        )
    }

    fun canonicalNoteKey(raw: String): String {
        val stripped = unitRegex.replace(normalizeDigitsOnly(raw), " ")
        return normalizeArabic(stripped)
            .replace("كهرباء", "كهربا")
            .replace("بانزين", "بنزين")
            .replace("شاوما", "شاورما")
            .replace("فطيره", "فطاير")
            .replace("ذبيب", "زبيب")
            .replace("مصروف لحلا", "مصروف حلا")
            .replace("جهاز الضغط", "جهاز ضغط")
            .replace("الاهل", "اهل")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun learnCategory(note: String, transactions: List<TransactionItem>): String? {
        val w = canonicalNoteKey(note)
        if (w.length < 2) return null
        val counts = mutableMapOf<String, Int>()
        for (t in transactions) {
            if (t.type != TransactionType.EXPENSE || t.category.isNullOrBlank() || t.category == "أخرى" || t.note.isBlank()) {
                continue
            }
            val tn = canonicalNoteKey(t.note)
            if (tn == w || (w.length >= 3 && (tn.contains(w) || w.contains(tn)))) {
                counts[t.category] = (counts[t.category] ?: 0) + 1
            }
        }
        return counts.maxByOrNull { it.value }?.key
    }

    fun guessCategory(
        rawNote: String,
        transactions: List<TransactionItem>,
        allowLearn: Boolean = true
    ): String {
        val s = normalizeArabic(rawNote)
        if (s.isBlank()) return "أخرى"
        for ((cat, words) in ExpenseCategories.keywords) {
            if (cat != "أخرى" && words.any { w -> s.contains(normalizeArabic(w)) }) {
                return cat
            }
        }
        if (allowLearn) {
            val learned = learnCategory(rawNote.trim(), transactions)
            if (learned != null) return learned
        }
        return "أخرى"
    }

    fun buildLearnedCategoryIndex(transactions: List<TransactionItem>): Map<String, String> {
        val countsByKey = HashMap<String, MutableMap<String, Int>>()
        for (t in transactions) {
            if (t.type != TransactionType.EXPENSE ||
                t.category.isNullOrBlank() ||
                t.category == "أخرى" ||
                t.note.isBlank()
            ) {
                continue
            }
            val key = canonicalNoteKey(t.note)
            if (key.length < 2) continue
            val catMap = countsByKey.getOrPut(key) { HashMap(4) }
            catMap[t.category] = (catMap[t.category] ?: 0) + 1
        }
        return countsByKey.mapValues { (_, counts) ->
            counts.maxByOrNull { it.value }?.key ?: "أخرى"
        }.filterValues { it != "أخرى" }
    }

    fun guessCategoryWithIndex(
        rawNote: String,
        learnedIndex: Map<String, String>
    ): String {
        val keywordGuess = guessCategory(rawNote, emptyList(), allowLearn = false)
        if (keywordGuess != "أخرى") return keywordGuess
        val w = canonicalNoteKey(rawNote)
        if (w.length < 2) return "أخرى"
        learnedIndex[w]?.let { return it }
        if (w.length >= 3) {
            for ((knownKey, cat) in learnedIndex) {
                if (knownKey.contains(w) || w.contains(knownKey)) {
                    return cat
                }
            }
        }
        return "أخرى"
    }

    fun uncategorizedSuggestions(transactions: List<TransactionItem>): List<TransactionItem> {
        val learnedIndex = buildLearnedCategoryIndex(transactions)
        return transactions.filter { t ->
            t.type == TransactionType.EXPENSE &&
                (t.category == "أخرى" || t.category.isNullOrBlank()) &&
                t.note.isNotBlank() &&
                guessCategoryWithIndex(t.note, learnedIndex) != "أخرى"
        }
    }

    fun pickMethod(
        currency: CurrencyCode,
        amount: Double,
        isIncome: Boolean,
        state: FinanceState
    ): WalletMethod? {
        val wb = state.wallets[currency] ?: WalletBalance(currency)
        val pref = state.settings.lastMethodByCurrency[currency] ?: state.settings.lastMethod
        if (isIncome) {
            if (pref != null && pref != WalletMethod.STASH) return pref
            return if (wb.electronic >= wb.cash) WalletMethod.ELECTRONIC else WalletMethod.CASH
        }
        if (pref != null && pref != WalletMethod.STASH && wb.amountFor(pref) >= amount) {
            return pref
        }
        return listOf(WalletMethod.ELECTRONIC, WalletMethod.CASH)
            .sortedByDescending { wb.amountFor(it) }
            .firstOrNull { wb.amountFor(it) >= amount }
    }

    fun predictMethod(
        note: String,
        category: String,
        currency: CurrencyCode,
        amount: Double,
        isIncome: Boolean,
        state: FinanceState
    ): WalletMethod? {
        val wb = state.wallets[currency] ?: WalletBalance(currency)
        fun isUsable(m: WalletMethod): Boolean =
            m != WalletMethod.STASH && (isIncome || wb.amountFor(m) >= amount)

        val key = canonicalNoteKey(note)
        if (key.length >= 2) {
            val noteMatches = state.transactions.filter { t ->
                t.method != WalletMethod.STASH &&
                    (if (isIncome) t.type == TransactionType.INCOME else t.type == TransactionType.EXPENSE) &&
                    t.note.isNotBlank() &&
                    canonicalNoteKey(t.note) == key
            }
            if (noteMatches.isNotEmpty()) {
                val topNoteMethod = noteMatches
                    .groupingBy { it.method }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key
                if (topNoteMethod != null && isUsable(topNoteMethod)) {
                    return topNoteMethod
                }
            }
        }

        if (!isIncome && category.isNotBlank() && category != "أخرى") {
            val catMatches = state.transactions.filter { t ->
                t.type == TransactionType.EXPENSE &&
                    t.method != WalletMethod.STASH &&
                    t.currency == currency &&
                    t.category == category
            }
            if (catMatches.size >= 2) {
                val topCatMethod = catMatches
                    .groupingBy { it.method }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key
                if (topCatMethod != null && isUsable(topCatMethod)) {
                    return topCatMethod
                }
            }
        }

        return pickMethod(currency, amount, isIncome, state)
    }

    private val unitRegex = Regex(
        "\\d+(?:[.,]\\d+)?\\s*(?:كيلو|كليو|كغ|غرام|غ|لتر|حبه|حبة|حبات|علبه|علبة|علب|ربطه|ربطة|ربطات|كيس|قطعه|قطعة|قطع|مرات|مرة)",
        RegexOption.IGNORE_CASE
    )
    private val numRegex = Regex("\\d+(?:[.,]\\d+)?")
    private val tryRegex = Regex("(₺|تركي|ليره تركيه|ليرة تركية|ل\\.?ت|try)", RegexOption.IGNORE_CASE)
    private val sypRegex = Regex("(ل\\.?س|سوري|سورية|ليرة|ليره|syp)", RegexOption.IGNORE_CASE)
    private val usdRegex = Regex("(\\$|دولار|usd)", RegexOption.IGNORE_CASE)
    private val cashRegex = Regex("(كاش|نقدي|نقدا|جيب)")
    private val elecRegex = Regex("(الكتروني|إلكتروني|بنك|تطبيق|شام كاش|بطاقة)")
    private val stripTokensRegex = Regex(
        "(₺|\\$|دولار|ليرة تركية|ليره تركيه|ليرة سورية|ليره سوريه|تركي|سوري|سورية|ليرة|ليره|ل\\.?س|ل\\.?ت|usd|try|syp|كاش|نقدي|نقدا|الكتروني|إلكتروني|شام كاش)",
        RegexOption.IGNORE_CASE
    )
    private val dateTokensRegex = Regex("(أمس|امس|اليوم)")
    private val incomeRegex = Regex("(راتب|وارد|قبضت|استلمت|دخل|حوالة|مكافأة|هدية مالية)")
    private val yesterdayRegex = Regex("(أمس|امس)")

    fun parseQuickEntry(
        raw: String,
        displayCurrency: CurrencyCode,
        transactions: List<TransactionItem>
    ): QuickParsedEntry? {
        val cleanS = normalizeDigitsOnly(raw)
        val unitFree = unitRegex.replace(cleanS, " ")
        val nums = numRegex.findAll(unitFree).map { it.value }.toList()
        val fallbackNums = numRegex.findAll(cleanS).map { it.value }.toList()
        val numStr = nums.lastOrNull() ?: fallbackNums.lastOrNull() ?: return null
        val amount = numStr.replace(',', '.').toDoubleOrNull() ?: return null
        if (amount <= 0.0) return null

        val currency = when {
            tryRegex.containsMatchIn(cleanS) -> CurrencyCode.TRY
            sypRegex.containsMatchIn(cleanS) -> CurrencyCode.SYP
            usdRegex.containsMatchIn(cleanS) -> CurrencyCode.USD
            else -> displayCurrency
        }

        val forcedMethod = when {
            cashRegex.containsMatchIn(cleanS) -> WalletMethod.CASH
            elecRegex.containsMatchIn(cleanS) -> WalletMethod.ELECTRONIC
            else -> null
        }

        val note = cleanS
            .replaceFirst(numStr, "")
            .replace(dateTokensRegex, "")
            .replace(stripTokensRegex, " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        val cat = guessCategory(note.ifBlank { cleanS }, transactions, allowLearn = true)
        val isIncome = incomeRegex.containsMatchIn(cleanS)
        val date = if (yesterdayRegex.containsMatchIn(cleanS)) daysAgoStr(1) else todayStr()

        return QuickParsedEntry(
            amount = amount,
            currency = currency,
            category = cat,
            note = note.ifBlank { cat },
            isIncome = isIncome,
            date = date,
            forcedMethod = forcedMethod
        )
    }

    fun computeMetrics(state: FinanceState): FinanceMetrics {
        val (day, totalDays) = currentDayAndMonthLength()
        val left = max(1, totalDays - day + 1)
        val mk = monthKey()
        val settings = state.settings

        val monthExpenses = state.transactions.filter {
            it.type == TransactionType.EXPENSE && it.date.startsWith(mk)
        }
        val spent = monthExpenses.sumOf { txUsd(it, settings) }
        val income = state.transactions
            .filter { it.type == TransactionType.INCOME && it.date.startsWith(mk) }
            .sumOf { txUsd(it, settings) }

        val d14 = daysAgoStr(14)
        val e14 = state.transactions.filter { it.type == TransactionType.EXPENSE && it.date >= d14 }
        val firstDate = e14.minOfOrNull { it.date } ?: "9999"
        val span = if (e14.isNotEmpty()) {
            min(14, max(1, daysBetween(firstDate, todayStr()) + 1))
        } else {
            14
        }
        val r14 = e14.sumOf { txUsd(it, settings) } / span

        val liquid = walletTotalUsd(state.wallets, listOf(WalletMethod.CASH, WalletMethod.ELECTRONIC), settings)
        val stash = walletTotalUsd(state.wallets, listOf(WalletMethod.STASH), settings)
        val recv = state.debts.filter { it.type == DebtType.RECEIVABLE }.sumOf { toUsd(it.remaining, it.currency, settings) }
        val pay = state.debts.filter { it.type == DebtType.PAYABLE }.sumOf { toUsd(it.remaining, it.currency, settings) }

        val reserve = income * settings.savingsPercent / 100.0
        val rawSafe = max(0.0, liquid - pay - reserve) / left
        val incRem = if (income > 0) max(0.0, income - reserve - spent) / left else 0.0
        val spreadSafe = max(0.0, liquid - pay - reserve) / (left + 20)
        val safe = if (left <= 10 && r14 > 0 && rawSafe > r14 * 2.2) {
            max(incRem, min(rawSafe, spreadSafe))
        } else {
            rawSafe
        }

        val cats = mutableMapOf<String, Double>()
        for (t in monthExpenses) {
            val k = t.category?.ifBlank { "أخرى" } ?: "أخرى"
            cats[k] = (cats[k] ?: 0.0) + txUsd(t, settings)
        }

        return FinanceMetrics(
            dayOfMonth = day,
            totalDaysInMonth = totalDays,
            daysLeft = left,
            spentUsd = spent,
            incomeUsd = income,
            burnRate14Usd = r14,
            liquidUsd = liquid,
            stashUsd = stash,
            receivableUsd = recv,
            payableUsd = pay,
            reserveUsd = reserve,
            safeDailyUsd = safe,
            rawSafeDailyUsd = rawSafe,
            categoryTotalsUsd = cats,
            projectedMonthSpendUsd = spent + r14 * left,
            runwayDays = if (r14 > 0) floor(liquid / r14).toInt() else null
        )
    }

    fun computeBudgetAlerts(state: FinanceState, metrics: FinanceMetrics): List<BudgetAlert> {
        val out = mutableListOf<BudgetAlert>()
        for ((cat, budget) in state.budgets) {
            val limitUsd = toUsd(budget.amount, budget.currency, state.settings)
            if (limitUsd <= 0.0) continue
            val spentUsd = metrics.categoryTotalsUsd[cat] ?: 0.0
            val pct = (spentUsd / limitUsd * 100.0).roundToInt()
            out.add(
                BudgetAlert(
                    category = cat,
                    budget = budget,
                    limitUsd = limitUsd,
                    spentUsd = spentUsd,
                    percent = pct,
                    isOver = spentUsd > limitUsd,
                    isWarning = spentUsd >= limitUsd * 0.8
                )
            )
        }
        return out.sortedByDescending { it.percent }
    }

    fun computeFxReports(state: FinanceState): List<FxExposureReport> {
        val sortedLog = state.fxLog.sortedBy { it.date }
        val total = walletTotalUsd(
            state.wallets,
            listOf(WalletMethod.CASH, WalletMethod.ELECTRONIC, WalletMethod.STASH),
            state.settings
        )
        val out = mutableListOf<FxExposureReport>()
        val d30 = daysAgoStr(30)
        val today = todayStr()

        for (c in listOf(CurrencyCode.TRY, CurrencyCode.SYP)) {
            val wb = state.wallets[c] ?: WalletBalance(c)
            val bal = wb.total
            val rate = state.settings.rate(c)
            if (bal <= 0.0 || rate <= 0.0 || total <= 0.0) continue

            val share = toUsd(bal, c, state.settings) / total
            val pts = sortedLog.filter { (if (c == CurrencyCode.TRY) it.fxTry else it.fxSyp) > 0.0 }
            val ref = pts.firstOrNull { it.date >= d30 } ?: pts.firstOrNull()
            var txt = "${c.arabicName}: رصيدك ${formatCurrency(bal, c)} (${(share * 100).roundToInt()}٪ من أموالك). "
            var adv: String? = null

            if (ref == null || pts.size < 2 || ref.date == today) {
                txt += "حدّث سعر الصرف في أيام مختلفة ليتتبع التغير."
            } else {
                val refRate = if (c == CurrencyCode.TRY) ref.fxTry else ref.fxSyp
                val ch = refRate / rate - 1.0
                val dU = bal / rate - bal / refRate
                val days = max(1, daysBetween(ref.date, today))
                val direction = if (ch < 0) "تآكلت القيمة بنحو " else "ارتفعت القيمة بنحو "
                val pctStr = String.format(Locale.US, "%.1f", abs(ch) * 100)
                val refStr = if (refRate % 1.0 == 0.0) refRate.toLong().toString() else refRate.toString()
                val curStr = if (rate % 1.0 == 0.0) rate.toLong().toString() else rate.toString()
                txt += "منذ $days يوماً $direction${formatDisplayFromUsd(abs(dU), state.settings)} ($pctStr٪: من $refStr إلى $curStr)."

                if (ch < -0.02 && share > 0.30) {
                    val spMonth = state.transactions
                        .filter { it.type == TransactionType.EXPENSE && it.date >= d30 && it.currency == c }
                        .sumOf { it.amount }
                    val keep = (spMonth * 1.2).roundToInt().toDouble()
                    val keepDisp = if (keep > 0.0) keep else bal * 0.4
                    adv = "نسبة ${(share * 100).roundToInt()}٪ من أموالك بـ${c.arabicName} وقيمتها تتراجع؛ احتفظ بما يكفي مصروف شهر تقريباً (${formatCurrency(keepDisp, c)}) وفكّر بتحويل الفائض للدولار."
                }
            }
            out.add(FxExposureReport(currency = c, summaryText = txt, adviceText = adv))
        }
        return out
    }

    fun computeCurrencyShares(state: FinanceState): List<CurrencyShare> {
        val total = walletTotalUsd(
            state.wallets,
            listOf(WalletMethod.CASH, WalletMethod.ELECTRONIC, WalletMethod.STASH),
            state.settings
        )
        if (total <= 0.0) return emptyList()
        return CurrencyCode.entries.mapNotNull { c ->
            val wb = state.wallets[c] ?: WalletBalance(c)
            val usd = toUsd(wb.total, c, state.settings)
            val pct = usd / total * 100.0
            if (pct > 0.5) CurrencyShare(c, pct, usd) else null
        }
    }

    fun computeFxProtectionAlert(state: FinanceState): FxProtectionAlert? {
        val total = walletTotalUsd(
            state.wallets,
            listOf(WalletMethod.CASH, WalletMethod.ELECTRONIC, WalletMethod.STASH),
            state.settings
        )
        if (total <= 0.0) return null
        val sortedLog = state.fxLog.sortedBy { it.date }
        val d30 = daysAgoStr(30)

        for (c in listOf(CurrencyCode.SYP, CurrencyCode.TRY)) {
            val wb = state.wallets[c] ?: WalletBalance(c)
            val bal = wb.total
            val rate = state.settings.rate(c)
            if (bal <= 0.0 || rate <= 0.0) continue

            val share = toUsd(bal, c, state.settings) / total
            val pts = sortedLog.filter { (if (c == CurrencyCode.TRY) it.fxTry else it.fxSyp) > 0.0 }
            val ref = pts.firstOrNull { it.date >= d30 } ?: pts.firstOrNull()
            if (ref == null || pts.size < 2) continue

            val refRate = if (c == CurrencyCode.TRY) ref.fxTry else ref.fxSyp
            if (refRate <= 0.0) continue
            val ch = refRate / rate - 1.0 // negative when currency weakens
            if (share >= 0.60 && ch <= -0.02) {
                val lossUsd = abs(bal / rate - bal / refRate)
                val spMonth = state.transactions
                    .filter { it.type == TransactionType.EXPENSE && it.date >= d30 && it.currency == c }
                    .sumOf { it.amount }
                val monthlyBuffer = if (spMonth > 0.0) spMonth * 1.2 else bal * 0.35
                val excess = (bal - monthlyBuffer).coerceAtLeast(0.0)
                val sharePct = (share * 100.0).roundToInt()
                val driftPct = abs(ch) * 100.0
                val driftStr = String.format(Locale.US, "%.1f", driftPct)
                val msg = if (excess > 0.0) {
                    "$sharePct٪ من سيولتك بـ${c.arabicName} وتراجعت قيمتها $driftStr٪ (تآكل ≈ ${formatDisplayFromUsd(lossUsd, state.settings)}). يُنصح بتحويل نحو ${formatCurrency(round2(excess), c)} للدولار لحماية قوتك الشرائية."
                } else {
                    "$sharePct٪ من سيولتك بـ${c.arabicName} وتراجعت قيمتها $driftStr٪ (تآكل ≈ ${formatDisplayFromUsd(lossUsd, state.settings)}). راقب سعر الصرف أو وزّع الفائض على الدولار."
                }
                return FxProtectionAlert(
                    currency = c,
                    sharePercent = sharePct,
                    driftPercent = driftPct,
                    estimatedLossUsd = lossUsd,
                    suggestedConvertAmount = round2(excess),
                    message = msg
                )
            }
        }
        return null
    }

    fun computeDebtStats(state: FinanceState): DebtRepaymentStats {
        val settled = state.debts.filter { it.remaining <= 0.0 }
        val paymentDatesByDebt = state.transactions
            .filter { it.type == TransactionType.DEBT_PAYMENT && !it.debtId.isNullOrBlank() }
            .groupBy { it.debtId!! }
            .mapValues { (_, list) -> list.maxOfOrNull { it.date } }

        val durations = settled.mapNotNull { d ->
            val lastPayDate = paymentDatesByDebt[d.id] ?: return@mapNotNull null
            daysBetween(d.date, lastPayDate).coerceAtLeast(0)
        }
        val avgDays = if (durations.isNotEmpty()) {
            (durations.sum().toDouble() / durations.size).roundToInt()
        } else null

        val frequentPeople = state.debts
            .map { it.person.trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(6)

        return DebtRepaymentStats(
            settledCount = settled.size,
            averageSettlementDays = avgDays,
            frequentPeople = frequentPeople
        )
    }

    fun frequentExpenseNotes(transactions: List<TransactionItem>, limit: Int = 8): List<String> {
        val grouped = linkedMapOf<String, MutableList<String>>()
        transactions
            .filter { it.type == TransactionType.EXPENSE && it.note.isNotBlank() }
            .forEach { t ->
                val key = canonicalNoteKey(t.note)
                if (key.length < 2) return@forEach
                grouped.getOrPut(key) { mutableListOf() }.add(t.note.trim())
            }
        return grouped.values
            .sortedByDescending { it.size }
            .map { it.last() }
            .distinct()
            .take(limit)
    }

    fun computeInsights(state: FinanceState, metrics: FinanceMetrics): List<InsightItem> {
        val o = mutableListOf<InsightItem>()
        val settings = state.settings
        val missing = listOf(CurrencyCode.SYP, CurrencyCode.TRY).filter { c ->
            settings.rate(c) <= 0.0 && (c == CurrencyCode.SYP || (state.wallets[c]?.total ?: 0.0) > 0.0)
        }
        if (missing.isNotEmpty()) {
            o.add(
                InsightItem(
                    "⚠️",
                    "أدخل سعر صرف ${missing.joinToString(" و") { it.arabicName }} من الإعدادات ليكتمل حساب مجموع أموالك."
                )
            )
        }

        computeBudgetAlerts(state, metrics).forEach { x ->
            if (x.isOver) {
                o.add(
                    InsightItem(
                        "🚨",
                        "تجاوزت ميزانية «${x.category}» (${formatCurrency(x.budget.amount, x.budget.currency)}) بنسبة ${x.percent}٪ — أنفقت ${formatDisplayFromUsd(x.spentUsd, settings)}."
                    )
                )
            } else if (x.isWarning) {
                o.add(
                    InsightItem(
                        "⚠️",
                        "اقتربت من سقف «${x.category}»: وصلت ${x.percent}٪ وتبقى لك ${formatDisplayFromUsd(x.limitUsd - x.spentUsd, settings)} حتى نهاية الشهر."
                    )
                )
            }
        }

        if (metrics.burnRate14Usd > 0) {
            o.add(
                InsightItem(
                    "📈",
                    "معدل إنفاقك آخر 14 يوماً ${formatDisplayFromUsd(metrics.burnRate14Usd, settings)} يومياً، وبهذه الوتيرة ينتهي الشهر عند ${formatDisplayFromUsd(metrics.projectedMonthSpendUsd, settings)} إنفاق."
                )
            )
        }

        if (metrics.runwayDays != null) {
            val icon = if (metrics.runwayDays < metrics.daysLeft) "🚨" else "🛡️"
            val suffix = if (metrics.runwayDays < metrics.daysLeft) {
                " — أقل من المتبقي من الشهر (${metrics.daysLeft} يوماً)."
            } else {
                " (أي نحو ${String.format(Locale.US, "%.1f", metrics.runwayDays / 30.0)} شهر)."
            }
            o.add(InsightItem(icon, "سيولتك تكفي حوالي ${metrics.runwayDays} يوماً بمعدلك الحالي$suffix"))
        }

        val top = metrics.categoryTotalsUsd.maxByOrNull { it.value }
        if (top != null && metrics.spentUsd > 0) {
            val pct = (top.value / metrics.spentUsd * 100.0).roundToInt()
            o.add(InsightItem("🏷️", "أكبر بند هذا الشهر: ${top.key} ($pct٪ من مصروفك)."))
        }

        val treats = metrics.categoryTotalsUsd["ترفيه"] ?: 0.0
        if (treats > 0 && metrics.spentUsd > 0 && treats / metrics.spentUsd >= 0.08) {
            val mk = monthKey()
            val cnt = state.transactions.count {
                it.type == TransactionType.EXPENSE && it.date.startsWith(mk) && it.category == "ترفيه"
            }
            val pct = (treats / metrics.spentUsd * 100.0).roundToInt()
            o.add(
                InsightItem(
                    "🍿",
                    "التسالي والمصاريف الصغيرة («ترفيه») تكررت $cnt مرة وبلغت ${formatDisplayFromUsd(treats, settings)} ($pct٪ من مصروفك)."
                )
            )
        }

        val mk = monthKey()
        val smallTxs = state.transactions.filter {
            it.type == TransactionType.EXPENSE && it.date.startsWith(mk) && txUsd(it, settings) in 0.01..3.0
        }
        val smallSumUsd = smallTxs.sumOf { txUsd(it, settings) }
        if (smallTxs.size >= 6 && metrics.spentUsd > 0 && smallSumUsd / metrics.spentUsd >= 0.12) {
            val pctSmall = (smallSumUsd / metrics.spentUsd * 100.0).roundToInt()
            o.add(
                InsightItem(
                    "🪙",
                    "المصاريف الصغيرة (أقل من 3$) تكررت ${smallTxs.size} مرة هذا الشهر وتجمّعت إلى ${formatDisplayFromUsd(smallSumUsd, settings)} ($pctSmall٪ من مصروفك)."
                )
            )
        }

        if (metrics.reserveUsd > 0) {
            o.add(
                InsightItem(
                    "🎯",
                    "هدف الادخار (${settings.savingsPercent}٪ من الوارد): احجز ${formatDisplayFromUsd(metrics.reserveUsd, settings)} هذا الشهر."
                )
            )
        } else if (metrics.stashUsd <= 0.0 && settings.savingsPercent > 0 && metrics.liquidUsd >= 100.0) {
            val suggestedStash = metrics.liquidUsd * settings.savingsPercent / 100.0
            o.add(
                InsightItem(
                    "🏦",
                    "المخبأ فارغ حالياً رغم تحديد نسبة ادخار ${settings.savingsPercent}٪ — حوّل ${formatDisplayFromUsd(suggestedStash, settings)} إلى المخبأ لحفظها."
                )
            )
        }

        val today = todayStr()
        state.debts.filter { it.remaining > 0 && !it.dueDate.isNullOrBlank() }.forEach { d ->
            val n = ceilDaysUntil(d.dueDate!!, today)
            if (n <= 7) {
                val verb = if (d.type == DebtType.PAYABLE) "عليك سداد " else "لك تحصيل "
                val prep = if (d.type == DebtType.PAYABLE) " إلى " else " من "
                val whenStr = if (n < 0) " (متأخر ${-n} يوماً)" else " خلال $n أيام"
                o.add(InsightItem("⏰", "$verb${formatCurrency(d.remaining, d.currency)}$prep${d.person}$whenStr"))
            }
        }

        computeFxReports(state).mapNotNull { it.adviceText }.forEach { adv ->
            o.add(InsightItem("💱", adv))
        }

        val duePatterns = detectRecurringPatterns(state).filter { it.isDueSoon }
        if (duePatterns.isNotEmpty()) {
            val names = duePatterns.take(2).joinToString(" و«", prefix = "«", postfix = "»") { it.label }
            o.add(
                InsightItem(
                    "🔁",
                    "مصاريف متكررة اقترب موعدها المعتاد: $names — احسب حسابها ضمن مصروف الأيام القادمة."
                )
            )
        }

        val d30 = daysAgoStr(30)
        val byDow = state.transactions
            .filter { it.type == TransactionType.EXPENSE && it.date >= d30 }
            .groupBy { dayOfWeekIndex(it.date).coerceIn(0, 6) }
            .mapValues { (_, list) -> list.sumOf { txUsd(it, settings) } }
        val peakDow = byDow.maxByOrNull { it.value }
        if (peakDow != null && byDow.size >= 3 && peakDow.value > 0) {
            val dayNames = listOf("الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")
            val total30 = byDow.values.sum()
            if (total30 > 0) {
                o.add(
                    InsightItem(
                        "📅",
                        "يوم ${dayNames[peakDow.key]} هو الأعلى إنفاقاً آخر 30 يوماً (${pct(peakDow.value, total30)}٪ من مصاريفك)."
                    )
                )
            }
        }

        val undocumentedCount = state.transactions.count {
            it.type == TransactionType.EXPENSE && it.note.isBlank()
        }
        if (undocumentedCount >= 3) {
            o.add(
                InsightItem(
                    "📝",
                    "لديك $undocumentedCount مصروفاً بدون وصف في السجل — إضافة كلمة قصيرة ترفع دقة التصنيف والتنبؤ."
                )
            )
        }

        if (o.isEmpty()) {
            o.add(InsightItem("✨", "سجّل أول مصروف لتبدأ التحليلات الذكية."))
        }
        return o
    }

    fun computeSmartCoach(state: FinanceState, metrics: FinanceMetrics): CoachSummary {
        val now = todayStr()
        val d7 = daysAgoStr(7)
        val dPrev = daysAgoStr(14)
        val settings = state.settings

        val last7 = state.transactions
            .filter { it.type == TransactionType.EXPENSE && it.date >= d7 }
            .sumOf { txUsd(it, settings) }
        val prev7 = state.transactions
            .filter { it.type == TransactionType.EXPENSE && it.date >= dPrev && it.date < d7 }
            .sumOf { txUsd(it, settings) }
        val todaySpend = state.transactions
            .filter { it.type == TransactionType.EXPENSE && it.date == now }
            .sumOf { txUsd(it, settings) }

        val avg7 = last7 / 7.0
        val change = if (prev7 > 0) (last7 - prev7) / prev7 * 100.0 else null
        val top = metrics.categoryTotalsUsd.maxByOrNull { it.value }
        val overBudget = computeBudgetAlerts(state, metrics).firstOrNull { it.isOver }

        val status: String
        val tone: ToneLevel
        val message: String

        when {
            metrics.liquidUsd <= 0 -> {
                status = "بحاجة لانتباه"
                tone = ToneLevel.ALERT
                message = "لا توجد سيولة متاحة مسجلة. راجع الأرصدة قبل اتخاذ قرار شراء."
            }
            metrics.safeDailyUsd <= 0 -> {
                status = "شدّ الحزام"
                tone = ToneLevel.ALERT
                message = "ميزانيتك المتاحة مضغوطة. أوقف الكماليات مؤقتاً وراجع المصاريف المتكررة."
            }
            overBudget != null -> {
                status = "انتبه للميزانية"
                tone = ToneLevel.WARN
                message = "بند «${overBudget.category}» تجاوز ميزانيته المحددة (${overBudget.percent}٪). هدّئ الصرف فيه حتى نهاية الشهر."
            }
            change != null && change > 20 -> {
                status = "الإنفاق يتسارع"
                tone = ToneLevel.WARN
                message = "مصروف آخر 7 أيام أعلى من الأسبوع السابق بـ ${change.roundToInt()}٪. جرّب تخفيض بند واحد هذا الأسبوع."
            }
            change != null && change < -10 -> {
                status = "تحسّن جيد"
                tone = ToneLevel.GOOD
                message = "إنفاقك انخفض ${abs(change).roundToInt()}٪ مقارنة بالأسبوع السابق. حافظ على هذا الإيقاع."
            }
            metrics.safeDailyUsd > metrics.burnRate14Usd * 1.4 && metrics.burnRate14Usd > 0 -> {
                status = "وضع مريح"
                tone = ToneLevel.GOOD
                message = "لديك هامش يومي مريح مقارنة بمعدلك الحالي؛ يمكنك تحويل الفائض إلى المخبأ أو لدولار."
            }
            else -> {
                status = "متوازن"
                tone = ToneLevel.GOOD
                message = "سجّل الحركات بانتظام؛ كلما زادت البيانات أصبحت التوصيات أدق."
            }
        }

        val tips = mutableListOf<String>()
        if (metrics.safeDailyUsd > 0) {
            val extra = if (metrics.rawSafeDailyUsd > metrics.safeDailyUsd * 1.8) " (للحفاظ على سيولة الشهر القادم)." else "."
            tips.add("السقف المتوازن لك ${formatDisplayFromUsd(metrics.safeDailyUsd, settings)} يومياً$extra")
        }
        if (todaySpend > avg7 * 1.5 && avg7 > 0) {
            tips.add("إنفاق اليوم (${formatDisplayFromUsd(todaySpend, settings)}) أعلى بوضوح من متوسطك اليومي هذا الأسبوع (${formatDisplayFromUsd(avg7, settings)}).")
        }
        if (top != null && metrics.spentUsd > 0) {
            tips.add("أكثر بند صرفت عليه هذا الشهر: «${top.key}» (${formatDisplayFromUsd(top.value, settings)}).")
        }
        val elec = walletTotalUsd(state.wallets, listOf(WalletMethod.ELECTRONIC), settings)
        val cashU = walletTotalUsd(state.wallets, listOf(WalletMethod.CASH), settings)
        if (elec > 0 && cashU > 0 && metrics.liquidUsd > 0) {
            val ep = (elec / metrics.liquidUsd * 100).roundToInt()
            val cp = (cashU / metrics.liquidUsd * 100).roundToInt()
            tips.add("توزيع السيولة: $ep٪ إلكتروني · $cp٪ نقدي.")
        }
        if (tips.isEmpty()) {
            tips.add("سجّل الوارد والمصروف فور حدوثهما لتحصل على تحليل واقعي.")
        }

        return CoachSummary(
            status = status,
            tone = tone,
            message = message,
            last7DaysUsd = last7,
            todaySpendUsd = todaySpend,
            tips = tips
        )
    }

    fun frequentTemplates(transactions: List<TransactionItem>, state: FinanceState? = null): List<FrequentTemplate> {
        val grouped = linkedMapOf<String, MutableList<TransactionItem>>()
        transactions.filter { it.type == TransactionType.EXPENSE && it.note.isNotBlank() }.forEach { t ->
            val key = canonicalNoteKey(t.note)
            if (key.length < 2) return@forEach
            grouped.getOrPut(key) { mutableListOf() }.add(t)
        }
        return grouped.values
            .filter { it.size >= 2 }
            .sortedByDescending { it.size }
            .take(6)
            .map { list ->
                val last = list.last()
                val preferred = list.groupingBy { it.method }.eachCount().maxByOrNull { it.value }?.key
                val label = last.note.trim()
                FrequentTemplate(
                    label = label,
                    count = list.size,
                    lastTransaction = last,
                    predictedMethod = if (state != null) {
                        predictMethod(
                            note = label,
                            category = last.category ?: "أخرى",
                            currency = last.currency,
                            amount = last.amount,
                            isIncome = false,
                            state = state
                        )
                    } else preferred
                )
            }
    }

    fun detectRecurringPatterns(state: FinanceState): List<RecurringPattern> {
        val today = todayStr()
        val grouped = linkedMapOf<String, MutableList<TransactionItem>>()
        state.transactions
            .filter { it.type == TransactionType.EXPENSE && it.note.isNotBlank() }
            .forEach { t ->
                val key = canonicalNoteKey(t.note)
                if (key.length < 2) return@forEach
                grouped.getOrPut(key) { mutableListOf() }.add(t)
            }

        return grouped.values
            .filter { it.size >= 2 }
            .map { rawList ->
                val sorted = rawList.sortedBy { it.date }
                val distinctDates = sorted.map { it.date }.distinct()
                val avgInterval = if (distinctDates.size >= 2) {
                    val totalSpan = max(1, daysBetween(distinctDates.first(), distinctDates.last()))
                    max(1, (totalSpan.toDouble() / (distinctDates.size - 1)).roundToInt())
                } else null
                val last = sorted.last()
                val daysSince = max(0, daysBetween(last.date, today))
                val dueSoon = avgInterval != null && avgInterval >= 3 && daysSince >= avgInterval - 2
                val preferredMethod = sorted.groupingBy { it.method }.eachCount().maxByOrNull { it.value }?.key
                    ?: last.method
                val avgUsd = sorted.sumOf { txUsd(it, state.settings) } / sorted.size
                val cleanLabel = last.note.trim().let {
                    if (it.length > 18) canonicalNoteKey(it) else it
                }
                RecurringPattern(
                    label = cleanLabel,
                    category = last.category?.ifBlank { "أخرى" } ?: "أخرى",
                    count = sorted.size,
                    averageIntervalDays = avgInterval,
                    daysSinceLast = daysSince,
                    isDueSoon = dueSoon,
                    lastAmount = last.amount,
                    lastCurrency = last.currency,
                    averageUsd = avgUsd,
                    preferredMethod = preferredMethod
                )
            }
            .sortedWith(
                compareByDescending<RecurringPattern> { it.isDueSoon }
                    .thenByDescending { it.count }
                    .thenByDescending { it.averageUsd }
            )
            .take(5)
    }

    fun suggestBudgets(state: FinanceState, metrics: FinanceMetrics): List<BudgetSuggestion> {
        val settings = state.settings
        val dc = settings.displayCurrency
        val rate = settings.rate(dc)
        if (rate <= 0.0) return emptyList()

        val mk = monthKey()
        val txCountByCat = state.transactions
            .filter { it.type == TransactionType.EXPENSE && it.date.startsWith(mk) }
            .groupingBy { it.category?.ifBlank { "أخرى" } ?: "أخرى" }
            .eachCount()

        return metrics.categoryTotalsUsd.entries
            .filter { (cat, usd) ->
                cat != "أخرى" &&
                    !state.budgets.containsKey(cat) &&
                    (usd >= 5.0 || (txCountByCat[cat] ?: 0) >= 2)
            }
            .sortedByDescending { it.value }
            .take(4)
            .map { (cat, usd) ->
                val rawDisplay = usd * 1.15 * rate
                val step = when (dc) {
                    CurrencyCode.USD -> 5.0
                    CurrencyCode.TRY -> 50.0
                    CurrencyCode.SYP -> 500.0
                }
                val rounded = (ceil(rawDisplay / step) * step).coerceAtLeast(step)
                BudgetSuggestion(
                    category = cat,
                    currentSpentUsd = usd,
                    suggestedAmount = rounded,
                    currency = dc,
                    txCount = txCountByCat[cat] ?: 1
                )
            }
    }

    fun netDailyUsd(state: FinanceState): Double {
        val d30 = daysAgoStr(30)
        val inc = state.transactions.filter { it.type == TransactionType.INCOME && it.date >= d30 }
            .sumOf { txUsd(it, state.settings) }
        val exp = state.transactions.filter { it.type == TransactionType.EXPENSE && it.date >= d30 }
            .sumOf { txUsd(it, state.settings) }
        return (inc - exp) / 30.0
    }

    fun planOrder(state: FinanceState): List<Pair<PlannedPurchaseItem, Double>> {
        val sorted = state.plannedPurchases.sortedWith(
            compareBy<PlannedPurchaseItem> { it.priority.rank }
                .thenBy { toUsd(it.amount, it.currency, state.settings) }
        )
        var cum = 0.0
        return sorted.map { p ->
            val item = p to cum
            cum += toUsd(p.amount, p.currency, state.settings)
            item
        }
    }

    fun advisePlan(
        plan: PlannedPurchaseItem,
        priorUsd: Double,
        whatIfDailyDisplay: Double,
        state: FinanceState,
        metrics: FinanceMetrics
    ): PurchaseAdvice {
        val settings = state.settings
        val c = toUsd(plan.amount, plan.currency, settings)
        if (c <= 0.0) {
            return PurchaseAdvice(
                ToneLevel.WARN,
                0.0,
                "أدخل سعر صرف عملة هذا البند من الإعدادات ليتم الحساب."
            )
        }
        val d30 = daysAgoStr(30)
        val i30 = state.transactions.filter { it.type == TransactionType.INCOME && it.date >= d30 }
            .sumOf { txUsd(it, settings) }
        val e30 = state.transactions.filter { it.type == TransactionType.EXPENSE && it.date >= d30 }
            .sumOf { txUsd(it, settings) }
        val net = (i30 - e30) / 30.0 + toUsd(whatIfDailyDisplay, settings.displayCurrency, settings)
        val cushion = metrics.burnRate14Usd * 30.0
        val free = metrics.liquidUsd - metrics.payableUsd - metrics.reserveUsd - metrics.burnRate14Usd * metrics.daysLeft - priorUsd
        val hard = metrics.liquidUsd - metrics.payableUsd - priorUsd
        val after = metrics.liquidUsd - priorUsd - c
        val pct = max(0.0, min(100.0, free / c * 100.0))
        val help = if (metrics.receivableUsd > 0 && free + metrics.receivableUsd >= c) {
            " تحصيل ديونك المستحقة لك يقرّبك من الهدف."
        } else ""

        val usdHave = (state.wallets[plan.currency] ?: WalletBalance(plan.currency)).liquid
        val fxReports = computeFxReports(state)
        val weakeningLocal = fxReports.firstOrNull { it.adviceText != null }
        val fxHedgeHint = if (
            plan.currency == CurrencyCode.USD &&
            usdHave < plan.amount &&
            weakeningLocal != null
        ) {
            " رصيدك بـ${plan.currency.arabicName} وحده (${formatCurrency(usdHave, plan.currency)}) لا يكفي، بينما تملك سيولة بـ${weakeningLocal.currency.arabicName} تتراجع قيمتها؛ تحويل جزء منها الآن يغطي الخطة ويحفظ القوة الشرائية."
        } else ""

        fun whenText(n: Int): String = "${daysAgoStr(-n)} (بعد $n يوماً تقريباً)"

        if (free >= c) {
            if (cushion > 0 && after < cushion) {
                return PurchaseAdvice(
                    ToneLevel.WARN,
                    max(0.0, min(100.0, after / cushion * 100.0)),
                    "⏳ السيولة تكفيه (${formatDisplayFromUsd(metrics.liquidUsd, settings)})، لكن سيتبقى لك بعدها ${formatDisplayFromUsd(after, settings)} فقط — أقل من مصروف شهر كامل (${formatDisplayFromUsd(cushion, settings)}). الأفضل توفير ${formatDisplayFromUsd(cushion - after, settings)} إضافية قبل الشراء.$fxHedgeHint"
                )
            }
            return PurchaseAdvice(
                ToneLevel.GOOD,
                100.0,
                "✅ الوقت مناسب الآن. بعد التنفيذ يبقى لك ${formatDisplayFromUsd(after, settings)} (يغطي شهرك والاحتياط).$fxHedgeHint"
            )
        }
        if (hard >= c) {
            if (plan.priority == PurchasePriority.ESSENTIAL) {
                return PurchaseAdvice(ToneLevel.WARN, pct, "⚠️ ضروري ويمكنك تنفيذه الآن، لكنه سيضغط على بقية الشهر.$fxHedgeHint")
            }
            val msg = if (net > 0) {
                "⏳ ممكن الآن لكنه يضغط على ميزانيتك. الأفضل الانتظار حتى ${whenText(ceil((c - free) / net).toInt())}.$fxHedgeHint"
            } else {
                "⏳ ممكن الآن لكنه يضغط على ميزانيتك.$fxHedgeHint"
            }
            return PurchaseAdvice(ToneLevel.WARN, pct, msg)
        }
        if (net > 0) {
            return PurchaseAdvice(
                ToneLevel.ALERT,
                pct,
                "🕒 الوقت غير مناسب الآن. ينقصك ${formatDisplayFromUsd(c - hard, settings)} من السيولة. الموعد المقترح: ${whenText(ceil((c - free) / net).toInt())}.$help$fxHedgeHint"
            )
        }
        return PurchaseAdvice(
            ToneLevel.ALERT,
            pct,
            "🛑 لا موعد قريب: إنفاقك في آخر 30 يوماً يساوي دخلك أو يزيد عليه. ينقصك ${formatDisplayFromUsd(c - hard, settings)}.$help$fxHedgeHint"
        )
    }

    // --- Local Offline Financial Assistant ---

    private val stopWords = setOf(
        "بدي", "بدّي", "اريد", "أريد", "شو", "رأيك", "رايك", "هل", "ممكن", "اشتري",
        "أشتري", "اشتريها", "شراء", "لازم", "ب", "بسعر", "بـ", "حوالي", "تقريبا",
        "تقريباً", "ضروري", "كمالي", "نفسي", "اختياري", "ضرورة", "لي", "أن", "ان", "و"
    )

    private fun hasAny(norm: String, vararg words: String): Boolean =
        words.any { norm.contains(normalizeArabic(it)) }

    private fun parseAskPurchase(raw: String, state: FinanceState): Pair<QuickParsedEntry, PurchasePriority>? {
        val parsed = parseQuickEntry(raw, state.settings.displayCurrency, state.transactions) ?: return null
        val cleaned = normalizeDigitsOnly(raw)
            .replaceFirst(numRegex, " ")
            .replace(stripTokensRegex, " ")
            .replace(Regex("[؟?!،,]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() && it !in stopWords }
            .joinToString(" ")
        val priority = when {
            Regex("(ضروري|ضرورة|مضطر)").containsMatchIn(raw) -> PurchasePriority.ESSENTIAL
            Regex("(كمالي|نفسي|اختياري)").containsMatchIn(raw) -> PurchasePriority.OPTIONAL
            else -> PurchasePriority.NORMAL
        }
        return parsed.copy(note = cleaned.ifBlank { parsed.note }) to priority
    }

    private fun consultPurchase(
        entry: QuickParsedEntry,
        priority: PurchasePriority,
        state: FinanceState
    ): AssistantReply {
        val m = computeMetrics(state)
        val settings = state.settings
        val c = toUsd(entry.amount, entry.currency, settings)
        if (c <= 0.0) {
            return AssistantReply(
                ToneLevel.WARN,
                "أحتاج سعر صرف ${entry.currency.arabicName} لأقارنه بأموالك. أدخله من الإعدادات ثم اسألني مجدداً."
            )
        }
        val cushion = m.burnRate14Usd * 30.0
        val free = m.liquidUsd - m.payableUsd - m.reserveUsd - m.burnRate14Usd * m.daysLeft
        val hard = m.liquidUsd - m.payableUsd
        val after = m.liquidUsd - c
        val runAfter = if (m.burnRate14Usd > 0) floor(after / m.burnRate14Usd).toInt() else null
        val wb = state.wallets[entry.currency] ?: WalletBalance(entry.currency)
        val have = wb.liquid
        val nd = netDailyUsd(state)

        val lines = mutableListOf<String>()
        val sugs = mutableListOf<String>()

        if (m.liquidUsd > 0) {
            lines.add("سعره ${formatDisplayFromUsd(c, settings)} أي ${(c / m.liquidUsd * 100).roundToInt()}٪ من سيولتك (${formatDisplayFromUsd(m.liquidUsd, settings)}).")
        }
        lines.add(
            if (free >= c) "بعد الشراء يبقى معك ${formatDisplayFromUsd(after, settings)} إجمالاً (هامش الشهر ${formatDisplayFromUsd(free - c, settings)})."
            else "ينقصك ${formatDisplayFromUsd(c - max(0.0, free), settings)} ليبقى الشراء مريحاً دون ضغط على باقي الشهر."
        )
        if (runAfter != null) {
            val warnStr = if (runAfter < 30) " — أي أقل من مصروف شهر كامل (${formatDisplayFromUsd(cushion, settings)})." else "."
            lines.add("بعد الشراء تكفيك السيولة نحو ${max(0, runAfter)} يوماً بمعدل إنفاقك الحالي (${formatDisplayFromUsd(m.burnRate14Usd, settings)}/يوم)$warnStr")
        }
        val catSpent = m.categoryTotalsUsd[entry.category] ?: 0.0
        if (catSpent > 0) {
            lines.add("أنفقت هذا الشهر على «${entry.category}» ${formatDisplayFromUsd(catSpent, settings)} أصلاً.")
        }
        if (m.payableUsd > 0) {
            lines.add("عليك ديون بقيمة ${formatDisplayFromUsd(m.payableUsd, settings)} وهي محسوبة من سيولتك.")
        }
        val openGoal = state.goals.firstOrNull { it.saved < it.target }
        if (openGoal != null && free < c) {
            lines.add("هدف الادخار «${openGoal.name}» ما زال ناقصاً ${formatCurrency(openGoal.target - openGoal.saved, openGoal.currency)}.")
        }
        if (have < entry.amount) {
            lines.add("رصيدك بـ${entry.currency.arabicName} (${formatCurrency(have, entry.currency)}) لا يكفي مباشرة؛ ستحتاج صرف عملة قبل الدفع.")
        }

        val lv: ToneLevel
        val title: String
        when {
            hard < c -> {
                lv = ToneLevel.ALERT
                title = if (priority == PurchasePriority.ESSENTIAL) {
                    "🚨 ضروري لكن سيولتك لا تكفيه الآن. تحتاج تدبير المبلغ أو تحصيل ديونك أولاً."
                } else {
                    "🛑 لا أنصح بالشراء الآن؛ سيولتك بعد الديون لا تغطيه."
                }
            }
            free >= c && (runAfter == null || runAfter >= 30) -> {
                if (priority == PurchasePriority.OPTIONAL && m.liquidUsd > 0 && c / m.liquidUsd > 0.3) {
                    lv = ToneLevel.WARN
                    title = "⏳ ممكن، لكنه كمالي ويستهلك أكثر من ثلث سيولتك."
                } else {
                    lv = ToneLevel.GOOD
                    title = "✅ نعم، الوقت مناسب. وضعك المالي يتحمل الشراء مع بقاء احتياط شهر كامل."
                }
            }
            free >= c && runAfter != null && runAfter < 30 -> {
                lv = ToneLevel.WARN
                title = "⏳ السيولة تكفيه نظرياً، لكن المتبقي بعدها (${formatDisplayFromUsd(after, settings)}) أقل من مصروف شهر كامل؛ قد تتضايق الشهر القادم."
            }
            else -> {
                lv = ToneLevel.WARN
                title = if (priority == PurchasePriority.ESSENTIAL) {
                    "⚠️ ضروري ويمكن تنفيذه، لكنه سيضغط على ميزانيتك."
                } else {
                    "⏳ ممكن لكنه يضغطك. الأفضل تأجيله أو انتظار وارد إضافي."
                }
            }
        }

        if (runAfter != null && runAfter < 30 && hard >= c) {
            sugs.add("للمحافظة على أمان شهر كامل بعد الشراء، تحتاج ≈ ${formatDisplayFromUsd(max(0.0, cushion - (after - m.payableUsd)), settings)} وارد إضافي أو تأجيل بسيط.")
        }
        if (free < c && nd > 0) {
            sugs.add("بمعدل فائضك آخر 30 يوماً يصبح مريحاً بعد ≈ ${ceil((c - max(0.0, free)) / nd).toInt()} يوماً.")
        }
        if (priority != PurchasePriority.ESSENTIAL && lv != ToneLevel.GOOD) {
            sugs.add("جرّب قاعدة الانتظار 48 ساعة؛ إذا بقيت تريده بعدها فهو مستحق.")
        }

        return AssistantReply(
            level = lv,
            title = title,
            lines = lines,
            suggestions = sugs,
            actionPayload = PurchaseActionPayload(
                name = entry.note,
                amount = entry.amount,
                currency = entry.currency,
                category = entry.category,
                priority = priority
            )
        )
    }

    private fun periodRange(norm: String): Triple<String, String?, String> = when {
        hasAny(norm, "اليوم") -> Triple(todayStr(), null, "اليوم")
        hasAny(norm, "امس") -> {
            val y = daysAgoStr(1)
            Triple(y, y, "أمس")
        }
        hasAny(norm, "اسبوع") -> Triple(daysAgoStr(6), null, "آخر 7 أيام")
        hasAny(norm, "الماضي", "السابق") -> {
            val pm = monthAgoKey(1)
            Triple("$pm-01", "$pm-31", "الشهر الماضي")
        }
        Regex(" (سنه|عام|سنوي|سنويا) ").containsMatchIn(" $norm ") -> Triple(daysAgoStr(364), null, "آخر سنة")
        else -> Triple("${monthKey()}-01", null, "هذا الشهر")
    }

    private fun spendInPeriod(state: FinanceState, from: String, to: String?): Triple<Double, Int, Map<String, Double>> {
        var tot = 0.0
        var count = 0
        val cats = mutableMapOf<String, Double>()
        state.transactions.filter {
            it.type == TransactionType.EXPENSE && it.date >= from && (to == null || it.date <= to)
        }.forEach { t ->
            val v = txUsd(t, state.settings)
            tot += v
            count++
            val k = t.category?.ifBlank { "أخرى" } ?: "أخرى"
            cats[k] = (cats[k] ?: 0.0) + v
        }
        return Triple(tot, count, cats)
    }

    private fun incInPeriod(state: FinanceState, from: String, to: String? = null): Double {
        return state.transactions.filter {
            it.type == TransactionType.INCOME && it.date >= from && (to == null || it.date <= to)
        }.sumOf { txUsd(it, state.settings) }
    }

    private fun pct(part: Double, total: Double): Int =
        if (total > 0.0) (part / total * 100.0).roundToInt() else 0

    private val buyExcludeWordRegex = Regex("(?:^|\\s)(كم|قديش|كيف|ليش|لماذا|وفر|توفير|ادخر|اجمع|%|٪)(?=\\s|$)")

    fun answerLocally(query: String, state: FinanceState): AssistantReply {
        val norm = normalizeArabic(query)
        val hasCur = Regex("(₺|\\$|دولار|ليره|تركي|سوري|ل\\.?س|usd|try|syp)", RegexOption.IGNORE_CASE).containsMatchIn(norm)
        val hasDigits = Regex("\\d").containsMatchIn(norm)
        val isBuy = hasDigits && (hasCur || hasAny(norm, "اشتري", "شراء", "بدي", "اريد", "اشتريها", "لازم")) &&
            !buyExcludeWordRegex.containsMatchIn(norm) && !norm.contains("%") && !norm.contains("٪")

        if (isBuy) {
            parseAskPurchase(query, state)?.let { (entry, prio) ->
                return consultPurchase(entry, prio, state)
            }
        }

        if (hasAny(norm, "شو يعني", "ما هو", "ما هي", "اشرح", "شرح", "عرف")) {
            kbAnswer(norm, state)?.let { return it }
        }

        return when {
            hasAny(norm, "ماذا لو", "لو وفرت", "لو خفضت", "لو قللت") -> handleWhatIf(norm, state)
            hasAny(norm, "غريب", "غير معتاد", "مبالغ", "مكرر", "مشتبه", "شاذ", "ارتفاع مفاجئ") -> handleAnomalies(state)
            hasAny(norm, "تقييم", "صحتي الماليه", "صحه ماليه", "درجه", "نقاط", "مؤشر الصحه") -> handleHealthScore(state)
            hasAny(norm, "متكرر", "تكرار", "انماط", "النمط", "عادة") -> handleRecurring(state)
            hasAny(norm, "اقترح ميزانيه", "ميزانيات مقترحه", "اقتراح ميزانيه") -> handleSuggestedBudgets(state)
            hasAny(norm, "كم صرفت", "كم دفعت", "كم انفقت", "كم صرفنا") -> handleSearch(norm, state)
            hasAny(norm, "قارن", "مقارنه", "الشهر الماضي", "ليش زاد", "زاد صرفي") -> handleCompare(state)
            hasDigits && hasAny(norm, "اجمع", "كم احتاج", "كم شهر", "كم يوم", "هدف") -> handleGoal(norm, state)
            hasAny(norm, "وفر", "توفير", "ادخر", "اقلل", "اخفض", "قلل") -> handleSave(norm, state)
            hasAny(norm, "دين", "ديون", "اسدد", "سداد") -> handleDebt(state)
            hasAny(norm, "طوارئ", "يكفيني", "تكفيني", "امان مالي") -> handleEmergency(state)
            hasAny(norm, "اخر الشهر", "نهايه الشهر", "توقع", "متوقع") -> handleForecast(state)
            hasAny(norm, "حول", "تحويل", "ليره", "سوري", "تركي", "عمله", "عملات", "دولار", "سعر الصرف", "صرافه", "تصريف", "صرفت", "بخسر", "خساره") -> handleFx(state)
            hasAny(norm, "50/30/20", "توزيع الدخل", "راتبي") -> handleBudget503020(state)
            hasAny(norm, "اكبر مصروف", "اغلى", "اكبر صرف") -> handleLargest(norm, state)
            hasAny(norm, "دخلي", "واردي", "الدخل") -> handleIncome(state)
            (hasAny(norm, "وين") && hasAny(norm, "صرف", "فلوس", "مصروف")) || hasAny(norm, "اكثر شي", "اكبر بند", "ميزانية") -> handleTop(state)
            hasAny(norm, "ملخص", "وضعي", "حالتي", "حلل", "تحليل", "كيف وضعي") -> handleSummary(state)
            hasAny(norm, "اصرف", "يومي", "اليوم", "متاح") -> handleSafeToday(state)
            else -> kbAnswer(norm, state) ?: if (hasAny(norm, "مرحبا", "هلا", "سلام", "ساعد", "مساعدة")) {
                handleHelp()
            } else {
                AssistantReply(
                    ToneLevel.WARN,
                    "ما فهمت سؤالك بدقة",
                    listOf("أعمل دون إنترنت على بياناتك المسجلة وميزانياتك وسجل الصرف."),
                    listOf("جرّب: «ما هي مصاريفي المتكررة؟» أو «هل أحوّل للدولار؟» أو «هل أشتري مكيف 400 دولار؟».")
                )
            }
        }
    }

    fun detectSpendingAnomalies(state: FinanceState, maxItems: Int = 6): List<SpendingAnomaly> {
        val expenses = state.transactions
            .filter { it.type == TransactionType.EXPENSE && it.amount > 0.0 }
            .sortedByDescending { it.date }
        if (expenses.isEmpty()) return emptyList()

        val settings = state.settings
        val cutoff30 = daysAgoStr(30)
        val cutoff14 = daysAgoStr(14)
        val anomalies = mutableListOf<SpendingAnomaly>()

        // 1. Category outlier expenses (last 30 days vs. historical category average)
        val byCategory = expenses.groupBy { it.category?.takeIf { c -> c.isNotBlank() } ?: "أخرى" }
        for ((cat, list) in byCategory) {
            if (list.size < 4) continue
            for (tx in list) {
                if (tx.date < cutoff30) continue
                val others = list.filter { it.id != tx.id }
                if (others.size < 3) continue
                val avgUsd = others.sumOf { txUsd(it, settings) } / others.size
                val currentUsd = txUsd(tx, settings)
                if (avgUsd > 0.0 && currentUsd >= max(avgUsd * 2.2, avgUsd + 10.0)) {
                    val ratio = r2(currentUsd / avgUsd)
                    anomalies.add(
                        SpendingAnomaly(
                            kind = AnomalyKind.OUTLIER_CATEGORY,
                            tone = if (ratio >= 3.0) ToneLevel.ALERT else ToneLevel.WARN,
                            title = "مصروف مرتفع في «$cat» (${ratio}× المعتاد)",
                            detail = "${tx.note.ifBlank { cat }} بتاريخ ${tx.date}: ${formatDisplayFromUsd(currentUsd, settings)} مقابل متوسط ${formatDisplayFromUsd(avgUsd, settings)}.",
                            date = tx.date,
                            amountUsd = currentUsd,
                            category = cat,
                            transactionId = tx.id
                        )
                    )
                }
            }
        }

        // 2. Daily spending spikes (last 14 days vs. trailing 30-day active-day average)
        val recent30 = expenses.filter { it.date >= cutoff30 }
        val dailyTotals = recent30.groupBy { it.date }
            .mapValues { (_, list) -> list.sumOf { txUsd(it, settings) } }
        if (dailyTotals.size >= 5) {
            val avgDaily = dailyTotals.values.sum() / dailyTotals.size
            for ((date, dayTotal) in dailyTotals.entries.sortedByDescending { it.key }) {
                if (date < cutoff14) continue
                if (avgDaily > 0.0 && dayTotal >= max(avgDaily * 2.5, avgDaily + 15.0)) {
                    val ratio = r2(dayTotal / avgDaily)
                    anomalies.add(
                        SpendingAnomaly(
                            kind = AnomalyKind.DAILY_SPIKE,
                            tone = if (ratio >= 3.5) ToneLevel.ALERT else ToneLevel.WARN,
                            title = "ارتفاع مفاجئ يوم $date (${ratio}×)",
                            detail = "إجمالي صرف اليوم ${formatDisplayFromUsd(dayTotal, settings)} مقارنة بمتوسطك اليومي ${formatDisplayFromUsd(avgDaily, settings)}.",
                            date = date,
                            amountUsd = dayTotal
                        )
                    )
                }
            }
        }

        // 3. Possible duplicate expenses (same currency & amount + matching note within 1 day)
        val recent30Sorted = recent30.sortedWith(compareByDescending<TransactionItem> { it.date }.thenByDescending { it.createdAt })
        val seenPairs = mutableSetOf<String>()
        for (i in recent30Sorted.indices) {
            val a = recent30Sorted[i]
            val keyA = canonicalNoteKey(a.note)
            if (keyA.length < 2) continue
            for (j in (i + 1) until min(i + 12, recent30Sorted.size)) {
                val b = recent30Sorted[j]
                if (abs(daysBetween(a.date, b.date)) > 1) continue
                if (a.currency != b.currency) continue
                if (abs(a.amount - b.amount) > 0.01) continue
                val keyB = canonicalNoteKey(b.note)
                if (keyA == keyB) {
                    val pairKey = listOf(a.id, b.id).sorted().joinToString(":")
                    if (seenPairs.add(pairKey)) {
                        val usd = txUsd(a, settings)
                        anomalies.add(
                            SpendingAnomaly(
                                kind = AnomalyKind.POSSIBLE_DUPLICATE,
                                tone = ToneLevel.WARN,
                                title = "عملية قد تكون مكررة: «${a.note.ifBlank { "مصروف" }}»",
                                detail = "تكرّر مبلغ ${formatCurrency(a.amount, a.currency)} بتاريخ ${b.date} و${a.date}. راجع السجل للتأكد.",
                                date = a.date,
                                amountUsd = usd,
                                category = a.category,
                                transactionId = a.id
                            )
                        )
                    }
                }
            }
        }

        return anomalies
            .sortedWith(compareByDescending<SpendingAnomaly> { it.tone == ToneLevel.ALERT }.thenByDescending { it.date }.thenByDescending { it.amountUsd })
            .take(maxItems)
    }

    fun computeHealthScore(
        state: FinanceState,
        metrics: FinanceMetrics = computeMetrics(state)
    ): FinancialHealthScore {
        val settings = state.settings
        val totalBalance = max(metrics.liquidUsd + metrics.stashUsd, 0.0)
        val monthIncome = max(metrics.incomeUsd, 0.0)
        val monthExpense = max(metrics.spentUsd, 0.0)
        val avgDaily = if (metrics.burnRate14Usd > 0.0) metrics.burnRate14Usd else monthExpense / 30.0

        // 1. Savings rate (25 pts)
        val savingsPts = when {
            monthIncome <= 0.0 -> 10
            else -> {
                val rate = (monthIncome - monthExpense) / monthIncome
                when {
                    rate >= 0.25 -> 25
                    rate >= 0.15 -> 20
                    rate >= 0.05 -> 14
                    rate >= 0.0 -> 8
                    else -> 2
                }
            }
        }
        val savingsNote = when {
            monthIncome <= 0.0 -> "لا يوجد دخل مسجل هذا الشهر لحساب معدل الادخار."
            monthIncome >= monthExpense -> "نسبة الادخار ${pct(monthIncome - monthExpense, monthIncome)}% من دخل الشهر."
            else -> "المصروف يتجاوز الدخل هذا الشهر بـ ${formatDisplayFromUsd(monthExpense - monthIncome, settings)}."
        }

        // 2. Budget adherence (20 pts)
        val activeBudgets = state.budgets.values.filter { it.amount > 0.0 }
        val budgetPts: Int
        val budgetNote: String
        if (activeBudgets.isEmpty()) {
            budgetPts = 10
            budgetNote = "لم تضبط ميزانيات للفئات بعد."
        } else {
            val alerts = computeBudgetAlerts(state, metrics)
            val exceeded = alerts.count { it.isOver }
            val warned = alerts.count { it.isWarning && !it.isOver }
            budgetPts = max(0, 20 - exceeded * 6 - warned * 2)
            budgetNote = when {
                exceeded == 0 && warned == 0 -> "كل الميزانيات (${activeBudgets.size}) ضمن الحدود الآمنة."
                exceeded > 0 -> "تجاوزت ${exceeded} ميزانية من أصل ${activeBudgets.size}."
                else -> "هناك ${warned} ميزانية قريبة من الحد."
            }
        }

        // 3. Debt load (20 pts)
        val openDebtsOnMe = max(metrics.payableUsd, 0.0)
        val debtRatio = if (totalBalance > 0.0) openDebtsOnMe / totalBalance else if (openDebtsOnMe > 0.0) 1.5 else 0.0
        val debtPts = when {
            openDebtsOnMe <= 0.0 -> 20
            debtRatio <= 0.25 -> 16
            debtRatio <= 0.5 -> 11
            debtRatio <= 1.0 -> 6
            else -> 2
        }
        val debtNote = when {
            openDebtsOnMe <= 0.0 -> "لا توجد ديون مفتوحة عليك."
            else -> "إجمالي الديون عليك ${formatDisplayFromUsd(openDebtsOnMe, settings)}."
        }

        // 4. Emergency runway (20 pts)
        val runwayDays = if (avgDaily > 0.0) (totalBalance / avgDaily).roundToInt() else if (totalBalance > 0.0) 180 else 0
        val runwayPts = when {
            runwayDays >= 90 -> 20
            runwayDays >= 45 -> 15
            runwayDays >= 21 -> 10
            runwayDays >= 7 -> 5
            else -> 1
        }
        val runwayNote = "رصيدك الحالي يكفي تقريباً لمدة $runwayDays يوماً بالمعدل الحالي."

        // 5. FX diversification & protection (15 pts)
        val fxAlert = computeFxProtectionAlert(state)
        val shares = computeCurrencyShares(state)
        val topShare = shares.maxOfOrNull { it.percent } ?: 0.0
        val fxPts = when {
            fxAlert != null -> 4
            shares.size >= 2 && topShare <= 75.0 -> 15
            totalBalance <= 0.0 -> 8
            else -> 11
        }
        val fxNote = fxAlert?.message ?: if (shares.size >= 2) "محفظتك موزعة على ${shares.size} عملات." else "الرصيد يتركز في عملة واحدة."

        val factors = listOf(
            HealthFactor("معدل الادخار", savingsPts, 25, savingsNote),
            HealthFactor("الالتزام بالميزانيات", budgetPts, 20, budgetNote),
            HealthFactor("عبء الديون", debtPts, 20, debtNote),
            HealthFactor("صندوق الطوارئ", runwayPts, 20, runwayNote),
            HealthFactor("تنويع العملات", fxPts, 15, fxNote)
        )
        val total = factors.sumOf { it.score }.coerceIn(0, 100)
        val (grade, tone) = when {
            total >= 85 -> "ممتاز" to ToneLevel.GOOD
            total >= 70 -> "جيد جداً" to ToneLevel.GOOD
            total >= 55 -> "جيد" to ToneLevel.WARN
            total >= 40 -> "يحتاج تحسين" to ToneLevel.WARN
            else -> "حرج" to ToneLevel.ALERT
        }
        val weakest = factors.minByOrNull { it.score.toDouble() / it.maxScore }
        val topRec = weakest?.let { "الأولوية الأولى: حسّن «${it.label}» — ${it.note}" }
            ?: "حافظ على توازنك المالي الحالي."

        return FinancialHealthScore(
            score = total,
            grade = grade,
            tone = tone,
            summary = "درجة صحتك المالية $total من 100 ($grade).",
            topRecommendation = topRec,
            factors = factors
        )
    }

    private fun handleAnomalies(state: FinanceState): AssistantReply {
        val anomalies = detectSpendingAnomalies(state)
        if (anomalies.isEmpty()) {
            return AssistantReply(
                ToneLevel.GOOD,
                "لم أرصد مصاريف غير معتادة أو مكررة",
                listOf("معدل صرفك خلال آخر 30 يوماً طبيعي ومتسق مع سجلّك السابق."),
                listOf("سأواصل مراقبة الارتفاعات المفاجئة والعمليات المكررة تلقائياً.")
            )
        }
        val tone = if (anomalies.any { it.tone == ToneLevel.ALERT }) ToneLevel.ALERT else ToneLevel.WARN
        return AssistantReply(
            tone,
            "رصدت ${anomalies.size} تنبيهات ذكية في الصرف",
            anomalies.map { "• ${it.title}: ${it.detail}" },
            listOf("راجع أي عملية مكررة أو غير متوقعة في سجل المعاملات.")
        )
    }

    private fun handleHealthScore(state: FinanceState): AssistantReply {
        val health = computeHealthScore(state)
        return AssistantReply(
            health.tone,
            "مؤشر صحتك المالية: ${health.score}/100 (${health.grade})",
            health.factors.map { "• ${it.label}: ${it.score}/${it.maxScore} — ${it.note}" },
            listOf(health.topRecommendation)
        )
    }

    private fun handleRecurring(state: FinanceState): AssistantReply {
        val patterns = detectRecurringPatterns(state)
        if (patterns.isEmpty()) {
            return AssistantReply(
                ToneLevel.WARN,
                "لم أكتشف مصاريف متكررة بعد.",
                listOf("سجّل أوصافاً واضحة لحركاتك وستظهر التكرارات والفترات تلقائياً.")
            )
        }
        val lines = patterns.map { p ->
            val interval = p.averageIntervalDays?.let { "كل ≈ $it يوماً" } ?: "متكرر"
            val dueTag = if (p.isDueSoon) " · مستحق قريباً" else ""
            "«${p.label}» (${p.count} مرات · $interval$dueTag): آخر مبلغ ${formatCurrency(p.lastAmount, p.lastCurrency)} (${p.preferredMethod.arabicLabel})"
        }
        val due = patterns.filter { it.isDueSoon }
        val sugs = if (due.isNotEmpty()) {
            listOf("احسب حساب «${due.first().label}» ضمن مصاريف الأيام القادمة.")
        } else {
            listOf("الاعتماد على الشراء بالجملة في البنود الثابتة يقلل التكرار والتكلفة.")
        }
        return AssistantReply(ToneLevel.GOOD, "أبرز مصاريفك المتكررة", lines, sugs)
    }

    private fun handleSuggestedBudgets(state: FinanceState): AssistantReply {
        val m = computeMetrics(state)
        val sugs = suggestBudgets(state, m)
        if (sugs.isEmpty()) {
            return AssistantReply(
                ToneLevel.GOOD,
                "ميزانياتك الحالية تغطي معظم بنود إنفاقك.",
                listOf("يمكنك إضافة أو تعديل أي ميزانية من تبويب التخطيط.")
            )
        }
        return AssistantReply(
            ToneLevel.GOOD,
            "ميزانيات مقترحة بناءً على إنفاقك الفعلي",
            sugs.map { s ->
                "«${s.category}»: صرفت ${formatDisplayFromUsd(s.currentSpentUsd, state.settings)} (${s.txCount} حركات) ← السقف المقترح ${formatCurrency(s.suggestedAmount, s.currency)}"
            },
            listOf("يمكنك اعتماد أي ميزانية بنقرة واحدة من تبويب التخطيط.")
        )
    }

    private fun handleSearch(norm: String, state: FinanceState): AssistantReply {
        val (from, to, label) = periodRange(norm)
        var cat: String? = null
        for ((k, words) in ExpenseCategories.keywords) {
            if (k != "أخرى" && (norm.contains(normalizeArabic(k)) || words.any { norm.contains(normalizeArabic(it)) })) {
                cat = k
                break
            }
        }
        val mTerm = Regex("(?:على|عن)\\s+(\\S+)").find(norm)?.groupValues?.getOrNull(1)?.removePrefix("ال") ?: ""
        var list = state.transactions.filter { it.type == TransactionType.EXPENSE && it.date >= from && (to == null || it.date <= to) }
        var what = "كل المصاريف"
        if (cat != null) {
            list = list.filter { it.category == cat }
            what = "«$cat»"
        } else if (mTerm.isNotBlank() && !hasAny(norm, "كل شي")) {
            val filtered = list.filter { normalizeArabic(it.note).contains(mTerm) }
            if (filtered.isNotEmpty()) {
                list = filtered
                what = "«$mTerm»"
            }
        }
        val settings = state.settings
        val tot = list.sumOf { txUsd(it, settings) }
        if (list.isEmpty()) {
            return AssistantReply(
                ToneLevel.WARN,
                "لا توجد مصاريف مطابقة $label.",
                emptyList(),
                listOf("جرّب صياغة مثل: كم صرفت على الطعام هذا الشهر؟")
            )
        }
        val all = spendInPeriod(state, from, to).first
        val lines = mutableListOf(
            "عدد العمليات ${list.size} بمتوسط ${formatDisplayFromUsd(tot / list.size, settings)} للعملية.",
            if (all > 0 && what != "كل المصاريف") "تمثل ${pct(tot, all)}٪ من مجمل مصروفك في الفترة."
            else "مجموع مصروفك $label ${formatDisplayFromUsd(all, settings)}."
        )
        if (cat != null) {
            state.budgets[cat]?.let { b ->
                val lim = toUsd(b.amount, b.currency, settings)
                if (lim > 0) lines.add("ميزانيتك لهذا البند ${formatCurrency(b.amount, b.currency)} (استهلكت ${pct(tot, lim)}٪).")
            }
        }
        return AssistantReply(ToneLevel.GOOD, "صرفت على $what $label: ${formatDisplayFromUsd(tot, settings)}", lines)
    }

    private fun handleCompare(state: FinanceState): AssistantReply {
        val m = computeMetrics(state)
        val settings = state.settings
        val pm = monthAgoKey(1)
        val (aTot, _, aCats) = spendInPeriod(state, "${monthKey()}-01", null)
        val (bTot, _, bCats) = spendInPeriod(state, "$pm-01", "$pm-31")
        if (bTot <= 0) {
            return AssistantReply(
                ToneLevel.WARN,
                "لا توجد بيانات كافية عن الشهر الماضي للمقارنة.",
                listOf("سجّل مصاريفك بانتظام وسأقارن لك تلقائياً.")
            )
        }
        val dpm = daysInMonth(pm.substring(0, 4).toInt(), pm.substring(5, 7).toInt())
        val da = aTot / m.dayOfMonth
        val db = bTot / dpm
        val ch = if (db > 0) ((da / db - 1.0) * 100.0).roundToInt() else 0
        val diffByCat = (aCats.keys + bCats.keys).map { k ->
            k to ((aCats[k] ?: 0.0) / m.dayOfMonth - (bCats[k] ?: 0.0) / dpm)
        }.sortedByDescending { it.second }

        val lines = mutableListOf(
            "الشهر الماضي: ${formatDisplayFromUsd(bTot, settings)} (بمعدل ${formatDisplayFromUsd(db, settings)} يومياً). هذا الشهر حتى الآن: ${formatDisplayFromUsd(aTot, settings)} (بمعدل ${formatDisplayFromUsd(da, settings)} يومياً).",
            "معدلك اليومي ${if (ch >= 0) "ارتفع " else "انخفض "}${abs(ch)}٪ مقارنة بالشهر الماضي."
        )
        if (diffByCat.isNotEmpty() && diffByCat.first().second > 0) {
            lines.add("أكبر ارتفاع في «${diffByCat.first().first}» بنحو ${formatDisplayFromUsd(diffByCat.first().second, settings)} يومياً.")
        }
        if (diffByCat.size > 1 && diffByCat.last().second < 0) {
            lines.add("أكبر انخفاض في «${diffByCat.last().first}».")
        }
        val sugs = if (ch > 15 && diffByCat.isNotEmpty() && diffByCat.first().second > 0) {
            listOf("ابدأ بتخفيض «${diffByCat.first().first}»؛ هو سبب معظم الزيادة.")
        } else emptyList()
        return AssistantReply(
            if (ch > 15) ToneLevel.WARN else ToneLevel.GOOD,
            if (ch > 15) "إنفاقك أعلى من الشهر الماضي" else "إنفاقك مستقر أو أفضل من الشهر الماضي",
            lines,
            sugs
        )
    }

    private fun handleGoal(norm: String, state: FinanceState): AssistantReply {
        val mm = Regex("(\\d+(?:\\.\\d+)?)\\s*(شهر|اشهر|شهور|سنه|سنوات|اسبوع)").find(norm)
        var months: Double? = null
        var q2 = norm
        if (mm != null) {
            val nVal = mm.groupValues[1].toDoubleOrNull() ?: 1.0
            months = if (mm.groupValues[2].contains("سن")) nVal * 12.0 else nVal
            q2 = norm.replaceFirst(mm.value, " ")
        }
        val p = parseQuickEntry(q2, state.settings.displayCurrency, state.transactions)
            ?: return AssistantReply(ToneLevel.WARN, "حدد المبلغ المستهدف، مثال: كم أحتاج لأجمع 400 دولار خلال 3 أشهر؟")
        val settings = state.settings
        val c = toUsd(p.amount, p.currency, settings)
        if (c <= 0) return AssistantReply(ToneLevel.WARN, "أحتاج أسعار الصرف من الإعدادات لأحسب بدقة.")
        val net = max(0.0, netDailyUsd(state) * 30.0)
        return if (months != null && months > 0) {
            val need = c / months
            val lines = mutableListOf(
                "لجمع ${formatCurrency(p.amount, p.currency)} خلال ${months.roundToInt()} شهر تحتاج ادخار ${formatDisplayFromUsd(need, settings)} شهرياً.",
                "متوسط فائضك الشهري آخر 30 يوماً (وارد − مصروف): ${formatDisplayFromUsd(net, settings)}."
            )
            if (need <= net) {
                lines.add("فائضك الحالي يغطيه، حوّل المبلغ للمخبأ فور استلام الوارد.")
                AssistantReply(ToneLevel.GOOD, "هدف واقعي ✅", lines)
            } else {
                val altMonths = if (net > 0) ceil(c / net).toInt().toString() else "—"
                AssistantReply(
                    ToneLevel.WARN,
                    "يحتاج جهداً إضافياً",
                    lines,
                    listOf("ينقصك ${formatDisplayFromUsd(need - net, settings)} شهرياً: خفّض نحو ${formatDisplayFromUsd((need - net) / 30.0, settings)} يومياً، أو مدّد المدة إلى $altMonths شهراً.")
                )
            }
        } else if (net > 0) {
            AssistantReply(
                ToneLevel.GOOD,
                "تجمع المبلغ بعد نحو ${ceil(c / net).toInt()} شهر",
                listOf("الهدف ${formatDisplayFromUsd(c, settings)} وفائضك الشهري الحالي ${formatDisplayFromUsd(net, settings)}."),
                listOf("أخبرني بالمدة التي تريدها (مثال: خلال 6 أشهر) لأحسب لك الادخار المطلوب شهرياً.")
            )
        } else {
            AssistantReply(
                ToneLevel.ALERT,
                "لا فائض حالياً لجمعه",
                listOf("إنفاقك آخر 30 يوماً يساوي دخلك أو يزيد."),
                listOf("ابدأ بتخفيض الكماليات أو زيادة الدخل ثم أعد السؤال.")
            )
        }
    }

    private fun handleSave(norm: String, state: FinanceState): AssistantReply {
        val m = computeMetrics(state)
        val settings = state.settings
        val mc = Regex("(\\d+(?:\\.\\d+)?)\\s*(?:٪|%|بالمئه|بالمية)").find(norm)
        val pctVal = min(60.0, mc?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 15.0)
        val mon = m.burnRate14Usd * 30.0
        if (mon <= 0) {
            return AssistantReply(
                ToneLevel.WARN,
                "لا أستطيع اقتراح توفير قبل أن تسجّل مصاريفك.",
                emptyList(),
                listOf("سجّل مصاريف عدة أيام ثم اسألني.")
            )
        }
        val tg = mon * pctVal / 100.0
        val cats = m.categoryTotalsUsd.entries
            .filter { it.key !in ExpenseCategories.fixedCategories }
            .sortedByDescending { it.value }
            .take(3)
        val lines = mutableListOf(
            "مصروفك الشهري المتوقع ≈ ${formatDisplayFromUsd(mon, settings)}، فتوفير ${pctVal.roundToInt()}٪ يعني ≈ ${formatDisplayFromUsd(tg, settings)} شهرياً (≈ ${formatDisplayFromUsd(tg / 30.0, settings)} يومياً)."
        )
        var got = 0.0
        cats.forEach { (k, v) ->
            val factor = if (k in ExpenseCategories.essentials) 0.1 else 0.25
            val cut = factor * v
            got += cut
            lines.add("«$k» (${formatDisplayFromUsd(v, settings)} هذا الشهر): خفضه ${(factor * 100).roundToInt()}٪ يوفر ≈ ${formatDisplayFromUsd(cut, settings)}.")
        }
        return AssistantReply(
            if (got >= tg) ToneLevel.GOOD else ToneLevel.WARN,
            if (got >= tg) "هدفك قابل للتحقيق ✅" else "هدف طموح بعض الشيء",
            lines,
            listOf(
                if (got >= tg) "اجعل التوفير تلقائياً: حوّل ${formatDisplayFromUsd(tg, settings)} للمخبأ أو لهدف ادخار فور كل وارد."
                else "التخفيضات تغطي ${formatDisplayFromUsd(got, settings)} فقط؛ ارفع الدخل أو راجع المصاريف الثابتة لسد ${formatDisplayFromUsd(tg - got, settings)}."
            )
        )
    }

    private fun handleDebt(state: FinanceState): AssistantReply {
        val m = computeMetrics(state)
        val settings = state.settings
        val payables = state.debts.filter { it.type == DebtType.PAYABLE && it.remaining > 0 }
            .sortedWith(
                compareBy<DebtItem> { it.dueDate?.ifBlank { "9999" } ?: "9999" }
                    .thenBy { toUsd(it.remaining, it.currency, settings) }
            )
        if (payables.isEmpty()) {
            val l = if (m.receivableUsd > 0) listOf("لك عند الناس ${formatDisplayFromUsd(m.receivableUsd, settings)}، تابع تحصيلها.") else emptyList()
            return AssistantReply(ToneLevel.GOOD, "لا ديون عليك حالياً 👏", l)
        }
        val lines = payables.mapIndexed { i, d ->
            val due = if (!d.dueDate.isNullOrBlank()) " (استحقاق ${d.dueDate})" else ""
            "${i + 1}. ${d.person}: ${formatCurrency(d.remaining, d.currency)}$due"
        }.toMutableList()
        val net = max(0.0, netDailyUsd(state) * 30.0)
        lines.add(
            "إجمالي ما عليك ${formatDisplayFromUsd(m.payableUsd, settings)}" +
                if (net > 0) "، وبفائضك الشهري ${formatDisplayFromUsd(net, settings)} تسدده خلال ≈ ${ceil(m.payableUsd / net).toInt()} شهر."
                else "، ولا فائض شهري حالياً."
        )
        val sugs = mutableListOf("رتّب السداد: الأقرب استحقاقاً أولاً ثم الأصغر لتنجز بسرعة وتخفف الضغط.")
        if (m.receivableUsd > 0) sugs.add("حصّل ما لك عند الناس (${formatDisplayFromUsd(m.receivableUsd, settings)}) ووجّهه للسداد.")
        return AssistantReply(
            if (m.liquidUsd < m.payableUsd) ToneLevel.ALERT else ToneLevel.WARN,
            "خطة سداد ديونك",
            lines,
            sugs
        )
    }

    private fun handleFx(state: FinanceState): AssistantReply {
        val settings = state.settings
        val tot = walletTotalUsd(state.wallets, WalletMethod.entries, settings)
        if (tot <= 0) return AssistantReply(ToneLevel.WARN, "أدخل أرصدتك وأسعار الصرف أولاً من الإعدادات.")
        val d30 = daysAgoStr(30)
        val ex = mutableMapOf<CurrencyCode, Double>()
        state.transactions.filter { it.type == TransactionType.EXPENSE && it.date >= d30 }.forEach { t ->
            ex[t.currency] = (ex[t.currency] ?: 0.0) + txUsd(t, settings)
        }
        val et = ex.values.sum()
        val lines = mutableListOf<String>()
        val sugs = mutableListOf<String>()

        CurrencyCode.entries.forEach { c ->
            val b = (state.wallets[c] ?: WalletBalance(c)).total
            val h = pct(toUsd(b, c, settings), tot)
            val e = pct(ex[c] ?: 0.0, et)
            if (b > 0 || e > 0) {
                lines.add("${c.arabicName}: $h٪ من أموالك (${formatCurrency(b, c)})، و$e٪ من مصروفك.")
                if (c != CurrencyCode.USD && h > e + 25 && h > 35) {
                    val need1mo = (ex[c] ?: 0.0) * settings.rate(c)
                    val surplus = max(0.0, b - need1mo * 1.5)
                    val extra = if (surplus > 0) {
                        "؛ الفائض (${formatCurrency(surplus, c)} ≈ ${formatDisplayFromUsd(toUsd(surplus, c, settings), settings)}) يُستحسن التفكير بتحويل جزء منه للدولار لحفظ القيمة."
                    } else ""
                    sugs.add("تحتفظ بـ$h٪ من أموالك بـ${c.arabicName}. مصروف شهر ونصف يكفيه ≈ ${formatCurrency(need1mo * 1.5, c)}$extra")
                }
            }
        }
        computeFxReports(state).forEach { lines.add(it.summaryText) }
        sugs.add("وزّع التحويل على دفعات وقارن سعر السوق قبل التنفيذ.")
        return AssistantReply(ToneLevel.WARN, "قراءة لتعرّضك للعملات", lines, sugs)
    }

    private fun handleEmergency(state: FinanceState): AssistantReply {
        val m = computeMetrics(state)
        val settings = state.settings
        val mon = m.burnRate14Usd * 30.0
        if (mon <= 0) return AssistantReply(ToneLevel.WARN, "سجّل مصاريفك أولاً لأحسب كم تكفيك أموالك.")
        val all = m.liquidUsd + m.stashUsd
        val mo = all / mon
        val lines = listOf(
            "أموالك (${formatDisplayFromUsd(all, settings)}) تكفي نحو ${String.format(Locale.US, "%.1f", mo)} شهر من إنفاقك الحالي (${formatDisplayFromUsd(mon, settings)} شهرياً).",
            "الهدف الشائع لصندوق الطوارئ: 3 إلى 6 أشهر، أي ${formatDisplayFromUsd(mon * 3, settings)} إلى ${formatDisplayFromUsd(mon * 6, settings)}."
        )
        val net = netDailyUsd(state) * 30.0
        val sugs = if (mo < 3.0) {
            val eta = if (net > 0) " (≈ ${ceil((mon * 3 - all) / net).toInt()} شهر بفائضك الحالي)." else "."
            listOf(
                "ينقصك ${formatDisplayFromUsd(mon * 3 - all, settings)} للوصول لـ 3 أشهر$eta",
                "أنشئ هدفاً باسم «صندوق طوارئ» من تبويب التخطيط."
            )
        } else emptyList()
        val lv = when {
            mo >= 3 -> ToneLevel.GOOD
            mo >= 1 -> ToneLevel.WARN
            else -> ToneLevel.ALERT
        }
        return AssistantReply(lv, if (mo >= 3) "صندوق طوارئك جيد ✅" else "صندوق طوارئك يحتاج تقوية", lines, sugs)
    }

    private fun handleForecast(state: FinanceState): AssistantReply {
        val m = computeMetrics(state)
        val settings = state.settings
        val rem = m.burnRate14Usd * m.daysLeft
        val end = m.liquidUsd - rem - m.payableUsd
        val lines = listOf(
            "متبقي ${m.daysLeft} يوماً، وبمعدلك ${formatDisplayFromUsd(m.burnRate14Usd, settings)} يومياً ستصرف ≈ ${formatDisplayFromUsd(rem, settings)}.",
            "إجمالي مصروف الشهر المتوقع ≈ ${formatDisplayFromUsd(m.projectedMonthSpendUsd, settings)}.",
            "سيولتك المتوقعة بعد ذلك والديون ≈ ${formatDisplayFromUsd(end, settings)}."
        )
        val sugs = when {
            end < 0 -> listOf("السيولة لن تكفي: اخفض إنفاقك اليومي إلى ≈ ${formatDisplayFromUsd(max(0.0, (m.liquidUsd - m.payableUsd) / m.daysLeft), settings)} أو حصّل ديونك.")
            m.safeDailyUsd > 0 -> listOf("السقف المتوازن لك ${formatDisplayFromUsd(m.safeDailyUsd, settings)} يومياً مع إبقاء احتياط للشهر القادم.")
            else -> emptyList()
        }
        return AssistantReply(if (end >= 0) ToneLevel.GOOD else ToneLevel.ALERT, "توقعي لنهاية الشهر", lines, sugs)
    }

    private fun handleBudget503020(state: FinanceState): AssistantReply {
        val d30 = daysAgoStr(30)
        val settings = state.settings
        val inc = incInPeriod(state, d30)
        if (inc <= 0) return AssistantReply(ToneLevel.WARN, "سجّل وارداً أولاً لأقارن توزيع دخلك بقاعدة 50/30/20.")
        val (tot, _, cats) = spendInPeriod(state, d30, null)
        val needs = cats.entries.filter { it.key in ExpenseCategories.essentials }.sumOf { it.value }
        val wants = tot - needs
        val sv = inc - tot
        return AssistantReply(
            if (sv / inc >= 0.2) ToneLevel.GOOD else ToneLevel.WARN,
            "توزيع دخلك آخر 30 يوماً مقابل 50/30/20",
            listOf(
                "احتياجات: ${pct(needs, inc)}٪ (المرجع 50٪)",
                "رغبات: ${pct(wants, inc)}٪ (المرجع 30٪)",
                "ادخار/فائض: ${(sv / inc * 100).roundToInt()}٪ (المرجع 20٪)",
                "الدخل ${formatDisplayFromUsd(inc, settings)} والمصروف ${formatDisplayFromUsd(tot, settings)}."
            )
        )
    }

    private fun handleIncome(state: FinanceState): AssistantReply {
        val settings = state.settings
        val a = (0..2).map { i ->
            val mk = monthAgoKey(i)
            incInPeriod(state, "$mk-01", "$mk-31")
        }
        val nz = a.filter { it > 0 }
        if (nz.isEmpty()) return AssistantReply(ToneLevel.WARN, "لا وارد مسجل آخر 3 أشهر.")
        val minVal = nz.min()
        val avg = nz.average()
        val vol = (nz.max() - minVal) / max(avg, 1.0)
        return AssistantReply(
            if (vol > 0.4) ToneLevel.WARN else ToneLevel.GOOD,
            "تحليل دخلك",
            listOf(
                "هذا الشهر ${formatDisplayFromUsd(a[0], settings)}، الماضي ${formatDisplayFromUsd(a[1], settings)}، قبله ${formatDisplayFromUsd(a[2], settings)}.",
                "المتوسط ≈ ${formatDisplayFromUsd(avg, settings)} وأدنى شهر ${formatDisplayFromUsd(minVal, settings)}."
            )
        )
    }

    private fun handleLargest(norm: String, state: FinanceState): AssistantReply {
        val (from, to, label) = periodRange(norm)
        val top = state.transactions
            .filter { it.type == TransactionType.EXPENSE && it.date >= from && (to == null || it.date <= to) }
            .sortedByDescending { txUsd(it, state.settings) }
            .take(3)
        return if (top.isNotEmpty()) {
            AssistantReply(
                ToneLevel.GOOD,
                "أكبر مصاريفك $label",
                top.mapIndexed { i, x ->
                    "${i + 1}. ${x.note.ifBlank { x.category ?: "مصروف" }}: ${formatCurrency(x.amount, x.currency)} (${x.date})"
                }
            )
        } else {
            AssistantReply(ToneLevel.WARN, "لا مصاريف $label.")
        }
    }

    private fun handleWhatIf(norm: String, state: FinanceState): AssistantReply {
        val p = parseQuickEntry(norm, state.settings.displayCurrency, state.transactions)
            ?: return AssistantReply(ToneLevel.WARN, "حدّد المبلغ، مثال: ماذا لو وفرت 5 دولار يومياً؟")
        val settings = state.settings
        val c = toUsd(p.amount, p.currency, settings)
        if (c <= 0) return AssistantReply(ToneLevel.WARN, "أحتاج أسعار الصرف من الإعدادات لأحسب بدقة.")
        val isMonthly = hasAny(norm, "شهري", "شهريا", "بالشهر")
        val pd = if (isMonthly) c / 30.0 else c
        val lines = mutableListOf(
            "توفير ${formatDisplayFromUsd(pd, settings)} يومياً = ${formatDisplayFromUsd(pd * 30, settings)} شهرياً = ${formatDisplayFromUsd(pd * 365, settings)} سنوياً."
        )
        val sugs = mutableListOf<String>()
        val g = state.goals.firstOrNull { it.saved < it.target }
        val nd = netDailyUsd(state)
        if (g != null) {
            val left = toUsd(g.target - g.saved, g.currency, settings)
            val goalText = if (nd > 0) {
                "من ≈ ${ceil(left / nd).toInt()} يوماً إلى ≈ ${ceil(left / (nd + pd)).toInt()} يوماً."
            } else {
                "يصبح قابلاً للتحقيق في ≈ ${ceil(left / pd).toInt()} يوماً."
            }
            lines.add("هدف «${g.name}»: $goalText")
        } else {
            sugs.add("أنشئ هدف ادخار من تبويب التخطيط لأربط هذا التوفير به.")
        }
        return AssistantReply(ToneLevel.GOOD, "أثر التوفير", lines, sugs)
    }

    private fun handleSummary(state: FinanceState): AssistantReply {
        val m = computeMetrics(state)
        val settings = state.settings
        val lines = mutableListOf(
            "سيولتك ${formatDisplayFromUsd(m.liquidUsd, settings)} ومخبؤك ${formatDisplayFromUsd(m.stashUsd, settings)}، وعليك ${formatDisplayFromUsd(m.payableUsd, settings)} ولك ${formatDisplayFromUsd(m.receivableUsd, settings)}.",
            "أنفقت هذا الشهر ${formatDisplayFromUsd(m.spentUsd, settings)} ووردك ${formatDisplayFromUsd(m.incomeUsd, settings)}، والسقف المتوازن يومياً ${formatDisplayFromUsd(m.safeDailyUsd, settings)} لباقي ${m.daysLeft} يوماً."
        )
        if (m.runwayDays != null) lines.add("سيولتك تكفي ≈ ${m.runwayDays} يوماً بمعدل إنفاقك.")
        val ins = computeInsights(state, m).filterNot { it.icon == "✨" }.take(3).map { it.text }
        val ok = m.safeDailyUsd > 0 && (m.runwayDays == null || m.runwayDays >= m.daysLeft)
        return AssistantReply(if (ok) ToneLevel.GOOD else ToneLevel.WARN, "تحليل وضعك المالي", lines, ins)
    }

    private fun handleTop(state: FinanceState): AssistantReply {
        val m = computeMetrics(state)
        val settings = state.settings
        val top = m.categoryTotalsUsd.entries.sortedByDescending { it.value }.take(3)
        return if (top.isNotEmpty()) {
            AssistantReply(
                ToneLevel.GOOD,
                "أكبر بنود إنفاقك هذا الشهر",
                top.map { (k, v) -> "$k: ${formatDisplayFromUsd(v, settings)} (${pct(v, m.spentUsd)}٪)" },
                listOf("راقب أول بند؛ أي توفير فيه يظهر أثره بسرعة.")
            )
        } else {
            AssistantReply(ToneLevel.WARN, "لا مصاريف هذا الشهر بعد.")
        }
    }

    private fun handleSafeToday(state: FinanceState): AssistantReply {
        val m = computeMetrics(state)
        val settings = state.settings
        val today = todayStr()
        val td = state.transactions.filter { it.type == TransactionType.EXPENSE && it.date == today }
            .sumOf { txUsd(it, settings) }
        return AssistantReply(
            if (m.safeDailyUsd > 0) ToneLevel.GOOD else ToneLevel.ALERT,
            if (m.safeDailyUsd > 0) "تقدر تصرف اليوم نحو ${formatDisplayFromUsd(max(0.0, m.safeDailyUsd - td), settings)}"
            else "ميزانيتك مضغوطة، لا يوجد هامش آمن للصرف.",
            listOf("حدّك اليومي المتوازن ${formatDisplayFromUsd(m.safeDailyUsd, settings)} وصرفت اليوم ${formatDisplayFromUsd(td, settings)}.")
        )
    }

    private fun handleHelp(): AssistantReply = AssistantReply(
        ToneLevel.GOOD,
        "أنا محللك المالي، أعمل دون إنترنت",
        listOf(
            "حلّل وضعي المالي · قارن مصروفي بالشهر الماضي",
            "كيف أوفر 20٪؟ · كم أحتاج لأجمع 400 دولار خلال 3 أشهر؟",
            "كيف أسدد ديوني؟ · هل أحوّل للدولار؟ · كم تكفيني أموالي؟",
            "بدي اشتري مكيف 400 دولار · كم صرفت على الطعام؟"
        ),
        listOf("أسألك أيضاً عن ميزانياتك المحددة وتعرّضك لليرة السورية والتركية.")
    )

    private data class KbEntry(val keys: List<String>, val title: String, val lines: List<String>)

    private val kbEntries = listOf(
        KbEntry(
            listOf("تضخم", "غلاء", "ارتفاع الاسعار"),
            "التضخم",
            listOf(
                "ارتفاع عام في الأسعار يقلل قدرتك الشرائية: نفس المبلغ يشتري أقل مع الوقت.",
                "المال المحفوظ نقداً بعملة تتضخم يخسر قيمته بصمت، فالادخار وحده لا يكفي؛ المهم حفظ القيمة."
            )
        ),
        KbEntry(
            listOf("سعر الصرف", "تعويم", "انخفاض العمله", "تدهور"),
            "سعر الصرف",
            listOf(
                "سعر عملة مقابل أخرى، يتأثر بالتضخم والطلب والسياسة النقدية.",
                "انخفاض عملتك يقلل قيمة مدخراتك بها، وارتفاعها يزيد قيمة ما تحتفظ به بغيرها."
            )
        ),
        KbEntry(
            listOf("صندوق الطوارئ", "طوارئ"),
            "صندوق الطوارئ",
            listOf("مبلغ سائل يغطي 3 إلى 6 أشهر من مصاريفك الأساسية لمواجهة أي ظرف مفاجئ.")
        ),
        KbEntry(
            listOf("فائده مركبه", "قاعده 72"),
            "الفائدة المركبة",
            listOf(
                "الربح على أصل المال وعلى الأرباح السابقة معاً، فينمو بتسارع مع الزمن.",
                "قاعدة 72: اقسم 72 على نسبة العائد السنوي لتعرف سنوات مضاعفة المال."
            )
        ),
        KbEntry(
            listOf("تنويع"),
            "التنويع",
            listOf("توزيع أموالك على عملات وأصول مختلفة حتى لا يضرب تراجع واحد كل مدخراتك.")
        ),
        KbEntry(
            listOf("استثمار", "اسهم", "ذهب", "عقار"),
            "الاستثمار للمبتدئ",
            listOf("قبل الاستثمار: سدّد الديون الغالية وكوّن صندوق طوارئ، ثم استثمر مبلغاً تتحمل تقلبه.")
        ),
        KbEntry(
            listOf("ميزانيه"),
            "إعداد ميزانية",
            listOf("اعرف دخلك الفعلي، وحدد سقفاً للفئات المتغيرة مثل الطعام والتسالي، وادّخر أولاً.")
        )
    )

    private fun kbAnswer(norm: String, state: FinanceState): AssistantReply? {
        var best: KbEntry? = null
        var bestScore = 0
        for (entry in kbEntries) {
            val score = entry.keys.filter { norm.contains(normalizeArabic(it)) }.sumOf { normalizeArabic(it).length } +
                if (norm.contains(normalizeArabic(entry.title))) 1 else 0
            if (score > bestScore) {
                bestScore = score
                best = entry
            }
        }
        if (best == null) return null
        val extra = mutableListOf<String>()
        if (best.title == "التضخم") {
            computeFxReports(state).firstOrNull()?.summaryText?.let { extra.add(it) }
        } else if (best.title == "صندوق الطوارئ") {
            val m = computeMetrics(state)
            val mon = m.burnRate14Usd * 30.0
            if (mon > 0) {
                extra.add("عندك حالياً ≈ ${String.format(Locale.US, "%.1f", (m.liquidUsd + m.stashUsd) / mon)} شهر من الإنفاق.")
            }
        }
        return AssistantReply(ToneLevel.GOOD, best.title, best.lines + extra)
    }

    // --- AI Snapshot & Backup JSON / CSV ---

    private fun r2(v: Double): Double = (v * 100.0).roundToInt() / 100.0

    fun buildAiSnapshotJson(state: FinanceState): String {
        val m = computeMetrics(state)
        val settings = state.settings
        val root = JSONObject()
        root.put("تاريخ_اليوم", todayStr())
        root.put("عملة_العرض", settings.displayCurrency.name)
        root.put("سعر_الدولار_مقابل", JSONObject().apply {
            put("TRY", settings.fxTry)
            put("SYP", settings.fxSyp)
        })
        root.put("المحافظ_بعملاتها", JSONObject().apply {
            CurrencyCode.entries.forEach { c ->
                val wb = state.wallets[c] ?: WalletBalance(c)
                put(c.name, JSONObject().apply {
                    put("cash", wb.cash)
                    put("electronic", wb.electronic)
                    put("stash", wb.stash)
                })
            }
        })
        root.put("بالدولار", JSONObject().apply {
            put("سيولة", r2(m.liquidUsd))
            put("مخبأ", r2(m.stashUsd))
            put("لي_عند_الناس", r2(m.receivableUsd))
            put("علي_للناس", r2(m.payableUsd))
            put("مصروف_الشهر", r2(m.spentUsd))
            put("وارد_الشهر", r2(m.incomeUsd))
            put("معدل_الإنفاق_اليومي", r2(m.burnRate14Usd))
            put("السقف_اليومي_المتوازن", r2(m.safeDailyUsd))
            put("أيام_متبقية_بالشهر", m.daysLeft)
            put("نسبة_الادخار", settings.savingsPercent)
        })
        root.put("ميزانيات_الفئات", JSONObject().apply {
            state.budgets.forEach { (k, b) ->
                put(k, JSONObject().apply {
                    put("amount", b.amount)
                    put("currency", b.currency.name)
                })
            }
        })
        root.put("مصروف_الشهر_حسب_الفئة", JSONObject().apply {
            m.categoryTotalsUsd.forEach { (k, v) -> put(k, r2(v)) }
        })
        root.put("سجل_سعر_الصرف", JSONArray().apply {
            state.fxLog.takeLast(10).forEach { f ->
                put(JSONObject().apply {
                    put("date", f.date)
                    put("TRY", f.fxTry)
                    put("SYP", f.fxSyp)
                })
            }
        })
        root.put("الديون", JSONArray().apply {
            state.debts.filter { it.remaining > 0 }.forEach { d ->
                put(JSONObject().apply {
                    put("نوع", if (d.type == DebtType.PAYABLE) "علي" else "لي")
                    put("متبقي", d.remaining)
                    put("عملة", d.currency.name)
                    put("استحقاق", d.dueDate ?: JSONObject.NULL)
                })
            }
        })
        root.put("الأهداف", JSONArray().apply {
            state.goals.forEach { g ->
                put(JSONObject().apply {
                    put("اسم", g.name)
                    put("هدف", g.target)
                    put("مدخر", g.saved)
                    put("عملة", g.currency.name)
                    put("موعد", g.deadline ?: JSONObject.NULL)
                })
            }
        })
        root.put("خطط_الشراء", JSONArray().apply {
            state.plannedPurchases.forEach { p ->
                put(JSONObject().apply {
                    put("اسم", p.name)
                    put("مبلغ", p.amount)
                    put("عملة", p.currency.name)
                    put("أهمية", p.priority.key)
                })
            }
        })
        root.put("التكرارات_المكتشفة", JSONArray().apply {
            detectRecurringPatterns(state).forEach { p ->
                put(JSONObject().apply {
                    put("بند", p.label)
                    put("فئة", p.category)
                    put("عدد", p.count)
                    p.averageIntervalDays?.let { put("كل_كم_يوم", it) }
                    put("أيام_منذ_آخر_مرة", p.daysSinceLast)
                    put("مستحق_قريبا", p.isDueSoon)
                    put("آخر_مبلغ", p.lastAmount)
                    put("عملة", p.lastCurrency.name)
                })
            }
        })
        root.put("الميزانيات_المقترحة", JSONArray().apply {
            suggestBudgets(state, m).forEach { s ->
                put(JSONObject().apply {
                    put("فئة", s.category)
                    put("مصروف_حالي_بالدولار", r2(s.currentSpentUsd))
                    put("سقف_مقترح", s.suggestedAmount)
                    put("عملة", s.currency.name)
                })
            }
        })
        root.put("مصاريف_بدون_وصف", state.transactions.count { it.type == TransactionType.EXPENSE && it.note.isBlank() })
        root.put("آخر_الحركات", JSONArray().apply {
            state.transactions.takeLast(25).forEach { x ->
                put(JSONObject().apply {
                    put("تاريخ", x.date)
                    put("نوع", x.type.key)
                    put("مبلغ", x.amount)
                    put("عملة", x.currency.name)
                    if (!x.category.isNullOrBlank()) put("فئة", x.category)
                    if (x.note.isNotBlank()) put("ملاحظة", x.note)
                })
            }
        })
        return root.toString()
    }

    fun exportBackupJson(state: FinanceState): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("updatedAt", System.currentTimeMillis())
        root.put("initialBalancesSet", state.settings.initialBalancesSet)
        root.put("settings", JSONObject().apply {
            put("displayCurrency", state.settings.displayCurrency.name)
            put("fx", JSONObject().apply {
                put("USD", 1)
                put("TRY", state.settings.fxTry)
                put("SYP", state.settings.fxSyp)
            })
            put("savingsPercent", state.settings.savingsPercent)
            put("theme", state.settings.themeMode.key)
        })
        root.put("lastMethodByCurrency", JSONObject().apply {
            state.settings.lastMethodByCurrency.forEach { (c, m) -> put(c.name, m.key) }
        })
        root.put("wallets", JSONObject().apply {
            CurrencyCode.entries.forEach { c ->
                val wb = state.wallets[c] ?: WalletBalance(c)
                put(c.name, JSONObject().apply {
                    put("cash", wb.cash)
                    put("electronic", wb.electronic)
                    put("stash", wb.stash)
                })
            }
        })
        root.put("debts", JSONArray().apply {
            state.debts.forEach { d ->
                put(JSONObject().apply {
                    put("id", d.id)
                    put("type", d.type.key)
                    put("person", d.person)
                    put("total", d.total)
                    put("remaining", d.remaining)
                    put("currency", d.currency.name)
                    put("date", d.date)
                    if (!d.dueDate.isNullOrBlank()) put("dueDate", d.dueDate)
                    put("disbursed", d.disbursed)
                    put("disbursementMethod", d.disbursementMethod.key)
                    put("createdAt", d.createdAt)
                })
            }
        })
        root.put("transactions", JSONArray().apply {
            state.transactions.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("type", t.type.key)
                    put("amount", t.amount)
                    put("currency", t.currency.name)
                    put("method", t.method.key)
                    put("usdValue", t.usdValue)
                    put("date", t.date)
                    put("createdAt", t.createdAt)
                    if (!t.category.isNullOrBlank()) put("category", t.category)
                    if (t.note.isNotBlank()) put("note", t.note)
                    if (!t.person.isNullOrBlank()) put("person", t.person)
                    if (!t.debtId.isNullOrBlank()) put("debtId", t.debtId)
                    t.debtType?.let { put("debtType", it.key) }
                    if (!t.goalId.isNullOrBlank()) put("goalId", t.goalId)
                    t.targetAmount?.let { put("targetAmount", it) }
                    t.targetCurrency?.let { put("targetCurrency", it.name) }
                    t.targetMethod?.let { put("targetMethod", it.key) }
                    t.feePercent?.let { put("feePercent", it) }
                    t.priceAmount?.let { put("priceAmount", it) }
                    t.priceCurrency?.let { put("priceCurrency", it.name) }
                    put("fxSnapshot", JSONObject().apply {
                        put("USD", 1)
                        put("TRY", t.fxSnapshotTry)
                        put("SYP", t.fxSnapshotSyp)
                    })
                })
            }
        })
        root.put("plannedPurchases", JSONArray().apply {
            state.plannedPurchases.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("amount", p.amount)
                    put("currency", p.currency.name)
                    put("priority", p.priority.key)
                    put("category", p.category)
                })
            }
        })
        root.put("goals", JSONArray().apply {
            state.goals.forEach { g ->
                put(JSONObject().apply {
                    put("id", g.id)
                    put("name", g.name)
                    put("target", g.target)
                    put("currency", g.currency.name)
                    put("saved", g.saved)
                    if (!g.deadline.isNullOrBlank()) put("deadline", g.deadline)
                })
            }
        })
        root.put("budgets", JSONObject().apply {
            state.budgets.forEach { (cat, b) ->
                put(cat, JSONObject().apply {
                    put("amount", b.amount)
                    put("currency", b.currency.name)
                })
            }
        })
        root.put("fxLog", JSONArray().apply {
            state.fxLog.forEach { f ->
                put(JSONObject().apply {
                    put("date", f.date)
                    put("TRY", f.fxTry)
                    put("SYP", f.fxSyp)
                })
            }
        })
        return root.toString(2)
    }

    fun parseBackupJson(jsonString: String): FinanceState {
        val root = JSONObject(jsonString)
        val walletsObj = root.getJSONObject("wallets")
        val wallets = CurrencyCode.entries.associateWith { c ->
            val o = walletsObj.optJSONObject(c.name)
            WalletBalance(
                currency = c,
                cash = round2(o?.optDouble("cash", 0.0) ?: 0.0),
                electronic = round2(o?.optDouble("electronic", 0.0) ?: 0.0),
                stash = round2(o?.optDouble("stash", 0.0) ?: 0.0)
            )
        }
        val setObj = root.optJSONObject("settings")
        val fxObj = setObj?.optJSONObject("fx")
        val lmcObj = root.optJSONObject("lastMethodByCurrency")
        val lmc = mutableMapOf<CurrencyCode, WalletMethod>()
        if (lmcObj != null) {
            CurrencyCode.entries.forEach { c ->
                val v = lmcObj.optString(c.name, "")
                if (v.isNotBlank()) lmc[c] = WalletMethod.fromKeyOrDefault(v)
            }
        }
        val topLastMethod = root.optString("lastMethod", "").ifBlank { null }
            ?.let { WalletMethod.fromKeyOrDefault(it) }
        val settings = FinanceSettings(
            displayCurrency = CurrencyCode.fromNameOrDefault(setObj?.optString("displayCurrency", "SYP")),
            fxTry = fxObj?.optDouble("TRY", 0.0) ?: 0.0,
            fxSyp = fxObj?.optDouble("SYP", 0.0) ?: 0.0,
            savingsPercent = (setObj?.optInt("savingsPercent", 10) ?: 10).coerceIn(0, 100),
            themeMode = ThemeMode.fromKey(setObj?.optString("theme", "auto")),
            aiEnabled = true,
            lastMethod = topLastMethod,
            lastMethodByCurrency = lmc,
            initialBalancesSet = root.optBoolean("initialBalancesSet", true)
        )

        val debts = mutableListOf<DebtItem>()
        val dArr = root.optJSONArray("debts")
        if (dArr != null) {
            for (i in 0 until dArr.length()) {
                val o = dArr.getJSONObject(i)
                debts.add(
                    DebtItem(
                        id = o.optString("id", uid()),
                        type = DebtType.fromKey(o.optString("type", "receivable")),
                        person = o.optString("person", ""),
                        total = o.optDouble("total", 0.0),
                        remaining = o.optDouble("remaining", 0.0),
                        currency = CurrencyCode.fromNameOrDefault(o.optString("currency", "USD")),
                        date = o.optString("date", todayStr()),
                        dueDate = o.optString("dueDate", "").ifBlank { null },
                        disbursed = o.optBoolean("disbursed", false),
                        disbursementMethod = WalletMethod.fromKeyOrDefault(o.optString("disbursementMethod", "electronic")),
                        createdAt = o.optString("createdAt", "")
                    )
                )
            }
        }

        val txs = mutableListOf<TransactionItem>()
        val tArr = root.optJSONArray("transactions")
        if (tArr != null) {
            for (i in 0 until tArr.length()) {
                val o = tArr.getJSONObject(i)
                val fxSnap = o.optJSONObject("fxSnapshot")
                val parsedPriceAmt = if (o.has("priceAmount") && !o.isNull("priceAmount")) {
                    o.optDouble("priceAmount").takeIf { it > 0.0 }
                } else null
                txs.add(
                    TransactionItem(
                        id = o.optString("id", uid()),
                        type = TransactionType.fromKey(o.optString("type", "expense")),
                        amount = o.optDouble("amount", 0.0),
                        currency = CurrencyCode.fromNameOrDefault(o.optString("currency", "USD")),
                        method = WalletMethod.fromKeyOrDefault(o.optString("method", "cash")),
                        usdValue = o.optDouble("usdValue", 0.0),
                        date = o.optString("date", todayStr()),
                        createdAt = o.optString("createdAt", ""),
                        category = o.optString("category", "").ifBlank { null },
                        note = o.optString("note", ""),
                        person = o.optString("person", "").ifBlank { null },
                        debtId = o.optString("debtId", "").ifBlank { null },
                        debtType = o.optString("debtType", "").ifBlank { null }?.let { DebtType.fromKey(it) },
                        goalId = o.optString("goalId", "").ifBlank { null },
                        targetAmount = if (o.has("targetAmount") && !o.isNull("targetAmount")) o.optDouble("targetAmount") else null,
                        targetCurrency = o.optString("targetCurrency", "").ifBlank { null }?.let { CurrencyCode.fromNameOrDefault(it) },
                        targetMethod = o.optString("targetMethod", "").ifBlank { null }?.let { WalletMethod.fromKeyOrDefault(it) },
                        feePercent = if (o.has("feePercent") && !o.isNull("feePercent")) o.optDouble("feePercent") else null,
                        priceAmount = parsedPriceAmt,
                        priceCurrency = if (parsedPriceAmt != null) {
                            o.optString("priceCurrency", "").ifBlank { null }?.let { CurrencyCode.fromNameOrDefault(it) }
                        } else null,
                        fxSnapshotTry = fxSnap?.optDouble("TRY", 0.0) ?: 0.0,
                        fxSnapshotSyp = fxSnap?.optDouble("SYP", 0.0) ?: 0.0
                    )
                )
            }
        }

        val plans = mutableListOf<PlannedPurchaseItem>()
        val pArr = root.optJSONArray("plannedPurchases")
        if (pArr != null) {
            for (i in 0 until pArr.length()) {
                val o = pArr.getJSONObject(i)
                plans.add(
                    PlannedPurchaseItem(
                        id = o.optString("id", uid()),
                        name = o.optString("name", ""),
                        amount = o.optDouble("amount", 0.0),
                        currency = CurrencyCode.fromNameOrDefault(o.optString("currency", "USD")),
                        priority = PurchasePriority.fromKey(o.optString("priority", "normal")),
                        category = o.optString("category", "أخرى")
                    )
                )
            }
        }

        val goals = mutableListOf<SavingsGoalItem>()
        val gArr = root.optJSONArray("goals")
        if (gArr != null) {
            for (i in 0 until gArr.length()) {
                val o = gArr.getJSONObject(i)
                goals.add(
                    SavingsGoalItem(
                        id = o.optString("id", uid()),
                        name = o.optString("name", ""),
                        target = o.optDouble("target", 0.0),
                        currency = CurrencyCode.fromNameOrDefault(o.optString("currency", "USD")),
                        saved = o.optDouble("saved", 0.0),
                        deadline = o.optString("deadline", "").ifBlank { null }
                    )
                )
            }
        }

        val budgets = mutableMapOf<String, CategoryBudgetItem>()
        val bObj = root.optJSONObject("budgets")
        if (bObj != null) {
            bObj.keys().forEach { cat ->
                val o = bObj.getJSONObject(cat)
                budgets[cat] = CategoryBudgetItem(
                    category = cat,
                    amount = o.optDouble("amount", 0.0),
                    currency = CurrencyCode.fromNameOrDefault(o.optString("currency", "USD"))
                )
            }
        }

        val fxLog = mutableListOf<FxLogEntry>()
        val fxArr = root.optJSONArray("fxLog")
        if (fxArr != null) {
            for (i in 0 until fxArr.length()) {
                val o = fxArr.getJSONObject(i)
                fxLog.add(
                    FxLogEntry(
                        date = o.optString("date", todayStr()),
                        fxTry = o.optDouble("TRY", 0.0),
                        fxSyp = o.optDouble("SYP", 0.0)
                    )
                )
            }
        }

        return FinanceState(
            settings = settings,
            wallets = wallets,
            transactions = txs,
            debts = debts,
            plannedPurchases = plans,
            goals = goals,
            budgets = budgets,
            fxLog = fxLog
        )
    }

    fun exportTransactionsCsv(transactions: List<TransactionItem>): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        val rows = mutableListOf(listOf("التاريخ", "النوع", "الفئة", "الوصف", "الوسيلة", "المبلغ", "العملة"))
        transactions.forEach { x ->
            rows.add(
                listOf(
                    x.date,
                    x.type.arabicLabel,
                    x.category ?: "",
                    x.note.ifBlank { x.person ?: "" },
                    x.method.arabicLabel,
                    x.amount.toString(),
                    x.currency.name
                )
            )
        }
        rows.forEachIndexed { idx, r ->
            sb.append(r.joinToString(",") { cell -> "\"${cell.replace("\"", "\"\"")}\"" })
            if (idx < rows.lastIndex) sb.append("\r\n")
        }
        return sb.toString()
    }

    fun formatMonthArabicLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size < 2) return monthKey
        val year = parts[0]
        val monthNum = parts[1].toIntOrNull() ?: return monthKey
        val monthName = when (monthNum) {
            1 -> "يناير"
            2 -> "فبراير"
            3 -> "مارس"
            4 -> "أبريل"
            5 -> "مايو"
            6 -> "يونيو"
            7 -> "يوليو"
            8 -> "أغسطس"
            9 -> "سبتمبر"
            10 -> "أكتوبر"
            11 -> "نوفمبر"
            12 -> "ديسمبر"
            else -> parts[1]
        }
        return "$monthName $year"
    }

    fun computeMonthlyComparison(
        state: FinanceState,
        currentMonthKey: String = monthKey(),
        previousMonthKey: String = monthAgoKey(1)
    ): MonthlyComparisonReport {
        val settings = state.settings
        val curExpenses = state.transactions.filter {
            it.type == TransactionType.EXPENSE && it.date.startsWith(currentMonthKey)
        }
        val prevExpenses = state.transactions.filter {
            it.type == TransactionType.EXPENSE && it.date.startsWith(previousMonthKey)
        }
        val curIncomeUsd = state.transactions
            .filter { it.type == TransactionType.INCOME && it.date.startsWith(currentMonthKey) }
            .sumOf { txUsd(it, settings) }
        val prevIncomeUsd = state.transactions
            .filter { it.type == TransactionType.INCOME && it.date.startsWith(previousMonthKey) }
            .sumOf { txUsd(it, settings) }

        val curSpentUsd = curExpenses.sumOf { txUsd(it, settings) }
        val prevSpentUsd = prevExpenses.sumOf { txUsd(it, settings) }
        val spentDeltaUsd = curSpentUsd - prevSpentUsd
        val spentDeltaPct = if (prevSpentUsd > 0.0) {
            ((spentDeltaUsd / prevSpentUsd) * 100.0).roundToInt()
        } else null

        val curCatMap = mutableMapOf<String, Double>()
        curExpenses.forEach { t ->
            val cat = t.category?.ifBlank { "أخرى" } ?: "أخرى"
            curCatMap[cat] = (curCatMap[cat] ?: 0.0) + txUsd(t, settings)
        }
        val prevCatMap = mutableMapOf<String, Double>()
        prevExpenses.forEach { t ->
            val cat = t.category?.ifBlank { "أخرى" } ?: "أخرى"
            prevCatMap[cat] = (prevCatMap[cat] ?: 0.0) + txUsd(t, settings)
        }

        val allCats = (curCatMap.keys + prevCatMap.keys).distinct()
        val categoryComparisons = allCats.map { cat ->
            val cur = curCatMap[cat] ?: 0.0
            val prev = prevCatMap[cat] ?: 0.0
            val delta = cur - prev
            val pct = if (prev > 0.0) ((delta / prev) * 100.0).roundToInt() else null
            CategoryMonthComparison(
                category = cat,
                currentMonthUsd = cur,
                previousMonthUsd = prev,
                deltaUsd = delta,
                deltaPercent = pct
            )
        }.sortedByDescending { max(it.currentMonthUsd, it.previousMonthUsd) }

        val currencyComparisons = CurrencyCode.entries.mapNotNull { curCode ->
            val curList = curExpenses.filter { it.currency == curCode }
            val prevList = prevExpenses.filter { it.currency == curCode }
            val curAmt = curList.sumOf { it.amount }
            val prevAmt = prevList.sumOf { it.amount }
            val curUsd = curList.sumOf { txUsd(it, settings) }
            val prevUsd = prevList.sumOf { txUsd(it, settings) }
            if (curAmt <= 0.0 && prevAmt <= 0.0 && curUsd <= 0.0 && prevUsd <= 0.0) {
                null
            } else {
                val deltaUsd = curUsd - prevUsd
                val pct = if (prevUsd > 0.0) {
                    ((deltaUsd / prevUsd) * 100.0).roundToInt()
                } else if (prevAmt > 0.0) {
                    (((curAmt - prevAmt) / prevAmt) * 100.0).roundToInt()
                } else null
                CurrencyMonthComparison(
                    currency = curCode,
                    currentAmount = curAmt,
                    previousAmount = prevAmt,
                    currentUsd = curUsd,
                    previousUsd = prevUsd,
                    deltaUsd = deltaUsd,
                    deltaPercent = pct
                )
            }
        }.sortedByDescending { max(it.currentUsd, it.previousUsd) }

        return MonthlyComparisonReport(
            currentMonthKey = currentMonthKey,
            previousMonthKey = previousMonthKey,
            currentMonthLabel = formatMonthArabicLabel(currentMonthKey),
            previousMonthLabel = formatMonthArabicLabel(previousMonthKey),
            currentSpentUsd = curSpentUsd,
            previousSpentUsd = prevSpentUsd,
            spentDeltaUsd = spentDeltaUsd,
            spentDeltaPercent = spentDeltaPct,
            currentIncomeUsd = curIncomeUsd,
            previousIncomeUsd = prevIncomeUsd,
            currentTxCount = curExpenses.size,
            previousTxCount = prevExpenses.size,
            categoryComparisons = categoryComparisons,
            currencyComparisons = currencyComparisons
        )
    }

    fun buildMonthlyReportText(
        state: FinanceState,
        comparison: MonthlyComparisonReport = computeMonthlyComparison(state)
    ): String {
        val settings = state.settings
        val metrics = computeMetrics(state)
        val alerts = computeBudgetAlerts(state, metrics)
        val sb = StringBuilder()

        sb.appendLine("📊 التقرير المالي الشهري — ${comparison.currentMonthLabel}")
        sb.appendLine("────────────────────────")
        sb.appendLine("• مصاريف الشهر: ${formatDisplayFromUsd(comparison.currentSpentUsd, settings)} (${comparison.currentTxCount} عملية)")
        sb.appendLine("• وارد الشهر: ${formatDisplayFromUsd(comparison.currentIncomeUsd, settings)}")
        val netUsd = comparison.currentIncomeUsd - comparison.currentSpentUsd
        sb.appendLine("• صافي الشهر: ${formatDisplayFromUsd(netUsd, settings)}")
        sb.appendLine("• السيولة المتاحة الآن: ${formatDisplayFromUsd(metrics.liquidUsd, settings)}")

        sb.appendLine()
        sb.appendLine("📈 مقارنة مع ${comparison.previousMonthLabel}:")
        sb.appendLine("• مصاريف الشهر الماضي: ${formatDisplayFromUsd(comparison.previousSpentUsd, settings)}")
        val deltaSign = if (comparison.spentDeltaUsd > 0) "+" else ""
        val pctTxt = comparison.spentDeltaPercent?.let { " ($deltaSign$it٪)" } ?: ""
        val trendWord = when {
            comparison.previousSpentUsd <= 0.0 -> "بداية تسجيل الشهر"
            comparison.spentDeltaUsd > 0 -> "ارتفاع بمقدار ${formatDisplayFromUsd(comparison.spentDeltaUsd, settings)}$pctTxt"
            comparison.spentDeltaUsd < 0 -> "انخفاض بمقدار ${formatDisplayFromUsd(abs(comparison.spentDeltaUsd), settings)}$pctTxt"
            else -> "ثابت بدون تغيير"
        }
        sb.appendLine("• التغير: $trendWord")

        if (comparison.categoryComparisons.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("🏷️ حسب الفئة:")
            comparison.categoryComparisons.take(8).forEach { c ->
                val p = c.deltaPercent?.let {
                    val s = if (it > 0) "+" else ""
                    " | التغير: $s$it٪"
                } ?: if (c.previousMonthUsd <= 0.0 && c.currentMonthUsd > 0.0) " | جديد" else ""
                sb.appendLine("- ${c.category}: ${formatDisplayFromUsd(c.currentMonthUsd, settings)} (السابق: ${formatDisplayFromUsd(c.previousMonthUsd, settings)}$p)")
            }
        }

        if (comparison.currencyComparisons.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("💱 حسب العملة:")
            comparison.currencyComparisons.forEach { cur ->
                val p = cur.deltaPercent?.let {
                    val s = if (it > 0) "+" else ""
                    " ($s$it٪)"
                } ?: ""
                sb.appendLine(
                    "- ${cur.currency.arabicName}: ${formatCurrency(cur.currentAmount, cur.currency)} " +
                        "[≈ ${formatDisplayFromUsd(cur.currentUsd, settings)}] مقابل " +
                        "${formatCurrency(cur.previousAmount, cur.currency)}$p"
                )
            }
        }

        if (alerts.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("🎯 حالة الميزانيات:")
            alerts.forEach { a ->
                val rem = a.limitUsd - a.spentUsd
                sb.appendLine("- ${a.category}: ${a.percent}٪ مستخدم (المتبقي ${formatDisplayFromUsd(rem, settings)})")
            }
        }

        sb.appendLine()
        sb.append("تم إنشاء التقرير من تطبيق ميزانيتي الذكية")
        return sb.toString()
    }

    fun exportMonthlyReportCsv(
        state: FinanceState,
        comparison: MonthlyComparisonReport = computeMonthlyComparison(state)
    ): String {
        val settings = state.settings
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("تقرير المقارنة الشهرية", comparison.currentMonthLabel, "مقابل", comparison.previousMonthLabel))
        rows.add(listOf("عملة العرض", settings.displayCurrency.name, "تاريخ التصدير", todayStr()))
        rows.add(emptyList())

        rows.add(listOf("الملخص العام", comparison.currentMonthLabel, comparison.previousMonthLabel, "الفرق", "نسبة التغير %"))
        rows.add(
            listOf(
                "إجمالي المصاريف",
                formatDisplayFromUsd(comparison.currentSpentUsd, settings),
                formatDisplayFromUsd(comparison.previousSpentUsd, settings),
                formatDisplayFromUsd(comparison.spentDeltaUsd, settings),
                comparison.spentDeltaPercent?.toString() ?: "-"
            )
        )
        rows.add(
            listOf(
                "إجمالي الوارد",
                formatDisplayFromUsd(comparison.currentIncomeUsd, settings),
                formatDisplayFromUsd(comparison.previousIncomeUsd, settings),
                formatDisplayFromUsd(comparison.currentIncomeUsd - comparison.previousIncomeUsd, settings),
                if (comparison.previousIncomeUsd > 0.0) {
                    (((comparison.currentIncomeUsd - comparison.previousIncomeUsd) / comparison.previousIncomeUsd) * 100.0).roundToInt().toString()
                } else "-"
            )
        )
        rows.add(emptyList())

        rows.add(listOf("المقارنة حسب الفئة", comparison.currentMonthLabel, comparison.previousMonthLabel, "الفرق", "نسبة التغير %"))
        comparison.categoryComparisons.forEach { c ->
            rows.add(
                listOf(
                    c.category,
                    formatDisplayFromUsd(c.currentMonthUsd, settings),
                    formatDisplayFromUsd(c.previousMonthUsd, settings),
                    formatDisplayFromUsd(c.deltaUsd, settings),
                    c.deltaPercent?.toString() ?: "جديد"
                )
            )
        }
        rows.add(emptyList())

        rows.add(listOf("المقارنة حسب العملة", "مبلغ الشهر الحالي", "مبلغ الشهر الماضي", "المكافئ الحالي", "المكافئ السابق", "نسبة التغير %"))
        comparison.currencyComparisons.forEach { cur ->
            rows.add(
                listOf(
                    cur.currency.arabicName,
                    formatCurrency(cur.currentAmount, cur.currency),
                    formatCurrency(cur.previousAmount, cur.currency),
                    formatDisplayFromUsd(cur.currentUsd, settings),
                    formatDisplayFromUsd(cur.previousUsd, settings),
                    cur.deltaPercent?.toString() ?: "جديد"
                )
            )
        }

        val currentMonthTxs = state.transactions.filter { it.date.startsWith(comparison.currentMonthKey) }
        if (currentMonthTxs.isNotEmpty()) {
            rows.add(emptyList())
            rows.add(listOf("تفاصيل حركات ${comparison.currentMonthLabel}"))
            rows.add(listOf("التاريخ", "النوع", "الفئة", "الوصف", "الوسيلة", "المبلغ", "العملة"))
            currentMonthTxs.forEach { x ->
                rows.add(
                    listOf(
                        x.date,
                        x.type.arabicLabel,
                        x.category ?: "",
                        x.note.ifBlank { x.person ?: "" },
                        x.method.arabicLabel,
                        x.amount.toString(),
                        x.currency.name
                    )
                )
            }
        }

        val sb = StringBuilder()
        sb.append('\uFEFF')
        rows.forEachIndexed { idx, r ->
            sb.append(r.joinToString(",") { cell -> "\"${cell.replace("\"", "\"\"")}\"" })
            if (idx < rows.lastIndex) sb.append("\r\n")
        }
        return sb.toString()
    }
}
