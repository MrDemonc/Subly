package com.demonlab.subly.ui.theme

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.demonlab.subly.data.SettingsStore

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SublyTheme(
  themeMode: Int,
  dynamicColor: Boolean,
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val darkTheme = when (themeMode) {
    SettingsStore.THEME_LIGHT -> false
    SettingsStore.THEME_DARK -> true
    else -> isSystemInDarkTheme()
  }

  val colorScheme = when {
    dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    darkTheme -> darkColorScheme()
    else -> expressiveLightColorScheme()
  }

  // Mantiene los iconos de las barras del sistema legibles incluso cuando el
  // usuario fuerza un tema distinto al del sistema.
  val view = LocalView.current
  val activity = remember(view) { view.context.findActivity() }
  DisposableEffect(activity, darkTheme) {
    activity?.enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.auto(
        Color.Transparent.toArgb(),
        Color.Transparent.toArgb(),
      ) { darkTheme },
      navigationBarStyle = SystemBarStyle.auto(
        Color.Transparent.toArgb(),
        Color.Transparent.toArgb(),
      ) { darkTheme },
    )
    onDispose { }
  }

  MaterialExpressiveTheme(
    colorScheme = colorScheme,
    typography = SublyTypography,
    shapes = SublyShapes,
    content = content,
  )
}

private tailrec fun Context.findActivity(): ComponentActivity? = when (this) {
  is ComponentActivity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}
