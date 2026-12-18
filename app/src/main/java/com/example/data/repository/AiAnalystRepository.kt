package com.example.data.repository

import android.content.Context
import android.util.Log
import android.util.LruCache
import com.example.data.local.AiCacheEntity
import com.example.data.local.ExpenseSummaryTuple
import com.example.data.local.FinanceDao
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.ChatMessage
import com.example.domain.model.FinanceState
import com.example.ops.ErrorMonitor
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

private const val TAG = "AiAnalystRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val AI_CACHE_TTL_MS = 6L * 60L * 60L * 1000L // 6 hours
private const val CIRCUIT_OPEN_COOLDOWN_MS = 120_000L
private const val CIRCUIT_FAILURE_THRESHOLD = 3
private const val MAX_RETRIES = 2
private const val DEFAULT_DAILY_AI_CAP = 40

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|500|502|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
    "internal error"
)
private val STREAM_OR_NETWORK_ERROR_PHRASES = listOf(
    "expected end of",
    "had 'eof'",
    "unexpected eof",
    "end of input",
    "json input",
    "something unexpected happened",
    "connection reset",
    "connection abort",
    "broken pipe",
    "socket",
    "eofexception",
    "stream was reset",
    "unable to resolve host",
    "failed to connect",
    "network is unreachable"
)

sealed interface AiStreamEvent {
    data class Streaming(val text: String) : AiStreamEvent
    data class Success(val text: String, val fromCache: Boolean = false) : AiStreamEvent
    data class Error(val message: String) : AiStreamEvent
}

data class AiExpenseAdvice(
    val summary: String,
    val statusLabel: String,
    val topLeakCategory: String,
    val tips: List<String>,
    val budgetRecommendation: String
)

sealed interface AiAdviceUiState {
    data object Idle : AiAdviceUiState
    data object Loading : AiAdviceUiState
    data class Success(val advice: AiExpenseAdvice) : AiAdviceUiState
    data class Error(val message: String) : AiAdviceUiState
}

enum class CircuitBreakerState(val arabicLabel: String) {
    CLOSED("مستقر (يعمل)"),
    OPEN("مفتوح (وضع الحماية المحلي)"),
    HALF_OPEN("اختبار إعادة الاتصال")
}

data class AiOpsStatus(
    val circuitState: CircuitBreakerState,
    val consecutiveFailures: Int,
    val dailyRequestsUsed: Int,
    val dailyRequestCap: Int,
    val cacheHits: Int,
    val cacheMisses: Int,
    val memoryCacheSize: Int
)

class AiAnalystRepository(
    private val context: Context? = null,
    private val dao: FinanceDao? = null
) {
    // L1 in-memory LRU cache (zero DB/network overhead on repeat questions)
    private val memoryCache = object : LruCache<String, CachedEntry>(48) {}
    private val cacheHits = AtomicInteger(0)
    private val cacheMisses = AtomicInteger(0)

    // Circuit Breaker state
    private val consecutiveFailures = AtomicInteger(0)
    private val circuitOpenedAtMs = AtomicLong(0L)

    // In-memory fallback daily quota counter (synced to SharedPreferences when Context exists)
    private val inMemQuotaDate = AtomicLong(0L)
    private val inMemQuotaCount = AtomicInteger(0)

    private data class CachedEntry(
        val responseText: String,
        val expiresAtMs: Long
    )

    private val systemPrompt = content {
        text(
            "أنت محلل اقتصادي ومالي شخصي مدمج في تطبيق «ميزانيتي». " +
                "تتحدث العربية بلهجة بسيطة وواضحة ومهنية وبإيجاز مرتب (نقاط قصيرة واضحة). " +
                "تجيب عن أي سؤال اقتصادي أو مالي اعتماداً على بيانات المستخدم الحقيقية وسجل المصاريف المخزن في قاعدة البيانات. " +
                "لا تخترع أسعار صرف أو أرقاماً غير موجودة في البيانات، وقدم نصائح عملية قابلة للتطبيق."
        )
    }

    private fun chatGenerationConfig(level: ThinkingLevel) = generationConfig {
        temperature = 0.4f
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val adviceSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "ملخص موجز وواضح لوضع المصاريف والسيولة الحالي بالعربية"),
            "statusLabel" to Schema.string(description = "تقييم قصير من كلمتين مثل: وضع مستقر، يحتاج ضبط، مصروف مرتفع"),
            "topLeakCategory" to Schema.string(description = "أكثر فئة أو بند يستنزف المصروف حسب قاعدة البيانات"),
            "tips" to Schema.array(
                items = Schema.string(),
                description = "من 3 إلى 4 نصائح عملية ومحددة بالأرقام لتقليل المصاريف أو تحسين الادخار"
            ),
            "budgetRecommendation" to Schema.string(description = "توصية واضحة بشأن الميزانية الشهرية أو سقف الإنفاق اليومي")
        )
    )

    private fun adviceGenerationConfig(level: ThinkingLevel) = generationConfig {
        temperature = 0.3f
        responseMimeType = "application/json"
        responseSchema = adviceSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = chatGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = chatGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val primaryAdviceModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = adviceGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackAdviceModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = adviceGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isFirebaseInitialized(): Boolean = try {
        FirebaseApp.getInstance()
        true
    } catch (_: IllegalStateException) {
        false
    }

    // --- Circuit Breaker Helpers ---
    fun getCircuitState(nowMs: Long = System.currentTimeMillis()): CircuitBreakerState {
        val fails = consecutiveFailures.get()
        if (fails < CIRCUIT_FAILURE_THRESHOLD) return CircuitBreakerState.CLOSED
        val openedAt = circuitOpenedAtMs.get()
        return if (nowMs - openedAt >= CIRCUIT_OPEN_COOLDOWN_MS) {
            CircuitBreakerState.HALF_OPEN
        } else {
            CircuitBreakerState.OPEN
        }
    }

    fun resetCircuitBreaker() {
        consecutiveFailures.set(0)
        circuitOpenedAtMs.set(0L)
    }

    private fun recordAiSuccess() {
        consecutiveFailures.set(0)
        circuitOpenedAtMs.set(0L)
    }

    private fun recordAiFailure() {
        val count = consecutiveFailures.incrementAndGet()
        if (count >= CIRCUIT_FAILURE_THRESHOLD) {
            circuitOpenedAtMs.set(System.currentTimeMillis())
        }
    }

    // --- Daily AI Quota / Billing Guardrail ---
    private fun todayOrdinal(): Long = System.currentTimeMillis() / 86_400_000L

    fun getDailyQuotaUsage(): Pair<Int, Int> {
        val ctx = context
        val today = FinanceEngine.todayStr()
        if (ctx != null) {
            val prefs = ctx.getSharedPreferences("meezani_ai_quota", Context.MODE_PRIVATE)
            val savedDate = prefs.getString("quota_date", "")
            val used = if (savedDate == today) prefs.getInt("quota_count", 0) else 0
            val cap = prefs.getInt("quota_cap", DEFAULT_DAILY_AI_CAP).coerceIn(5, 500)
            return used to cap
        }
        val ord = todayOrdinal()
        val used = if (inMemQuotaDate.get() == ord) inMemQuotaCount.get() else 0
        return used to DEFAULT_DAILY_AI_CAP
    }

    fun setDailyQuotaCap(cap: Int) {
        val ctx = context ?: return
        ctx.getSharedPreferences("meezani_ai_quota", Context.MODE_PRIVATE)
            .edit()
            .putInt("quota_cap", cap.coerceIn(5, 500))
            .apply()
    }

    private fun tryConsumeQuota(): Boolean {
        val (used, cap) = getDailyQuotaUsage()
        if (used >= cap) return false
        val ctx = context
        val today = FinanceEngine.todayStr()
        if (ctx != null) {
            ctx.getSharedPreferences("meezani_ai_quota", Context.MODE_PRIVATE)
                .edit()
                .putString("quota_date", today)
                .putInt("quota_count", used + 1)
                .apply()
        } else {
            val ord = todayOrdinal()
            if (inMemQuotaDate.getAndSet(ord) != ord) {
                inMemQuotaCount.set(1)
            } else {
                inMemQuotaCount.incrementAndGet()
            }
        }
        return true
    }

    fun getAiOpsStatus(): AiOpsStatus {
        val (used, cap) = getDailyQuotaUsage()
        return AiOpsStatus(
            circuitState = getCircuitState(),
            consecutiveFailures = consecutiveFailures.get(),
            dailyRequestsUsed = used,
            dailyRequestCap = cap,
            cacheHits = cacheHits.get(),
            cacheMisses = cacheMisses.get(),
            memoryCacheSize = memoryCache.size()
        )
    }

    // --- L1 (LRU) + L2 (Room) Cache Helpers ---
    private fun computeCacheKey(
        kind: String,
        normalizedQuery: String,
        state: FinanceState,
        storedExpenses: List<ExpenseSummaryTuple>
    ): String {
        val walletSig = state.wallets.entries
            .sortedBy { it.key.name }
            .joinToString("|") { (c, w) -> "${c.name}:${w.cash},${w.electronic},${w.stash}" }
        val latestTx = state.transactions.lastOrNull()?.createdAt.orEmpty()
        val expSig = "${storedExpenses.size}:${storedExpenses.firstOrNull()?.date.orEmpty()}:${storedExpenses.firstOrNull()?.amount ?: 0.0}"
        val rawKey = "$kind|$normalizedQuery|tx=${state.transactions.size}|latest=$latestTx|$walletSig|fx=${state.settings.fxTry}/${state.settings.fxSyp}|$expSig"
        val digest = MessageDigest.getInstance("SHA-256").digest(rawKey.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private suspend fun lookupCachedResponse(key: String, nowMs: Long = System.currentTimeMillis()): String? {
        memoryCache.get(key)?.let { entry ->
            if (entry.expiresAtMs > nowMs) {
                cacheHits.incrementAndGet()
                return entry.responseText
            }
            memoryCache.remove(key)
        }
        val dbHit = dao?.let { runCatching { it.getAiCacheEntry(key) }.getOrNull() }
        if (dbHit != null && dbHit.expiresAtMs > nowMs) {
            memoryCache.put(key, CachedEntry(dbHit.responseText, dbHit.expiresAtMs))
            cacheHits.incrementAndGet()
            return dbHit.responseText
        }
        cacheMisses.incrementAndGet()
        return null
    }

    private suspend fun storeCachedResponse(key: String, text: String, nowMs: Long = System.currentTimeMillis()) {
        if (text.isBlank()) return
        val expiresAt = nowMs + AI_CACHE_TTL_MS
        memoryCache.put(key, CachedEntry(text, expiresAt))
        dao?.let {
            runCatching {
                it.upsertAiCache(
                    AiCacheEntity(
                        cacheKey = key,
                        responseText = text,
                        createdAtMs = nowMs,
                        expiresAtMs = expiresAt
                    )
                )
            }
        }
    }

    // --- Error Classification & Exponential Backoff Retry ---
    private fun collectErrorText(e: Throwable): String = buildString {
        var cur: Throwable? = e
        var depth = 0
        while (cur != null && depth < 4) {
            val msg = cur.localizedMessage?.trim().orEmpty()
            if (msg.isNotEmpty() && !this.contains(msg, ignoreCase = true)) {
                if (isNotEmpty()) append(" | ")
                append(msg)
            }
            cur = cur.cause
            depth++
        }
    }

    private fun isStreamOrNetworkDrop(e: Throwable): Boolean {
        if (e is java.io.IOException || e.cause is java.io.IOException) return true
        val lower = collectErrorText(e).lowercase()
        if ("app check" in lower || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(lower)) {
            return false
        }
        return STREAM_OR_NETWORK_ERROR_PHRASES.any { phrase -> phrase in lower }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException || e is TimeoutCancellationException) {
            return true
        }
        val message = collectErrorText(e).lowercase()
        if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
            return false
        }
        if (isStreamOrNetworkDrop(e)) {
            return true
        }
        if (e is ServerException) {
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
            TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }

    private suspend fun <T> executeWithRetry(
        timeoutMs: Long,
        maxAttempts: Int = MAX_RETRIES + 1,
        call: suspend () -> T
    ): T {
        var attempt = 0
        var lastError: Exception? = null
        while (attempt < maxAttempts) {
            try {
                return withTimeout(timeoutMs) { call() }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                currentCoroutineContext().ensureActive()
                lastError = e
            } catch (e: Exception) {
                lastError = e
                if (!isTransientAiFailure(e)) throw e
            }
            attempt++
            if (attempt < maxAttempts) {
                val backoffMs = (600L * (1 shl (attempt - 1))) + Random.nextLong(80L, 260L)
                Log.w(TAG, "Transient AI error on attempt $attempt; retrying in ${backoffMs}ms")
                delay(backoffMs)
            }
        }
        throw lastError ?: IllegalStateException("فشل تنفيذ طلب الذكاء الاصطناعي")
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return executeWithRetry(timeoutMs = PRIMARY_TIMEOUT_MS, maxAttempts = 2) { block(primary) }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after retries; falling back", e)
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return executeWithRetry(timeoutMs = FALLBACK_TIMEOUT_MS, maxAttempts = 2) { block(fallback) }
    }

    private fun formatFriendlyError(e: Exception, defaultMsg: String): String {
        val raw = collectErrorText(e)
        val lower = raw.lowercase()
        val shortDetail = raw.take(220)
        val appCheckMode = com.example.firebase.activeAppCheckMode

        if (lower.contains("default firebaseapp is not initialized")) {
            return "إعدادات Firebase (ملف google-services.json) غير مدمجة في هذه النسخة. أضف GOOGLE_SERVICES_JSON في أسرار GitHub ثم أعد بناء التطبيق."
        }
        if (lower.contains("location is not supported") ||
            lower.contains("not available in your country") ||
            (lower.contains("region") && lower.contains("not supported"))
        ) {
            return "خدمة الذكاء الاصطناعي غير متاحة في منطقتك الجغرافية حالياً. جرّب تشغيل VPN على دولة مدعومة (مثل أوروبا أو أمريكا) ثم أعد المحاولة."
        }
        if (lower.contains("app check") || lower.contains("recaptcha") || lower.contains("attestation")) {
            return "تعذر التحقق الأمني (App Check) [الوضع الحالي: $appCheckMode]. يمكنك إدخال رمز App Check Debug Token مباشرة من الإعدادات -> المحلل الاقتصادي.\nالتفاصيل: $shortDetail"
        }
        if (lower.contains("403") || lower.contains("permission_denied") || lower.contains("forbidden")) {
            return "تم رفض الاتصال بالمحلل الذكي (403) [وضع التحقق: $appCheckMode]. قد يكون السبب الحظر الجغرافي (جرّب VPN) أو حاجة نسخة Debug لإدخال رمز App Check من الإعدادات.\nالتفاصيل: $shortDetail"
        }
        if (isStreamOrNetworkDrop(e)) {
            return "انقطع الاتصال مؤقتاً أثناء استقبال الرد من المحلل الذكي (بسبب تقطّع الشبكة أو الـ VPN). تم عرض التحليل المحلي بديلاً."
        }
        return raw.ifBlank { defaultMsg }
    }

    private fun buildCombinedDatabaseContextJson(
        state: FinanceState,
        storedExpenses: List<ExpenseSummaryTuple>
    ): String {
        val baseSnapshot = JSONObject(FinanceEngine.buildAiSnapshotJson(state))
        val expensesArray = JSONArray()
        storedExpenses.take(60).forEach { exp ->
            expensesArray.put(
                JSONObject().apply {
                    put("date", exp.date)
                    put("amount", exp.amount)
                    put("currency", exp.currency)
                    put("category", exp.category)
                    put("method", exp.method)
                    if (exp.description.isNotBlank()) {
                        put("description", exp.description)
                    }
                }
            )
        }
        baseSnapshot.put("عدد_المصاريف_المخزنة", storedExpenses.size)
        baseSnapshot.put("سجل_المصاريف_من_قاعدة_البيانات", expensesArray)
        return baseSnapshot.toString()
    }

    private fun parseAdviceJson(rawJson: String): AiExpenseAdvice {
        val obj = JSONObject(rawJson)
        val tipsArr = obj.optJSONArray("tips")
        val tips = buildList {
            if (tipsArr != null) {
                for (i in 0 until tipsArr.length()) {
                    val t = tipsArr.optString(i).trim()
                    if (t.isNotEmpty()) add(t)
                }
            }
        }
        return AiExpenseAdvice(
            summary = obj.optString("summary").ifBlank { "تم تحليل سجل المصاريف بنجاح." },
            statusLabel = obj.optString("statusLabel").ifBlank { "تحليل ذكي" },
            topLeakCategory = obj.optString("topLeakCategory").ifBlank { "غير محدد" },
            tips = tips,
            budgetRecommendation = obj.optString("budgetRecommendation").ifBlank { "" }
        )
    }

    suspend fun generateStructuredExpenseAdvice(
        state: FinanceState,
        storedExpenses: List<ExpenseSummaryTuple>
    ): Result<AiExpenseAdvice> = withContext(Dispatchers.IO) {
        val cacheKey = computeCacheKey("ADVICE", "structured_expense_advice", state, storedExpenses)
        lookupCachedResponse(cacheKey)?.let { cachedJson ->
            runCatching { parseAdviceJson(cachedJson) }.getOrNull()?.let { parsed ->
                return@withContext Result.success(parsed)
            }
        }

        if (!isFirebaseInitialized()) {
            return@withContext Result.failure(
                IllegalStateException(
                    "إعدادات Firebase (ملف google-services.json) غير مدمجة في هذه النسخة. أضف GOOGLE_SERVICES_JSON في أسرار GitHub ثم أعد بناء التطبيق."
                )
            )
        }

        if (getCircuitState() == CircuitBreakerState.OPEN) {
            return@withContext Result.failure(
                IllegalStateException("تم تفعيل وضع الحماية مؤقتاً لتكرار فشل الخدمة السحابية؛ يواصل التطبيق العمل بالمحلل المحلي.")
            )
        }

        if (!tryConsumeQuota()) {
            val (_, cap) = getDailyQuotaUsage()
            return@withContext Result.failure(
                IllegalStateException("تم الوصول إلى الحد اليومي للإنفاق ($cap طلباً/يومياً) لحماية الميزانية. التحليل المحلي متاح دائماً.")
            )
        }

        val dbJson = buildCombinedDatabaseContextJson(state, storedExpenses)
        val prompt = content("user") {
            text(
                "حلّل بيانات المصاريف والميزانيات المخزنة في قاعدة البيانات التالية وقدم نصائح مالية عملية:\n$dbJson"
            )
        }
        try {
            val rawJson = runWithFallback(
                primary = primaryAdviceModel,
                fallback = fallbackAdviceModel
            ) { model ->
                model.generateContent(prompt).text.orEmpty()
            }
            if (rawJson.isBlank()) {
                throw IllegalStateException("أعاد النموذج رداً فارغاً.")
            }
            val parsed = parseAdviceJson(rawJson)
            recordAiSuccess()
            storeCachedResponse(cacheKey, rawJson)
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            recordAiFailure()
            ErrorMonitor.captureException(TAG, e, "Structured advice timeout")
            Result.failure(IllegalStateException("انتهت مهلة تحليل المصاريف. حاول مجدداً."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            recordAiFailure()
            ErrorMonitor.captureException(TAG, e, "Structured advice error")
            Result.failure(IllegalStateException(formatFriendlyError(e, "تعذر الحصول على نصائح Gemini الآن.")))
        }
    }

    fun streamAnalysis(
        query: String,
        history: List<ChatMessage>,
        state: FinanceState,
        storedExpenses: List<ExpenseSummaryTuple>,
        localHint: String
    ): Flow<AiStreamEvent> = flow {
        val normQuery = FinanceEngine.normalizeArabic(query).trim().replace(Regex("\\s+"), " ")
        val cacheKey = computeCacheKey("CHAT", normQuery, state, storedExpenses)
        lookupCachedResponse(cacheKey)?.let { cachedReply ->
            emit(AiStreamEvent.Success(cachedReply, fromCache = true))
            return@flow
        }

        if (!isFirebaseInitialized()) {
            emit(
                AiStreamEvent.Error(
                    "إعدادات Firebase (ملف google-services.json) غير مدمجة في هذه النسخة. أضف GOOGLE_SERVICES_JSON في أسرار GitHub ثم أعد بناء التطبيق."
                )
            )
            return@flow
        }

        if (getCircuitState() == CircuitBreakerState.OPEN) {
            emit(
                AiStreamEvent.Error(
                    "الخدمة السحابية متوقفة مؤقتاً (وضع الحماية التلقائي) — تم الاعتماد على المحلل المحلي لضمان استمرار التطبيق."
                )
            )
            return@flow
        }

        if (!tryConsumeQuota()) {
            val (_, cap) = getDailyQuotaUsage()
            emit(
                AiStreamEvent.Error(
                    "تم بلوغ الحد اليومي لطلبات الذكاء الاصطناعي ($cap طلباً) لمنع الفواتير الزائدة. يواصل المحلل المحلي الإجابة فوراً."
                )
            )
            return@flow
        }

        val snapshot = buildCombinedDatabaseContextJson(state, storedExpenses)
        val recentHistory = history
            .filter { !it.isLoading && !it.isStreaming }
            .takeLast(4)

        val promptText = buildString {
            appendLine("بيانات المستخدم والمصاريف المخزنة في قاعدة البيانات (JSON):")
            appendLine(snapshot)
            if (localHint.isNotBlank()) {
                appendLine()
                appendLine("[حساب محلي أولي: $localHint]")
            }
            if (recentHistory.isNotEmpty()) {
                appendLine()
                appendLine("سياق المحادثة السابقة:")
                recentHistory.forEach { msg ->
                    if (msg.isUser) {
                        appendLine("المستخدم: ${msg.userText}")
                    } else {
                        val replyText = msg.aiText ?: msg.localReply?.let {
                            listOf(it.title).plus(it.lines).joinToString(" | ")
                        }.orEmpty()
                        if (replyText.isNotBlank()) {
                            appendLine("المساعد: ${replyText.take(300)}")
                        }
                    }
                }
            }
            appendLine()
            append("سؤال المستخدم الحالي: $query")
        }

        val promptContent = content("user") {
            text(promptText)
        }

        try {
            val fullText = try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    val accumulated = StringBuilder()
                    primaryChatModel.generateContentStream(promptContent).collect { chunk ->
                        val chunkText = chunk.text.orEmpty()
                        if (chunkText.isNotEmpty()) {
                            accumulated.append(chunkText)
                            emit(AiStreamEvent.Streaming(accumulated.toString()))
                        }
                    }
                    accumulated.toString().trim()
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary stream timed out; falling back with retry", e)
                executeWithRetry(timeoutMs = FALLBACK_TIMEOUT_MS, maxAttempts = 2) {
                    fallbackChatModel.generateContent(promptContent).text.orEmpty().trim()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) {
                    throw e
                }
                Log.w(TAG, "Primary stream interrupted (${collectErrorText(e).take(120)}); retrying non-streaming", e)
                runWithFallback(
                    primary = primaryChatModel,
                    fallback = fallbackChatModel
                ) { model ->
                    model.generateContent(promptContent).text.orEmpty().trim()
                }
            }

            if (fullText.isNotBlank()) {
                recordAiSuccess()
                storeCachedResponse(cacheKey, fullText)
                emit(AiStreamEvent.Success(fullText, fromCache = false))
            } else {
                recordAiFailure()
                emit(AiStreamEvent.Error("أعاد النموذج رداً فارغاً."))
            }
        } catch (e: TimeoutCancellationException) {
            recordAiFailure()
            ErrorMonitor.captureException(TAG, e, "AI stream timeout after retries")
            emit(AiStreamEvent.Error("انتهت مهلة الاتصال بالمحلل الذكي. حاول مجدداً."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            recordAiFailure()
            ErrorMonitor.captureException(TAG, e, "AI stream error")
            emit(AiStreamEvent.Error(formatFriendlyError(e, "تعذر الاتصال بالمحلل الذكي.")))
        }
    }.flowOn(Dispatchers.IO)
}
