package com.demonlab.subly

import android.content.Context
import android.content.Intent
import android.os.Build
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
import com.demonlab.subly.ui.settings.SettingsScreen
import com.demonlab.subly.ui.theme.SublyTheme
import com.demonlab.subly.util.appSettingsIntent
import com.demonlab.subly.util.createDefaultSmsIntent
import com.demonlab.subly.util.hasContactsPermission
import com.demonlab.subly.util.hasNotificationsPermission
import com.demonlab.subly.util.hasSmsPermissions
import com.demonlab.subly.util.isDefaultSmsApp

class SettingsActivity : ComponentActivity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    if (!hasSmsPermissions(this)) {
      finish()
      return
    }

    setContent {
      val settings = remember { SettingsStore(applicationContext) }
      var isDefaultSms by remember { mutableStateOf(isDefaultSmsApp(applicationContext)) }
      var contactsGranted by remember { mutableStateOf(hasContactsPermission(applicationContext)) }
      var notificationsGranted by remember {
        mutableStateOf(hasNotificationsPermission(applicationContext))
      }

      val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
      ) {
        isDefaultSms = isDefaultSmsApp(applicationContext)
      }

      val contactsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
      ) {
        contactsGranted = hasContactsPermission(applicationContext)
      }

      val notificationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
      ) {
        notificationsGranted = hasNotificationsPermission(applicationContext)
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
            contactsGranted = hasContactsPermission(applicationContext)
            notificationsGranted = hasNotificationsPermission(applicationContext)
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
        SettingsScreen(
          settings = settings,
          isDefaultSms = isDefaultSms,
          contactsGranted = contactsGranted,
          notificationsGranted = notificationsGranted,
          onRequestDefaultSms = requestRole,
          onRequestContacts = { contactsLauncher.launch(android.Manifest.permission.READ_CONTACTS) },
          onRequestNotifications = {
            if (Build.VERSION.SDK_INT >= 33) {
              notificationsLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
          },
          onOpenAppSettings = {
            runCatching { startActivity(appSettingsIntent(this)) }
          },
          onBack = { finish() },
        )
      }
    }
  }

  companion object {
    fun createIntent(context: Context): Intent =
      Intent(context, SettingsActivity::class.java)
  }
}
