package com.motoveyn.app.service

import android.app.Notification
import android.app.PendingIntent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.motoveyn.app.ble.MotoveynBleManager
import com.motoveyn.app.data.MotoveynRepository
import com.motoveyn.app.model.ActiveCallState
import com.motoveyn.app.model.CallSource
import com.motoveyn.app.model.Maneuver
import com.motoveyn.app.model.NavProvider
import com.motoveyn.app.model.NavigationState
import com.motoveyn.app.protocol.AlertType
import com.motoveyn.app.protocol.CallState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar
import java.util.regex.Pattern

/**
 * Intercepts live Google Maps / Waze Turn-by-Turn notifications (including Android 14/15/16
 * Ongoing Activity & Samsung NowBar extras), WhatsApp & WhatsApp Business Voice/Video calls
 * (with Answer/Decline PendingIntents), and WhatsApp message alerts.
 */
class MotoveynNotificationListener : NotificationListenerService() {

    companion object {
        private const val GMAPS_PKG = "com.google.android.apps.maps"
        private const val WAZE_PKG = "com.waze"
        private const val WHATSAPP_PKG = "com.whatsapp"
        private const val WHATSAPP_BIZ_PKG = "com.whatsapp.w4b"
        private const val TELEGRAM_PKG = "org.telegram.messenger"
        private const val TELEGRAM_WEB_PKG = "org.telegram.messenger.web"
        private val SMS_PKGS = setOf(
            "com.google.android.apps.messaging",
            "com.android.mms",
            "com.samsung.android.messaging",
            "com.oplus.mms",
            "com.oneplus.mms"
        )

        // Matches "80 m", "80\u00A0m", "1.2 km", "500 ft", "0.3 mi", "200 yd"
        private val DIST_PATTERN = Pattern.compile("(?i)(\\d+(?:[.,]\\d+)?)[\\s\\u00A0]*(km|mi|ft|yd|m)\\b")
        private val CLOCK_PATTERN = Pattern.compile("(\\d{1,2}):(\\d{2})(?:[\\s\\u00A0]*([ap]m))?", Pattern.CASE_INSENSITIVE)
        private val ETA_MIN_PATTERN = Pattern.compile("(\\d+)[\\s\\u00A0]*min", Pattern.CASE_INSENSITIVE)
        private val ETA_HR_PATTERN = Pattern.compile("(\\d+)[\\s\\u00A0]*(?:hr|hour)", Pattern.CASE_INSENSITIVE)
        private val EXIT_NUM_PATTERN = Pattern.compile("(?i)(?:(\\d+)(?:st|nd|rd|th)\\s+exit|exit\\s*#?\\s*(\\d+))")

        private val _listenerConnected = MutableStateFlow(false)
        val listenerConnected: StateFlow<Boolean> = _listenerConnected.asStateFlow()

        private val _liveNav = MutableStateFlow(NavigationState())
        val liveNav: StateFlow<NavigationState> = _liveNav.asStateFlow()

        private val _liveCall = MutableStateFlow(ActiveCallState())
        val liveCall: StateFlow<ActiveCallState> = _liveCall.asStateFlow()

        fun clearLiveNav() {
            _liveNav.value = NavigationState(isActive = false, provider = _liveNav.value.provider)
        }

        fun updateCellularCall(isRinging: Boolean, isActive: Boolean, callerName: String, callerNumber: String) {
            _liveCall.value = if (isRinging || isActive) {
                ActiveCallState(
                    isRinging = isRinging,
                    isActive = isActive,
                    callerName = callerName,
                    callerNumber = callerNumber,
                    source = CallSource.CELLULAR
                )
            } else {
                ActiveCallState()
            }
        }

        fun simulateCall(callerName: String, source: CallSource, ble: MotoveynBleManager) {
            if (_liveCall.value.hasCall) return
            val simulated = ActiveCallState(
                isRinging = true,
                isActive = false,
                callerName = callerName,
                source = source
            )
            _liveCall.value = simulated
            ble.sendCallToCluster(CallState.INCOMING_CALL, callerName, source == CallSource.WHATSAPP)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                if (_liveCall.value === simulated) {
                    _liveCall.value = ActiveCallState()
                    ble.sendCallToCluster(CallState.NO_CALL, null, source == CallSource.WHATSAPP)
                }
            }, 8000L)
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

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mapsIcons by lazy { MapsIcons(applicationContext) }
    private var whatsappCallKey: String? = null
    private var activeKey: String? = null
    private var pending: Job? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        _listenerConnected.value = true
        MotoveynBleManager.getInstance(applicationContext)
            .logDiagnostic("NOTIF", "NOTIFICATION LISTENER CONNECTED")
        runCatching { activeNotifications }.getOrNull()?.filter {
            it.packageName == GMAPS_PKG || it.packageName == WAZE_PKG
        }?.sortedBy { it.postTime }?.forEach { onNotificationPosted(it) }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        pending?.cancel()
        whatsappCallKey?.let { clearWhatsAppCall(it, MotoveynBleManager.getInstance(applicationContext)) }
        _listenerConnected.value = false
        MotoveynBleManager.getInstance(applicationContext)
            .logDiagnostic("NOTIF", "NOTIFICATION LISTENER DISCONNECTED", true)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        val notif = sbn.notification ?: return
        val extras = notif.extras ?: return
        val ble = MotoveynBleManager.getInstance(applicationContext)

        when {
            pkg == GMAPS_PKG || pkg == WAZE_PKG -> {
                if (!isNavigationNotification(notif, extras)) return
                activeKey = sbn.key
                pending?.cancel()
                pending = scope.launch { handleNavigationNotification(pkg, notif, extras, ble) }
            }
            pkg == WHATSAPP_PKG || pkg == WHATSAPP_BIZ_PKG -> handleWhatsAppNotification(sbn.key, notif, extras, ble)
            pkg == TELEGRAM_PKG || pkg == TELEGRAM_WEB_PKG -> handleChatAlert(notif, extras, ble, isSms = false, isTelegram = true)
            pkg in SMS_PKGS -> handleChatAlert(notif, extras, ble, isSms = true, isTelegram = false)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        val ble = MotoveynBleManager.getInstance(applicationContext)
        when (pkg) {
            GMAPS_PKG, WAZE_PKG -> {
                if (activeKey != sbn.key) return
                activeKey = null
                pending?.cancel()
                if (_liveNav.value.isActive) {
                    clearLiveNav()
                    ble.stopNavigation()
                }
            }

            WHATSAPP_PKG, WHATSAPP_BIZ_PKG -> {
                clearWhatsAppCall(sbn.key, ble)
            }
        }
    }

    private suspend fun handleNavigationNotification(
        pkg: String,
        notif: Notification,
        extras: Bundle,
        ble: MotoveynBleManager
    ) {
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()

        // Android 14+/15+/16+ Ongoing Activity & Samsung NowBar fields
        val primaryInfo = extras.getCharSequence("android.ongoingActivityNoti.primaryInfo")?.toString()?.trim()
            ?: extras.getCharSequence("android.ongoingActivityNoti.nowbarPrimaryInfo")?.toString()?.trim()
            ?: extras.getCharSequence("android.ongoingActivityNoti.chipExpandedText")?.toString()?.trim()
            ?: ""
        val secondaryInfo = extras.getCharSequence("android.ongoingActivityNoti.secondaryInfo")?.toString()?.trim()
            ?: extras.getCharSequence("android.ongoingActivityNoti.nowbarSecondaryInfo")?.toString()?.trim()
            ?: ""

        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString(" ").orEmpty()
        if (listOf(title, text, subText, bigText, lines, primaryInfo, secondaryInfo).all { it.isBlank() }) {
            return
        }
        if (title.isEmpty() && subText.isEmpty() && text.contains("rerout", ignoreCase = true)) {
            return
        }

        // 1. Step distance in metres
        var stepMeters = parseDistanceMeters(primaryInfo)
        if (stepMeters < 0) stepMeters = parseDistanceMeters(title)
        if (stepMeters < 0) stepMeters = parseDistanceMeters(text)
        if (stepMeters < 0) stepMeters = parseDistanceMeters(bigText)
        if (stepMeters < 0) stepMeters = parseDistanceMeters(lines)
        val hasStep = stepMeters >= 0
        if (!hasStep) stepMeters = 0

        // 2. Total remaining distance in metres
        var totalMeters = parseDistanceMeters(subText)
        if (totalMeters < 0) totalMeters = parseDistanceMeters(secondaryInfo)
        val remainingMeters = totalMeters
        if (totalMeters < 0) {
            val progressMax = runCatching { extras.getInt(Notification.EXTRA_PROGRESS_MAX, -1) }.getOrDefault(-1)
            if (progressMax > 1000) totalMeters = progressMax
        }
        if (totalMeters < 0) totalMeters = stepMeters

        // 3. Maneuver + Roundabout Exit
        val combined = "$primaryInfo $title $text $bigText $lines $secondaryInfo".lowercase()
        val instruction = Direction.fromText(combined, if (hasStep) stepMeters else -1)
        val icon = if (pkg == GMAPS_PKG) withContext(Dispatchers.Default) {
            mapsIcons.recognize(notif.getLargeIcon()) ?: mapsIcons.recognize(notif.smallIcon)
        } else null
        val maneuver = Direction.select(icon, instruction, remainingMeters)
        val source = when {
            maneuver == Maneuver.UNKNOWN -> "unknown"
            maneuver == instruction -> "text"
            else -> "icon"
        }
        val roundaboutExit = if (maneuver == Maneuver.ROUNDABOUT_LEFT || maneuver == Maneuver.ROUNDABOUT_RIGHT) {
            parseRoundaboutExit(combined)
        } else {
            0
        }

        // 4. Clean street name
        val street = cleanStreetName(
            secondaryInfo.ifBlank { text.ifBlank { bigText } },
            title
        )

        // 5. ETA clock
        val (etaHour12, etaMinute, isPm) = parseEta(subText.ifBlank { secondaryInfo })
        val etaLabel = "%d:%02d %s".format(etaHour12, etaMinute, if (isPm) "PM" else "AM")

        val settings = MotoveynRepository(applicationContext).loadSettings()
        val enableBlink = settings.proximityBlinkUnder100m && hasStep && maneuver != Maneuver.UNKNOWN
        val isBlinking = enableBlink && stepMeters in 0..99 && maneuver != Maneuver.DESTINATION_REACHED
        val provider = if (pkg == WAZE_PKG) NavProvider.WAZE else NavProvider.GOOGLE_MAPS

        _liveNav.value = NavigationState(
            isActive = true,
            maneuver = maneuver,
            distanceMeters = stepMeters,
            streetName = street,
            totalDistanceKm = totalMeters / 1000.0,
            etaText = etaLabel,
            roundaboutExit = roundaboutExit,
            isBlinkingUnder100m = isBlinking,
            provider = provider
        )

        val locked = getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked
        ble.logDiagnostic("MAPS", "$provider source=$source icon=$icon text=$instruction " +
            "selected=$maneuver step=${if (hasStep) stepMeters else -1}m remaining=${remainingMeters}m exit=$roundaboutExit locked=$locked")

        ble.sendTurnByTurn(
            maneuver = maneuver,
            distanceMeters = stepMeters,
            streetName = street,
            roundaboutExit = roundaboutExit,
            enableBlink = enableBlink,
            totalDistanceMeters = totalMeters,
            etaHour12 = etaHour12,
            etaMinute = etaMinute,
            isPm = isPm,
            continuousStream = true
        )
    }

    private fun clearWhatsAppCall(key: String, ble: MotoveynBleManager) {
        if (whatsappCallKey != key) return
        whatsappCallKey = null
        if (_liveCall.value.source != CallSource.WHATSAPP) return
        _liveCall.value = ActiveCallState()
        ble.sendCallToCluster(CallState.NO_CALL, null, true)
    }

    private fun handleWhatsAppNotification(
        key: String,
        notif: Notification,
        extras: Bundle,
        ble: MotoveynBleManager
    ) {
        val title = sequenceOf(Notification.EXTRA_TITLE, Notification.EXTRA_CONVERSATION_TITLE)
            .mapNotNull { extras.getCharSequence(it)?.toString()?.trim() }
            .firstOrNull { it.isNotBlank() }.orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val settings = MotoveynRepository(applicationContext).loadSettings()
        val kind = WhatsAppEvent.classify(notif.category, title, text)
        if (kind == WhatsAppEvent.MISSED || kind == WhatsAppEvent.ENDED) {
            if (notif.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
            if (whatsappCallKey == key || title == _liveCall.value.callerName) {
                whatsappCallKey?.let { clearWhatsAppCall(it, ble) }
            }
            if (!settings.whatsappCallsEnabled) return
            if (kind == WhatsAppEvent.MISSED) ble.sendMissedCall(title.ifBlank { "WhatsApp" }, "")
            return
        }
        if (kind == WhatsAppEvent.CALL) {
            if (!settings.whatsappCallsEnabled) return
            whatsappCallKey = key
            var answerPi: PendingIntent? = null
            var declinePi: PendingIntent? = null
            notif.actions?.forEach { action ->
                val actLabel = action.title?.toString()?.lowercase().orEmpty()
                when {
                    actLabel.contains("answer") || actLabel.contains("accept") -> answerPi = action.actionIntent
                    actLabel.contains("decline") || actLabel.contains("reject") || actLabel.contains("hang") -> declinePi = action.actionIntent
                }
            }
            val ongoing = text.contains("ongoing", true) || text.contains("in progress", true) ||
                (answerPi == null && notif.actions?.any { it.title?.toString()?.contains("hang", true) == true } == true)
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
            return
        }
        clearWhatsAppCall(key, ble)
        val isMessage = notif.category == Notification.CATEGORY_MESSAGE || extras.containsKey(Notification.EXTRA_MESSAGES)
        val skip = when {
            !settings.whatsappAlertsEnabled -> "disabled"
            settings.quietRideMode && _liveNav.value.isActive -> "quiet ride"
            notif.flags and Notification.FLAG_GROUP_SUMMARY != 0 -> "summary"
            !isMessage && notif.flags and Notification.FLAG_ONGOING_EVENT != 0 -> "ongoing"
            !isMessage && (title.isBlank() || title.equals("WhatsApp", true) ||
                title.contains("Checking for new messages", true) || title.contains("messages from", true) ||
                title.contains("WhatsApp Web", true)) -> "service"
            else -> null
        }
        if (skip == null) ble.sendMessageAlert(title.ifBlank { "WhatsApp" }, AlertType.WHATSAPP)
        else ble.logDiagnostic("NOTIF", "WhatsApp skipped ($skip)")
    }

    private fun handleChatAlert(
        notif: Notification,
        extras: Bundle,
        ble: MotoveynBleManager,
        isSms: Boolean,
        isTelegram: Boolean
    ) {
        if ((notif.flags and Notification.FLAG_ONGOING_EVENT) != 0) return
        val settings = MotoveynRepository(applicationContext).loadSettings()
        if (settings.quietRideMode && _liveNav.value.isActive) return
        if (isSms && !settings.smsAlertsEnabled) return
        if (isTelegram && !settings.telegramAlertsEnabled) return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            ?: extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()?.trim()
            ?: return
        if (title.isBlank() || title.equals("Messages", true) || title.equals("Telegram", true)) return

        val label = if (isTelegram) "${title.take(16)} (TG)" else title
        ble.sendMessageAlert(label, if (isSms) AlertType.SMS else AlertType.WHATSAPP)
    }

    private fun isNavigationNotification(n: Notification, ex: Bundle): Boolean {
        if (Notification.CATEGORY_NAVIGATION == n.category) return true
        if (n.category?.contains("nav", ignoreCase = true) == true) return true
        if (ex.containsKey("android.ongoingActivityNoti.primaryInfo")) return true
        if (ex.containsKey("android.ongoingActivityNoti.nowbarPrimaryInfo")) return true
        if (ex.containsKey("android.ongoingActivityNoti.style")) return true

        val channelId = n.channelId?.lowercase().orEmpty()
        if (channelId.contains("navigation") ||
            channelId.contains("foreground") ||
            channelId.contains("waze") ||
            channelId.contains("drive")
        ) return true

        if ((n.flags and Notification.FLAG_ONGOING_EVENT) != 0 &&
            (ex.containsKey(Notification.EXTRA_TITLE) || ex.containsKey(Notification.EXTRA_TEXT))
        ) return true

        return false
    }

    private fun parseRoundaboutExit(lower: String): Int {
        val m = EXIT_NUM_PATTERN.matcher(lower)
        if (m.find()) {
            val g1 = m.group(1)?.toIntOrNull()
            val g2 = m.group(2)?.toIntOrNull()
            return (g1 ?: g2 ?: 1).coerceIn(1, 15)
        }
        return when {
            lower.contains("first exit") -> 1
            lower.contains("second exit") -> 2
            lower.contains("third exit") -> 3
            lower.contains("fourth exit") -> 4
            lower.contains("fifth exit") -> 5
            else -> 0
        }
    }

    private fun parseDistanceMeters(raw: String): Int {
        if (raw.isBlank()) return -1
        val m = DIST_PATTERN.matcher(raw)
        if (!m.find()) return -1
        val num = m.group(1)?.replace(',', '.')?.toDoubleOrNull() ?: return -1
        return when (m.group(2)?.lowercase()) {
            "m" -> num.toInt()
            "km" -> (num * 1000.0).toInt()
            "mi" -> (num * 1609.34).toInt()
            "ft" -> (num * 0.3048).toInt()
            "yd" -> (num * 0.9144).toInt()
            else -> -1
        }
    }

    private fun parseEta(raw: String): Triple<Int, Int, Boolean> {
        val clock = CLOCK_PATTERN.matcher(raw)
        if (clock.find()) {
            var h = clock.group(1)?.toIntOrNull() ?: 12
            val min = clock.group(2)?.toIntOrNull() ?: 0
            val ampm = clock.group(3)?.lowercase()
            val isPm = when (ampm) {
                "pm" -> true
                "am" -> false
                else -> {
                    val pm = h >= 12
                    if (h == 0) h = 12 else if (h > 12) h -= 12
                    return Triple(h, min, pm)
                }
            }
            if (h == 0) h = 12
            return Triple(h.coerceIn(1, 12), min.coerceIn(0, 59), isPm)
        }

        val cal = Calendar.getInstance()
        var addSec = 0
        val hrM = ETA_HR_PATTERN.matcher(raw)
        if (hrM.find()) addSec += (hrM.group(1)?.toIntOrNull() ?: 0) * 3600
        val minM = ETA_MIN_PATTERN.matcher(raw)
        if (minM.find()) addSec += (minM.group(1)?.toIntOrNull() ?: 0) * 60
        if (addSec > 0) cal.add(Calendar.SECOND, addSec)

        val isPm = cal.get(Calendar.AM_PM) == Calendar.PM
        val h = cal.get(Calendar.HOUR).let { if (it == 0) 12 else it }
        return Triple(h, cal.get(Calendar.MINUTE), isPm)
    }

    private fun cleanStreetName(text: String, title: String): String {
        var s = text.trim()
        if (s.isBlank()) {
            s = title.trim().replace(
                Regex("(?i)^(?:head (?:north|south|east|west|toward)|turn (?:left|right|sharp left|sharp right|slight left|slight right)|take a (?:left|right)|keep (?:left|right)|continue (?:onto|on|straight)?)\\s+(?:on|onto|toward|at)?\\s*"),
                ""
            )
        }
        for (prefix in listOf("toward ", "onto ", "on ", "in ")) {
            if (s.startsWith(prefix, ignoreCase = true)) {
                s = s.substring(prefix.length)
                break
            }
        }
        val sanitized = s.replace(Regex("[^0-9a-zA-Z. ]"), " ").replace(Regex("\\s+"), " ").trim()
        return sanitized.take(24).trim()
    }
}
