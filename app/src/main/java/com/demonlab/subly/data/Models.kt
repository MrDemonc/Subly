package com.demonlab.subly.data

import android.content.ContentUris
import android.net.Uri
import android.provider.Telephony

data class Conversation(
  val threadId: Long,
  val address: String,
  val snippet: String,
  val date: Long,
  val unreadCount: Int,
  val lastType: Int,
  val displayName: String? = null,
  val hasMms: Boolean = false,
) {
  val title: String
    get() = displayName?.takeIf { it.isNotBlank() } ?: address

  val isOutgoing: Boolean
    get() = lastType == Telephony.Sms.MESSAGE_TYPE_SENT ||
      lastType == Telephony.Sms.MESSAGE_TYPE_OUTBOX ||
      lastType == Telephony.Sms.MESSAGE_TYPE_FAILED
}

data class MmsPart(
  val id: Long,
  val contentType: String,
  val text: String? = null,
  val fileName: String? = null,
) {
  val contentUri: Uri
    get() = ContentUris.withAppendedId(Telephony.Mms.Part.CONTENT_URI, id)

  val isImage: Boolean
    get() = contentType.startsWith("image/", ignoreCase = true)

  val isVideo: Boolean
    get() = contentType.startsWith("video/", ignoreCase = true)

  val isAudio: Boolean
    get() = contentType.startsWith("audio/", ignoreCase = true)

  val isText: Boolean
    get() = contentType.equals("text/plain", ignoreCase = true)

  val isSmil: Boolean
    get() = contentType.equals("application/smil", ignoreCase = true)

  val isAttachment: Boolean
    get() = !isText && !isSmil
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
  val isMms: Boolean = false,
  val subject: String? = null,
  val parts: List<MmsPart> = emptyList(),
  val isPendingDownload: Boolean = false,
) {
  val uniqueKey: String
    get() = if (isMms) "mms-$id" else "sms-$id"

  val attachments: List<MmsPart>
    get() = parts.filter { it.isAttachment }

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
  val label: String? = null,
  val starred: Boolean = false,
)
