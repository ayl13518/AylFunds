package com.aylmer.aylfunds.sms

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.aylmer.aylfunds.designsys.component.AylOutlinedTextField
import com.aylmer.aylfunds.designsys.component.DropdownList
import com.aylmer.aylfunds.navigation.AylTopBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsScreen(
    navController: NavHostController,
    viewModel: SmsViewModel = hiltViewModel(),
) {
    val senders by viewModel.senders.collectAsState()
    val accounts by viewModel.accounts.collectAsState()
    val message by viewModel.message.collectAsState()

    Scaffold(
        topBar = {
            AylTopBar(
                titleRes = "Text messages",
                navigationIcon = Icons.Rounded.ArrowBackIosNew,
                navigationIconContentDescription = "Back",
                onNavigationClick = { navController.popBackStack() },
                actionIcon = Icons.AutoMirrored.Default.Help,
                actionIconContentDescription = "Help",
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PermissionSection()

            if (message.isNotEmpty()) Text(text = message, color = MaterialTheme.colorScheme.primary)

            Heading("Senders")
            Text(text = "Only texts from these senders are read. All others are ignored.")
            senders.forEach { item ->
                key(item.sender) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = item.sender, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (accounts.isEmpty() || item.accName in accounts) item.accName
                                else "${item.accName} no longer exists. Add this sender again."
                            )
                        }
                        TextButton(onClick = { viewModel.deleteSender(item.sender) }) {
                            Text(text = "Remove")
                        }
                    }
                }
            }
            AddSender(accounts = accounts, onSave = viewModel::saveSender)

            if (senders.isNotEmpty()) {
                PasteText(senders = senders.map { it.sender }, onRead = viewModel::readPastedText)
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun PermissionSection() {
    val context = LocalContext.current
    fun canReceive() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
        PackageManager.PERMISSION_GRANTED

    var allowed by remember { mutableStateOf(canReceive()) }
    var refused by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        allowed = canReceive()
        refused = !allowed
    }
    if (allowed) return

    Text(text = "New texts are not being read yet.")
    if (refused) {
        Text(
            text = "Not allowed. If Android did not ask, open the phone's App info for AylFunds, " +
                "choose Allow restricted settings in the menu, then allow SMS under Permissions."
        )
    }
    Button(
        onClick = {
            launcher.launch(arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.POST_NOTIFICATIONS))
        }
    ) {
        Text(text = "Read new texts automatically")
    }
}

@Composable
private fun AddSender(accounts: List<String>, onSave: (String, String) -> Unit) {
    var sender by remember { mutableStateOf("") }
    var account by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(0) }

    AylOutlinedTextField(
        label = "Sender name, as shown in your messages",
        value = sender,
        onValueChange = { sender = it },
        modifier = Modifier.fillMaxWidth(),
    )
    // A new key clears the dropdown after saving
    key(saved) {
        DropdownList(
            label = "Account",
            itemList = accounts,
            onTypeChange = { account = it },
            modifier = Modifier.fillMaxWidth(),
            defaultSelectedItem = account,
        )
    }
    Button(
        enabled = sender.isNotBlank() && account.isNotEmpty(),
        onClick = {
            onSave(sender, account)
            sender = ""
            account = ""
            saved++
        }
    ) {
        Text(text = "Save sender")
    }
}

@Composable
private fun PasteText(senders: List<String>, onRead: (String, String) -> Unit) {
    var sender by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    Heading("Try a text")
    DropdownList(
        label = "Sender",
        itemList = senders,
        onTypeChange = { sender = it },
        modifier = Modifier.fillMaxWidth(),
        defaultSelectedItem = sender,
    )
    OutlinedTextField(
        label = { Text(text = "Paste the text here") },
        value = body,
        onValueChange = { body = it },
        modifier = Modifier.fillMaxWidth(),
        minLines = 3,
    )
    Button(
        enabled = sender in senders && body.isNotBlank(),
        onClick = {
            onRead(sender, body)
            body = ""
        }
    ) {
        Text(text = "Read text")
    }
}
