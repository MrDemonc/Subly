package com.demonlab.subly

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.demonlab.subly.sms.Notifications

data class IncomingSms(
  val threadId: Long?,
  val address: String,
  val body: String,
  val key: Long = System.nanoTime(),
)

class MainActivity : ComponentActivity() {

  private var incomingSms by mutableStateOf<IncomingSms?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    handleIntent(intent)

    setContent {
      SublyApp(
        incomingSms = incomingSms,
        onIncomingSmsHandled = { incomingSms = null },
      )
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleIntent(intent)
  }

  private fun handleIntent(intent: Intent?) {
    if (intent == null) return

    if (intent.action == Intent.ACTION_SENDTO) {
      val data = intent.data ?: return
      val address = data.schemeSpecificPart
        ?.removePrefix("//")
        ?.substringBefore('?')
        ?.substringBefore(',')
        ?.trim()
        .orEmpty()
      val body = intent.getStringExtra("sms_body")
        ?: intent.getStringExtra(Intent.EXTRA_TEXT)
        ?: data.getQueryParameter("body")
        ?: ""
      incomingSms = IncomingSms(threadId = null, address = address, body = body)
      return
    }

    val threadId = intent.getLongExtra(Notifications.EXTRA_THREAD_ID, -1L)
    val address = intent.getStringExtra(Notifications.EXTRA_ADDRESS).orEmpty()
    if (threadId > 0) {
      incomingSms = IncomingSms(threadId = threadId, address = address, body = "")
    }
  }
}
