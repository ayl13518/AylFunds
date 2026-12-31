package com.aylmer.aylfunds.sms

import com.aylmer.aylfunds.di.MainRepository
import com.aylmer.aylfunds.models.TransactionType
import com.aylmer.aylfunds.utils.convertMillisToDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SmsImporter @Inject constructor(
    private val smsDao: SmsDao,
    private val mainRepo: MainRepository,
) {
    /** Saves a draft and returns it. Null when the sender is not listed or there is nothing new to add. */
    suspend fun import(sender: String, body: String, receivedAt: Long): SmsDraft? {
        val mapping = smsDao.findSender(sender.trim()) ?: return null
        val parsed = SmsParser.parse(body) ?: return null

        val category =
            if (parsed.tranType == TransactionType.Expense)
                mainRepo.getCategoryForMerchant(parsed.merchantKey.ifBlank { mapping.sender.uppercase() })
            else null

        val draft = SmsDraft(
            fingerprint = fingerprint(mapping.sender, parsed, receivedAt),
            sender = mapping.sender,
            tranType = parsed.tranType.name,
            amount = parsed.amount,
            dateTrans = convertMillisToDate(receivedAt),
            accName = mapping.accName,
            budName = category.orEmpty(),
            note = parsed.merchant.ifBlank { mapping.sender },
        )
        val id = smsDao.insertDraft(draft)
        return if (id > 0) draft.copy(id = id) else null
    }
}

/** Uses the reference number when there is one, otherwise the time the text arrived. */
fun fingerprint(sender: String, parsed: ParsedSms, receivedAt: Long): String =
    listOf(
        sender.lowercase(),
        parsed.tranType.name,
        parsed.amount.toString(),
        parsed.refNo.ifBlank { "at$receivedAt" },
    ).joinToString("|")
