package com.demonlab.subly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val avatarPalettes = listOf(
  listOf(Color(0xFF5B4CF5), Color(0xFF9B8CFF)),
  listOf(Color(0xFF00796B), Color(0xFF4DD0C4)),
  listOf(Color(0xFFC2410C), Color(0xFFFF8A65)),
  listOf(Color(0xFF8E24AA), Color(0xFFE17BEF)),
  listOf(Color(0xFF1565C0), Color(0xFF64B5F6)),
  listOf(Color(0xFF00695C), Color(0xFF80CBC4)),
  listOf(Color(0xFFB45309), Color(0xFFFFCA28)),
  listOf(Color(0xFF9D174D), Color(0xFFF48FB1)),
)

@Composable
fun ConversationAvatar(
  name: String?,
  address: String,
  modifier: Modifier = Modifier,
  size: Dp = 52.dp,
) {
  val palette = avatarPalettes[(address.hashCode() and 0x7FFFFFFF) % avatarPalettes.size]
  Box(
    modifier = modifier
      .size(size)
      .clip(CircleShape)
      .background(Brush.linearGradient(palette)),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = initials(name, address),
      color = Color.White,
      fontWeight = FontWeight.Bold,
      fontSize = (size.value * 0.34f).sp,
      letterSpacing = 0.5.sp,
    )
  }
}

private fun initials(name: String?, address: String): String {
  val cleanName = name?.trim().orEmpty()
  if (cleanName.isNotEmpty()) {
    val parts = cleanName.split(' ').filter { it.isNotBlank() }
    val letters = when {
      parts.size >= 2 -> "${parts.first().first()}${parts.last().first()}"
      else -> parts.first().take(2)
    }
    return letters.uppercase().take(2)
  }

  val digits = address.filter { it.isLetterOrDigit() }
  return digits.takeLast(2).uppercase().ifEmpty { "?" }
}
