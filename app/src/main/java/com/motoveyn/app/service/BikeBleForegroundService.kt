package com.motoveyn.app.service

import android.Manifest
import android.app.PendingIntent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.LocationManager
import android.os.Build
import com.motoveyn.app.MainActivity
import com.motoveyn.app.ble.MotoveynBleManager
import com.motoveyn.app.data.MotoveynRepository
import com.motoveyn.app.data.RideDiagnostics
import com.motoveyn.app.tracking.RideAndParkingManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat

class BikeBleForegroundService : Service() {

    companion object {
        private const val CHANNEL_ID = "motoveyn_ble_channel"
        private const val NOTIF_ID = 2001
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val ble = MotoveynBleManager.getInstance(this)
        val rides = RideAndParkingManager.getInstance(this)
        val enabled = MotoveynRepository(this).loadSettings().autoRideLoggingEnabled
        val canTrack = enabled &&
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED &&
            getSystemService(LocationManager::class.java).isProviderEnabled(LocationManager.GPS_PROVIDER)

        fun promote(track: Boolean) {
            val message = when {
                track -> "Bike connected · GPS ride logging active"
                enabled -> "Open Motoveyn and enable precise location for ride logging"
                else -> "Bike connection active"
            }
            val notification = NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Motoveyn · Pulsar NS200")
                .setContentText(message)
                .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .build()
            if (Build.VERSION.SDK_INT >= 29) {
                var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                if (track) types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                startForeground(NOTIF_ID, notification, types)
            } else startForeground(NOTIF_ID, notification)
        }

        var tracking = canTrack
        try {
            promote(tracking)
        } catch (e: SecurityException) {
            tracking = false
            RideDiagnostics.record(this, "FGS location unavailable")
            if (runCatching { promote(false) }.isFailure) {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        RideDiagnostics.record(this, "FGS location=$tracking ready=${ble.otcReady.value}")
        if (tracking && ble.otcReady.value) rides.onBikeConnected()
        if (intent == null) {
            // Recover checkpointed rides even if Android restarted only the service.
            if (MotoveynRepository(this).loadSettings().autoConnectOnIgnition) ble.startAutoConnectLoop()
            if (!ble.otcReady.value) stopSelf()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Motoveyn BLE Bridge",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }
}
