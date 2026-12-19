package com.mydialer.app.telecom

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager

/** Thin wrapper over TelecomManager for placing calls and choosing a SIM. */
@SuppressLint("MissingPermission")
object CallPlacer {

    private fun tm(context: Context): TelecomManager? =
        context.getSystemService(TelecomManager::class.java)

    fun accounts(context: Context): List<PhoneAccountHandle> = try {
        tm(context)?.callCapablePhoneAccounts.orEmpty()
    } catch (e: SecurityException) {
        emptyList()
    }

    /** The SIM chosen in system settings as the calling default, or null when set to "ask every time". */
    fun defaultAccount(context: Context): PhoneAccountHandle? = try {
        tm(context)?.getDefaultOutgoingPhoneAccount(PhoneAccount.SCHEME_TEL)
    } catch (e: SecurityException) {
        null
    }

    fun label(context: Context, handle: PhoneAccountHandle): String = try {
        tm(context)?.getPhoneAccount(handle)?.label?.toString()
    } catch (e: SecurityException) {
        null
    } ?: "SIM"

    /** Returns false if the call could not be started (e.g. permission revoked). */
    fun place(context: Context, number: String, handle: PhoneAccountHandle?): Boolean {
        val extras = Bundle()
        if (handle != null) extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
        return try {
            tm(context)?.placeCall(Uri.fromParts(PhoneAccount.SCHEME_TEL, number, null), extras)
            true
        } catch (e: SecurityException) {
            false
        }
    }
}
