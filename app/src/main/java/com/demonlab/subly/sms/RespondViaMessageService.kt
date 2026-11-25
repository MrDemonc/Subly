package com.demonlab.subly.sms

import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.demonlab.subly.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Responde a "Responder por mensaje" del marcador del sistema cuando Subly
 * es la app de SMS predeterminada.
 */
class RespondViaMessageService : Service() {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val body = intent?.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
    val address = intent?.data?.schemeSpecificPart
      ?.removePrefix("//")
      ?.substringBefore('?')
      ?.trim()
      .orEmpty()

    if (body.isEmpty() || address.isEmpty()) {
      stopSelf(startId)
      return START_NOT_STICKY
    }

    scope.launch {
      try {
        SmsSender.send(applicationContext, address, body).onFailure {
          Notifications.notifyError(
            applicationContext,
            getString(R.string.notification_reply_failed),
          )
        }
      } finally {
        stopSelf(startId)
      }
    }

    return START_NOT_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onDestroy() {
    scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
    super.onDestroy()
  }
}
