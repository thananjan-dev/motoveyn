package com.motoveyn.app.service

import android.app.Notification
import android.app.PendingIntent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.motoveyn.app.ble.MotoveynBleManager
import com.motoveyn.app.model.ActiveCallState
import com.motoveyn.app.model.CallSource
import com.motoveyn.app.model.Maneuver
import com.motoveyn.app.model.NavProvider
import com.motoveyn.app.model.NavigationState
import com.motoveyn.app.protocol.AlertType
import com.motoveyn.app.protocol.CallState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Intercepts live Google Maps / Waze Turn-by-Turn notifications (zero API key needed),
 * WhatsApp & WhatsApp Business Voice/Video calls (with Answer/Decline PendingIntents),
 * cellular calls, and SMS/WhatsApp message alerts.
 */
class MotoveynNotificationListener : NotificationListenerService() {

    companion object {
        private const val GMAPS_PKG = "com.google.android.apps.maps"
        private const val WAZE_PKG = "com.waze"
        private const val WHATSAPP_PKG = "com.whatsapp"
        private const val WHATSAPP_BIZ_PKG = "com.whatsapp.w4b"

        private val _listenerConnected = MutableStateFlow(false)
        val listenerConnected: StateFlow<Boolean> = _listenerConnected.asStateFlow()

        private val _liveNav = MutableStateFlow(NavigationState())
        val liveNav: StateFlow<NavigationState> = _liveNav.asStateFlow()

        private val _liveCall = MutableStateFlow(ActiveCallState())
        val liveCall: StateFlow<ActiveCallState> = _liveCall.asStateFlow()

        fun simulateCall(callerName: String, source: CallSource, ble: MotoveynBleManager) {
            _liveCall.value = ActiveCallState(
                isRinging = true,
                isActive = false,
                callerName = callerName,
                source = source
            )
            ble.sendCallToCluster(CallState.INCOMING_CALL, callerName, source == CallSource.WHATSAPP)
        }

        fun answerLiveCall(ble: MotoveynBleManager) {
            val cur = _liveCall.value
            try {
                cur.answerIntent?.send()
            } catch (_: Exception) {
            }
            _liveCall.value = cur.copy(isRinging = false, isActive = true)
            ble.sendCallToCluster(CallState.ACTIVE_CALL, cur.callerName, cur.source == CallSource.WHATSAPP)
        }

        fun declineLiveCall(ble: MotoveynBleManager) {
            val cur = _liveCall.value
            try {
                cur.declineIntent?.send()
            } catch (_: Exception) {
            }
            _liveCall.value = cur.copy(isRinging = false, isActive = false)
            ble.sendCallToCluster(CallState.NO_CALL, null, cur.source == CallSource.WHATSAPP)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        _listenerConnected.value = true
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _listenerConnected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        val notif = sbn.notification ?: return
        val extras = notif.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val ble = MotoveynBleManager.getInstance(applicationContext)

        when {
            pkg == GMAPS_PKG || pkg == WAZE_PKG -> {
                val combined = "$title $text".lowercase()
                val maneuver = parseManeuver(combined)
                val meters = parseDistanceMeters(combined)
                val street = text.ifBlank { title }.take(31)
                val provider = if (pkg == WAZE_PKG) NavProvider.WAZE else NavProvider.GOOGLE_MAPS
                _liveNav.value = _liveNav.value.copy(
                    isActive = true,
                    maneuver = maneuver,
                    distanceMeters = meters,
                    streetName = street,
                    isBlinkingUnder100m = meters in 1..99,
                    provider = provider
                )
                ble.sendTurnByTurn(maneuver, meters, street)
            }

            pkg == WHATSAPP_PKG || pkg == WHATSAPP_BIZ_PKG -> {
                val isCall = notif.category == Notification.CATEGORY_CALL ||
                    text.contains("voice call", true) ||
                    text.contains("video call", true) ||
                    text.contains("incoming", true)

                if (isCall && title.isNotBlank()) {
                    var answerPi: PendingIntent? = null
                    var declinePi: PendingIntent? = null
                    notif.actions?.forEach { action ->
                        val actLabel = action.title?.toString()?.lowercase().orEmpty()
                        when {
                            actLabel.contains("answer") || actLabel.contains("accept") -> answerPi = action.actionIntent
                            actLabel.contains("decline") || actLabel.contains("reject") || actLabel.contains("hang") -> declinePi = action.actionIntent
                        }
                    }
                    val ongoing = text.contains("ongoing", true)
                    _liveCall.value = ActiveCallState(
                        isRinging = !ongoing,
                        isActive = ongoing,
                        callerName = title,
                        source = CallSource.WHATSAPP,
                        answerIntent = answerPi,
                        declineIntent = declinePi
                    )
                    ble.sendCallToCluster(
                        if (ongoing) CallState.ACTIVE_CALL else CallState.INCOMING_CALL,
                        title,
                        isWhatsApp = true
                    )
                } else if (title.isNotBlank() && !title.contains("WhatsApp", true)) {
                    ble.sendMessageAlert(title, AlertType.WHATSAPP)
                }
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        if (pkg == WHATSAPP_PKG || pkg == WHATSAPP_BIZ_PKG) {
            if (_liveCall.value.source == CallSource.WHATSAPP && (_liveCall.value.isRinging || _liveCall.value.isActive)) {
                _liveCall.value = _liveCall.value.copy(isRinging = false, isActive = false)
                MotoveynBleManager.getInstance(applicationContext).sendCallToCluster(CallState.NO_CALL, null, true)
            }
        }
    }

    private fun parseManeuver(lower: String): Maneuver = when {
        lower.contains("u-turn") -> Maneuver.U_TURN_RIGHT
        lower.contains("roundabout") -> Maneuver.ROUNDABOUT_RIGHT
        lower.contains("sharp left") -> Maneuver.TURN_SHARP_LEFT
        lower.contains("sharp right") -> Maneuver.TURN_SHARP_RIGHT
        lower.contains("left") -> Maneuver.TURN_LEFT
        lower.contains("right") -> Maneuver.TURN_RIGHT
        lower.contains("arrive") || lower.contains("destination") -> Maneuver.DESTINATION_REACHED
        else -> Maneuver.STRAIGHT
    }

    private fun parseDistanceMeters(lower: String): Int {
        val mMatch = Regex("(\\d+)\\s*m\\b").find(lower)
        if (mMatch != null) return mMatch.groupValues[1].toIntOrNull() ?: 180
        val kmMatch = Regex("(\\d+(?:\\.\\d+)?)\\s*km").find(lower)
        if (kmMatch != null) return ((kmMatch.groupValues[1].toDoubleOrNull() ?: 1.0) * 1000).toInt()
        return 180
    }
}
