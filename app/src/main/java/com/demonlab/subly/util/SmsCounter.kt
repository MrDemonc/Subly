package com.demonlab.subly.util

object SmsCounter {

  // Caracteres del alfabeto GSM 7-bit básico.
  private const val GSM_BASIC =
    "@£$¥èéùìòÇ\nØø\rÅåΔ_ΦΓΛΩΠΨΣΘΞÆæßÉ !\"#¤%&'()*+,-./0123456789:;<=>?" +
      "¡ABCDEFGHIJKLMNOPQRSTUVWXYZÄÖÑÜ§¿abcdefghijklmnopqrstuvwxyzäöñüà"

  fun isGsm7(text: String): Boolean = text.all { it in GSM_BASIC }

  fun parts(text: String): Int {
    if (text.isEmpty()) return 0
    return if (isGsm7(text)) {
      if (text.length <= 160) 1 else (text.length + 152) / 153
    } else {
      if (text.length <= 70) 1 else (text.length + 66) / 67
    }
  }
}
