package com.demonlab.subly

import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.demonlab.subly.data.SettingsStore
import com.demonlab.subly.data.SmsRepository
import com.demonlab.subly.ui.conversation.ConversationScreen
import com.demonlab.subly.ui.conversations.ConversationsScreen
import com.demonlab.subly.ui.newmessage.NewMessageScreen
import com.demonlab.subly.ui.onboarding.PermissionScreen
import com.demonlab.subly.ui.settings.SettingsScreen
import com.demonlab.subly.ui.theme.SublyTheme
import com.demonlab.subly.util.appSettingsIntent
import com.demonlab.subly.util.createDefaultSmsIntent
import com.demonlab.subly.util.hasContactsPermission
import com.demonlab.subly.util.hasNotificationsPermission
import com.demonlab.subly.util.hasSmsPermissions
import com.demonlab.subly.util.isDefaultSmsApp
import com.demonlab.subly.util.smsPermissionRequest

@Composable
fun SublyApp(
  incomingSms: IncomingSms?,
  onIncomingSmsHandled: () -> Unit,
) {
  val context = LocalContext.current
  val repository = remember { SmsRepository(context) }
  val settings = remember { SettingsStore(context) }

  var smsGranted by remember { mutableStateOf(hasSmsPermissions(context)) }
  var contactsGranted by remember { mutableStateOf(hasContactsPermission(context)) }
  var notificationsGranted by remember { mutableStateOf(hasNotificationsPermission(context)) }
  var isDefaultSms by remember { mutableStateOf(isDefaultSmsApp(context)) }
  var permissionRequested by rememberSaveable { mutableStateOf(false) }
  var dataRefreshToken by remember { mutableIntStateOf(0) }

  val smsPermissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestMultiplePermissions(),
  ) {
    permissionRequested = true
    smsGranted = hasSmsPermissions(context)
    notificationsGranted = hasNotificationsPermission(context)
  }

  val contactsLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) {
    contactsGranted = hasContactsPermission(context)
    repository.clearContactCache()
  }

  val notificationsLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) {
    notificationsGranted = hasNotificationsPermission(context)
  }

  val roleLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.StartActivityForResult(),
  ) {
    isDefaultSms = isDefaultSmsApp(context)
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        smsGranted = hasSmsPermissions(context)
        contactsGranted = hasContactsPermission(context)
        notificationsGranted = hasNotificationsPermission(context)
        isDefaultSms = isDefaultSmsApp(context)
        repository.clearContactCache()
        dataRefreshToken++
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val requestRole: () -> Unit = {
    val intent = createDefaultSmsIntent(context)
    if (intent != null) {
      roleLauncher.launch(intent)
    } else {
      Toast.makeText(context, R.string.role_unavailable, Toast.LENGTH_LONG).show()
    }
  }

  SublyTheme(
    themeMode = settings.themeMode,
    dynamicColor = settings.dynamicColor,
  ) {
    if (!smsGranted) {
      PermissionScreen(
        showSettingsHint = permissionRequested,
        onRequest = {
          permissionRequested = true
          smsPermissionLauncher.launch(smsPermissionRequest())
        },
        onOpenSettings = {
          runCatching { context.startActivity(appSettingsIntent(context)) }
        },
      )
    } else {
      AppNavigation(
        repository = repository,
        settings = settings,
        isDefaultSms = isDefaultSms,
        contactsGranted = contactsGranted,
        notificationsGranted = notificationsGranted,
        incomingSms = incomingSms,
        refreshToken = dataRefreshToken,
        onIncomingSmsHandled = onIncomingSmsHandled,
        onRequestDefaultSms = requestRole,
        onRequestContacts = { contactsLauncher.launch(android.Manifest.permission.READ_CONTACTS) },
        onRequestNotifications = {
          if (Build.VERSION.SDK_INT >= 33) {
            notificationsLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
          }
        },
        onOpenAppSettings = {
          runCatching { context.startActivity(appSettingsIntent(context)) }
        },
      )
    }
  }
}

@Composable
private fun AppNavigation(
  repository: SmsRepository,
  settings: SettingsStore,
  isDefaultSms: Boolean,
  contactsGranted: Boolean,
  notificationsGranted: Boolean,
  incomingSms: IncomingSms?,
  refreshToken: Int,
  onIncomingSmsHandled: () -> Unit,
  onRequestDefaultSms: () -> Unit,
  onRequestContacts: () -> Unit,
  onRequestNotifications: () -> Unit,
  onOpenAppSettings: () -> Unit,
) {
  val navController = rememberNavController()

  LaunchedEffect(incomingSms?.key) {
    val link = incomingSms ?: return@LaunchedEffect
    val route = if (link.threadId != null && link.threadId > 0) {
      conversationRoute(link.threadId, link.address)
    } else {
      newMessageRoute(link.address, link.body)
    }
    navController.navigate(route) { launchSingleTop = true }
    onIncomingSmsHandled()
  }

  NavHost(
    navController = navController,
    startDestination = "conversations",
  ) {
    composable("conversations") {
      ConversationsScreen(
        repository = repository,
        isDefaultSms = isDefaultSms,
        refreshToken = refreshToken,
        onRequestDefaultSms = onRequestDefaultSms,
        onOpenSettings = { navController.navigate("settings") },
        onOpenConversation = { threadId, address ->
          navController.navigate(conversationRoute(threadId, address))
        },
        onNewMessage = { navController.navigate(newMessageRoute("", "")) },
      )
    }

    composable(
      route = "conversation/{threadId}?address={address}",
      arguments = listOf(
        navArgument("threadId") { type = NavType.LongType },
        navArgument("address") {
          type = NavType.StringType
          defaultValue = ""
        },
      ),
    ) { entry ->
      val threadId = entry.arguments?.getLong("threadId") ?: 0L
      val address = entry.arguments?.getString("address").orEmpty()
      ConversationScreen(
        repository = repository,
        isDefaultSms = isDefaultSms,
        threadId = threadId,
        address = address,
        onRequestDefaultSms = onRequestDefaultSms,
        onBack = { navController.popBackStack() },
      )
    }

    composable(
      route = "new?address={address}&body={body}",
      arguments = listOf(
        navArgument("address") {
          type = NavType.StringType
          defaultValue = ""
        },
        navArgument("body") {
          type = NavType.StringType
          defaultValue = ""
        },
      ),
    ) { entry ->
      val address = entry.arguments?.getString("address").orEmpty()
      val body = entry.arguments?.getString("body").orEmpty()
      NewMessageScreen(
        repository = repository,
        initialAddress = address,
        initialBody = body,
        isDefaultSms = isDefaultSms,
        contactsGranted = contactsGranted,
        onRequestContacts = onRequestContacts,
        onRequestDefaultSms = onRequestDefaultSms,
        onSent = { threadId, sentAddress ->
          navController.navigate(conversationRoute(threadId, sentAddress)) {
            popUpTo("conversations")
            launchSingleTop = true
          }
        },
        onBack = { navController.popBackStack() },
      )
    }

    composable("settings") {
      SettingsScreen(
        settings = settings,
        isDefaultSms = isDefaultSms,
        contactsGranted = contactsGranted,
        notificationsGranted = notificationsGranted,
        onRequestDefaultSms = onRequestDefaultSms,
        onRequestContacts = onRequestContacts,
        onRequestNotifications = onRequestNotifications,
        onOpenAppSettings = onOpenAppSettings,
        onBack = { navController.popBackStack() },
      )
    }
  }
}

private fun conversationRoute(threadId: Long, address: String): String =
  "conversation/$threadId?address=${Uri.encode(address)}"

private fun newMessageRoute(address: String, body: String): String =
  "new?address=${Uri.encode(address)}&body=${Uri.encode(body)}"
