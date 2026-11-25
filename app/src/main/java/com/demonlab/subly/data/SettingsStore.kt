package com.demonlab.subly.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

class SettingsStore(context: Context) {

  private val prefs = context.applicationContext.getSharedPreferences(
    "subly_settings",
    Context.MODE_PRIVATE,
  )

  var themeMode by mutableIntStateOf(prefs.getInt(KEY_THEME, THEME_SYSTEM))
    private set

  var dynamicColor by mutableStateOf(prefs.getBoolean(KEY_DYNAMIC_COLOR, true))
    private set

  fun updateThemeMode(mode: Int) {
    themeMode = mode
    prefs.edit { putInt(KEY_THEME, mode) }
  }

  fun updateDynamicColor(enabled: Boolean) {
    dynamicColor = enabled
    prefs.edit { putBoolean(KEY_DYNAMIC_COLOR, enabled) }
  }

  fun refresh() {
    themeMode = prefs.getInt(KEY_THEME, THEME_SYSTEM)
    dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, true)
  }

  companion object {
    const val THEME_SYSTEM = 0
    const val THEME_LIGHT = 1
    const val THEME_DARK = 2

    private const val KEY_THEME = "theme_mode"
    private const val KEY_DYNAMIC_COLOR = "dynamic_color"
  }
}
