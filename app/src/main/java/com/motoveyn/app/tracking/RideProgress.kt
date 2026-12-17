package com.motoveyn.app.tracking

import com.motoveyn.app.model.RideTrip
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

internal class RideProgress(val start: Long) {
    private val id = UUID.randomUUID().toString()
    private val label = SimpleDateFormat("dd MMM · HH:mm", Locale.US).format(Date(start))
    private var lastCheckpoint = 0L
    var meters = 0.0
        private set
    var topSpeed = 0.0
        private set

    fun add(delta: Double, seconds: Double, speed: Double, accuracy: Double): Boolean {
        if (seconds <= 0 || delta < 3 || delta > 65 * seconds + accuracy) return false
        if (speed < 2 && delta < accuracy) return false
        // A long GPS outage is a new starting fix, not a straight road between the fixes.
        if (seconds <= 90) meters += delta
        topSpeed = maxOf(topSpeed, speed)
        return true
    }

    fun shouldCheckpoint(now: Long): Boolean {
        if (meters < 200 || (lastCheckpoint != 0L && now - lastCheckpoint < 10_000)) return false
        lastCheckpoint = now
        return true
    }

    fun snapshot(end: Long): RideTrip? {
        if (meters < 200) return null
        val elapsed = (end - start).coerceAtLeast(1000L)
        return RideTrip(id, label, start, end, meters / 1000, (elapsed / 60000).toInt().coerceAtLeast(1),
            (meters * 3600 / elapsed).coerceAtMost(220.0), topSpeed)
    }
}
