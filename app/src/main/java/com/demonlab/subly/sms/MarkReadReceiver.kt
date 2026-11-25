package com.demonlab.subly.sms

import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MarkReadReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != ACTION_MARK_READ) return

    val threadId = intent.getLongExtra(Notifications.EXTRA_THREAD_ID, 0L)
    val address = intent.getStringExtra(Notifications.EXTRA_ADDRESS).orEmpty()
    val pending = goAsync()

    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        if (threadId > 0) {
          runCatching {
            context.contentResolver.update(
              Telephony.Sms.CONTENT_URI,
              ContentValues().apply {
                put(Telephony.Sms.READ, 1)
                put(Telephony.Sms.SEEN, 1)
              },
              "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
              arrayOf(threadId.toString()),
            )
          }
        }
        Notifications.cancel(context, threadId, address)
      } finally {
        pending.finish()
      }
    }
  }

  companion object {
    const val ACTION_MARK_READ = "com.demonlab.subly.action.MARK_READ"
  }
}
