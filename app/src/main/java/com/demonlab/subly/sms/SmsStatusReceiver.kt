package com.demonlab.subly.sms

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import androidx.core.net.toUri

class SmsStatusReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    val rowUri = intent.getStringExtra(SmsSender.EXTRA_ROW_URI) ?: return
    val success = resultCode == Activity.RESULT_OK
    val status = if (success) {
      Telephony.Sms.STATUS_COMPLETE
    } else {
      Telephony.Sms.STATUS_FAILED
    }

    runCatching {
      context.contentResolver.update(
        rowUri.toUri(),
        ContentValues().apply { put(Telephony.Sms.STATUS, status) },
        null,
        null,
      )
    }
  }
}
