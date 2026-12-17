package com.motoveyn.app.data

import android.content.Context
import androidx.core.content.edit
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Only structured ride and navigation events belong here. No notification content or locations. */
object RideDiagnostics {
    private const val LIMIT = 400
    private val clock = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss")
    private fun store(context: Context) = context.getSharedPreferences("ride_diagnostics", Context.MODE_PRIVATE)

    @Synchronized
    fun record(context: Context, event: String) {
        val prefs = store(context)
        val next = prefs.getLong("next", 0)
        prefs.edit {
            putString((next % LIMIT).toString(), "${LocalDateTime.now().format(clock)} $event")
            putLong("next", next + 1)
        }
    }

    @Synchronized
    fun history(context: Context): List<String> {
        val prefs = store(context)
        val next = prefs.getLong("next", 0)
        return ((next - LIMIT).coerceAtLeast(0) until next).mapNotNull {
            prefs.getString((it % LIMIT).toString(), null)
        }
    }
}
