package com.motoveyn.app.service

import androidx.core.content.edit
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import com.motoveyn.app.data.MotoveynRepository
import com.motoveyn.app.model.AppSettingsState
import com.motoveyn.app.model.ServiceType
import com.motoveyn.app.model.TyrePressureState
import com.motoveyn.app.model.VaultDocument
import com.motoveyn.app.model.nextService
import java.util.concurrent.TimeUnit

/**
 * Local offline reminder engine for NS200 maintenance intervals, tyre pressure checks,
 * and Document Vault expiry dates (Insurance, PUC, License).
 * Rate-limited to once every 24h per alert key so it never spams the rider.
 */
object ReminderNotifier {

    private const val CHANNEL_ID = "motoveyn_reminders"
    private const val PREFS_NAME = "motoveyn_reminder_throttle"
    private const val COOLDOWN_MS = 24L * 60L * 60L * 1000L

    fun checkAndNotify(
        context: Context,
        settings: AppSettingsState,
        docs: List<VaultDocument>,
        tyre: TyrePressureState
    ) {
        ensureChannel(context)
        val now = System.currentTimeMillis()

        val next = settings.nextService(MotoveynRepository(context).loadServiceRecords())
        if (next != null && next.remainingKm <= 0) {
            postOnce(
                context,
                key = "scheduled_service",
                notifId = 3105,
                title = "NS200 ${next.type.label} due",
                body = "Scheduled at ${next.dueKm} km. Current odometer: ${settings.odometerKm} km."
            )
        }
        if (settings.lastChainLubeOdoKm >= 0 && settings.chainLubeKmSince >= 500) {
            postOnce(
                context,
                key = "chain_lube",
                notifId = 3101,
                title = "NS200 Chain Lube Due",
                body = "${settings.chainLubeKmSince} km since last lube (500 km interval)."
            )
        }
        if (settings.lastEngineOilOdoKm >= 0 && settings.engineOilKmSince >= ServiceType.ENGINE_OIL.defaultIntervalKm) {
            postOnce(
                context,
                key = "engine_oil",
                notifId = 3102,
                title = "NS200 Engine Oil Change Due",
                body = "${settings.engineOilKmSince} km since last 20W-50 oil change (${"%,d".format(ServiceType.ENGINE_OIL.defaultIntervalKm)} km interval)."
            )
        }
        if (settings.lastAirFilterOdoKm >= 0 && settings.airFilterKmSince >= 10000) {
            postOnce(
                context,
                key = "air_filter",
                notifId = 3103,
                title = "NS200 Air Filter Due",
                body = "${settings.airFilterKmSince} km since last air filter service (10,000 km interval)."
            )
        }

        // Document expiry alerts (within 15 days or expired)
        docs.forEachIndexed { idx, doc ->
            if (doc.expiryEpochMs > 0L) {
                val daysLeft = TimeUnit.MILLISECONDS.toDays(doc.expiryEpochMs - now)
                if (daysLeft <= 15L) {
                    val body = when {
                        daysLeft < 0L -> "${doc.title} expired ${-daysLeft} days ago — renew soon."
                        daysLeft == 0L -> "${doc.title} expires today!"
                        else -> "${doc.title} expires in $daysLeft days."
                    }
                    postOnce(
                        context,
                        key = "doc_${doc.id}",
                        notifId = 3200 + (idx % 50),
                        title = "Document Expiry Alert · ${doc.title}",
                        body = body
                    )
                }
            }
        }

        // Tyre pressure check reminder (every 14 days after first check)
        if (tyre.lastCheckedMs > 0L) {
            val daysSince = TimeUnit.MILLISECONDS.toDays(now - tyre.lastCheckedMs)
            if (daysSince >= 14L) {
                postOnce(
                    context,
                    key = "tyre_psi",
                    notifId = 3104,
                    title = "Check NS200 Tyre Pressure",
                    body = "Last checked $daysSince days ago. Recommended cold PSI: 25 Front / 28–32 Rear."
                )
            }
        }
    }

    private fun postOnce(context: Context, key: String, notifId: Int, title: String, body: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val last = prefs.getLong(key, 0L)
        if (now - last < COOLDOWN_MS) return

        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        runCatching {
            mgr.notify(notifId, notif)
            prefs.edit { putLong(key, now) }
        }
    }

    private fun ensureChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Maintenance & Document Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        )
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }
}
