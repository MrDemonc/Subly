package com.demonlab.subly.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.demonlab.subly.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReplyReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != ACTION_REPLY) return

    val reply = RemoteInput.getResultsFromIntent(intent)
      ?.getCharSequence(Notifications.KEY_REPLY)
      ?.toString()
      ?.trim()
      .orEmpty()
    if (reply.isEmpty()) return

    val address = intent.getStringExtra(Notifications.EXTRA_ADDRESS) ?: return
    val threadId = intent.getLongExtra(Notifications.EXTRA_THREAD_ID, 0L)
    val pending = goAsync()

    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        Notifications.cancel(context, threadId, address)
        SmsSender.send(context, address, reply).onFailure {
          Notifications.notifyError(context, context.getString(R.string.notification_reply_failed))
        }
      } finally {
        pending.finish()
      }
    }
  }

  companion object {
    const val ACTION_REPLY = "com.demonlab.subly.action.REPLY"
  }
}
