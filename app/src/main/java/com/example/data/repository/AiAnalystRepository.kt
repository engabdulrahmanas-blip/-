package com.example.data.repository

import android.util.Log
import com.example.data.local.ExpenseEntity
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.ChatMessage
import com.example.domain.model.FinanceState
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
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "AiAnalystRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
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
    "deadline exceeded"
)

sealed interface AiStreamEvent {
    data class Streaming(val text: String) : AiStreamEvent
    data class Success(val text: String) : AiStreamEvent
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

class AiAnalystRepository {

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

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun formatFriendlyError(e: Exception, defaultMsg: String): String {
        val raw = buildString {
            val main = e.localizedMessage?.trim().orEmpty()
            val cause = e.cause?.localizedMessage?.trim().orEmpty()
            if (main.isNotEmpty()) append(main)
            if (cause.isNotEmpty() && !main.contains(cause, ignoreCase = true)) {
                if (isNotEmpty()) append(" | ")
                append(cause)
            }
        }
        val lower = raw.lowercase()
        val shortDetail = raw.take(220)
        val appCheckMode = com.example.firebase.activeAppCheckMode

        if (lower.contains("default firebaseapp is not initialized")) {
            return "إعدادات Firebase (ملف google-services.json) غير مدمجة في هذه النسخة. أضف GOOGLE_SERVICES_JSON في أسرار GitHub ثم أعد بناء التطبيق."
        }
        if (lower.contains("location is not supported") ||
            lower.contains("not available in your country") ||
            lower.contains("region") && lower.contains("not supported")
        ) {
            return "خدمة الذكاء الاصطناعي غير متاحة في منطقتك الجغرافية حالياً. جرّب تشغيل VPN على دولة مدعومة (مثل أوروبا أو أمريكا) ثم أعد المحاولة."
        }
        if (lower.contains("app check") || lower.contains("recaptcha") || lower.contains("attestation")) {
            return "تعذر التحقق الأمني (App Check) [الوضع الحالي: $appCheckMode]. يمكنك إدخال رمز App Check Debug Token مباشرة من الإعدادات -> المحلل الاقتصادي.\nالتفاصيل: $shortDetail"
        }
        if (lower.contains("403") || lower.contains("permission_denied") || lower.contains("forbidden")) {
            return "تم رفض الاتصال بالمحلل الذكي (403) [وضع التحقق: $appCheckMode]. قد يكون السبب الحظر الجغرافي (جرّب VPN) أو حاجة نسخة Debug لإدخال رمز App Check من الإعدادات.\nالتفاصيل: $shortDetail"
        }
        return raw.ifBlank { defaultMsg }
    }

    private fun buildCombinedDatabaseContextJson(
        state: FinanceState,
        storedExpenses: List<ExpenseEntity>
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

    suspend fun generateStructuredExpenseAdvice(
        state: FinanceState,
        storedExpenses: List<ExpenseEntity>
    ): Result<AiExpenseAdvice> = withContext(Dispatchers.IO) {
        if (!isFirebaseInitialized()) {
            Log.e(TAG, "FirebaseApp is not initialized (missing google-services.json in APK).")
            return@withContext Result.failure(
                IllegalStateException(
                    "إعدادات Firebase (ملف google-services.json) غير مدمجة في هذه النسخة. أضف GOOGLE_SERVICES_JSON في أسرار GitHub ثم أعد بناء التطبيق."
                )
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
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (rawJson.isBlank()) {
                throw IllegalStateException("أعاد النموذج رداً فارغاً.")
            }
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
            Result.success(
                AiExpenseAdvice(
                    summary = obj.optString("summary").ifBlank { "تم تحليل سجل المصاريف بنجاح." },
                    statusLabel = obj.optString("statusLabel").ifBlank { "تحليل ذكي" },
                    topLeakCategory = obj.optString("topLeakCategory").ifBlank { "غير محدد" },
                    tips = tips,
                    budgetRecommendation = obj.optString("budgetRecommendation").ifBlank { "" }
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Structured AI expense advice timed out after fallback", e)
            Result.failure(IllegalStateException("انتهت مهلة تحليل المصاريف. حاول مجدداً."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Structured AI expense advice failed", e)
            Result.failure(IllegalStateException(formatFriendlyError(e, "تعذر الحصول على نصائح Gemini الآن.")))
        }
    }

    fun streamAnalysis(
        query: String,
        history: List<ChatMessage>,
        state: FinanceState,
        storedExpenses: List<ExpenseEntity>,
        localHint: String
    ): Flow<AiStreamEvent> = flow {
        if (!isFirebaseInitialized()) {
            Log.e(TAG, "FirebaseApp is not initialized (missing google-services.json in APK).")
            emit(
                AiStreamEvent.Error(
                    "إعدادات Firebase (ملف google-services.json) غير مدمجة في هذه النسخة. أضف GOOGLE_SERVICES_JSON في أسرار GitHub ثم أعد بناء التطبيق."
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
            val fullText = runWithFallback(
                primary = primaryChatModel,
                fallback = fallbackChatModel
            ) { model ->
                val accumulated = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    val chunkText = chunk.text.orEmpty()
                    if (chunkText.isNotEmpty()) {
                        accumulated.append(chunkText)
                        emit(AiStreamEvent.Streaming(accumulated.toString()))
                    }
                }
                accumulated.toString().trim()
            }
            if (fullText.isNotBlank()) {
                emit(AiStreamEvent.Success(fullText))
            } else {
                emit(AiStreamEvent.Error("أعاد النموذج رداً فارغاً."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI stream timed out after fallback", e)
            emit(AiStreamEvent.Error("انتهت مهلة الاتصال بالمحلل الذكي. حاول مجدداً."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI analysis failed", e)
            emit(AiStreamEvent.Error(formatFriendlyError(e, "تعذر الاتصال بالمحلل الذكي.")))
        }
    }.flowOn(Dispatchers.IO)
}
