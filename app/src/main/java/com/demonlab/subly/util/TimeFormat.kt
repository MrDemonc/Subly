package com.demonlab.subly.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeFormat {

  private val zone: ZoneId
    get() = ZoneId.systemDefault()

  fun conversationTime(millis: Long): String {
    if (millis <= 0) return ""
    val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    return when {
      date == today -> clock(millis)
      date == today.minusDays(1) -> "Ayer"
      date.isAfter(today.minusDays(7)) ->
        format(millis, "EEE").replaceFirstChar { it.titlecase(locale()) }
      else -> format(millis, "d/M/yy")
    }
  }

  fun dayLabel(millis: Long): String {
    val date = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    return when {
      date == today -> "Hoy"
      date == today.minusDays(1) -> "Ayer"
      date.year == today.year ->
        format(millis, "EEEE d MMMM").replaceFirstChar { it.titlecase(locale()) }
      else -> format(millis, "d MMMM yyyy").replaceFirstChar { it.titlecase(locale()) }
    }
  }

  fun clock(millis: Long): String = format(millis, "HH:mm")

  private fun format(millis: Long, pattern: String): String =
    DateTimeFormatter.ofPattern(pattern, locale())
      .format(Instant.ofEpochMilli(millis).atZone(zone))

  private fun locale(): Locale = Locale.getDefault()
}
