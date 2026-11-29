package com.example.data.repository

import android.util.Log
import com.example.data.local.ExpenseEntity
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.ChatMessage
import com.example.domain.model.FinanceState
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "AiAnalystRepo"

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

    private val chatConfig = generationConfig {
        temperature = 0.4f
        maxOutputTokens = 950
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

    private val adviceConfig = generationConfig {
        temperature = 0.3f
        responseMimeType = "application/json"
        responseSchema = adviceSchema
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = chatConfig,
            systemInstruction = systemPrompt
        )
    }

    private val fastFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = chatConfig,
            systemInstruction = systemPrompt
        )
    }

    private val structuredAdviceModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = adviceConfig,
            systemInstruction = systemPrompt
        )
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
        val dbJson = buildCombinedDatabaseContextJson(state, storedExpenses)
        val prompt = content("user") {
            text(
                "حلّل بيانات المصاريف والميزانيات المخزنة في قاعدة البيانات التالية وقدم نصائح مالية عملية:\n$dbJson"
            )
        }
        try {
            val response = withTimeout(60_000L) {
                structuredAdviceModel.generateContent(prompt)
            }
            val rawJson = response.text ?: throw IllegalStateException("أعاد النموذج رداً فارغاً.")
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
            Log.e(TAG, "Structured AI expense advice timed out", e)
            Result.failure(IllegalStateException("انتهت مهلة تحليل المصاريف بعد 60 ثانية. حاول مجدداً."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Structured AI expense advice failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "تعذر الحصول على نصائح Gemini الآن."))
        }
    }

    fun streamAnalysis(
        query: String,
        history: List<ChatMessage>,
        state: FinanceState,
        storedExpenses: List<ExpenseEntity>,
        localHint: String
    ): Flow<AiStreamEvent> = flow {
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

        val accumulated = StringBuilder()
        try {
            withTimeout(45_000L) {
                primaryModel.generateContentStream(promptContent).collect { chunk ->
                    val chunkText = chunk.text.orEmpty()
                    if (chunkText.isNotEmpty()) {
                        accumulated.append(chunkText)
                        emit(AiStreamEvent.Streaming(accumulated.toString()))
                    }
                }
            }
            val finalResult = accumulated.toString().trim()
            if (finalResult.isNotBlank()) {
                emit(AiStreamEvent.Success(finalResult))
            } else {
                emit(AiStreamEvent.Error("أعاد النموذج رداً فارغاً."))
            }
        } catch (e: TimeoutCancellationException) {
            val partial = accumulated.toString().trim()
            if (partial.isNotBlank()) {
                Log.w(TAG, "Primary stream timed out after partial output; keeping partial response.")
                emit(AiStreamEvent.Success(partial))
                return@flow
            }
            Log.w(TAG, "Primary model timed out before first token; trying fast fallback model.", e)
            try {
                val fallbackResp = withTimeout(30_000L) {
                    fastFallbackModel.generateContent(promptContent)
                }
                val fallbackText = fallbackResp.text?.trim().orEmpty()
                if (fallbackText.isNotBlank()) {
                    emit(AiStreamEvent.Success(fallbackText))
                } else {
                    emit(AiStreamEvent.Error("انتهت مهلة الاتصال بالمحلل الذكي."))
                }
            } catch (e2: TimeoutCancellationException) {
                Log.e(TAG, "Fallback AI analysis also timed out", e2)
                emit(AiStreamEvent.Error("انتهت مهلة الاتصال بالمحلل الذكي."))
            } catch (e2: CancellationException) {
                throw e2
            } catch (e2: Exception) {
                Log.e(TAG, "Fallback Firebase AI analysis failed", e2)
                emit(AiStreamEvent.Error(e2.localizedMessage ?: "تعذر الاتصال بالمحلل الذكي."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI analysis failed", e)
            emit(AiStreamEvent.Error(e.localizedMessage ?: "تعذر الاتصال بالمحلل الذكي."))
        }
    }.flowOn(Dispatchers.IO)
}
