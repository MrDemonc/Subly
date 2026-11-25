package com.demonlab.subly.sms

import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.demonlab.subly.R
import com.demonlab.subly.data.ContactResolver

class SmsReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return

    val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
    if (messages.isEmpty()) return

    val resolver = context.contentResolver
    val contactResolver = ContactResolver(context)

    messages.groupBy { it.originatingAddress.orEmpty() }.forEach { (rawAddress, parts) ->
      val address = rawAddress.ifBlank { context.getString(R.string.unknown_sender) }
      val body = parts.joinToString(separator = "") { it.messageBody.orEmpty() }
      val timestamp = parts.mapNotNull { part ->
        part.timestampMillis.takeIf { it > 0 }
      }.minOrNull() ?: System.currentTimeMillis()

      val threadId = runCatching {
        Telephony.Threads.getOrCreateThreadId(context, address)
      }.getOrDefault(-1L)

      if (threadId > 0) {
        val values = ContentValues().apply {
          put(Telephony.Sms.ADDRESS, address)
          put(Telephony.Sms.BODY, body)
          put(Telephony.Sms.DATE, timestamp)
          put(Telephony.Sms.DATE_SENT, timestamp)
          put(Telephony.Sms.READ, 0)
          put(Telephony.Sms.SEEN, 0)
          put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
          put(Telephony.Sms.THREAD_ID, threadId)
        }
        runCatching { resolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values) }
      }

      Notifications.notifyIncoming(
        context = context,
        threadId = threadId,
        address = address,
        body = body.ifBlank { " " },
        senderName = contactResolver.displayName(address),
        timestamp = timestamp,
      )
    }
  }
}
