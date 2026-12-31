package com.aylmer.aylfunds.sms

import com.aylmer.aylfunds.models.TransactionType

/** What could be read from one text. */
data class ParsedSms(
    val tranType: TransactionType,
    val amount: Double,
    /** Empty when the text names no shop or person. */
    val merchant: String,
    /** Merchant without the branch code, so every branch can share one category. */
    val merchantKey: String,
    val refNo: String,
)

/**
 * Reads the usual wording of bank and e-wallet texts, whoever sent them.
 * Which senders are read at all is decided by the user's list, not here.
 */
object SmsParser {

    // Success! You paid PHP344.00 at SHOP NAME. Maya account: 123456******7890. Ref. No. 123456789012
    private val mayaPayment = Regex(
        """^Success! You paid PHP ?([\d,]+\.\d{2}) at (.+?)\. """ +
            """Maya account: \d*\*+\d{4}\. Ref\. No\. ?(\w+)\.?$""",
        RegexOption.IGNORE_CASE
    )

    private val amount = Regex(
        """(?<![A-Za-z])(?:PHP|₱|P)\s?(\d[\d,]*(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE
    )
    private val notTheAmount = Regex(
        """\b(?:balance|bal|fee|limit)\b[^\d₱]{0,20}$""", RegexOption.IGNORE_CASE
    )

    private val moneyOut = Regex(
        """\b(?:paid|payment of|purchase|purchased|spent|charged|debited|withdrawn|withdrew|""" +
            """withdrawal|sent|transferred|transfer of)\b""",
        RegexOption.IGNORE_CASE
    )
    private val moneyIn = Regex(
        """\b(?:received|credited|deposited|deposit of|refund|refunded|cash[- ]in)\b""",
        RegexOption.IGNORE_CASE
    )

    /** Codes, failed payments, bills and promos: money has not moved. */
    private val notCompleted = Regex(
        """\b(?:unsuccessful|not successful|failed|declined|insufficient|cancelled|canceled|""" +
            """could not|unable to|due|will be|minimum)\b""" +
            """|T&C|\bis your\b.{0,25}\b(?:OTP|PIN|code|password)\b""" +
            """|\b(?:OTP|PIN|code|password)\b.{0,25}\bis:?\s*\d""",
        RegexOption.IGNORE_CASE
    )

    private val counterparty = Regex(
        """\b(?:at|to|from)\s+(.+?)""" +
            """(?=\.\s(?:your|you|new|available|avail|ref|the|please|thank|if|not|never|bal)\b|""" +
            """(?<!\b[A-Za-z]{1,3})\.(?:\s|$)|[,;]|\.?\s(?:on|via|using|with|for|dated|thru|through|ref|reference|trace|txn)\b|\.?$)""",
        RegexOption.IGNORE_CASE
    )
    private val notACounterparty = Regex(
        """^(?:your|you|our|account|acct|a/c|\d{1,2}[:/-]\d{2})\b.*""", RegexOption.IGNORE_CASE
    )

    private val reference = Regex(
        """\b(?:ref|reference|trace|transaction|txn|trn)\b\.?\s*(?:no|number|id|code)?\.?\s*[:#]?\s*""" +
            """(?=[A-Z-]*\d)([A-Z0-9-]{6,})""",
        RegexOption.IGNORE_CASE
    )

    private val branchCode = Regex("""\s+[A-Z]{0,3}\d{2,}$""")

    /** Null when the text is not a completed transaction. */
    fun parse(body: String): ParsedSms? {
        val text = body.trim().replace(Regex("""\s+"""), " ")

        mayaPayment.find(text)?.destructured?.let { (paid, shop, ref) ->
            return build(TransactionType.Expense, paid, shop, ref)
        }

        if (notCompleted.containsMatchIn(text)) return null

        // "Refund for your purchase" is money in, "payment received by SHOP" is money out: first word wins
        val out = moneyOut.find(text)?.range?.first ?: Int.MAX_VALUE
        val into = moneyIn.find(text)?.range?.first ?: Int.MAX_VALUE
        if (out == into) return null
        val type = if (out < into) TransactionType.Expense else TransactionType.Income

        val found = amount.findAll(text)
            .firstOrNull { !notTheAmount.containsMatchIn(text.substring(0, it.range.first)) }
            ?: return null

        val merchant = counterparty.findAll(text)
            .map { it.groupValues[1].trim() }
            .firstOrNull { !notACounterparty.matches(it) && !amount.containsMatchIn(it) }
            .orEmpty()

        return build(type, found.groupValues[1], merchant, reference.find(text)?.groupValues?.get(1).orEmpty())
    }

    private fun build(type: TransactionType, rawAmount: String, rawMerchant: String, refNo: String): ParsedSms? {
        val value = rawAmount.replace(",", "").toDoubleOrNull()?.takeIf { it > 0 } ?: return null
        // The CSV backup separates fields with commas, so keep them out of the note
        val merchant = rawMerchant.replace(",", " ").trim()
        return ParsedSms(type, value, merchant, merchant.uppercase().replace(branchCode, ""), refNo)
    }
}
