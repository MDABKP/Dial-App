package com.mydialer.app.ui

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

object Perms {
    private val core = arrayOf(
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.CALL_PHONE,
        Manifest.permission.READ_PHONE_STATE,
    )

    /** Everything we ask for; notifications are optional but needed for incoming-call banners. */
    fun all(): Array<String> =
        (if (Build.VERSION.SDK_INT >= 33) core + Manifest.permission.POST_NOTIFICATIONS else core) +
            Manifest.permission.WRITE_CALL_LOG

    fun coreGranted(context: Context): Boolean = core.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
}

fun isDefaultDialer(context: Context): Boolean {
    val rm = context.getSystemService(RoleManager::class.java) ?: return false
    return rm.isRoleHeld(RoleManager.ROLE_DIALER)
}
