package com.motoveyn.app.service

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import com.motoveyn.app.ble.MotoveynBleManager
import com.motoveyn.app.data.MotoveynRepository
import com.motoveyn.app.model.CallSource
import com.motoveyn.app.protocol.CallState

internal fun shouldDeferRingingBroadcast(
    sdkInt: Int,
    hasCallLogPermission: Boolean,
    hasIncomingNumberExtra: Boolean
): Boolean = sdkInt >= Build.VERSION_CODES.P && hasCallLogPermission && !hasIncomingNumberExtra

/**
 * Intercepts cellular PHONE_STATE broadcasts, resolves Contact display names when permitted,
 * mirrors incoming/active calls to the NS200 LCD (0210676e), and pushes unanswered calls
 * to the OTC Missed Call characteristic (0310676e).
 */
class CellularCallReceiver : BroadcastReceiver() {

    companion object {
        @Volatile
        private var lastState: String = TelephonyManager.EXTRA_STATE_IDLE
        @Volatile
        private var lastCallerName: String = ""
        @Volatile
        private var lastCallerNumber: String = ""
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val settings = MotoveynRepository(context).loadSettings()

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        if (!settings.cellularCallerIdEnabled && state != TelephonyManager.EXTRA_STATE_IDLE) return
        @Suppress("DEPRECATION")
        val rawNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)?.trim().orEmpty()
        val ble = MotoveynBleManager.getInstance(context)

        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                val hasCallLogPerm = context.checkSelfPermission(Manifest.permission.READ_CALL_LOG) ==
                    PackageManager.PERMISSION_GRANTED
                @Suppress("DEPRECATION")
                val hasIncomingExtra = intent.hasExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                if (shouldDeferRingingBroadcast(Build.VERSION.SDK_INT, hasCallLogPerm, hasIncomingExtra)) {
                    return
                }
                val number = rawNumber.ifBlank { lastCallerNumber }
                val contactName = resolveContactName(context, number)
                val display = contactName.ifBlank { number.ifBlank { "Incoming Call" } }
                lastCallerName = display
                lastCallerNumber = number
                lastState = state

                MotoveynNotificationListener.updateCellularCall(
                    isRinging = true,
                    isActive = false,
                    callerName = display,
                    callerNumber = number
                )
                ble.sendCallToCluster(CallState.INCOMING_CALL, display, isWhatsApp = false)
            }

            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                if (lastState == TelephonyManager.EXTRA_STATE_RINGING) {
                    val display = lastCallerName.ifBlank { "Active Call" }
                    MotoveynNotificationListener.updateCellularCall(
                        isRinging = false,
                        isActive = true,
                        callerName = display,
                        callerNumber = lastCallerNumber
                    )
                    ble.sendCallToCluster(CallState.ACTIVE_CALL, display, isWhatsApp = false)
                }
                lastState = state
            }

            TelephonyManager.EXTRA_STATE_IDLE -> {
                if (lastState == TelephonyManager.EXTRA_STATE_IDLE) return
                val wasRinging = lastState == TelephonyManager.EXTRA_STATE_RINGING
                val missedName = lastCallerName
                val missedNumber = lastCallerNumber
                lastState = state
                lastCallerName = ""
                lastCallerNumber = ""

                if (MotoveynNotificationListener.liveCall.value.source == CallSource.WHATSAPP) return
                MotoveynNotificationListener.updateCellularCall(
                    isRinging = false,
                    isActive = false,
                    callerName = "",
                    callerNumber = ""
                )
                ble.sendCallToCluster(CallState.NO_CALL, null, isWhatsApp = false)

                if (wasRinging && settings.cellularCallerIdEnabled) {
                    ble.sendMissedCall(if (missedNumber.isBlank()) "Missed Call" else missedName, missedNumber)
                }
            }
        }
    }

    private fun resolveContactName(context: Context, phoneNumber: String): String {
        if (phoneNumber.isBlank()) return ""
        return runCatching {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0)?.trim().orEmpty() else ""
            }.orEmpty()
        }.getOrDefault("")
    }
}
