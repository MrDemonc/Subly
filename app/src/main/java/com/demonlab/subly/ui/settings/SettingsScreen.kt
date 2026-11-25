package com.demonlab.subly.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.os.Build
import com.demonlab.subly.BuildConfig
import com.demonlab.subly.R
import com.demonlab.subly.data.SettingsStore
import com.demonlab.subly.ui.components.SectionHeader
import com.demonlab.subly.ui.components.SettingsCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  settings: SettingsStore,
  isDefaultSms: Boolean,
  contactsGranted: Boolean,
  notificationsGranted: Boolean,
  onRequestDefaultSms: () -> Unit,
  onRequestContacts: () -> Unit,
  onRequestNotifications: () -> Unit,
  onOpenAppSettings: () -> Unit,
  onBack: () -> Unit,
) {
  var showLicense by rememberSaveable { mutableStateOf(false) }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.back),
            )
          }
        },
        title = { Text(stringResource(R.string.settings_title)) },
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.padding(innerPadding),
      contentPadding = androidx.compose.foundation.layout.PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 8.dp,
        bottom = 32.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      item {
        SectionHeader(stringResource(R.string.settings_appearance))
        SettingsCard {
          ListItem(
            leadingContent = { Icon(Icons.Rounded.Palette, contentDescription = null) },
            colors = transparentListItemColors(),
            content = { Text(stringResource(R.string.settings_theme)) },
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ThemeChip(
              label = stringResource(R.string.theme_system),
              selected = settings.themeMode == SettingsStore.THEME_SYSTEM,
              onClick = { settings.updateThemeMode(SettingsStore.THEME_SYSTEM) },
            )
            ThemeChip(
              label = stringResource(R.string.theme_light),
              selected = settings.themeMode == SettingsStore.THEME_LIGHT,
              onClick = { settings.updateThemeMode(SettingsStore.THEME_LIGHT) },
            )
            ThemeChip(
              label = stringResource(R.string.theme_dark),
              selected = settings.themeMode == SettingsStore.THEME_DARK,
              onClick = { settings.updateThemeMode(SettingsStore.THEME_DARK) },
            )
          }
          SettingDivider()
          ListItem(
            supportingContent = {
              Text(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                  stringResource(R.string.settings_dynamic_color_desc)
                } else {
                  stringResource(R.string.settings_dynamic_unavailable)
                },
              )
            },
            leadingContent = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
            trailingContent = {
              Switch(
                checked = settings.dynamicColor,
                onCheckedChange = settings::updateDynamicColor,
                enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
              )
            },
            colors = transparentListItemColors(),
            content = { Text(stringResource(R.string.settings_dynamic_color)) },
          )
        }
      }

      item {
        Spacer(Modifier.height(12.dp))
        SectionHeader(stringResource(R.string.settings_messaging))
        SettingsCard {
          ListItem(
            supportingContent = {
              Text(
                if (isDefaultSms) {
                  stringResource(R.string.settings_default_sms_active)
                } else {
                  stringResource(R.string.settings_default_sms_inactive)
                },
              )
            },
            leadingContent = { Icon(Icons.Rounded.Sms, contentDescription = null) },
            trailingContent = {
              if (isDefaultSms) {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
              } else {
                TextButton(onClick = onRequestDefaultSms) {
                  Text(stringResource(R.string.role_banner_action))
                }
              }
            },
            colors = transparentListItemColors(),
            content = { Text(stringResource(R.string.settings_default_sms)) },
          )
          SettingDivider()
          ListItem(
            supportingContent = {
              Text(
                if (contactsGranted) {
                  stringResource(R.string.settings_contacts_active)
                } else {
                  stringResource(R.string.settings_contacts_inactive)
                },
              )
            },
            leadingContent = { Icon(Icons.Rounded.Contacts, contentDescription = null) },
            trailingContent = {
              if (contactsGranted) {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
              } else {
                TextButton(onClick = onRequestContacts) {
                  Text(stringResource(R.string.settings_grant))
                }
              }
            },
            colors = transparentListItemColors(),
            content = { Text(stringResource(R.string.settings_contacts)) },
          )
          SettingDivider()
          ListItem(
            supportingContent = {
              Text(
                if (notificationsGranted) {
                  stringResource(R.string.settings_notifications_active)
                } else {
                  stringResource(R.string.settings_notifications_inactive)
                },
              )
            },
            leadingContent = { Icon(Icons.Rounded.Notifications, contentDescription = null) },
            trailingContent = {
              if (notificationsGranted) {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
              } else {
                TextButton(onClick = onRequestNotifications) {
                  Text(stringResource(R.string.settings_grant))
                }
              }
            },
            colors = transparentListItemColors(),
            content = { Text(stringResource(R.string.settings_notifications)) },
          )
          SettingDivider()
          ListItem(
            modifier = Modifier.clickable(onClick = onOpenAppSettings),
            supportingContent = { Text(stringResource(R.string.settings_system_desc)) },
            leadingContent = { Icon(Icons.Rounded.Settings, contentDescription = null) },
            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
            colors = transparentListItemColors(),
            content = { Text(stringResource(R.string.settings_system)) },
          )
        }
      }

      item {
        Spacer(Modifier.height(16.dp))
        Surface(
          shape = RoundedCornerShape(24.dp),
          color = MaterialTheme.colorScheme.tertiaryContainer,
          contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(Icons.Rounded.Info, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Column {
              Text(
                text = stringResource(R.string.settings_sms_only_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = stringResource(R.string.settings_sms_only_body),
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
        }
      }

      item {
        Spacer(Modifier.height(16.dp))
        SectionHeader(stringResource(R.string.settings_privacy))
        Surface(
          shape = RoundedCornerShape(26.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Rounded.WifiOff,
              contentDescription = null,
              modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column {
              Text(
                text = stringResource(R.string.settings_privacy_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.settings_privacy_body),
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
        }
      }

      item {
        Spacer(Modifier.height(16.dp))
        SectionHeader(stringResource(R.string.settings_about))
        SettingsCard {
          ListItem(
            supportingContent = {
              Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME))
            },
            leadingContent = { Icon(Icons.Rounded.Sms, contentDescription = null) },
            colors = transparentListItemColors(),
            content = { Text(stringResource(R.string.app_name)) },
          )
          SettingDivider()
          ListItem(
            modifier = Modifier.clickable { showLicense = true },
            supportingContent = { Text(stringResource(R.string.settings_license_name)) },
            leadingContent = { Icon(Icons.Rounded.Lock, contentDescription = null) },
            colors = transparentListItemColors(),
            content = { Text(stringResource(R.string.settings_license)) },
          )
          SettingDivider()
          ListItem(
            leadingContent = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
            colors = transparentListItemColors(),
            content = { Text(stringResource(R.string.settings_made_with)) },
          )
        }
      }
    }
  }

  if (showLicense) {
    AlertDialog(
      onDismissRequest = { showLicense = false },
      title = { Text(stringResource(R.string.settings_license_name)) },
      text = {
        Column(
          modifier = Modifier
            .heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState()),
        ) {
          Text(
            text = stringResource(R.string.settings_license_body),
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      },
      confirmButton = {
        TextButton(onClick = { showLicense = false }) {
          Text(stringResource(R.string.close))
        }
      },
    )
  }
}

@Composable
private fun ThemeChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = { Text(label) },
    shape = RoundedCornerShape(12.dp),
  )
}

@Composable
private fun SettingDivider() {
  HorizontalDivider(
    modifier = Modifier.padding(start = 16.dp),
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
  )
}

@Composable
private fun transparentListItemColors() = ListItemDefaults.colors(
  containerColor = Color.Transparent,
)
