package com.example.shamcash

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Log
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyCode
import com.example.domain.model.FinanceState
import com.example.domain.model.TransactionItem
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val TAG = "ShamCashParser"
private const val MAX_RENDER_DIM = 1400

data class ShamCashTransferDraft(
    val id: String = FinanceEngine.uid(),
    val isExpense: Boolean = true,
    val amount: Double = 0.0,
    val currency: CurrencyCode = CurrencyCode.SYP,
    val date: String = FinanceEngine.todayStr(),
    val counterparty: String = "",
    val referenceNumber: String = "",
    val receiptNote: String = "",
    val suggestedCategory: String = "أخرى",
    val source: String = "إيصال شام كاش",
    val rawSummary: String = "",
    val capturedAtMs: Long = System.currentTimeMillis()
) {
    fun buildDefaultNote(): String {
        val parts = mutableListOf<String>()
        val cleanReceiptNote = receiptNote.trim().takeIf { it.isNotEmpty() && it != "-" && it != "—" }
        if (cleanReceiptNote != null) {
            parts.add(cleanReceiptNote)
        }
        val cleanParty = counterparty.trim()
        if (cleanParty.isNotEmpty()) {
            val prefix = if (isExpense) "شام كاش إلى" else "شام كاش من"
            parts.add("$prefix $cleanParty")
        } else if (parts.isEmpty()) {
            parts.add(if (isExpense) "تحويل شام كاش" else "وارد شام كاش")
        }
        val cleanRef = referenceNumber.trim()
        if (cleanRef.isNotEmpty()) {
            parts.add("#$cleanRef")
        }
        return parts.joinToString(" • ")
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("isExpense", isExpense)
        put("amount", amount)
        put("currency", currency.name)
        put("date", date)
        put("counterparty", counterparty)
        put("referenceNumber", referenceNumber)
        put("receiptNote", receiptNote)
        put("suggestedCategory", suggestedCategory)
        put("source", source)
        put("rawSummary", rawSummary)
        put("capturedAtMs", capturedAtMs)
    }

    companion object {
        fun fromJson(obj: JSONObject): ShamCashTransferDraft = ShamCashTransferDraft(
            id = obj.optString("id").ifBlank { FinanceEngine.uid() },
            isExpense = obj.optBoolean("isExpense", true),
            amount = obj.optDouble("amount", 0.0),
            currency = CurrencyCode.fromNameOrDefault(obj.optString("currency", "SYP")),
            date = obj.optString("date").ifBlank { FinanceEngine.todayStr() },
            counterparty = obj.optString("counterparty"),
            referenceNumber = obj.optString("referenceNumber"),
            receiptNote = obj.optString("receiptNote"),
            suggestedCategory = obj.optString("suggestedCategory").ifBlank { "أخرى" },
            source = obj.optString("source").ifBlank { "إيصال شام كاش" },
            rawSummary = obj.optString("rawSummary"),
            capturedAtMs = obj.optLong("capturedAtMs", System.currentTimeMillis())
        )
    }
}

object ShamCashParser {

    private val refRegex = Regex(
        "(?:رقم\\s*العملية|رقم\\s*الحوالة|رقم\\s*المرجع|ref(?:erence)?\\s*(?:no|num|#|id)?|id|#)\\s*[:\\-#]?\\s*(\\d{5,16})",
        RegexOption.IGNORE_CASE
    )
    private val dateYmdRegex = Regex("(20\\d{2})[-/](\\d{1,2})[-/](\\d{1,2})")
    private val dateDmyRegex = Regex("(\\d{1,2})[-/](\\d{1,2})[-/](20\\d{2})")

    // Matches either "SYP 400", "USD 25.5", "$100" OR "400 SYP", "150,000 ل.س", "50 دولار"
    private val curBeforeAmountRegex = Regex(
        "(SYP|USD|TRY|\\$|₺|ل\\.?س|ليره\\s*سوريه|ليره\\s*تركيه|ليره|سوري|تركي|دولار)\\s*([0-9][0-9,.\\s]*)",
        RegexOption.IGNORE_CASE
    )
    private val amountBeforeCurRegex = Regex(
        "([0-9][0-9,.]*)\\s*(SYP|USD|TRY|\\$|₺|ل\\.?س|ليره\\s*سوريه|ليره\\s*تركيه|ليره|سوري|تركي|دولار)",
        RegexOption.IGNORE_CASE
    )
    private val plainAmountRegex = Regex("(?:المبلغ|مبلغ|بقيمه|بمبلغ|amount)\\s*[:\\-]?\\s*([0-9][0-9,.]*)", RegexOption.IGNORE_CASE)

    private val receiveKeywords = listOf(
        "استلام", "استلمت", "وصل", "وصلك", "وصلتك", "ايداع", "تم استلام", "تم ايداع",
        "حواله وارده", "رصيد وارد", "received", "credited", "incoming", "deposit"
    )
    private val sendKeywords = listOf(
        "ارسال", "ارسلت", "تحويل", "حولت", "دفع", "دفعت", "خصم", "تم ارسال", "تم تحويل",
        "sent", "transferred", "debited", "paid", "outgoing"
    )

    private val fromPartyRegex = Regex(
        "(?:اسم\\s*المرسل|من\\s*حساب|من\\s*قبل|من)\\s*[:\\-]?\\s*([^\\n.,،()]{2,45})",
        RegexOption.IGNORE_CASE
    )
    private val toPartyRegex = Regex(
        "(?:اسم\\s*المستلم|الى\\s*حساب|إلى\\s*حساب|الى|إلى|للمستلم)\\s*[:\\-]?\\s*([^\\n.,،()]{2,45})",
        RegexOption.IGNORE_CASE
    )

    fun isShamCashNotification(packageName: String, title: String, text: String): Boolean {
        val pkg = packageName.lowercase()
        val combined = FinanceEngine.normalizeArabic("$title $text")
        if ("sham" in pkg && ("cash" in pkg || "pay" in pkg || "wallet" in pkg)) return true
        if (pkg.contains("shamcash")) return true
        if ("شام كاش" in combined || "shamcash" in combined || "sham cash" in combined) return true
        return false
    }

    fun parseShamCashText(
        rawText: String,
        source: String = "إشعار شام كاش",
        state: FinanceState? = null
    ): ShamCashTransferDraft? {
        val normalizedDigits = FinanceEngine.normalizeDigitsOnly(rawText)
        val normalized = FinanceEngine.normalizeArabic(rawText)
        if (normalized.isBlank()) return null

        val hasReceive = receiveKeywords.any { it in normalized }
        val hasSend = sendKeywords.any { it in normalized }
        val isExpense = when {
            hasReceive && !hasSend -> false
            hasSend && !hasReceive -> true
            hasReceive && hasSend -> {
                val recIdx = receiveKeywords.mapNotNull { kw -> normalized.indexOf(kw).takeIf { it >= 0 } }.minOrNull() ?: Int.MAX_VALUE
                val sendIdx = sendKeywords.mapNotNull { kw -> normalized.indexOf(kw).takeIf { it >= 0 } }.minOrNull() ?: Int.MAX_VALUE
                sendIdx < recIdx
            }
            else -> source.contains("إيصال") // notifications from Sham Cash are typically incoming receipts
        }

        // Extract reference number first so we don't confuse it with the amount
        val refMatch = refRegex.find(normalizedDigits)
        val refNumber = refMatch?.groupValues?.getOrNull(1).orEmpty()
        val textWithoutRef = if (refMatch != null) {
            normalizedDigits.replace(refMatch.value, " ")
        } else {
            normalizedDigits
        }

        val (amount, currency) = extractAmountAndCurrency(textWithoutRef) ?: return null
        if (amount <= 0.0) return null

        val date = extractDate(normalizedDigits) ?: FinanceEngine.todayStr()

        val partyRaw = if (isExpense) {
            toPartyRegex.find(rawText)?.groupValues?.getOrNull(1)
        } else {
            fromPartyRegex.find(rawText)?.groupValues?.getOrNull(1)
        }.orEmpty()
            .replace(Regex("[*]{3,}\\d+"), "")
            .trim()
            .take(40)

        val draft = ShamCashTransferDraft(
            isExpense = isExpense,
            amount = FinanceEngine.round2(amount),
            currency = currency,
            date = date,
            counterparty = partyRaw,
            referenceNumber = refNumber,
            receiptNote = "",
            suggestedCategory = suggestCategory(partyRaw, "", isExpense, state),
            source = source,
            rawSummary = rawText.trim().take(240)
        )
        return draft
    }

    fun suggestCategory(
        counterparty: String,
        receiptNote: String,
        isExpense: Boolean,
        state: FinanceState?
    ): String {
        if (!isExpense) return "وارد"
        val combined = "$receiptNote $counterparty".trim()
        if (combined.isNotEmpty() && state != null) {
            FinanceEngine.learnCategory(combined, state.transactions)?.let { return it }
        }
        val guessed = FinanceEngine.guessCategory(combined, state?.transactions.orEmpty())
        return if (guessed.isNotBlank()) guessed else "أخرى"
    }

    fun findDuplicateByReference(referenceNumber: String, transactions: List<TransactionItem>): TransactionItem? {
        val clean = referenceNumber.trim()
        if (clean.length < 5) return null
        return transactions.firstOrNull { tx ->
            tx.note.contains("#$clean") || tx.note.contains(clean)
        }
    }

    fun renderReceiptUriToBitmap(context: Context, uri: Uri, mimeTypeHint: String? = null): Bitmap? {
        val resolvedMime = mimeTypeHint?.lowercase()
            ?: context.contentResolver.getType(uri)?.lowercase()
            ?: uri.toString().lowercase()
        val isPdf = resolvedMime.contains("pdf") || uri.toString().lowercase().endsWith(".pdf")
        return if (isPdf) {
            renderPdfFirstPage(context, uri)
        } else {
            decodeSampledImage(context, uri)
        }
    }

    private fun renderPdfFirstPage(context: Context, uri: Uri): Bitmap? {
        return try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return null
                    renderer.openPage(0).use { page ->
                        val scale = min(
                            2.2f,
                            MAX_RENDER_DIM.toFloat() / max(page.width, page.height).coerceAtLeast(1)
                        ).coerceAtLeast(1.0f)
                        val width = (page.width * scale).roundToInt().coerceAtLeast(1)
                        val height = (page.height * scale).roundToInt().coerceAtLeast(1)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to render PDF receipt", t)
            null
        }
    }

    private fun decodeSampledImage(context: Context, uri: Uri): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sampleSize = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > MAX_RENDER_DIM) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, opts)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to decode receipt image", t)
            null
        }
    }

    private fun extractAmountAndCurrency(text: String): Pair<Double, CurrencyCode>? {
        val normText = FinanceEngine.normalizeArabic(text)
        curBeforeAmountRegex.find(normText)?.let { m ->
            val cur = parseCurrencyToken(m.groupValues[1])
            val num = parseNumericAmount(m.groupValues[2])
            if (cur != null && num != null && num > 0.0) return num to cur
        }
        amountBeforeCurRegex.find(normText)?.let { m ->
            val num = parseNumericAmount(m.groupValues[1])
            val cur = parseCurrencyToken(m.groupValues[2])
            if (cur != null && num != null && num > 0.0) return num to cur
        }
        plainAmountRegex.find(normText)?.let { m ->
            val num = parseNumericAmount(m.groupValues[1])
            if (num != null && num > 0.0) return num to CurrencyCode.SYP
        }
        return null
    }

    private fun parseCurrencyToken(token: String): CurrencyCode? {
        val t = FinanceEngine.normalizeArabic(token).trim()
        return when {
            t == "usd" || t == "$" || "دولار" in t -> CurrencyCode.USD
            t == "try" || t == "₺" || "ترك" in t -> CurrencyCode.TRY
            t == "syp" || "ل.س" in t || "لس" == t || "سور" in t || "ليره" in t -> CurrencyCode.SYP
            else -> null
        }
    }

    private fun parseNumericAmount(raw: String): Double? {
        val cleaned = raw.trim().replace(" ", "")
        if (cleaned.isEmpty()) return null
        val normalized = when {
            cleaned.contains(",") && cleaned.contains(".") -> cleaned.replace(",", "")
            cleaned.contains(",") -> {
                val parts = cleaned.split(",")
                if (parts.size == 2 && parts[1].length <= 2) {
                    cleaned.replace(",", ".")
                } else {
                    cleaned.replace(",", "")
                }
            }
            else -> cleaned
        }
        return normalized.toDoubleOrNull()
    }

    private fun extractDate(text: String): String? {
        dateYmdRegex.find(text)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return@let
            val mo = m.groupValues[2].toIntOrNull() ?: return@let
            val d = m.groupValues[3].toIntOrNull() ?: return@let
            if (mo in 1..12 && d in 1..31) {
                return "%04d-%02d-%02d".format(y, mo, d)
            }
        }
        dateDmyRegex.find(text)?.let { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return@let
            val mo = m.groupValues[2].toIntOrNull() ?: return@let
            val y = m.groupValues[3].toIntOrNull() ?: return@let
            if (mo in 1..12 && d in 1..31) {
                return "%04d-%02d-%02d".format(y, mo, d)
            }
        }
        return null
    }
}
