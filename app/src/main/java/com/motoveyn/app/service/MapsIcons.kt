package com.motoveyn.app.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.os.Build
import com.motoveyn.app.model.Maneuver
import kotlin.math.abs

/** Match rendered notification arrows to the resources of the installed Maps version.
 * Never assume resource IDs are stable or keep notification images on disk. */
internal class MapsIcons(private val context: Context) {
    private val pkg = "com.google.android.apps.maps"
    private val resources by lazy { context.packageManager.getResourcesForApplication(pkg) }

    private val templates by lazy {
        val names = mutableListOf("straight", "destination")
        for (side in listOf("left", "right")) {
            for (type in listOf("turn_normal", "turn_slight", "turn_sharp", "u_turn", "fork", "keep", "merge",
                "destination", "off_ramp_normal", "on_ramp_normal", "off_ramp_slight", "on_ramp_slight")) {
                names.add("${type}_$side")
            }
        }
        for (rotation in listOf("cw", "ccw")) {
            val base = "roundabout_enter_and_exit_$rotation"
            names += listOf(base, "roundabout_enter_$rotation", "roundabout_exit_$rotation")
            for (exit in listOf("straight", "u_turn", "normal_left", "normal_right", "slight_left",
                "slight_right", "sharp_left", "sharp_right")) names.add("${base}_$exit")
        }
        names.mapNotNull { suffix ->
            val name = "maneuver_$suffix"
            val direction = Direction.fromResource(name) ?: return@mapNotNull null
            @Suppress("DiscouragedApi")
            val id = resources.getIdentifier(name, "drawable", pkg)
            if (id == 0) return@mapNotNull null
            runCatching { mask(resources.getDrawable(id, null)) }.getOrNull()?.let { direction to it }
        }
    }

    fun recognize(icon: Icon?): Maneuver? {
        if (icon == null) return null
        return runCatching {
            if (Build.VERSION.SDK_INT >= 28) {
                if (icon.type == Icon.TYPE_RESOURCE && icon.resPackage == pkg) {
                    Direction.fromResource(resources.getResourceEntryName(icon.resId))?.let { return it }
                }
                if (icon.type != Icon.TYPE_BITMAP && icon.type != Icon.TYPE_ADAPTIVE_BITMAP &&
                    icon.type != Icon.TYPE_RESOURCE) return null
            }
            val shape = mask(icon.loadDrawable(context) ?: return null) ?: return null
            val scores = templates.map { (direction, sample) ->
                var intersection = 0
                var union = 0
                for (i in shape.indices) {
                    if (shape[i] && sample[i]) intersection++
                    if (shape[i] || sample[i]) union++
                }
                direction to intersection.toDouble() / union
            }
            val best = scores.maxByOrNull { it.second } ?: return null
            // Mirrored roundabouts share most of the ring. Relax separation only for near-exact matches.
            val margin = if (best.second >= 0.93) 0.035 else 0.045
            if (best.second < 0.72 || scores.any { it.first != best.first && it.second > best.second - margin }) null
            else best.first
        }.getOrNull()
    }

    // Remove background color and padding before comparing silhouettes.
    private fun mask(drawable: Drawable): BooleanArray? {
        val n = 128
        val bitmap = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, n, n)
        drawable.draw(Canvas(bitmap))
        val pixels = IntArray(n * n)
        bitmap.getPixels(pixels, 0, n, 0, 0, n, n)
        bitmap.recycle()
        val bg = pixels[0]
        val transparent = (bg ushr 24) < 96
        val ink = BooleanArray(n * n)
        var x0 = n
        var y0 = n
        var x1 = 0
        var y1 = 0
        for (i in pixels.indices) {
            val p = pixels[i]
            if (p ushr 24 < 112) continue
            if (!transparent && abs((p and 255) - (bg and 255)) +
                abs((p shr 8 and 255) - (bg shr 8 and 255)) +
                abs((p shr 16 and 255) - (bg shr 16 and 255)) < 180) continue
            ink[i] = true
            x0 = minOf(x0, i % n)
            x1 = maxOf(x1, i % n)
            y0 = minOf(y0, i / n)
            y1 = maxOf(y1, i / n)
        }
        if (x1 - x0 < 6 || y1 - y0 < 6) return null
        val side = 64
        return BooleanArray(side * side) { i ->
            val x = x0 + (i % side * 2 + 1) * (x1 - x0 + 1) / (2 * side)
            val y = y0 + (i / side * 2 + 1) * (y1 - y0 + 1) / (2 * side)
            ink[y * n + x]
        }
    }
}
