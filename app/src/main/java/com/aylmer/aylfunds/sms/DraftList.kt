package com.aylmer.aylfunds.sms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aylmer.aylfunds.designsys.component.AylOutlinedNumber
import com.aylmer.aylfunds.designsys.component.AylOutlinedTextField
import com.aylmer.aylfunds.designsys.component.DropdownList
import com.aylmer.aylfunds.designsys.component.OutlinedDatesField
import com.aylmer.aylfunds.models.TransactionType

/** The "To confirm" tab of the Transactions screen. */
@Composable
fun DraftList(viewModel: SmsViewModel, contentPadding: PaddingValues) {
    val drafts by viewModel.drafts.collectAsState()
    val accounts by viewModel.accounts.collectAsState()
    val expenseCategories by viewModel.expenseCategories.collectAsState()
    val incomeCategories by viewModel.incomeCategories.collectAsState()
    val message by viewModel.message.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .consumeWindowInsets(contentPadding)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (message.isNotEmpty()) Text(text = message, color = MaterialTheme.colorScheme.primary)
        if (drafts.isEmpty()) {
            Text(text = "Nothing to confirm. Transactions read from your texts will appear here.")
        }
        drafts.forEach { draft ->
            key(draft.id) {
                DraftCard(
                    draft = draft,
                    accounts = accounts,
                    categories = if (draft.tranType == TransactionType.Income.name) incomeCategories
                    else expenseCategories,
                    onConfirm = viewModel::confirm,
                    onDismiss = { viewModel.dismiss(draft) },
                )
            }
        }
    }
}

@Composable
private fun DraftCard(
    draft: SmsDraft,
    accounts: List<String>,
    categories: List<String>,
    onConfirm: (SmsDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    var amount by remember { mutableStateOf(java.math.BigDecimal.valueOf(draft.amount).toPlainString()) }
    var date by remember { mutableStateOf(draft.dateTrans) }
    var account by remember { mutableStateOf(draft.accName) }
    var category by remember { mutableStateOf(draft.budName) }
    var note by remember { mutableStateOf(draft.note) }

    // An account or category that was deleted since cannot be used
    val validAccount = if (account in accounts) account else ""
    val validCategory = if (category in categories) category else ""
    val value = amount.toDoubleOrNull() ?: 0.0

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = "${draft.tranType} from ${draft.sender}", style = MaterialTheme.typography.titleMedium)
            AylOutlinedNumber(
                label = "Amount",
                value = amount,
                onValueChange = { amount = it },
                modifier = Modifier.fillMaxWidth(),
            )
            DropdownList(
                label = "Category",
                itemList = categories,
                onTypeChange = { category = it },
                modifier = Modifier.fillMaxWidth(),
                defaultSelectedItem = validCategory,
            )
            DropdownList(
                label = "Account",
                itemList = accounts,
                onTypeChange = { account = it },
                modifier = Modifier.fillMaxWidth(),
                defaultSelectedItem = validAccount,
            )
            OutlinedDatesField(defaultDate = date, onValueChange = { date = it })
            AylOutlinedTextField(
                label = "Notes",
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = value > 0 && validAccount.isNotEmpty() && validCategory.isNotEmpty(),
                    onClick = {
                        onConfirm(
                            draft.copy(
                                amount = value,
                                dateTrans = date,
                                accName = validAccount,
                                budName = validCategory,
                                note = note,
                            )
                        )
                    }
                ) {
                    Text(text = "Confirm")
                }
                TextButton(onClick = onDismiss) { Text(text = "Dismiss") }
            }
        }
    }
}
