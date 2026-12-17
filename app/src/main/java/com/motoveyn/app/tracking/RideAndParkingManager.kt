package com.motoveyn.app.tracking

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import androidx.core.net.toUri
import android.os.Bundle
import android.os.Looper
import com.motoveyn.app.data.MotoveynRepository
import com.motoveyn.app.model.ParkingPin
import com.motoveyn.app.model.RideTrip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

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
    private var accumulatedMeters = 0.0
    private var topSpeedKmh = 0.0
    private var rideStartMs = 0L

    var onTripCompleted: ((RideTrip) -> Unit)? = null

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(loc: Location) {
            if (loc.hasAccuracy() && loc.accuracy > 40f) return
            val prev = lastLocation
            if (prev != null) {
                val delta = prev.distanceTo(loc).toDouble()
                if (delta in 3.0..500.0) {
                    accumulatedMeters += delta
                }
            }
            lastLocation = loc
            val speedKmh = if (loc.hasSpeed()) (loc.speed * 3.6).coerceIn(0.0, 220.0) else 0.0
            if (speedKmh > topSpeedKmh) topSpeedKmh = speedKmh

            _liveRide.value = _liveRide.value.copy(
                distanceKm = accumulatedMeters / 1000.0,
                currentSpeedKmh = speedKmh,
                topSpeedKmh = topSpeedKmh
            )
        }

        @Deprecated("Deprecated in Android API")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    fun onBikeConnected() {
        // Rider is back on the NS200 — automatically clear the previous parking pin
        if (_parkingPin.value != null) {
            clearParkingPin()
        }
        val settings = repo.loadSettings()
        if (!settings.autoRideLoggingEnabled) return
        if (_liveRide.value.isRecording) return

        accumulatedMeters = 0.0
        topSpeedKmh = 0.0
        rideStartMs = System.currentTimeMillis()
        lastLocation = bestLastKnownLocation()
        _liveRide.value = LiveRideStatus(
            isRecording = true,
            distanceKm = 0.0,
            currentSpeedKmh = 0.0,
            topSpeedKmh = 0.0,
            startTimeMs = rideStartMs
        )

        runCatching {
            locationManager?.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                3000L,
                8f,
                locationListener,
                Looper.getMainLooper()
            )
        }
    }

    fun onBikeDisconnected() {
        val settings = repo.loadSettings()
        if (settings.autoParkingPinEnabled) {
            captureParkingPin(label = "Auto-pinned on ignition OFF")
        }
        finishRideIfRecording()
    }

    fun finishRideIfRecording() {
        if (!_liveRide.value.isRecording) return
        runCatching { locationManager?.removeUpdates(locationListener) }

        val endMs = System.currentTimeMillis()
        val distKm = accumulatedMeters / 1000.0
        val durationMin = ((endMs - rideStartMs) / 60_000L).toInt().coerceAtLeast(1)
        val avgKmh = if (durationMin > 0) (distKm / (durationMin / 60.0)).coerceIn(0.0, 180.0) else 0.0

        _liveRide.value = LiveRideStatus(isRecording = false)

        if (distKm >= 0.2) {
            val dateLabel = SimpleDateFormat("dd MMM · HH:mm", Locale.US).format(Date(rideStartMs))
            val trip = RideTrip(
                id = UUID.randomUUID().toString(),
                dateLabel = dateLabel,
                startMs = rideStartMs,
                endMs = endMs,
                distanceKm = distKm,
                durationMin = durationMin,
                avgSpeedKmh = avgKmh,
                topSpeedKmh = topSpeedKmh
            )
            val updated = (listOf(trip) + _rideTrips.value).take(50)
            _rideTrips.value = updated
            repo.saveRideTrips(updated)
            onTripCompleted?.invoke(trip)
        }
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
