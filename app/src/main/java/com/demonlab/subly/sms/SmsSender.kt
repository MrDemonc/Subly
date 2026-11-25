package com.demonlab.subly.sms

import android.app.PendingIntent
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import com.demonlab.subly.util.isDefaultSmsApp
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

object SmsSender {

  const val ACTION_SENT = "com.demonlab.subly.action.SMS_SENT"
  const val ACTION_DELIVERED = "com.demonlab.subly.action.SMS_DELIVERED"
  const val EXTRA_ROW_URI = "com.demonlab.subly.extra.ROW_URI"

  private val requestCode = AtomicInteger(1000)

  fun send(context: Context, address: String, body: String): Result<Long> {
    val cleanAddress = address.trim()
    if (cleanAddress.isEmpty()) {
      return Result.failure(IllegalArgumentException("Dirección vacía"))
    }
    if (body.isBlank()) {
      return Result.failure(IllegalArgumentException("Mensaje vacío"))
    }
    if (!isDefaultSmsApp(context)) {
      return Result.failure(IllegalStateException("Subly no es la app de SMS predeterminada"))
    }

    val resolver = context.contentResolver
    val threadId = runCatching {
      Telephony.Threads.getOrCreateThreadId(context, cleanAddress)
    }.getOrDefault(-1L)
    if (threadId <= 0) {
      return Result.failure(IOException("No se pudo crear la conversación"))
    }

    val now = System.currentTimeMillis()
    val values = ContentValues().apply {
      put(Telephony.Sms.ADDRESS, cleanAddress)
      put(Telephony.Sms.BODY, body)
      put(Telephony.Sms.DATE, now)
      put(Telephony.Sms.DATE_SENT, now)
      put(Telephony.Sms.READ, 1)
      put(Telephony.Sms.SEEN, 1)
      put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
      put(Telephony.Sms.STATUS, Telephony.Sms.STATUS_PENDING)
      put(Telephony.Sms.THREAD_ID, threadId)
    }

    val rowUri = runCatching {
      resolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
    }.getOrNull() ?: return Result.failure(IOException("No se pudo guardar el mensaje"))

    return try {
      val smsManager = smsManager(context)
      val parts = smsManager.divideMessage(body)

      val sentIntents = ArrayList<PendingIntent>(parts.size)
      val deliveredIntents = ArrayList<PendingIntent>(parts.size)

      parts.indices.forEach { index ->
        val sentIntent = Intent(context, SmsStatusReceiver::class.java).apply {
          action = ACTION_SENT
          data = rowUri.buildUpon().appendQueryParameter("part", index.toString()).build()
          putExtra(EXTRA_ROW_URI, rowUri.toString())
        }
        val deliveredIntent = Intent(context, SmsStatusReceiver::class.java).apply {
          action = ACTION_DELIVERED
          data = rowUri.buildUpon().appendQueryParameter("part", index.toString()).build()
          putExtra(EXTRA_ROW_URI, rowUri.toString())
        }
        sentIntents += PendingIntent.getBroadcast(
          context,
          requestCode.incrementAndGet(),
          sentIntent,
          pendingIntentFlags(),
        )
        deliveredIntents += PendingIntent.getBroadcast(
          context,
          requestCode.incrementAndGet(),
          deliveredIntent,
          pendingIntentFlags(),
        )
      }

      smsManager.sendMultipartTextMessage(
        cleanAddress,
        null,
        parts,
        sentIntents,
        deliveredIntents,
      )

      Result.success(ContentUris.parseId(rowUri))
    } catch (t: Throwable) {
      runCatching { resolver.delete(rowUri, null, null) }
      Result.failure(t)
    }
  }

  private fun smsManager(context: Context): SmsManager {
    val defaultManager = context.getSystemService(SmsManager::class.java)
      ?: throw IllegalStateException("SmsManager no disponible")
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val subscriptionId = runCatching {
        SubscriptionManager.getDefaultSmsSubscriptionId()
      }.getOrDefault(SubscriptionManager.INVALID_SUBSCRIPTION_ID)
      if (subscriptionId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
        return defaultManager.createForSubscriptionId(subscriptionId)
      }
    }
    return defaultManager
  }

  private fun pendingIntentFlags(): Int {
    var flags = PendingIntent.FLAG_UPDATE_CURRENT
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      flags = flags or PendingIntent.FLAG_IMMUTABLE
    }
    return flags
  }
}
