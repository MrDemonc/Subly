package com.demonlab.subly.data

import android.provider.Telephony

data class Conversation(
  val threadId: Long,
  val address: String,
  val snippet: String,
  val date: Long,
  val unreadCount: Int,
  val lastType: Int,
  val displayName: String? = null,
) {
  val title: String
    get() = displayName?.takeIf { it.isNotBlank() } ?: address

  val isOutgoing: Boolean
    get() = lastType == Telephony.Sms.MESSAGE_TYPE_SENT ||
      lastType == Telephony.Sms.MESSAGE_TYPE_OUTBOX ||
      lastType == Telephony.Sms.MESSAGE_TYPE_FAILED
}

data class Message(
  val id: Long,
  val threadId: Long,
  val address: String,
  val body: String,
  val date: Long,
  val type: Int,
  val read: Boolean,
  val status: Int,
) {
  val isOutgoing: Boolean
    get() = type == Telephony.Sms.MESSAGE_TYPE_SENT ||
      type == Telephony.Sms.MESSAGE_TYPE_OUTBOX ||
      type == Telephony.Sms.MESSAGE_TYPE_FAILED

  val isFailed: Boolean
    get() = type == Telephony.Sms.MESSAGE_TYPE_FAILED ||
      status == Telephony.Sms.STATUS_FAILED

  val isPending: Boolean
    get() = !isFailed && (type == Telephony.Sms.MESSAGE_TYPE_OUTBOX ||
      status == Telephony.Sms.STATUS_PENDING)
}

data class ContactSuggestion(
  val name: String,
  val number: String,
)
