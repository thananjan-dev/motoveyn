package com.motoveyn.app.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.os.Build
import com.motoveyn.app.model.Maneuver
import kotlin.math.abs

internal class IconMask(val words: LongArray, val popcount: Int, val hash: Long) {
    companion object {
        const val WORD_COUNT = 64
        const val SIDE = 64
        private const val FNV_OFFSET_BASIS = -3750763034362895579L
        private const val FNV_PRIME = 1099511628211L

        fun fromBooleans(bits: BooleanArray): IconMask {
            val words = LongArray(WORD_COUNT)
            var pop = 0
            var hash = FNV_OFFSET_BASIS
            for (w in 0 until WORD_COUNT) {
                val base = w shl 6
                var word = 0L
                for (b in 0 until 64) {
                    if (bits[base + b]) {
                        word = word or (1L shl b)
                    }
                }
                words[w] = word
                pop += word.countOneBits()
                hash = (hash xor word) * FNV_PRIME
            }
            return IconMask(words, pop, hash)
        }

        fun matchIconMask(shape: IconMask, templates: List<Pair<Maneuver, IconMask>>): Maneuver? {
            if (shape.popcount == 0) return null
            val shapeWords = shape.words
            val shapePop = shape.popcount
            var bestDir: Maneuver? = null
            var bestScore = -1.0
            var bestOtherScore = -1.0

            for (idx in templates.indices) {
                val entry = templates[idx]
                val direction = entry.first
                val sample = entry.second
                val sampleWords = sample.words
                var intersection = 0
                for (w in 0 until WORD_COUNT) {
                    intersection += (shapeWords[w] and sampleWords[w]).countOneBits()
                }
                val union = shapePop + sample.popcount - intersection
                val score = if (union == 0) 0.0 else intersection.toDouble() / union
                if (bestDir == null) {
                    bestDir = direction
                    bestScore = score
                } else if (score > bestScore) {
                    if (direction != bestDir && bestScore > bestOtherScore) {
                        bestOtherScore = bestScore
                    }
                    bestDir = direction
                    bestScore = score
                } else if (direction != bestDir && score > bestOtherScore) {
                    bestOtherScore = score
                }
            }

            if (bestDir == null || bestScore < 0.72) return null
            val margin = if (bestScore >= 0.93) 0.035 else 0.045
            return if (bestOtherScore > bestScore - margin) null else bestDir
        }
    }
}

/** Match rendered notification arrows to the resources of the installed Maps version.
 * Never assume resource IDs are stable or keep notification images on disk. */
internal class MapsIcons(private val context: Context) {
    private val pkg = "com.google.android.apps.maps"
    private val resources by lazy { context.packageManager.getResourcesForApplication(pkg) }

    private val scratchSize = 128
    private val scratchLock = Any()
    private val scratchBitmap: Bitmap by lazy {
        Bitmap.createBitmap(scratchSize, scratchSize, Bitmap.Config.ARGB_8888)
    }
    private val scratchCanvas: Canvas by lazy { Canvas(scratchBitmap) }
    private val scratchPixels = IntArray(scratchSize * scratchSize)
    private val scratchInk = BooleanArray(scratchSize * scratchSize)
    private val scratchSampled = BooleanArray(IconMask.SIDE * IconMask.SIDE)

    private class CachedEntry(val mask: IconMask, val maneuver: Maneuver?)
    private val cacheLock = Any()
    private val matchCache = LinkedHashMap<Long, MutableList<CachedEntry>>(32, 0.75f, true)
    private var cachedCount = 0

    private val templates: List<Pair<Maneuver, IconMask>> by lazy {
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
            synchronized(cacheLock) {
                matchCache[shape.hash]?.firstOrNull { it.mask.words.contentEquals(shape.words) }?.let {
                    return it.maneuver
                }
            }
            val matched = IconMask.matchIconMask(shape, templates)
            synchronized(cacheLock) {
                val bucket = matchCache.getOrPut(shape.hash) { ArrayList(1) }
                if (bucket.none { it.mask.words.contentEquals(shape.words) }) {
                    bucket.add(CachedEntry(shape, matched))
                    cachedCount++
                    while (cachedCount > MAX_CACHE_ENTRIES) {
                        val iter = matchCache.entries.iterator()
                        if (!iter.hasNext()) break
                        val eldest = iter.next()
                        cachedCount -= eldest.value.size
                        iter.remove()
                    }
                }
            }
            matched
        }.getOrNull()
    }

    // Remove background color and padding before packing into a 64x64 bitmask.
    private fun mask(drawable: Drawable): IconMask? = synchronized(scratchLock) {
        val n = scratchSize
        scratchBitmap.eraseColor(0)
        drawable.setBounds(0, 0, n, n)
        drawable.draw(scratchCanvas)
        scratchBitmap.getPixels(scratchPixels, 0, n, 0, 0, n, n)
        val pixels = scratchPixels
        val ink = scratchInk
        val bg = pixels[0]
        val transparent = (bg ushr 24) < 96
        var x0 = n
        var y0 = n
        var x1 = 0
        var y1 = 0
        val bgR = bg and 255
        val bgG = bg shr 8 and 255
        val bgB = bg shr 16 and 255
        for (i in pixels.indices) {
            ink[i] = false
            val p = pixels[i]
            if (p ushr 24 < 112) continue
            if (!transparent && abs((p and 255) - bgR) +
                abs((p shr 8 and 255) - bgG) +
                abs((p shr 16 and 255) - bgB) < 180) continue
            ink[i] = true
            val x = i % n
            val y = i / n
            if (x < x0) x0 = x
            if (x > x1) x1 = x
            if (y < y0) y0 = y
            if (y > y1) y1 = y
        }
        if (x1 - x0 < 6 || y1 - y0 < 6) return null
        val side = IconMask.SIDE
        val wSpan = x1 - x0 + 1
        val hSpan = y1 - y0 + 1
        val sampled = scratchSampled
        for (sy in 0 until side) {
            val rowOffset = (y0 + (sy * 2 + 1) * hSpan / (2 * side)) * n
            val dstOffset = sy * side
            for (sx in 0 until side) {
                val x = x0 + (sx * 2 + 1) * wSpan / (2 * side)
                sampled[dstOffset + sx] = ink[rowOffset + x]
            }
        }
        IconMask.fromBooleans(sampled)
    }

    private companion object {
        const val MAX_CACHE_ENTRIES = 32
    }
}
