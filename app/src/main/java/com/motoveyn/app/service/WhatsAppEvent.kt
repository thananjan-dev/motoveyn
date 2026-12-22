package com.motoveyn.app.service

import android.app.Notification

internal enum class WhatsAppEvent {
    MESSAGE, CALL, ENDED, MISSED;

    companion object {
        private val missed = Regex("""(?i)^(?:[0-9]+ )?missed (?:group )?(?:voice |video )?calls?\b""")
        private val ended = Regex("""(?i)^(?:(?:voice |video )?call (?:ended|declined|cancelled)|no answer)$""")
        private val ringing = Regex("""(?i)^(?:incoming|ongoing) (?:group )?(?:voice |video )?call$""")

        fun classify(category: String?, title: String, text: String): WhatsAppEvent = when {
            category == Notification.CATEGORY_MISSED_CALL -> MISSED
            category == Notification.CATEGORY_MESSAGE -> MESSAGE
            missed.containsMatchIn(text) || missed.containsMatchIn(title) -> MISSED
            ended.matches(text) || ended.matches(title) -> ENDED
            category == Notification.CATEGORY_CALL || ringing.matches(text) || ringing.matches(title) -> CALL
            else -> MESSAGE
        }
    }
}
