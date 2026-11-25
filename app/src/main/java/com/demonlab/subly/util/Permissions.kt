
package com.demonlab.subly.util

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.provider.Telephony
import androidx.core.content.ContextCompat
import androidx.core.net.toUri

fun hasSmsPermissions(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context, Manifest.permission.READ_SMS
    ) == PackageManager.PERMISSION_GRANTED &&
    ContextCompat.checkSelfPermission(
        context, Manifest.permission.SEND_SMS
    ) == PackageManager.PERMISSION_GRANTED &&
    ContextCompat.checkSelfPermission(
        context, Manifest.permission.RECEIVE_SMS
    ) == PackageManager.PERMISSION_GRANTED

fun hasContactsPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context, Manifest.permission.READ_CONTACTS
    ) == PackageManager.PERMISSION_GRANTED

fun hasNotificationsPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < 33 ||
    ContextCompat.checkSelfPermission(
        context, Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED

fun smsPermissionRequest(): Array<String> = buildList {
    add(Manifest.permission.READ_SMS)
    add(Manifest.permission.SEND_SMS)
    add(Manifest.permission.RECEIVE_SMS)

    if (Build.VERSION.SDK_INT >= 33) {
        add(Manifest.permission.POST_NOTIFICATIONS)
    }
}.toTypedArray()

/**
 * Comprueba si Subly tiene el rol de aplicación SMS predeterminada.
 */
fun isDefaultSmsApp(context: Context): Boolean =
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager =
                context.getSystemService(RoleManager::class.java)

            roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true
        } else {
            Telephony.Sms.getDefaultSmsPackage(context) ==
                context.packageName
        }
    }.getOrDefault(false)

/**
 * Solicita al usuario establecer Subly como aplicación SMS predeterminada.
 */
fun createDefaultSmsIntent(context: Context): Intent? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val roleManager =
            context.getSystemService(RoleManager::class.java)
                ?: return null

        if (!roleManager.isRoleAvailable(RoleManager.ROLE_SMS)) {
            return null
        }

        if (roleManager.isRoleHeld(RoleManager.ROLE_SMS)) {
            return null
        }

        return roleManager.createRequestRoleIntent(
            RoleManager.ROLE_SMS
        )
    }

    if (isDefaultSmsApp(context)) return null

    return Intent(
        Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT
    ).apply {
        putExtra(
            Telephony.Sms.Intents.EXTRA_PACKAGE_NAME,
            context.packageName
        )
    }
}

fun appSettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, url.toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
