package com.example.data.repository

import android.util.Log
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.ChatMessage
import com.example.domain.model.FinanceState
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withTimeout

private const val TAG = "AiAnalystRepo"

sealed interface AiStreamEvent {
    data class Streaming(val text: String) : AiStreamEvent
    data class Success(val text: String) : AiStreamEvent
    data class Error(val message: String) : AiStreamEvent
}

class AiAnalystRepository {

    private val systemPrompt = content {
        text(
            "أنت محلل اقتصادي ومالي شخصي مدمج في تطبيق «ميزانيتي». " +
                "تتحدث العربية بلهجة بسيطة وواضحة ومهنية وبإيجاز مرتب (نقاط قصيرة واضحة). " +
                "تجيب عن أي سؤال اقتصادي أو مالي اعتماداً على أرقام المستخدم الحقيقية المرفقة. " +
                "لا تخترع أسعار صرف أو أرقاماً غير موجودة في البيانات."
        )
    }

    private val config = generationConfig {
        temperature = 0.4f
        maxOutputTokens = 900
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = config,
            systemInstruction = systemPrompt
        )
    }

    private val fastFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = config,
            systemInstruction = systemPrompt
        )
    }

    fun streamAnalysis(
        query: String,
        history: List<ChatMessage>,
        state: FinanceState,
        localHint: String
    ): Flow<AiStreamEvent> = flow {
        val snapshot = FinanceEngine.buildAiSnapshotJson(state)
        val recentHistory = history
            .filter { !it.isLoading && !it.isStreaming }
            .takeLast(4)

        val promptText = buildString {
            appendLine("بيانات المستخدم الحالية (JSON):")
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
            withTimeout(30_000L) {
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
                val fallbackResp = withTimeout(20_000L) {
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
