package com.demonlab.subly.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import java.util.concurrent.ConcurrentHashMap

/**
 * Resuelve números de teléfono a nombres de contacto. Todo ocurre en local y solo
 * si el usuario ha concedido el permiso de contactos.
 */
class ContactResolver(context: Context) {

  private val appContext = context.applicationContext
  private val resolver = appContext.contentResolver
  private val cache = ConcurrentHashMap<String, String>()

  fun hasPermission(): Boolean =
    ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CONTACTS) ==
      PackageManager.PERMISSION_GRANTED

  fun displayName(address: String): String? {
    if (address.isBlank() || !hasPermission()) return null

    val cached = cache[address]
    if (cached != null) return cached.ifEmpty { null }

    val name = runCatching {
      val uri = Uri.withAppendedPath(
        ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
        Uri.encode(address),
      )
      resolver.query(
        uri,
        arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
        null,
        null,
        null,
      )?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
      }
    }.getOrNull()

    cache[address] = name.orEmpty()
    return name
  }

  fun resolveNames(addresses: Collection<String>): Map<String, String?> =
    addresses.distinct().associateWith { displayName(it) }

  fun loadContacts(limit: Int = 150): List<ContactSuggestion> {
    if (!hasPermission()) return emptyList()

    val sortOrder =
      "${ContactsContract.CommonDataKinds.Phone.STARRED} DESC, " +
        "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC"

    return queryPhoneContacts(
      uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
      sortOrder = sortOrder,
      limit = limit,
    )
  }

  fun search(query: String, limit: Int = 30): List<ContactSuggestion> {
    if (!hasPermission() || query.isBlank()) return emptyList()

    val uri = Uri.withAppendedPath(
      ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI,
      Uri.encode(query.trim()),
    )
    return queryPhoneContacts(uri = uri, sortOrder = null, limit = limit)
  }

  private fun queryPhoneContacts(
    uri: Uri,
    sortOrder: String?,
    limit: Int,
  ): List<ContactSuggestion> = runCatching {
    val found = LinkedHashMap<String, ContactSuggestion>()
    val projection = arrayOf(
      ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
      ContactsContract.CommonDataKinds.Phone.NUMBER,
      ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER,
      ContactsContract.CommonDataKinds.Phone.TYPE,
      ContactsContract.CommonDataKinds.Phone.LABEL,
      ContactsContract.CommonDataKinds.Phone.STARRED,
    )
    resolver.query(uri, projection, null, null, sortOrder)?.use { cursor ->
      val nameIndex = cursor.getColumnIndexOrThrow(
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
      )
      val numberIndex = cursor.getColumnIndexOrThrow(
        ContactsContract.CommonDataKinds.Phone.NUMBER,
      )
      val normalizedIndex = cursor.getColumnIndex(
        ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER,
      )
      val typeIndex = cursor.getColumnIndex(
        ContactsContract.CommonDataKinds.Phone.TYPE,
      )
      val labelIndex = cursor.getColumnIndex(
        ContactsContract.CommonDataKinds.Phone.LABEL,
      )
      val starredIndex = cursor.getColumnIndex(
        ContactsContract.CommonDataKinds.Phone.STARRED,
      )
      while (cursor.moveToNext() && found.size < limit) {
        val name = cursor.getString(nameIndex)?.trim().orEmpty()
        val number = cursor.getString(numberIndex)?.trim().orEmpty()
        if (number.isBlank()) continue

        val normalized = if (normalizedIndex >= 0) {
          cursor.getString(normalizedIndex)?.trim().orEmpty()
        } else {
          ""
        }
        val key = normalized.ifBlank {
          number.filter { it.isDigit() || it == '+' }.ifEmpty { number }
        }
        val typeLabel = if (typeIndex >= 0) {
          val type = cursor.getInt(typeIndex)
          val customLabel = if (labelIndex >= 0) cursor.getString(labelIndex) else null
          ContactsContract.CommonDataKinds.Phone.getTypeLabel(
            appContext.resources,
            type,
            customLabel,
          )?.toString()?.takeIf { it.isNotBlank() }
        } else {
          null
        }
        val starred = starredIndex >= 0 && cursor.getInt(starredIndex) == 1

        found.putIfAbsent(
          key,
          ContactSuggestion(
            name = name.ifBlank { number },
            number = number,
            label = typeLabel,
            starred = starred,
          ),
        )
      }
    }
    found.values.toList()
  }.getOrDefault(emptyList())

  fun clearCache() = cache.clear()
}
