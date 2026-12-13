package com.example

import com.example.domain.model.CurrencyCode
import com.example.domain.model.TransactionItem
import com.example.domain.model.TransactionType
import com.example.domain.model.WalletMethod
import com.example.shamcash.ShamCashParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShamCashParserTest {

    @Test
    fun parsesIncomingShamCashNotification() {
        val notif = "تم استلام 50 USD من أحمد المحمد رقم العملية 666830999"
        assertTrue(ShamCashParser.isShamCashNotification("com.shamcash.app", "شام كاش", notif))

        val draft = ShamCashParser.parseShamCashText(notif)
        assertNotNull(draft)
        assertFalse(draft!!.isExpense)
        assertEquals(50.0, draft.amount, 0.001)
        assertEquals(CurrencyCode.USD, draft.currency)
        assertEquals("666830999", draft.referenceNumber)
        assertTrue(draft.counterparty.contains("أحمد"))
    }

    @Test
    fun parsesOutgoingShamCashReceiptText() {
        val receiptText = """
            ShamCash
            العملية: إرسال
            رقم العملية: 666830577
            تاريخ العملية: 17:10:32 - 2026-12-12
            اسم المرسل: عبد الرحمن محمود أسعد
            اسم المستلم: عبدالرحمن محمد الأحمد
            المبلغ: SYP 400
            الملاحظة: -
        """.trimIndent()

        val draft = ShamCashParser.parseShamCashText(receiptText, source = "إيصال شام كاش")
        assertNotNull(draft)
        assertTrue(draft!!.isExpense)
        assertEquals(400.0, draft.amount, 0.001)
        assertEquals(CurrencyCode.SYP, draft.currency)
        assertEquals("2026-12-12", draft.date)
        assertEquals("666830577", draft.referenceNumber)
        assertTrue(draft.buildDefaultNote().contains("#666830577"))
    }

    @Test
    fun detectsDuplicateByReferenceNumber() {
        val existing = listOf(
            TransactionItem(
                id = "t1",
                type = TransactionType.EXPENSE,
                amount = 400.0,
                currency = CurrencyCode.SYP,
                method = WalletMethod.ELECTRONIC,
                category = "أخرى",
                note = "شام كاش إلى عبدالرحمن • #666830577",
                date = "2026-12-12",
                usdValue = 0.03,
                createdAt = "2026-12-12T17:10:32Z"
            )
        )
        assertNotNull(ShamCashParser.findDuplicateByReference("666830577", existing))
        assertNull(ShamCashParser.findDuplicateByReference("999999999", existing))
    }
}
