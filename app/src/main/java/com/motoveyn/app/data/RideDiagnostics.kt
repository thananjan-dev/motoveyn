package com.motoveyn.app.data

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import androidx.core.content.edit
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Only structured ride and navigation events belong here. No notification content or locations. */
object RideDiagnostics {
    private const val LIMIT = 400
    private const val FLUSH_BATCH_SIZE = 20
    private const val FLUSH_DELAY_MS = 2_000L
    private val clock = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss")
    private val pending = ArrayDeque<String>()
    private val lock = Any()
    @Volatile
    private var appContext: Context? = null
    private val flushThread by lazy {
        HandlerThread("RideDiagnosticsFlush").apply { start() }
    }
    private val flushHandler by lazy { Handler(flushThread.looper) }
    private val flushRunnable = Runnable {
        appContext?.let { flush(it) }
    }

    private fun store(context: Context) = context.getSharedPreferences("ride_diagnostics", Context.MODE_PRIVATE)

    fun record(context: Context, event: String) {
        val line = "${LocalDateTime.now().format(clock)} $event"
        val app = context.applicationContext
        val shouldFlushNow: Boolean
        synchronized(lock) {
            appContext = app
            if (pending.size >= LIMIT) pending.removeFirst()
            pending.addLast(line)
            shouldFlushNow = pending.size >= FLUSH_BATCH_SIZE
        }
        if (shouldFlushNow) {
            flushHandler.removeCallbacks(flushRunnable)
            flushHandler.post(flushRunnable)
        } else {
            flushHandler.removeCallbacks(flushRunnable)
            flushHandler.postDelayed(flushRunnable, FLUSH_DELAY_MS)
        }
    }

    fun flush(context: Context) {
        val batch: List<String>
        synchronized(lock) {
            if (pending.isEmpty()) return
            batch = pending.toList()
            pending.clear()
        }
        val prefs = store(context.applicationContext)
        var next = prefs.getLong("next", 0)
        prefs.edit {
            for (line in batch) {
                putString((next % LIMIT).toString(), line)
                next++
            }
            putLong("next", next)
        }
    }

    fun history(context: Context): List<String> {
        flush(context)
        val prefs = store(context)
        val next = prefs.getLong("next", 0)
        return ((next - LIMIT).coerceAtLeast(0) until next).mapNotNull {
            prefs.getString((it % LIMIT).toString(), null)
        }
    }
}
