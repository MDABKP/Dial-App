package com.mydialer.app.telecom

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager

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

    /** Stable key for storing a SIM choice in settings. */
    fun key(handle: PhoneAccountHandle): String = "${handle.componentName.flattenToString()}/${handle.id}"

    /** call-log PHONE_ACCOUNT_ID (subscription id or ICCID) -> physical SIM slot, 1-based. */
    fun slotMap(context: Context): Map<String, Int> = try {
        val map = HashMap<String, Int>()
        context.getSystemService(SubscriptionManager::class.java)
            ?.activeSubscriptionInfoList
            ?.forEach { info ->
                val slot = info.simSlotIndex + 1
                map[info.subscriptionId.toString()] = slot
                val icc = info.iccId
                if (!icc.isNullOrBlank()) map[icc] = slot
            }
        map
    } catch (e: Exception) {
        emptyMap()
    }

    /** 1-based SIM slot for a calling account, or 0 when unknown. */
    fun slotOf(context: Context, handle: PhoneAccountHandle?): Int =
        if (handle == null) 0 else slotMap(context)[handle.id] ?: 0
}
