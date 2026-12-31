package com.aylmer.aylfunds.sms

import com.aylmer.aylfunds.models.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The Maya payment is real wording. The other texts are made-up examples of common wording. */
class SmsParserTest {

    private fun maya(amount: String, shop: String, ref: String = "123456789012") =
        "Success! You paid PHP$amount at $shop. Maya account: 123456******7890. Ref. No. $ref"

    private fun check(body: String, type: TransactionType, amount: Double, merchant: String, ref: String = "") {
        val sms = SmsParser.parse(body) ?: throw AssertionError("Not read: $body")
        assertEquals(type, sms.tranType)
        assertEquals(amount, sms.amount, 0.001)
        assertEquals(merchant, sms.merchant)
        assertEquals(ref, sms.refNo)
    }

    @Test
    fun readsMayaPayment() {
        check(maya("344.00", "BURGER KING BK3068"), TransactionType.Expense, 344.0, "BURGER KING BK3068", "123456789012")
        check(maya("12,345.67", "ST. LUKE'S MED. CENTER"), TransactionType.Expense, 12345.67, "ST. LUKE'S MED. CENTER", "123456789012")
        check(maya("759.00", "GRAB").replace(". ", ".\n"), TransactionType.Expense, 759.0, "GRAB", "123456789012")
    }

    @Test
    fun dropsBranchCodeFromMerchantKey() {
        assertEquals("BURGER KING", SmsParser.parse(maya("344.00", "BURGER KING BK3068"))!!.merchantKey)
        assertEquals("GRAB", SmsParser.parse(maya("759.00", "GRAB"))!!.merchantKey)
    }

    @Test
    fun readsCommonExpenseWording() {
        check("You have paid P250.50 to MERALCO on 12/19/2026. Ref No: ABC123456.", TransactionType.Expense, 250.5, "MERALCO", "ABC123456")
        check("Your card ending 1234 was charged PHP 1,500.00 at SM STORE on Dec 19 at 10:17AM.", TransactionType.Expense, 1500.0, "SM STORE")
        check("Php500 was debited from your account at 10:17 for transfer to JUAN D. via InstaPay.", TransactionType.Expense, 500.0, "JUAN D")
        check("You withdrew ₱2,000.00 from your account. Available balance: ₱8,000.00", TransactionType.Expense, 2000.0, "")
    }

    @Test
    fun readsMoneyIn() {
        check("You have received PHP 1,000.00 from MARIA C. Your new balance is PHP 5,000.00. Ref. No. 9876543210", TransactionType.Income, 1000.0, "MARIA C", "9876543210")
        check("Refund of PHP344.00 for your purchase at BURGER KING.", TransactionType.Income, 344.0, "BURGER KING")
    }

    @Test
    fun skipsBalanceWhenItComesFirst() {
        check("Balance: PHP 900.00. You paid PHP 100.00 at GRAB.", TransactionType.Expense, 100.0, "GRAB")
    }

    @Test
    fun ignoresTextsWhereNoMoneyMoved() {
        listOf(
            "Enjoy instant miles and global lounge access on your holiday travels.",
            "Get P100 off when you spend P500 at GRAB. T&Cs apply.",
            "Sorry, your payment of PHP344.00 at GRAB was unsuccessful.",
            "000000 is your one-time PIN to pay PHP344.00 at GRAB.",
            "Your OTP is 000000 for the payment of PHP344.00 at GRAB.",
            "Your payment of PHP 3,000.00 is due on Dec 31.",
            "See you at 5, I paid for lunch already",
        ).forEach { assertNull(SmsParser.parse(it)) }
    }

    @Test
    fun keepsCommasOutOfTheNote() {
        assertEquals("GRAB INC", SmsParser.parse(maya("100.00", "GRAB, INC"))!!.merchant.replace("  ", " "))
    }

    @Test
    fun repeatedTextHasTheSameFingerprint() {
        val first = SmsParser.parse(maya("100.00", "GRAB", "111111111111"))!!
        val other = SmsParser.parse(maya("100.00", "GRAB", "222222222222"))!!
        assertEquals(fingerprint("Maya", first, 1), fingerprint("maya", first, 2))
        assertNotEquals(fingerprint("Maya", first, 1), fingerprint("Maya", other, 1))
    }
}
