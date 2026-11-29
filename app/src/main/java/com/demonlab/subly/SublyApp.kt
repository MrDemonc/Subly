package com.demonlab.subly

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import com.demonlab.subly.ui.conversations.ConversationsScreen
import com.demonlab.subly.ui.newmessage.NewMessageScreen
import com.demonlab.subly.ui.onboarding.PermissionScreen
import com.demonlab.subly.ui.theme.SublyTheme
import com.demonlab.subly.util.appSettingsIntent
import com.demonlab.subly.util.createDefaultSmsIntent
import com.demonlab.subly.util.hasContactsPermission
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
  var isDefaultSms by remember { mutableStateOf(isDefaultSmsApp(context)) }
  var permissionRequested by rememberSaveable { mutableStateOf(false) }
  var dataRefreshToken by remember { mutableIntStateOf(0) }

  val smsPermissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestMultiplePermissions(),
  ) {
    permissionRequested = true
    smsGranted = hasSmsPermissions(context)
  }

  val contactsLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) {
    contactsGranted = hasContactsPermission(context)
    repository.clearContactCache()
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
        isDefaultSms = isDefaultSmsApp(context)
        settings.refresh()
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
        isDefaultSms = isDefaultSms,
        contactsGranted = contactsGranted,
        incomingSms = incomingSms,
        refreshToken = dataRefreshToken,
        onIncomingSmsHandled = onIncomingSmsHandled,
        onRequestDefaultSms = requestRole,
        onRequestContacts = { contactsLauncher.launch(android.Manifest.permission.READ_CONTACTS) },
      )
    }
  }
}

@Composable
private fun AppNavigation(
  repository: SmsRepository,
  isDefaultSms: Boolean,
  contactsGranted: Boolean,
  incomingSms: IncomingSms?,
  refreshToken: Int,
  onIncomingSmsHandled: () -> Unit,
  onRequestDefaultSms: () -> Unit,
  onRequestContacts: () -> Unit,
) {
  val context = LocalContext.current
  val navController = rememberNavController()

  LaunchedEffect(incomingSms?.key) {
    val link = incomingSms ?: return@LaunchedEffect
    if (link.threadId != null && link.threadId > 0) {
      context.startActivity(ConversationActivity.createIntent(context, link.threadId, link.address))
    } else {
      navController.navigate(newMessageRoute(link.address, link.body)) { launchSingleTop = true }
    }
    onIncomingSmsHandled()
  }

  val emphasizedDecelerate = remember { CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f) }

  NavHost(
    navController = navController,
    startDestination = "conversations",
  ) {
    composable(
      route = "conversations",
      exitTransition = {
        fadeOut(
          animationSpec = tween(320, easing = FastOutSlowInEasing),
          targetAlpha = 0.85f,
        )
      },
      popEnterTransition = {
        fadeIn(
          animationSpec = tween(320, easing = FastOutSlowInEasing),
          initialAlpha = 0.85f,
        )
      },
    ) {
      ConversationsScreen(
        repository = repository,
        isDefaultSms = isDefaultSms,
        refreshToken = refreshToken,
        onRequestDefaultSms = onRequestDefaultSms,
        onOpenSettings = { context.startActivity(SettingsActivity.createIntent(context)) },
        onOpenConversation = { threadId, address ->
          context.startActivity(ConversationActivity.createIntent(context, threadId, address))
        },
        onNewMessage = { navController.navigate(newMessageRoute("", "")) },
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
      enterTransition = {
        slideInVertically(
          animationSpec = tween(340, easing = emphasizedDecelerate),
          initialOffsetY = { fullHeight -> fullHeight },
        )
      },
      exitTransition = {
        fadeOut(animationSpec = tween(220))
      },
      popEnterTransition = {
        fadeIn(animationSpec = tween(220))
      },
      popExitTransition = {
        slideOutVertically(
          animationSpec = tween(320, easing = FastOutSlowInEasing),
          targetOffsetY = { fullHeight -> fullHeight },
        )
      },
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
          navController.popBackStack("conversations", inclusive = false)
          context.startActivity(ConversationActivity.createIntent(context, threadId, sentAddress))
        },
        onBack = { navController.popBackStack() },
      )
    }
  }
}

private fun newMessageRoute(address: String, body: String): String =
  "new?address=${Uri.encode(address)}&body=${Uri.encode(body)}"
