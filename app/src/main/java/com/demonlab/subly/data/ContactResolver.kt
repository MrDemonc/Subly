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

  fun search(query: String, limit: Int = 8): List<ContactSuggestion> {
    if (!hasPermission() || query.isBlank()) return emptyList()

    return runCatching {
      val uri = Uri.withAppendedPath(
        ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI,
        Uri.encode(query),
      )
      val found = LinkedHashMap<String, ContactSuggestion>()
      resolver.query(
        uri,
        arrayOf(
          ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
          ContactsContract.CommonDataKinds.Phone.NUMBER,
        ),
        null,
        null,
        null,
      )?.use { cursor ->
        val nameIndex = cursor.getColumnIndexOrThrow(
          ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        )
        val numberIndex = cursor.getColumnIndexOrThrow(
          ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        while (cursor.moveToNext() && found.size < limit) {
          val name = cursor.getString(nameIndex)?.trim().orEmpty()
          val number = cursor.getString(numberIndex)?.trim().orEmpty()
          if (number.isNotBlank()) {
            found.putIfAbsent(number, ContactSuggestion(name.ifBlank { number }, number))
          }
        }
      }
      found.values.toList()
    }.getOrDefault(emptyList())
  }

  fun clearCache() = cache.clear()
}
