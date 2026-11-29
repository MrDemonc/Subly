package com.demonlab.subly.data

import android.content.ContentValues
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import androidx.core.net.toUri
import com.demonlab.subly.R
import java.nio.charset.Charset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.withContext

class SmsRepository(context: Context) {

  private val appContext = context.applicationContext
  private val resolver = appContext.contentResolver

  val contacts = ContactResolver(appContext)

  /**
   * Emite cada vez que cambia el historial de SMS o MMS del sistema.
   */
  @OptIn(FlowPreview::class)
  fun observeChanges(): Flow<Unit> = callbackFlow {
    val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
      override fun onChange(selfChange: Boolean) {
        trySend(Unit)
      }
    }
    resolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, observer)
    runCatching { resolver.registerContentObserver(Telephony.Mms.CONTENT_URI, true, observer) }
    resolver.registerContentObserver(Telephony.Threads.CONTENT_URI, true, observer)
    runCatching { resolver.registerContentObserver(Telephony.MmsSms.CONTENT_URI, true, observer) }
    trySend(Unit)
    awaitClose { resolver.unregisterContentObserver(observer) }
  }.debounce(150).conflate()

  suspend fun loadConversations(): List<Conversation> = withContext(Dispatchers.IO) {
    val conversations = LinkedHashMap<Long, Conversation>()
    loadSmsConversations(conversations)
    mergeMmsConversations(conversations)

    val allAddresses = conversations.values
      .flatMap { splitAddresses(it.address) }
      .distinct()
    val names = contacts.resolveNames(allAddresses)

    conversations.values
      .map { conv ->
        val parts = splitAddresses(conv.address)
        val resolvedName = if (parts.size > 1) {
          parts.joinToString(", ") { number -> names[number]?.takeIf { it.isNotBlank() } ?: number }
        } else {
          names[conv.address]
        }
        conv.copy(displayName = resolvedName)
      }
      .sortedByDescending { it.date }
  }

  private fun loadSmsConversations(conversations: LinkedHashMap<Long, Conversation>) {
    val projection = arrayOf(
      Telephony.Sms._ID,
      Telephony.Sms.THREAD_ID,
      Telephony.Sms.ADDRESS,
      Telephony.Sms.BODY,
      Telephony.Sms.DATE,
      Telephony.Sms.TYPE,
      Telephony.Sms.READ,
    )

    val cursor = runCatching {
      resolver.query(
        Telephony.Sms.CONTENT_URI,
        projection,
        null,
        null,
        "${Telephony.Sms.DATE} DESC LIMIT 6000",
      )
    }.getOrNull() ?: resolver.query(
      Telephony.Sms.CONTENT_URI,
      projection,
      null,
      null,
      "${Telephony.Sms.DATE} DESC",
    )

    cursor?.use { c ->
      val threadIndex = c.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
      val addressIndex = c.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
      val bodyIndex = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
      val dateIndex = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
      val typeIndex = c.getColumnIndexOrThrow(Telephony.Sms.TYPE)
      val readIndex = c.getColumnIndexOrThrow(Telephony.Sms.READ)

      while (c.moveToNext()) {
        val threadId = c.getLong(threadIndex)
        if (threadId <= 0) continue

        val address = c.getString(addressIndex)?.trim().orEmpty()
        if (address.isEmpty()) continue

        val type = c.getInt(typeIndex)
        val unread = if (type == Telephony.Sms.MESSAGE_TYPE_INBOX && c.getInt(readIndex) == 0) 1 else 0
        val existing = conversations[threadId]

        if (existing == null) {
          conversations[threadId] = Conversation(
            threadId = threadId,
            address = address,
            snippet = c.getString(bodyIndex).orEmpty().replace('\n', ' ').trim(),
            date = c.getLong(dateIndex),
            unreadCount = unread,
            lastType = type,
          )
        } else if (unread > 0) {
          conversations[threadId] = existing.copy(unreadCount = existing.unreadCount + unread)
        }
      }
    }
  }

  private data class MmsHeader(
    val id: Long,
    val threadId: Long,
    val dateMillis: Long,
    val box: Int,
    val messageType: Int,
    val subject: String?,
  )

  private fun mergeMmsConversations(conversations: LinkedHashMap<Long, Conversation>) {
    val projection = arrayOf(
      Telephony.Mms._ID,
      Telephony.Mms.THREAD_ID,
      Telephony.Mms.DATE,
      Telephony.Mms.MESSAGE_BOX,
      Telephony.Mms.READ,
      Telephony.Mms.SUBJECT,
      Telephony.Mms.SUBJECT_CHARSET,
      Telephony.Mms.MESSAGE_TYPE,
    )

    val latestMmsByThread = LinkedHashMap<Long, MmsHeader>()
    val unreadMmsByThread = HashMap<Long, Int>()

    runCatching {
      val cursor = runCatching {
        resolver.query(
          Telephony.Mms.CONTENT_URI,
          projection,
          "${Telephony.Mms.MESSAGE_BOX} != ?",
          arrayOf(Telephony.Mms.MESSAGE_BOX_DRAFTS.toString()),
          "${Telephony.Mms.DATE} DESC LIMIT 2000",
        )
      }.getOrNull() ?: resolver.query(
        Telephony.Mms.CONTENT_URI,
        projection,
        "${Telephony.Mms.MESSAGE_BOX} != ?",
        arrayOf(Telephony.Mms.MESSAGE_BOX_DRAFTS.toString()),
        "${Telephony.Mms.DATE} DESC",
      )

      cursor?.use { c ->
        val idIndex = c.getColumnIndexOrThrow(Telephony.Mms._ID)
        val threadIndex = c.getColumnIndexOrThrow(Telephony.Mms.THREAD_ID)
        val dateIndex = c.getColumnIndexOrThrow(Telephony.Mms.DATE)
        val boxIndex = c.getColumnIndexOrThrow(Telephony.Mms.MESSAGE_BOX)
        val readIndex = c.getColumnIndexOrThrow(Telephony.Mms.READ)
        val subjectIndex = c.getColumnIndexOrThrow(Telephony.Mms.SUBJECT)
        val charsetIndex = c.getColumnIndexOrThrow(Telephony.Mms.SUBJECT_CHARSET)
        val mTypeIndex = c.getColumnIndexOrThrow(Telephony.Mms.MESSAGE_TYPE)

        while (c.moveToNext()) {
          val threadId = c.getLong(threadIndex)
          if (threadId <= 0) continue

          val box = c.getInt(boxIndex)
          if (box == Telephony.Mms.MESSAGE_BOX_INBOX && c.getInt(readIndex) == 0) {
            unreadMmsByThread[threadId] = (unreadMmsByThread[threadId] ?: 0) + 1
          }

          if (!latestMmsByThread.containsKey(threadId)) {
            latestMmsByThread[threadId] = MmsHeader(
              id = c.getLong(idIndex),
              threadId = threadId,
              dateMillis = c.getLong(dateIndex) * 1000L,
              box = box,
              messageType = c.getInt(mTypeIndex),
              subject = decodeMmsSubject(c.getString(subjectIndex), c.getInt(charsetIndex)),
            )
          }
        }
      }
    }

    unreadMmsByThread.forEach { (threadId, mmsUnread) ->
      val existing = conversations[threadId]
      if (existing != null && mmsUnread > 0) {
        conversations[threadId] = existing.copy(unreadCount = existing.unreadCount + mmsUnread)
      }
    }

    latestMmsByThread.forEach { (threadId, mms) ->
      val existing = conversations[threadId]
      if (existing == null || mms.dateMillis >= existing.date) {
        val parts = loadMmsParts(listOf(mms.id))[mms.id].orEmpty()
        val addresses = loadMmsPeerAddresses(mms.id, mms.box)
        val address = addresses.joinToString(", ")
          .ifBlank { existing?.address.orEmpty() }
          .ifBlank { appContext.getString(R.string.unknown_sender) }
        val isPendingDownload = mms.messageType == MMS_TYPE_NOTIFICATION_IND &&
          parts.none { !it.isSmil }
        val snippet = buildMmsSnippet(mms.subject, parts, isPendingDownload)

        conversations[threadId] = Conversation(
          threadId = threadId,
          address = address,
          snippet = snippet,
          date = mms.dateMillis,
          unreadCount = existing?.unreadCount ?: (unreadMmsByThread[threadId] ?: 0),
          lastType = mapMmsBoxToSmsType(mms.box),
          hasMms = true,
        )
      } else if (!existing.hasMms) {
        conversations[threadId] = existing.copy(hasMms = true)
      }
    }
  }

  suspend fun loadMessages(threadId: Long, fallbackAddress: String = ""): List<Message> =
    withContext(Dispatchers.IO) {
      if (threadId <= 0 && fallbackAddress.isBlank()) return@withContext emptyList()

      val smsMessages = loadSmsMessages(threadId, fallbackAddress)
      val mmsMessages = if (threadId > 0) loadMmsMessages(threadId, fallbackAddress) else emptyList()

      (smsMessages + mmsMessages).sortedWith(
        compareBy<Message>({ it.date }, { if (it.isMms) 1 else 0 }, { it.id }),
      )
    }

  private fun loadSmsMessages(threadId: Long, fallbackAddress: String): List<Message> {
    val selection: String
    val args: Array<String>
    if (threadId > 0) {
      selection = "${Telephony.Sms.THREAD_ID} = ?"
      args = arrayOf(threadId.toString())
    } else {
      selection = "${Telephony.Sms.ADDRESS} = ?"
      args = arrayOf(fallbackAddress)
    }

    val projection = arrayOf(
      Telephony.Sms._ID,
      Telephony.Sms.THREAD_ID,
      Telephony.Sms.ADDRESS,
      Telephony.Sms.BODY,
      Telephony.Sms.DATE,
      Telephony.Sms.TYPE,
      Telephony.Sms.READ,
      Telephony.Sms.STATUS,
    )

    val messages = mutableListOf<Message>()
    resolver.query(
      Telephony.Sms.CONTENT_URI,
      projection,
      selection,
      args,
      "${Telephony.Sms.DATE} ASC, ${Telephony.Sms._ID} ASC",
    )?.use { c ->
      val idIndex = c.getColumnIndexOrThrow(Telephony.Sms._ID)
      val threadIndex = c.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
      val addressIndex = c.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
      val bodyIndex = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
      val dateIndex = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
      val typeIndex = c.getColumnIndexOrThrow(Telephony.Sms.TYPE)
      val readIndex = c.getColumnIndexOrThrow(Telephony.Sms.READ)
      val statusIndex = c.getColumnIndexOrThrow(Telephony.Sms.STATUS)

      while (c.moveToNext()) {
        messages += Message(
          id = c.getLong(idIndex),
          threadId = c.getLong(threadIndex),
          address = c.getString(addressIndex)?.takeIf { it.isNotBlank() } ?: fallbackAddress,
          body = c.getString(bodyIndex).orEmpty(),
          date = c.getLong(dateIndex),
          type = c.getInt(typeIndex),
          read = c.getInt(readIndex) == 1,
          status = c.getInt(statusIndex),
        )
      }
    }
    return messages
  }

  private fun loadMmsMessages(threadId: Long, fallbackAddress: String): List<Message> {
    val projection = arrayOf(
      Telephony.Mms._ID,
      Telephony.Mms.THREAD_ID,
      Telephony.Mms.DATE,
      Telephony.Mms.MESSAGE_BOX,
      Telephony.Mms.READ,
      Telephony.Mms.STATUS,
      Telephony.Mms.SUBJECT,
      Telephony.Mms.SUBJECT_CHARSET,
      Telephony.Mms.MESSAGE_TYPE,
    )

    val headers = mutableListOf<Pair<MmsHeader, Pair<Boolean, Int>>>()
    runCatching {
      resolver.query(
        Telephony.Mms.CONTENT_URI,
        projection,
        "${Telephony.Mms.THREAD_ID} = ? AND ${Telephony.Mms.MESSAGE_BOX} != ?",
        arrayOf(threadId.toString(), Telephony.Mms.MESSAGE_BOX_DRAFTS.toString()),
        "${Telephony.Mms.DATE} ASC, ${Telephony.Mms._ID} ASC",
      )?.use { c ->
        val idIndex = c.getColumnIndexOrThrow(Telephony.Mms._ID)
        val threadIndex = c.getColumnIndexOrThrow(Telephony.Mms.THREAD_ID)
        val dateIndex = c.getColumnIndexOrThrow(Telephony.Mms.DATE)
        val boxIndex = c.getColumnIndexOrThrow(Telephony.Mms.MESSAGE_BOX)
        val readIndex = c.getColumnIndexOrThrow(Telephony.Mms.READ)
        val statusIndex = c.getColumnIndexOrThrow(Telephony.Mms.STATUS)
        val subjectIndex = c.getColumnIndexOrThrow(Telephony.Mms.SUBJECT)
        val charsetIndex = c.getColumnIndexOrThrow(Telephony.Mms.SUBJECT_CHARSET)
        val mTypeIndex = c.getColumnIndexOrThrow(Telephony.Mms.MESSAGE_TYPE)

        while (c.moveToNext()) {
          val header = MmsHeader(
            id = c.getLong(idIndex),
            threadId = c.getLong(threadIndex),
            dateMillis = c.getLong(dateIndex) * 1000L,
            box = c.getInt(boxIndex),
            messageType = c.getInt(mTypeIndex),
            subject = decodeMmsSubject(c.getString(subjectIndex), c.getInt(charsetIndex)),
          )
          val read = c.getInt(readIndex) == 1
          val status = c.getInt(statusIndex)
          headers += header to (read to status)
        }
      }
    }

    if (headers.isEmpty()) return emptyList()

    val partsByMms = loadMmsParts(headers.map { it.first.id })
    return headers.map { (header, readAndStatus) ->
      val parts = partsByMms[header.id].orEmpty()
      val textBody = parts
        .filter { it.isText && !it.text.isNullOrBlank() }
        .joinToString("\n") { it.text.orEmpty() }
      val peerAddresses = loadMmsPeerAddresses(header.id, header.box)
      val address = peerAddresses.joinToString(", ")
        .ifBlank { fallbackAddress }
      val isPendingDownload = header.messageType == MMS_TYPE_NOTIFICATION_IND &&
        parts.none { !it.isSmil }

      Message(
        id = header.id,
        threadId = header.threadId,
        address = address,
        body = textBody,
        date = header.dateMillis,
        type = mapMmsBoxToSmsType(header.box),
        read = readAndStatus.first,
        status = if (readAndStatus.second == Telephony.Sms.STATUS_FAILED) {
          Telephony.Sms.STATUS_FAILED
        } else {
          Telephony.Sms.STATUS_NONE
        },
        isMms = true,
        subject = header.subject,
        parts = parts,
        isPendingDownload = isPendingDownload,
      )
    }
  }

  private fun loadMmsParts(mmsIds: List<Long>): Map<Long, List<MmsPart>> {
    if (mmsIds.isEmpty()) return emptyMap()

    val result = HashMap<Long, MutableList<MmsPart>>()
    val projection = arrayOf(
      Telephony.Mms.Part._ID,
      Telephony.Mms.Part.MSG_ID,
      Telephony.Mms.Part.CONTENT_TYPE,
      Telephony.Mms.Part.TEXT,
      Telephony.Mms.Part.NAME,
      Telephony.Mms.Part.FILENAME,
      Telephony.Mms.Part._DATA,
    )

    mmsIds.chunked(200).forEach { chunk ->
      val placeholders = chunk.joinToString(",") { "?" }
      val args = chunk.map { it.toString() }.toTypedArray()
      runCatching {
        resolver.query(
          Telephony.Mms.Part.CONTENT_URI,
          projection,
          "${Telephony.Mms.Part.MSG_ID} IN ($placeholders)",
          args,
          "${Telephony.Mms.Part._ID} ASC",
        )?.use { c ->
          val idIndex = c.getColumnIndexOrThrow(Telephony.Mms.Part._ID)
          val msgIdIndex = c.getColumnIndexOrThrow(Telephony.Mms.Part.MSG_ID)
          val ctIndex = c.getColumnIndexOrThrow(Telephony.Mms.Part.CONTENT_TYPE)
          val textIndex = c.getColumnIndexOrThrow(Telephony.Mms.Part.TEXT)
          val nameIndex = c.getColumnIndexOrThrow(Telephony.Mms.Part.NAME)
          val fnIndex = c.getColumnIndexOrThrow(Telephony.Mms.Part.FILENAME)
          val dataIndex = c.getColumnIndexOrThrow(Telephony.Mms.Part._DATA)

          while (c.moveToNext()) {
            val partId = c.getLong(idIndex)
            val msgId = c.getLong(msgIdIndex)
            val contentType = c.getString(ctIndex)?.trim().orEmpty()
            if (contentType.isEmpty()) continue

            val inlineText = c.getString(textIndex)
            val dataPath = c.getString(dataIndex)
            val text = when {
              !contentType.equals("text/plain", ignoreCase = true) -> inlineText
              !inlineText.isNullOrEmpty() -> inlineText
              !dataPath.isNullOrBlank() -> readPartText(partId)
              else -> inlineText
            }
            val fileName = c.getString(fnIndex)?.takeIf { it.isNotBlank() }
              ?: c.getString(nameIndex)?.takeIf { it.isNotBlank() }

            result.getOrPut(msgId) { mutableListOf() } += MmsPart(
              id = partId,
              contentType = contentType,
              text = text,
              fileName = fileName,
            )
          }
        }
      }
    }

    return result
  }

  private fun readPartText(partId: Long): String? = runCatching {
    val uri = android.content.ContentUris.withAppendedId(Telephony.Mms.Part.CONTENT_URI, partId)
    resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
  }.getOrNull()

  private fun loadMmsPeerAddresses(mmsId: Long, box: Int): List<String> {
    val addrUri: Uri = "content://mms/$mmsId/addr".toUri()
    val desiredType = if (box == Telephony.Mms.MESSAGE_BOX_INBOX) MMS_ADDR_FROM else MMS_ADDR_TO
    val all = mutableListOf<Pair<Int, String>>()

    runCatching {
      resolver.query(
        addrUri,
        arrayOf(Telephony.Mms.Addr.ADDRESS, Telephony.Mms.Addr.TYPE),
        null,
        null,
        null,
      )?.use { c ->
        val addressIndex = c.getColumnIndexOrThrow(Telephony.Mms.Addr.ADDRESS)
        val typeIndex = c.getColumnIndexOrThrow(Telephony.Mms.Addr.TYPE)
        while (c.moveToNext()) {
          val address = c.getString(addressIndex)?.trim().orEmpty()
          if (address.isEmpty() || address == INSERT_ADDRESS_TOKEN) continue
          all += c.getInt(typeIndex) to address
        }
      }
    }

    val preferred = all.filter { it.first == desiredType }.map { it.second }.distinct()
    return preferred.ifEmpty { all.map { it.second }.distinct() }
  }

  private fun buildMmsSnippet(
    subject: String?,
    parts: List<MmsPart>,
    isPendingDownload: Boolean,
  ): String {
    val text = parts.firstOrNull { it.isText && !it.text.isNullOrBlank() }
      ?.text
      ?.replace('\n', ' ')
      ?.trim()
    val attachment = parts.firstOrNull { it.isAttachment }
    val mediaLabel = when {
      attachment == null -> null
      attachment.isImage -> "📷 ${appContext.getString(R.string.mms_image)}"
      attachment.isVideo -> "🎥 ${appContext.getString(R.string.mms_video)}"
      attachment.isAudio -> "🎵 ${appContext.getString(R.string.mms_audio)}"
      else -> "📎 ${attachment.fileName ?: appContext.getString(R.string.mms_attachment)}"
    }

    return when {
      !text.isNullOrBlank() && mediaLabel != null -> "$mediaLabel · $text"
      !text.isNullOrBlank() -> text
      mediaLabel != null && !subject.isNullOrBlank() -> "$mediaLabel · $subject"
      mediaLabel != null -> mediaLabel
      !subject.isNullOrBlank() -> subject
      isPendingDownload -> appContext.getString(R.string.mms_not_downloaded)
      else -> appContext.getString(R.string.mms_short)
    }
  }

  private fun decodeMmsSubject(raw: String?, charsetMib: Int): String? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return null
    if (charsetMib == 0 || value.any { it.code > 0xFF }) return value

    val charset = when (charsetMib) {
      106 -> Charsets.UTF_8
      4 -> Charsets.ISO_8859_1
      3 -> Charsets.US_ASCII
      1015 -> Charsets.UTF_16
      else -> Charset.defaultCharset()
    }
    return runCatching {
      String(value.toByteArray(Charsets.ISO_8859_1), charset).trim().ifEmpty { value }
    }.getOrDefault(value)
  }

  private fun mapMmsBoxToSmsType(box: Int): Int = when (box) {
    Telephony.Mms.MESSAGE_BOX_INBOX -> Telephony.Sms.MESSAGE_TYPE_INBOX
    Telephony.Mms.MESSAGE_BOX_SENT -> Telephony.Sms.MESSAGE_TYPE_SENT
    Telephony.Mms.MESSAGE_BOX_OUTBOX -> Telephony.Sms.MESSAGE_TYPE_OUTBOX
    Telephony.Mms.MESSAGE_BOX_FAILED -> Telephony.Sms.MESSAGE_TYPE_FAILED
    else -> Telephony.Sms.MESSAGE_TYPE_INBOX
  }

  private fun splitAddresses(address: String): List<String> =
    address.split(',').map { it.trim() }.filter { it.isNotEmpty() }

  suspend fun markThreadRead(threadId: Long) = withContext(Dispatchers.IO) {
    if (threadId <= 0) return@withContext
    val values = ContentValues().apply {
      put(Telephony.Sms.READ, 1)
      put(Telephony.Sms.SEEN, 1)
    }
    runCatching {
      resolver.update(
        Telephony.Sms.CONTENT_URI,
        values,
        "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
        arrayOf(threadId.toString()),
      )
    }
    runCatching {
      resolver.update(
        Telephony.Mms.CONTENT_URI,
        ContentValues().apply {
          put(Telephony.Mms.READ, 1)
          put(Telephony.Mms.SEEN, 1)
        },
        "${Telephony.Mms.THREAD_ID} = ? AND ${Telephony.Mms.READ} = 0",
        arrayOf(threadId.toString()),
      )
    }
  }

  suspend fun getOrCreateThreadId(address: String): Long = withContext(Dispatchers.IO) {
    Telephony.Threads.getOrCreateThreadId(appContext, address)
  }

  suspend fun deleteConversation(threadId: Long): Boolean = withContext(Dispatchers.IO) {
    if (threadId <= 0) return@withContext false
    val smsDeleted = runCatching {
      resolver.delete(
        Telephony.Sms.CONTENT_URI,
        "${Telephony.Sms.THREAD_ID} = ?",
        arrayOf(threadId.toString()),
      )
    }.getOrDefault(0)
    val mmsDeleted = runCatching {
      resolver.delete(
        Telephony.Mms.CONTENT_URI,
        "${Telephony.Mms.THREAD_ID} = ?",
        arrayOf(threadId.toString()),
      )
    }.getOrDefault(0)
    smsDeleted > 0 || mmsDeleted > 0
  }

  suspend fun sendMessage(address: String, body: String): Result<Long> =
    withContext(Dispatchers.IO) {
      com.demonlab.subly.sms.SmsSender.send(appContext, address, body)
    }

  suspend fun loadContacts(limit: Int = 150): List<ContactSuggestion> =
    withContext(Dispatchers.IO) { contacts.loadContacts(limit) }

  suspend fun searchContacts(query: String): List<ContactSuggestion> =
    withContext(Dispatchers.IO) { contacts.search(query) }

  suspend fun displayName(address: String): String? =
    withContext(Dispatchers.IO) {
      val parts = splitAddresses(address)
      if (parts.size > 1) {
        val names = contacts.resolveNames(parts)
        parts.joinToString(", ") { number -> names[number]?.takeIf { it.isNotBlank() } ?: number }
      } else {
        contacts.displayName(address)
      }
    }

  fun clearContactCache() = contacts.clearCache()

  companion object {
    private const val MMS_TYPE_NOTIFICATION_IND = 130
    private const val MMS_ADDR_FROM = 137
    private const val MMS_ADDR_TO = 151
    private const val INSERT_ADDRESS_TOKEN = "insert-address-token"
  }
}
