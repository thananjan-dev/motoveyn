package com.motoveyn.app.tracking

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import androidx.core.net.toUri
import android.os.Bundle
import android.os.Looper
import com.motoveyn.app.data.MotoveynRepository
import com.motoveyn.app.data.RideDiagnostics
import com.motoveyn.app.widget.MotoveynWidgetProvider
import com.motoveyn.app.model.ParkingPin
import com.motoveyn.app.model.RideTrip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LiveRideStatus(
    val isRecording: Boolean = false,
    val distanceKm: Double = 0.0,
    val currentSpeedKmh: Double = 0.0,
    val topSpeedKmh: Double = 0.0,
    val startTimeMs: Long = 0L
)

/**
 * Zero-dependency native Android GPS Ride Logger & Auto Parking Pin manager.
 * Starts recording when the NS200 BLE connects, finishes + saves the RideTrip & ParkingPin
 * when ignition turns OFF (BLE disconnects).
 */
@SuppressLint("MissingPermission")
class RideAndParkingManager private constructor(private val context: Application) {

    companion object {
        @Volatile
        private var instance: RideAndParkingManager? = null

        fun getInstance(context: Context): RideAndParkingManager =
            instance ?: synchronized(this) {
                instance ?: RideAndParkingManager(context.applicationContext as Application).also { instance = it }
            }
    }

    private val repo = MotoveynRepository(context)
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val _parkingPin = MutableStateFlow(repo.loadParkingPin())
    val parkingPin: StateFlow<ParkingPin?> = _parkingPin.asStateFlow()

    private val _rideTrips = MutableStateFlow(repo.loadRideTrips())
    val rideTrips: StateFlow<List<RideTrip>> = _rideTrips.asStateFlow()

    private val _liveRide = MutableStateFlow(LiveRideStatus())
    val liveRide: StateFlow<LiveRideStatus> = _liveRide.asStateFlow()

    private var lastLocation: Location? = null
    private var ride: RideProgress? = null
    private var disconnectedAt: Long? = null
    private val handler = android.os.Handler(Looper.getMainLooper())
    private val finalizeDisconnect = Runnable {
        finishRideIfRecording()
        context.stopService(Intent(context, com.motoveyn.app.service.BikeBleForegroundService::class.java))
    }

    var onTripCompleted: ((RideTrip) -> Unit)? = null

    init { recoverPendingRide() }

    private fun recoverPendingRide() {
        repo.pendingRide()?.let { trip ->
            _rideTrips.value = repo.completeRide(trip)
            RideDiagnostics.record(context, "RIDE recovered through last GPS fix")
        }
    }

    internal fun acceptLocation(loc: Location) {
        val progress = ride ?: return
        if (disconnectedAt != null) return
        if (!loc.hasAccuracy() || loc.accuracy > 40f) return
        val previous = lastLocation
        if (previous != null && loc.elapsedRealtimeNanos <= previous.elapsedRealtimeNanos) return
        val speed = if (loc.hasSpeed()) (loc.speed * 3.6).coerceIn(0.0, 220.0) else 0.0
        if (previous == null) RideDiagnostics.record(context, "GPS first fix")
        else {
            val elapsed = (loc.elapsedRealtimeNanos - previous.elapsedRealtimeNanos) / 1e9
            val meters = previous.distanceTo(loc).toDouble()
            if (!progress.add(meters, elapsed, speed, loc.accuracy.toDouble())) return
        }
        lastLocation = loc
        val now = System.currentTimeMillis()
        if (progress.shouldCheckpoint(now)) progress.snapshot(now)?.let(repo::checkpoint)
        _liveRide.value = LiveRideStatus(true, progress.meters / 1000, speed, progress.topSpeed, progress.start)
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(loc: Location) = acceptLocation(loc)
        @Deprecated("Deprecated in Android API")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) = RideDiagnostics.record(context, "GPS enabled")
        override fun onProviderDisabled(provider: String) = RideDiagnostics.record(context, "GPS disabled")
    }

    fun cancelPendingDisconnect() {
        disconnectedAt = null
        handler.removeCallbacks(finalizeDisconnect)
        if (_parkingPin.value != null) clearParkingPin()
    }

    fun onBikeConnected() {
        cancelPendingDisconnect()
        if (!repo.loadSettings().autoRideLoggingEnabled || ride != null) return
        val manager = locationManager ?: return
        lastLocation = null
        val progress = RideProgress(System.currentTimeMillis())
        runCatching {
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 5f,
                locationListener, Looper.getMainLooper())
        }.onFailure {
            RideDiagnostics.record(context, "GPS registration failed ${it.javaClass.simpleName}")
        }.onSuccess {
            ride = progress
            _liveRide.value = LiveRideStatus(isRecording = true, startTimeMs = progress.start)
            RideDiagnostics.record(context, "RIDE started")
        }
    }

    fun onBikeDisconnected(immediate: Boolean = false) {
        disconnectedAt = System.currentTimeMillis()
        ride?.snapshot(System.currentTimeMillis())?.let(repo::checkpoint)
        RideDiagnostics.record(context, "BLE disconnected")
        if (repo.loadSettings().autoParkingPinEnabled) captureParkingPin("Auto-pinned on ignition OFF")
        handler.removeCallbacks(finalizeDisconnect)
        // Let a short radio dropout rejoin the same trip, even if Maps has already closed.
        if (immediate) finalizeDisconnect.run() else handler.postDelayed(finalizeDisconnect, 12_000L)
    }

    fun finishRideIfRecording() {
        val progress = ride ?: return
        ride = null
        runCatching { locationManager?.removeUpdates(locationListener) }
        _liveRide.value = LiveRideStatus()
        val trip = progress.snapshot(disconnectedAt ?: System.currentTimeMillis())
        if (trip == null) {
            RideDiagnostics.record(context, "RIDE skipped: ${progress.meters.toInt()}m, below 200m")
            return
        }
        _rideTrips.value = repo.completeRide(trip)
        RideDiagnostics.record(context, "RIDE saved ${progress.meters.toInt()}m ${trip.durationMin}min")
        MotoveynWidgetProvider.requestRefresh(context)
        onTripCompleted?.invoke(trip)
    }

    fun captureParkingPin(label: String = "Pinned manually"): ParkingPin? {
        val loc = lastLocation ?: bestLastKnownLocation() ?: return null
        val pin = ParkingPin(
            lat = loc.latitude,
            lon = loc.longitude,
            timestampMs = System.currentTimeMillis(),
            label = label
        )
        _parkingPin.value = pin
        repo.saveParkingPin(pin)
        return pin
    }

    fun clearParkingPin() {
        _parkingPin.value = null
        repo.saveParkingPin(null)
    }

    fun deleteRide(id: String) {
        val updated = _rideTrips.value.filterNot { it.id == id }
        repo.saveRideTrips(updated)
        _rideTrips.value = updated
    }

    fun reloadFromRepo() {
        recoverPendingRide()
        _parkingPin.value = repo.loadParkingPin()
        _rideTrips.value = repo.loadRideTrips()
    }

    fun openWalkBackToBike(): Boolean {
        val pin = _parkingPin.value ?: return false
        val navUri = "google.navigation:q=${pin.lat},${pin.lon}&mode=w".toUri()
        val navIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(navIntent)
            true
        }.getOrElse {
            val geoUri = "geo:${pin.lat},${pin.lon}?q=${pin.lat},${pin.lon}(NS200+Parked)".toUri()
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, geoUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                true
            }.getOrDefault(false)
        }
    }

    fun requestCurrentLocation(onResult: (Location?) -> Unit) {
        val cached = lastLocation ?: bestLastKnownLocation()
        if (cached != null && (System.currentTimeMillis() - cached.time) <= 120_000L) {
            onResult(cached)
            return
        }
        val mgr = locationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && mgr != null) {
            val provider = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .firstOrNull { p -> runCatching { mgr.isProviderEnabled(p) }.getOrDefault(false) }
            if (provider != null) {
                val requested = runCatching {
                    mgr.getCurrentLocation(provider, null, context.mainExecutor) { fresh ->
                        onResult(fresh ?: cached)
                    }
                    true
                }.getOrDefault(false)
                if (requested) return
            }
        }
        onResult(cached)
    }

    private fun bestLastKnownLocation(): Location? {
        val mgr = locationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (p in providers) {
            val loc = runCatching { mgr.getLastKnownLocation(p) }.getOrNull() ?: continue
            if (best == null || loc.time > best.time) best = loc
        }
        return best
    }
}
