package com.mydialer.app.telecom

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.TelephonyManager

/** Thin wrapper over TelecomManager for placing calls and listing SIMs. */
@SuppressLint("MissingPermission")
object CallPlacer {

    /** A calling SIM. [slot] is 1-based, in the order the system lists the accounts. */
    data class SimInfo(val handle: PhoneAccountHandle, val slot: Int, val label: String)

    private fun tm(context: Context): TelecomManager? =
        context.getSystemService(TelecomManager::class.java)

    /** Accounts that can place calls, SIM-backed ones first choice. Empty without READ_PHONE_STATE. */
    fun accounts(context: Context): List<PhoneAccountHandle> {
        val telecom = tm(context) ?: return emptyList()
        return try {
            val all = telecom.callCapablePhoneAccounts.orEmpty()
            val sims = all.filter {
                telecom.getPhoneAccount(it)?.hasCapabilities(PhoneAccount.CAPABILITY_SIM_SUBSCRIPTION) == true
            }
            sims.ifEmpty { all }
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    fun sims(context: Context): List<SimInfo> {
        val telephony = context.getSystemService(TelephonyManager::class.java)
        return accounts(context).mapIndexed { i, handle ->
            val carrier = try {
                telephony?.createForPhoneAccountHandle(handle)?.simOperatorName
            } catch (e: Exception) {
                null
            }
            val label = buildString {
                append("SIM ").append(i + 1)
                if (!carrier.isNullOrBlank()) append(" · ").append(carrier)
            }
            SimInfo(handle, i + 1, label)
        }
    }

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
