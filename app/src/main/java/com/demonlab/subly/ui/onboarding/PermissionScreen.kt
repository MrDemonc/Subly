package com.demonlab.subly.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.demonlab.subly.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PermissionScreen(
  showSettingsHint: Boolean,
  onRequest: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  val colorScheme = MaterialTheme.colorScheme
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          listOf(
            colorScheme.primaryContainer.copy(alpha = 0.85f),
            colorScheme.background,
            colorScheme.background,
          ),
        ),
      ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 28.dp, vertical = 32.dp),
    ) {
      Spacer(Modifier.height(16.dp))
      Box(
        modifier = Modifier
          .size(132.dp)
          .clip(MaterialShapes.Cookie9Sided.toShape())
          .background(colorScheme.primary),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Forum,
          contentDescription = null,
          tint = colorScheme.onPrimary,
          modifier = Modifier.size(64.dp),
        )
      }

      Spacer(Modifier.height(28.dp))
      Text(
        text = stringResource(R.string.onboarding_hero_title),
        style = MaterialTheme.typography.displaySmall,
        fontWeight = FontWeight.Bold,
        color = colorScheme.onBackground,
      )
      Spacer(Modifier.height(12.dp))
      Text(
        text = stringResource(R.string.onboarding_hero_body),
        style = MaterialTheme.typography.bodyLarge,
        color = colorScheme.onSurfaceVariant,
      )

      Spacer(Modifier.height(32.dp))
      FeaturePoint(
        icon = Icons.Rounded.Shield,
        title = stringResource(R.string.onboarding_point_private_title),
        body = stringResource(R.string.onboarding_point_private_body),
      )
      Spacer(Modifier.height(20.dp))
      FeaturePoint(
        icon = Icons.Rounded.Code,
        title = stringResource(R.string.onboarding_point_open_title),
        body = stringResource(R.string.onboarding_point_open_body),
      )
      Spacer(Modifier.height(20.dp))
      FeaturePoint(
        icon = Icons.Rounded.AutoAwesome,
        title = stringResource(R.string.onboarding_point_simple_title),
        body = stringResource(R.string.onboarding_point_simple_body),
      )

      Spacer(Modifier.height(36.dp))
      Button(
        onClick = onRequest,
        modifier = Modifier
          .fillMaxWidth()
          .height(58.dp),
        shape = RoundedCornerShape(22.dp),
      ) {
        Text(
          text = stringResource(R.string.onboarding_allow),
          style = MaterialTheme.typography.titleMedium,
        )
      }
      TextButton(
        onClick = onOpenSettings,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(stringResource(R.string.onboarding_open_settings))
      }
      if (showSettingsHint) {
        Text(
          text = stringResource(R.string.onboarding_permission_denied),
          style = MaterialTheme.typography.bodySmall,
          color = colorScheme.error,
        )
      }
      Spacer(Modifier.height(16.dp))
      Text(
        text = stringResource(R.string.app_tagline),
        style = MaterialTheme.typography.labelMedium,
        color = colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun FeaturePoint(
  icon: ImageVector,
  title: String,
  body: String,
) {
  Row(verticalAlignment = Alignment.Top) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      modifier = Modifier.size(44.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(22.dp),
        )
      }
    }
    Spacer(Modifier.width(14.dp))
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = body,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
