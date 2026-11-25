package com.demonlab.subly.sms

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.demonlab.subly.MainActivity
import com.demonlab.subly.R
import com.demonlab.subly.util.hasNotificationsPermission

object Notifications {

  const val CHANNEL_ID = "subly_messages"
  const val EXTRA_ADDRESS = "com.demonlab.subly.extra.ADDRESS"
  const val EXTRA_THREAD_ID = "com.demonlab.subly.extra.THREAD_ID"
  const val KEY_REPLY = "com.demonlab.subly.extra.REPLY"

  private const val MMS_NOTIFICATION_ID = 424242
  private const val ERROR_NOTIFICATION_ID = 424243

  fun ensureChannel(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java) ?: return
    if (manager.getNotificationChannel(CHANNEL_ID) != null) return
    val channel = NotificationChannel(
      CHANNEL_ID,
      context.getString(R.string.notifications_channel_name),
      NotificationManager.IMPORTANCE_HIGH,
    ).apply {
      description = context.getString(R.string.notifications_channel_description)
      enableVibration(true)
    }
    manager.createNotificationChannel(channel)
  }

  private fun canNotify(context: Context): Boolean =
    hasNotificationsPermission(context) &&
      NotificationManagerCompat.from(context).areNotificationsEnabled()

  // canNotify() ya comprueba POST_NOTIFICATIONS; lint no sigue ese flujo.
  @SuppressLint("MissingPermission")
  fun notifyIncoming(
    context: Context,
    threadId: Long,
    address: String,
    body: String,
    senderName: String?,
    timestamp: Long,
  ) {
    if (!canNotify(context)) return
    ensureChannel(context)

    val sender = senderName?.takeIf { it.isNotBlank() }
      ?: address.takeIf { it.isNotBlank() }
      ?: context.getString(R.string.unknown_sender)
    val whenTime = timestamp.takeIf { it > 0 } ?: System.currentTimeMillis()
    val senderPerson = Person.Builder().setName(sender).setImportant(true).build()
    val me = Person.Builder().setName(context.getString(R.string.me)).setKey("me").build()

    val style = NotificationCompat.MessagingStyle(me)
      .addMessage(body, whenTime, senderPerson)

    val replyIntent = Intent(context, ReplyReceiver::class.java).apply {
      action = ReplyReceiver.ACTION_REPLY
      data = "subly://reply/$threadId".toUri()
      putExtra(EXTRA_ADDRESS, address)
      putExtra(EXTRA_THREAD_ID, threadId)
    }
    val replyPending = PendingIntent.getBroadcast(
      context,
      notificationId(threadId, address),
      replyIntent,
      mutablePendingIntentFlags(),
    )
    val replyAction = NotificationCompat.Action.Builder(
      R.drawable.ic_notification,
      context.getString(R.string.reply),
      replyPending,
    ).addRemoteInput(
      RemoteInput.Builder(KEY_REPLY)
        .setLabel(context.getString(R.string.reply))
        .build(),
    ).build()

    val readIntent = Intent(context, MarkReadReceiver::class.java).apply {
      action = MarkReadReceiver.ACTION_MARK_READ
      data = "subly://read/$threadId".toUri()
      putExtra(EXTRA_ADDRESS, address)
      putExtra(EXTRA_THREAD_ID, threadId)
    }
    val readPending = PendingIntent.getBroadcast(
      context,
      notificationId(threadId, address),
      readIntent,
      immutablePendingIntentFlags(),
    )
    val readAction = NotificationCompat.Action.Builder(
      R.drawable.ic_check_notification,
      context.getString(R.string.mark_as_read),
      readPending,
    ).build()

    val contentIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      data = "subly://thread/$threadId".toUri()
      putExtra(EXTRA_ADDRESS, address)
      putExtra(EXTRA_THREAD_ID, threadId)
    }
    val contentPending = PendingIntent.getActivity(
      context,
      notificationId(threadId, address),
      contentIntent,
      immutablePendingIntentFlags(),
    )

    val publicVersion = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification)
      .setContentTitle(context.getString(R.string.app_name))
      .setContentText(context.getString(R.string.notification_private_body))
      .build()

    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification)
      .setContentTitle(sender)
      .setContentText(body)
      .setStyle(style)
      .setCategory(NotificationCompat.CATEGORY_MESSAGE)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setAutoCancel(true)
      .setWhen(whenTime)
      .setShowWhen(true)
      .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
      .setPublicVersion(publicVersion)
      .setContentIntent(contentPending)
      .setColor(ContextCompat.getColor(context, R.color.ic_launcher_background))
      .setSubText(context.getString(R.string.app_name))
      .addAction(replyAction)
      .addAction(readAction)
      .build()

    runCatching {
      NotificationManagerCompat.from(context)
        .notify(notificationId(threadId, address), notification)
    }
  }

  // canNotify() ya comprueba POST_NOTIFICATIONS; lint no sigue ese flujo.
  @SuppressLint("MissingPermission")
  fun notifyMms(context: Context) {
    if (!canNotify(context)) return
    ensureChannel(context)

    val contentIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val pending = PendingIntent.getActivity(
      context,
      MMS_NOTIFICATION_ID,
      contentIntent,
      immutablePendingIntentFlags(),
    )

    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification)
      .setContentTitle(context.getString(R.string.mms_notification_title))
      .setContentText(context.getString(R.string.mms_notification_body))
      .setStyle(
        NotificationCompat.BigTextStyle()
          .bigText(context.getString(R.string.mms_notification_body)),
      )
      .setCategory(NotificationCompat.CATEGORY_MESSAGE)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setAutoCancel(true)
      .setContentIntent(pending)
      .build()

    runCatching {
      NotificationManagerCompat.from(context).notify(MMS_NOTIFICATION_ID, notification)
    }
  }

  // canNotify() ya comprueba POST_NOTIFICATIONS; lint no sigue ese flujo.
  @SuppressLint("MissingPermission")
  fun notifyError(context: Context, message: String) {
    if (!canNotify(context)) return
    ensureChannel(context)

    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification)
      .setContentTitle(context.getString(R.string.app_name))
      .setContentText(message)
      .setStyle(NotificationCompat.BigTextStyle().bigText(message))
      .setPriority(NotificationCompat.PRIORITY_DEFAULT)
      .setAutoCancel(true)
      .build()

    runCatching {
      NotificationManagerCompat.from(context).notify(ERROR_NOTIFICATION_ID, notification)
    }
  }

  fun cancel(context: Context, threadId: Long, address: String) {
    runCatching {
      NotificationManagerCompat.from(context).cancel(notificationId(threadId, address))
    }
  }

  private fun notificationId(threadId: Long, address: String): Int {
    val raw = if (threadId > 0) threadId else address.hashCode().toLong()
    return (raw and 0x7FFFFFFF).toInt().let { if (it == 0) 1 else it }
  }

  private fun immutablePendingIntentFlags(): Int {
    var flags = PendingIntent.FLAG_UPDATE_CURRENT
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      flags = flags or PendingIntent.FLAG_IMMUTABLE
    }
    return flags
  }

  private fun mutablePendingIntentFlags(): Int {
    var flags = PendingIntent.FLAG_UPDATE_CURRENT
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      flags = flags or PendingIntent.FLAG_MUTABLE
    }
    return flags
  }
}
