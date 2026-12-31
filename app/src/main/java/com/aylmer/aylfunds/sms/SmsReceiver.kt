package com.aylmer.aylfunds.sms

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.aylmer.aylfunds.MainActivity
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

const val EXTRA_OPEN_SMS = "openSms"
private const val CHANNEL_ID = "sms_drafts"

/** Turns texts from listed senders into drafts. Texts from anyone else are dropped unread. */
class SmsReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun smsImporter(): SmsImporter
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        // A long text arrives in several parts
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent).orEmpty().filterNotNull()
        val sender = parts.firstOrNull()?.originatingAddress ?: return
        val body = parts.joinToString("") { it.messageBody.orEmpty() }
        val receivedAt = System.currentTimeMillis()

        val app = context.applicationContext
        val importer = EntryPointAccessors.fromApplication(app, Dependencies::class.java).smsImporter()
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                importer.import(sender, body, receivedAt)?.let { notifyDraft(app, it) }
            } catch (e: Exception) {
                Log.e("SmsReceiver", "Could not save the draft", e)
            } finally {
                pending.finish()
            }
        }
    }

    private fun notifyDraft(context: Context, draft: SmsDraft) {
        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        if (allowed != PackageManager.PERMISSION_GRANTED) return

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Transactions to confirm", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_OPEN_SMS, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val tap = PendingIntent.getActivity(
            context, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val amount = String.format(Locale.US, "%,.2f", draft.amount)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_input_add)
            .setContentTitle("${draft.tranType} to confirm: PHP $amount")
            .setContentText("${draft.note} (${draft.accName})")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()
        manager.notify(draft.id.toInt(), notification)
    }
}
