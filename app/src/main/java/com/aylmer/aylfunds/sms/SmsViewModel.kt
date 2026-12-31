package com.aylmer.aylfunds.sms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aylmer.aylfunds.data.ExpTrans
import com.aylmer.aylfunds.di.MainRepository
import com.aylmer.aylfunds.models.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SmsViewModel @Inject constructor(
    private val smsDao: SmsDao,
    private val mainRepo: MainRepository,
    private val importer: SmsImporter,
) : ViewModel() {

    val drafts = smsDao.getPendingDrafts().asState()
    val senders = smsDao.getSenders().asState()
    val accounts = mainRepo.getAllAccountName().asState()
    val expenseCategories = mainRepo.getCategoryByType(TransactionType.Expense.name).asState()
    val incomeCategories = mainRepo.getCategoryByType(TransactionType.Income.name).asState()

    /** Result of the last action, shown on the screen. */
    val message = MutableStateFlow("")

    fun saveSender(sender: String, accName: String) {
        viewModelScope.launch {
            smsDao.upsertSender(SmsSender(sender.trim(), accName))
            message.value = "Texts from ${sender.trim()} go to $accName"
        }
    }

    fun deleteSender(sender: String) {
        viewModelScope.launch { smsDao.deleteSender(sender) }
    }

    /** Runs a pasted text through the same steps as a real one. */
    fun readPastedText(sender: String, body: String) {
        viewModelScope.launch {
            val draft = importer.import(sender, body, System.currentTimeMillis())
            message.value =
                if (draft != null) "Draft added. Find it in Transactions, under To confirm."
                else "No draft added: not a completed transaction, or it was read before."
        }
    }

    /** [draft] holds the user's edits. Only this adds the transaction and changes the balance. */
    fun confirm(draft: SmsDraft) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                if (smsDao.changeStatus(draft.id, SmsDraft.PENDING, SmsDraft.CONFIRMED) != 1) return@withContext
                try {
                    mainRepo.updateAccountBalance(
                        ExpTrans(
                            amount = draft.amount,
                            dateTrans = draft.dateTrans,
                            accName = draft.accName,
                            budName = draft.budName,
                            tranType = draft.tranType,
                            note = draft.note,
                        )
                    )
                    message.value = "Transaction added"
                } catch (e: Exception) {
                    smsDao.changeStatus(draft.id, SmsDraft.CONFIRMED, SmsDraft.PENDING)
                    message.value = "Could not add the transaction. Check the account balance before trying again."
                }
            }
        }
    }

    fun dismiss(draft: SmsDraft) {
        viewModelScope.launch {
            smsDao.changeStatus(draft.id, SmsDraft.PENDING, SmsDraft.DISMISSED)
        }
    }

    private fun <T> Flow<List<T>>.asState(): StateFlow<List<T>> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
