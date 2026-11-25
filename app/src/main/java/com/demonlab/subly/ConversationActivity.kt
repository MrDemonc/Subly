package com.demonlab.subly

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.demonlab.subly.data.SettingsStore
import com.demonlab.subly.data.SmsRepository
import com.demonlab.subly.sms.Notifications
import com.demonlab.subly.ui.conversation.ConversationScreen
import com.demonlab.subly.ui.theme.SublyTheme
import com.demonlab.subly.util.createDefaultSmsIntent
import com.demonlab.subly.util.hasSmsPermissions
import com.demonlab.subly.util.isDefaultSmsApp

class ConversationActivity : ComponentActivity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    if (!hasSmsPermissions(this)) {
      finish()
      return
    }

    val threadId = intent.getLongExtra(Notifications.EXTRA_THREAD_ID, 0L)
    val address = intent.getStringExtra(Notifications.EXTRA_ADDRESS).orEmpty()

    setContent {
      val repository = remember { SmsRepository(applicationContext) }
      val settings = remember { SettingsStore(applicationContext) }
      var isDefaultSms by remember { mutableStateOf(isDefaultSmsApp(applicationContext)) }

      val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
      ) {
        isDefaultSms = isDefaultSmsApp(applicationContext)
      }

      val lifecycleOwner = LocalLifecycleOwner.current
      DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
          if (event == Lifecycle.Event.ON_RESUME) {
            if (!hasSmsPermissions(applicationContext)) {
              finish()
              return@LifecycleEventObserver
            }
            isDefaultSms = isDefaultSmsApp(applicationContext)
            settings.refresh()
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
      }

      val requestRole: () -> Unit = {
        val roleIntent = createDefaultSmsIntent(this)
        if (roleIntent != null) {
          roleLauncher.launch(roleIntent)
        } else {
          Toast.makeText(this, R.string.role_unavailable, Toast.LENGTH_LONG).show()
        }
      }

      SublyTheme(
        themeMode = settings.themeMode,
        dynamicColor = settings.dynamicColor,
      ) {
        ConversationScreen(
          repository = repository,
          isDefaultSms = isDefaultSms,
          threadId = threadId,
          address = address,
          onRequestDefaultSms = requestRole,
          onBack = { finish() },
        )
      }
    }
  }

  companion object {
    fun createIntent(context: Context, threadId: Long, address: String): Intent =
      Intent(context, ConversationActivity::class.java).apply {
        putExtra(Notifications.EXTRA_THREAD_ID, threadId)
        putExtra(Notifications.EXTRA_ADDRESS, address)
      }
  }
}
