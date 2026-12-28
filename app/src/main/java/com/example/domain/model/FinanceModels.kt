package com.example.domain.model

import androidx.compose.ui.graphics.Color

enum class CurrencyCode(
    val arabicName: String,
    val symbol: String,
    val decimals: Int,
    val chartColorHex: Long
) {
    USD("دولار", "$", 2, 0xFF3F6EE8),
    TRY("ليرة تركية", "₺", 2, 0xFFE8A23F),
    SYP("ليرة سورية", "ل.س", 0, 0xFF13A56C);

    val chartColor: Color get() = Color(chartColorHex)

    companion object {
        val activeCurrencies: List<CurrencyCode> = listOf(SYP, USD)

        fun fromNameOrDefault(value: String?): CurrencyCode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SYP
    }
}

enum class WalletMethod(val arabicLabel: String, val key: String) {
    CASH("نقدي", "cash"),
    ELECTRONIC("إلكتروني", "electronic"),
    STASH("المخبأ", "stash");

    companion object {
        fun fromKeyOrDefault(key: String?): WalletMethod =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) || it.name.equals(key, ignoreCase = true) }
                ?: CASH
    }
}

enum class TransactionType(val key: String, val arabicLabel: String) {
    EXPENSE("expense", "مصروف"),
    INCOME("income", "وارد"),
    TRANSFER("transfer", "تحويل"),
    LOAN_OUT("loan_out", "سلفة"),
    DEBT_PAYMENT("debt_payment", "دفعة دين");

    companion object {
        fun fromKey(key: String?): TransactionType =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) || it.name.equals(key, ignoreCase = true) }
                ?: EXPENSE
    }
}

enum class DebtType(val key: String, val arabicLabel: String) {
    RECEIVABLE("receivable", "لي عند الناس"),
    PAYABLE("payable", "عليّ للناس");

    companion object {
        fun fromKey(key: String?): DebtType =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: RECEIVABLE
    }
}

enum class PurchasePriority(val key: String, val arabicLabel: String, val rank: Int) {
    ESSENTIAL("essential", "ضروري", 0),
    NORMAL("normal", "مهم", 1),
    OPTIONAL("optional", "كمالي", 2);

    companion object {
        fun fromKey(key: String?): PurchasePriority =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: NORMAL
    }
}

enum class ThemeMode(val key: String, val arabicLabel: String) {
    AUTO("auto", "تلقائي"),
    LIGHT("light", "فاتح"),
    DARK("dark", "داكن");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: AUTO
    }
}

object ExpenseCategories {
    val keywords: LinkedHashMap<String, List<String>> = linkedMapOf(
        "طعام وشراب" to listOf(
            "قهوة", "طعام", "اكل", "مطعم", "خبز", "سوبرماركت", "شاي", "غداء", "عشاء", "فطور",
            "فروج", "دجاج", "لحم", "سمك", "طون", "بيض", "لبن", "جبن", "زيت", "شاوما", "شاورما",
            "فلافل", "منسف", "عصير", "معجنات", "فطاير", "فطيرة", "مناقيش", "كعك", "سحلب",
            "خضرة", "خضار", "بندورة", "بطاطا", "تفاح", "موز", "فواكه", "تمر", "ذرة", "ذبيب", "زبيب",
            "اندومي", "صندويشة", "شيش", "مي", "ماء شرب", "غراض", "مونة", "حلاوة الجبن", "كروما",
            "عدس", "رز", "سكر", "طحين", "معروك"
        ),
        "ترفيه" to listOf(
            "سينما", "لعبة", "رحلة", "مشوار", "سفر", "بزر", "شيبس", "كولا", "بيبسي", "بشار",
            "حلو", "بسكويت", "شوكولا", "نابلسية", "هريسة", "كنافة", "بوظة", "عزيمة"
        ),
        "مواصلات" to listOf(
            "تاكسي", "تكسي", "بنزين", "بانزين", "مازوت", "مواصلات", "باص", "سرفيس", "ميكانيك",
            "تغيير زيت", "غسيل سيارة", "غسولة", "شحن", "حماة", "دمشق", "حلب", "حمص"
        ),
        "منزل وفواتير" to listOf(
            "ايجار", "كهربا", "كهرباء", "مياه", "ماء", "فاتورة", "غاز", "انبوبة", "نظافة",
            "ديتول", "صيانة", "بيم", "اثاث", "مفروشات", "شطف", "لمبة", "ادوات منزلية"
        ),
        "صحة ودواء" to listOf(
            "دواء", "صيدلية", "طبيب", "دكتور", "مستشفى", "مشفى", "تحليل", "تحاليل", "قطرة",
            "معجون اسنان", "معجون", "فرشاة", "فيتامين", "شاش", "جهاز ضغط", "عسل", "مرهم", "عيادة", "اسنان"
        ),
        "عائلة ومصاريف شخصية" to listOf(
            "حلا", "مصروف لحلا", "مصروف حلا", "ابي", "امي", "اهلي", "الاهل", "اولاد",
            "حلاقة", "مصروف", "عناية", "كريم", "عطر"
        ),
        "اتصالات وإنترنت" to listOf(
            "انترنت", "نت", "رصيد", "جوال", "هاتف", "باقة", "تعبئة", "اتصال", "راوتر"
        ),
        "ملابس ومشتريات" to listOf(
            "ملابس", "حذاء", "بنطلون", "كنزة", "قميص", "جاكيت", "شراء", "سوق"
        ),
        "تعليم" to listOf(
            "تعليم", "تعليم عالي", "رسوم تسجيل", "رسوم", "كتاب", "دورة", "مدرسة",
            "جامعة", "كلية", "قسط", "قرطاسية", "دفتر", "نوطة", "امتحان"
        ),
        "معاملات وأوراق" to listOf(
            "عدلية", "تصديق", "شهادة", "لا حكم عليه", "مصنف", "طابع", "جواز",
            "هوية", "معاملة", "معاملات", "وكالة", "توثيق", "سجل مدني", "نفوس"
        ),
        "هدايا ومساعدات" to listOf(
            "هدية", "صدقة", "زكاة", "عيدية", "كفار", "كفارة", "شرشف للاهل", "مساعدة", "تبرع"
        ),
        "أخرى" to emptyList()
    )

    val all: List<String> = keywords.keys.toList()
    val budgetable: List<String> = all.filter { it != "أخرى" }
    val essentials: Set<String> = setOf(
        "منزل وفواتير", "صحة ودواء", "تعليم", "مواصلات", "اتصالات وإنترنت", "طعام وشراب", "معاملات وأوراق"
    )
    val fixedCategories: Set<String> = setOf("منزل وفواتير", "صحة ودواء", "تعليم", "معاملات وأوراق")

    val chartColors: List<Color> = listOf(
        Color(0xFF3F6EE8),
        Color(0xFF13A56C),
        Color(0xFFE8A23F),
        Color(0xFFD0394A),
        Color(0xFF8A5CF0),
        Color(0xFF1FA7C9),
        Color(0xFFE86FA5),
        Color(0xFF7B8AA3),
        Color(0xFF9ACD32),
        Color(0xFF5C6BC0),
        Color(0xFFF97316),
        Color(0xFF999999)
    )
}

data class FinanceSettings(
    val displayCurrency: CurrencyCode = CurrencyCode.SYP,
    val fxTry: Double = 0.0,
    val fxSyp: Double = 0.0,
    val savingsPercent: Int = 10,
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val aiEnabled: Boolean = true,
    val lastMethod: WalletMethod? = null,
    val lastMethodByCurrency: Map<CurrencyCode, WalletMethod> = emptyMap(),
    val initialBalancesSet: Boolean = false
) {
    fun rate(currency: CurrencyCode): Double = when (currency) {
        CurrencyCode.USD -> 1.0
        CurrencyCode.TRY -> fxTry
        CurrencyCode.SYP -> fxSyp
    }
}

data class WalletBalance(
    val currency: CurrencyCode,
    val cash: Double = 0.0,
    val electronic: Double = 0.0,
    val stash: Double = 0.0
) {
    val liquid: Double get() = cash + electronic
    val total: Double get() = cash + electronic + stash

    fun amountFor(method: WalletMethod): Double = when (method) {
        WalletMethod.CASH -> cash
        WalletMethod.ELECTRONIC -> electronic
        WalletMethod.STASH -> stash
    }

    fun updated(method: WalletMethod, newAmount: Double): WalletBalance {
        val cleaned = kotlin.math.round(newAmount * 100.0) / 100.0
        val safe = if (cleaned == -0.0) 0.0 else cleaned
        return when (method) {
            WalletMethod.CASH -> copy(cash = safe)
            WalletMethod.ELECTRONIC -> copy(electronic = safe)
            WalletMethod.STASH -> copy(stash = safe)
        }
    }
}

data class TransactionItem(
    val id: String,
    val type: TransactionType,
    val amount: Double,
    val currency: CurrencyCode,
    val method: WalletMethod,
    val usdValue: Double,
    val date: String,
    val createdAt: String,
    val category: String? = null,
    val note: String = "",
    val person: String? = null,
    val debtId: String? = null,
    val debtType: DebtType? = null,
    val goalId: String? = null,
    val targetAmount: Double? = null,
    val targetCurrency: CurrencyCode? = null,
    val targetMethod: WalletMethod? = null,
    val feePercent: Double? = null,
    val priceAmount: Double? = null,
    val priceCurrency: CurrencyCode? = null,
    val fxSnapshotTry: Double = 0.0,
    val fxSnapshotSyp: Double = 0.0
)

data class DebtItem(
    val id: String,
    val type: DebtType,
    val person: String,
    val total: Double,
    val remaining: Double,
    val currency: CurrencyCode,
    val date: String,
    val dueDate: String? = null,
    val disbursed: Boolean = false,
    val disbursementMethod: WalletMethod = WalletMethod.ELECTRONIC,
    val createdAt: String = ""
)

data class PlannedPurchaseItem(
    val id: String,
    val name: String,
    val amount: Double,
    val currency: CurrencyCode,
    val priority: PurchasePriority = PurchasePriority.NORMAL,
    val category: String = "أخرى"
)

data class SavingsGoalItem(
    val id: String,
    val name: String,
    val target: Double,
    val currency: CurrencyCode,
    val saved: Double = 0.0,
    val deadline: String? = null
)

data class CategoryBudgetItem(
    val category: String,
    val amount: Double,
    val currency: CurrencyCode
)

data class FxLogEntry(
    val date: String,
    val fxTry: Double,
    val fxSyp: Double
)

enum class ToneLevel { GOOD, WARN, ALERT }

data class BudgetAlert(
    val category: String,
    val budget: CategoryBudgetItem,
    val limitUsd: Double,
    val spentUsd: Double,
    val percent: Int,
    val isOver: Boolean,
    val isWarning: Boolean
)

data class InsightItem(
    val icon: String,
    val text: String
)

data class FinanceMetrics(
    val dayOfMonth: Int,
    val totalDaysInMonth: Int,
    val daysLeft: Int,
    val spentUsd: Double,
    val incomeUsd: Double,
    val burnRate14Usd: Double,
    val liquidUsd: Double,
    val stashUsd: Double,
    val receivableUsd: Double,
    val payableUsd: Double,
    val reserveUsd: Double,
    val safeDailyUsd: Double,
    val rawSafeDailyUsd: Double,
    val categoryTotalsUsd: Map<String, Double>,
    val projectedMonthSpendUsd: Double,
    val runwayDays: Int?
)

data class CoachSummary(
    val status: String,
    val tone: ToneLevel,
    val message: String,
    val last7DaysUsd: Double,
    val todaySpendUsd: Double,
    val tips: List<String>
)

data class FxExposureReport(
    val currency: CurrencyCode,
    val summaryText: String,
    val adviceText: String? = null
)

data class CurrencyShare(
    val currency: CurrencyCode,
    val percent: Double,
    val usdValue: Double
)

data class FxProtectionAlert(
    val currency: CurrencyCode,
    val sharePercent: Int,
    val driftPercent: Double,
    val estimatedLossUsd: Double,
    val suggestedConvertAmount: Double,
    val message: String
)

data class DebtRepaymentStats(
    val settledCount: Int,
    val averageSettlementDays: Int?,
    val frequentPeople: List<String>
)

data class PurchaseAdvice(
    val level: ToneLevel,
    val percent: Double,
    val message: String
)

data class FrequentTemplate(
    val label: String,
    val count: Int,
    val lastTransaction: TransactionItem,
    val predictedMethod: WalletMethod? = null
)

data class RecurringPattern(
    val label: String,
    val category: String,
    val count: Int,
    val averageIntervalDays: Int?,
    val daysSinceLast: Int,
    val isDueSoon: Boolean,
    val lastAmount: Double,
    val lastCurrency: CurrencyCode,
    val averageUsd: Double,
    val preferredMethod: WalletMethod
)

data class BudgetSuggestion(
    val category: String,
    val currentSpentUsd: Double,
    val suggestedAmount: Double,
    val currency: CurrencyCode,
    val txCount: Int
)

data class QuickParsedEntry(
    val amount: Double,
    val currency: CurrencyCode,
    val category: String,
    val note: String,
    val isIncome: Boolean,
    val date: String,
    val forcedMethod: WalletMethod?
)

data class PurchaseActionPayload(
    val name: String,
    val amount: Double,
    val currency: CurrencyCode,
    val category: String,
    val priority: PurchasePriority
)

data class AssistantReply(
    val level: ToneLevel,
    val title: String,
    val lines: List<String> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val actionPayload: PurchaseActionPayload? = null
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val userText: String = "",
    val isLoading: Boolean = false,
    val isStreaming: Boolean = false,
    val aiText: String? = null,
    val aiError: String? = null,
    val localReply: AssistantReply? = null
)

data class CategoryMonthComparison(
    val category: String,
    val currentMonthUsd: Double,
    val previousMonthUsd: Double,
    val deltaUsd: Double,
    val deltaPercent: Int?
)

data class CurrencyMonthComparison(
    val currency: CurrencyCode,
    val currentAmount: Double,
    val previousAmount: Double,
    val currentUsd: Double,
    val previousUsd: Double,
    val deltaUsd: Double,
    val deltaPercent: Int?
)

data class MonthlyComparisonReport(
    val currentMonthKey: String,
    val previousMonthKey: String,
    val currentMonthLabel: String,
    val previousMonthLabel: String,
    val currentSpentUsd: Double,
    val previousSpentUsd: Double,
    val spentDeltaUsd: Double,
    val spentDeltaPercent: Int?,
    val currentIncomeUsd: Double,
    val previousIncomeUsd: Double,
    val currentTxCount: Int,
    val previousTxCount: Int,
    val categoryComparisons: List<CategoryMonthComparison>,
    val currencyComparisons: List<CurrencyMonthComparison>
)

enum class AnomalyKind(val arabicLabel: String) {
    OUTLIER_CATEGORY("مصروف أعلى من المعتاد"),
    DAILY_SPIKE("ارتفاع مفاجئ في الصرف اليومي"),
    POSSIBLE_DUPLICATE("عملية قد تكون مكررة")
}

data class SpendingAnomaly(
    val kind: AnomalyKind,
    val tone: ToneLevel,
    val title: String,
    val detail: String,
    val date: String,
    val amountUsd: Double,
    val category: String? = null,
    val transactionId: String? = null
)

data class HealthFactor(
    val label: String,
    val score: Int,
    val maxScore: Int,
    val note: String
)

data class FinancialHealthScore(
    val score: Int,
    val grade: String,
    val tone: ToneLevel,
    val summary: String,
    val topRecommendation: String,
    val factors: List<HealthFactor>
)

data class FinanceState(
    val settings: FinanceSettings = FinanceSettings(),
    val wallets: Map<CurrencyCode, WalletBalance> = CurrencyCode.entries.associateWith { WalletBalance(it) },
    val transactions: List<TransactionItem> = emptyList(),
    val debts: List<DebtItem> = emptyList(),
    val plannedPurchases: List<PlannedPurchaseItem> = emptyList(),
    val goals: List<SavingsGoalItem> = emptyList(),
    val budgets: Map<String, CategoryBudgetItem> = emptyMap(),
    val fxLog: List<FxLogEntry> = emptyList()
)
