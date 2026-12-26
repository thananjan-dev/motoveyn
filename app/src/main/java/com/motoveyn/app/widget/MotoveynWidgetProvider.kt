package com.motoveyn.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.motoveyn.app.MainActivity
import com.motoveyn.app.R
import com.motoveyn.app.ble.BleLinkState
import com.motoveyn.app.ble.MotoveynBleManager
import com.motoveyn.app.data.MotoveynRepository
import com.motoveyn.app.model.ServiceType
import com.motoveyn.app.model.estimateFuelGauge
import com.motoveyn.app.model.nextService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MotoveynWidgetProvider : AppWidgetProvider() {

    companion object {
        fun requestRefresh(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, MotoveynWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                ids.forEach { id -> updateWidget(context, mgr, id) }
            }
        }

        private fun updateWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val repo = MotoveynRepository(context)
            val settings = repo.loadSettings()
            val fuel = repo.loadFuelEntries()
            val pin = repo.loadParkingPin()
            val ble = MotoveynBleManager.getInstance(context)

            val validMpgs = fuel.filter { it.mileageKmPerL > 0 }
            val avgMpg = if (validMpgs.isNotEmpty()) validMpgs.map { it.mileageKmPerL }.average() else 0.0
            val fuelEst = estimateFuelGauge(settings, fuel)
            val estRangeKm = when {
                fuelEst.hasBaseline -> fuelEst.dteKm
                avgMpg > 0 -> (avgMpg * settings.tankLiters).toInt()
                else -> 0
            }

            val next = settings.nextService(repo.loadServiceRecords())
            val serviceText = when {
                next != null -> {
                    val kind = next.type.label.substringBefore(" ")
                    if (next.remainingKm <= 0) "$kind due" else "$kind ${next.remainingKm} km"
                }
                settings.lastChainLubeOdoKm < 0 -> "No service yet"
                settings.chainLubeKmSince >= 500 -> "Chain DUE"
                settings.lastEngineOilOdoKm >= 0 && settings.engineOilKmSince >= ServiceType.ENGINE_OIL.defaultIntervalKm -> "Oil DUE"
                else -> "Chain ${(500 - settings.chainLubeKmSince).coerceAtLeast(0)}km"
            }

            val pinText = if (pin != null) {
                SimpleDateFormat("HH:mm", Locale.US).format(Date(pin.timestampMs))
            } else {
                "Not pinned"
            }

            val statusText = when (ble.linkState.value) {
                BleLinkState.CONNECTED -> "CONNECTED"
                BleLinkState.CONNECTING -> "LINKING..."
                BleLinkState.SCANNING -> "AUTO-SCAN"
                BleLinkState.DISCONNECTED -> if (settings.autoConnectOnIgnition) "STANDBY" else "IDLE"
            }

            val launchIntent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val views = RemoteViews(context.packageName, R.layout.widget_motoveyn).apply {
                setTextViewText(R.id.widget_status, statusText)
                setTextViewText(R.id.widget_range, if (estRangeKm > 0) "${estRangeKm} km" else "-- km")
                setTextViewText(R.id.widget_service, serviceText)
                setTextViewText(R.id.widget_pin, pinText)
                setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            }
            mgr.updateAppWidget(widgetId, views)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> updateWidget(context, appWidgetManager, id) }
    }
}
