package com.demonlab.subly.data

import android.content.ContentValues
import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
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
   * Emite cada vez que cambia el historial de SMS del sistema.
   */
  @OptIn(FlowPreview::class)
  fun observeChanges(): Flow<Unit> = callbackFlow {
    val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
      override fun onChange(selfChange: Boolean) {
        trySend(Unit)
      }
    }
    resolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, observer)
    resolver.registerContentObserver(Telephony.Threads.CONTENT_URI, true, observer)
    trySend(Unit)
    awaitClose { resolver.unregisterContentObserver(observer) }
  }.debounce(150).conflate()

  suspend fun loadConversations(): List<Conversation> = withContext(Dispatchers.IO) {
    val projection = arrayOf(
      Telephony.Sms._ID,
      Telephony.Sms.THREAD_ID,
      Telephony.Sms.ADDRESS,
      Telephony.Sms.BODY,
      Telephony.Sms.DATE,
      Telephony.Sms.TYPE,
      Telephony.Sms.READ,
    )

    val conversations = LinkedHashMap<Long, Conversation>()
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
      val idIndex = c.getColumnIndexOrThrow(Telephony.Sms._ID)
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

    val names = contacts.resolveNames(conversations.values.map { it.address })
    conversations.values
      .map { it.copy(displayName = names[it.address]) }
      .sortedByDescending { it.date }
  }

  suspend fun loadMessages(threadId: Long, fallbackAddress: String = ""): List<Message> =
    withContext(Dispatchers.IO) {
      if (threadId <= 0 && fallbackAddress.isBlank()) return@withContext emptyList()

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
      messages
    }

  suspend fun markThreadRead(threadId: Long) = withContext(Dispatchers.IO) {
    if (threadId <= 0) return@withContext
    runCatching {
      resolver.update(
        Telephony.Sms.CONTENT_URI,
        ContentValues().apply {
          put(Telephony.Sms.READ, 1)
          put(Telephony.Sms.SEEN, 1)
        },
        "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
        arrayOf(threadId.toString()),
      )
    }
  }

  suspend fun getOrCreateThreadId(address: String): Long = withContext(Dispatchers.IO) {
    Telephony.Threads.getOrCreateThreadId(appContext, address)
  }

  suspend fun deleteConversation(threadId: Long): Boolean = withContext(Dispatchers.IO) {
    if (threadId <= 0) return@withContext false
    runCatching {
      resolver.delete(
        Telephony.Sms.CONTENT_URI,
        "${Telephony.Sms.THREAD_ID} = ?",
        arrayOf(threadId.toString()),
      ) > 0
    }.getOrDefault(false)
  }

  suspend fun sendMessage(address: String, body: String): Result<Long> =
    withContext(Dispatchers.IO) {
      com.demonlab.subly.sms.SmsSender.send(appContext, address, body)
    }

  suspend fun searchContacts(query: String): List<ContactSuggestion> =
    withContext(Dispatchers.IO) { contacts.search(query) }

  suspend fun displayName(address: String): String? =
    withContext(Dispatchers.IO) { contacts.displayName(address) }

  fun clearContactCache() = contacts.clearCache()
}
