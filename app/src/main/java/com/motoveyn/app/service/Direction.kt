package com.motoveyn.app.service

import com.motoveyn.app.model.Maneuver
import java.util.regex.Pattern

internal object Direction {
    private val DIST_PATTERN = Pattern.compile("(?i)(\\d+(?:[.,]\\d+)*)[\\s\\u00A0]*(km|mi|ft|yd|m)\\b")
    private val THOUSANDS_COMMA_REGEX = Regex("""^\d{1,3}(,\d{3})+$""")
    private val THOUSANDS_DOT_REGEX = Regex("""^\d{1,3}(\.\d{3})+$""")
    private val ARRIVED_REGEX = Regex("""\b(arrived|your destination is)\b""")
    private val instruction = Regex(
        """\b(?:(u[\s-]?turn|sharp|slight|bear|keep|turn|take a|fork|stay|merge)\s+(?:to the )?(left|right)|""" +
            """(left|right) (?:onto|at)\b|(?:continue |go |head )?straight(?: ahead)?\b|u[\s-]?turn\b|roundabout|rotary)\b"""
    )

    fun select(icon: Maneuver?, text: Maneuver?, remainingMeters: Int): Maneuver {
        // A destination pin can be the next step well before arrival.
        if (text == Maneuver.DESTINATION_REACHED) {
            return if (remainingMeters in 0..50) text else Maneuver.UNKNOWN
        }
        if (icon == Maneuver.ROUNDABOUT_LEFT || icon == Maneuver.ROUNDABOUT_RIGHT) return icon
        return text ?: icon?.takeUnless { it == Maneuver.DESTINATION_REACHED } ?: Maneuver.UNKNOWN
    }

    fun fromText(raw: String, meters: Int): Maneuver? {
        val text = raw.lowercase().replace('‑', '-').replace('–', '-').replace('\u00a0', ' ')
        val match = instruction.find(text)
        if (meters in 0..50 && match == null && ARRIVED_REGEX.containsMatchIn(text))
            return Maneuver.DESTINATION_REACHED
        if (match == null) return when (text.trim()) {
            "left", "←" -> Maneuver.TURN_LEFT
            "right", "→" -> Maneuver.TURN_RIGHT
            "↑" -> Maneuver.STRAIGHT
            else -> null
        }
        val left = match.value.endsWith("left")
        return when {
            "straight" in match.value -> Maneuver.STRAIGHT
            match.value in listOf("roundabout", "rotary") ->
                if ("left" in text) Maneuver.ROUNDABOUT_LEFT else Maneuver.ROUNDABOUT_RIGHT
            match.value.startsWith("u") -> if (left) Maneuver.U_TURN_LEFT else Maneuver.U_TURN_RIGHT
            match.groupValues[1] == "sharp" -> if (left) Maneuver.TURN_SHARP_LEFT else Maneuver.TURN_SHARP_RIGHT
            match.groupValues[1] in listOf("slight", "bear") -> if (left) Maneuver.TURN_SLIGHT_LEFT else Maneuver.TURN_SLIGHT_RIGHT
            match.groupValues[1] in listOf("keep", "stay", "fork", "merge") -> if (left) Maneuver.KEEP_LEFT else Maneuver.KEEP_RIGHT
            left -> Maneuver.TURN_LEFT
            else -> Maneuver.TURN_RIGHT
        }
    }

    fun parseDistanceMeters(raw: String): Int {
        if (raw.isBlank()) return -1
        val m = DIST_PATTERN.matcher(raw)
        if (!m.find()) return -1
        val s = m.group(1) ?: return -1
        val hasComma = ',' in s
        val hasDot = '.' in s
        val normalized = when {
            hasComma && hasDot -> {
                if (s.lastIndexOf('.') > s.lastIndexOf(',')) {
                    s.replace(",", "")
                } else {
                    s.replace(".", "").replace(',', '.')
                }
            }
            hasComma -> {
                when {
                    THOUSANDS_COMMA_REGEX.matches(s) -> s.replace(",", "")
                    s.count { it == ',' } == 1 -> s.replace(',', '.')
                    else -> return -1
                }
            }
            hasDot -> {
                if (s.count { it == '.' } > 1) {
                    if (THOUSANDS_DOT_REGEX.matches(s)) s.replace(".", "") else return -1
                } else {
                    s
                }
            }
            else -> s
        }
        val num = normalized.toDoubleOrNull() ?: return -1
        return when (m.group(2)?.lowercase()) {
            "m" -> num.toInt()
            "km" -> (num * 1000.0).toInt()
            "mi" -> (num * 1609.34).toInt()
            "ft" -> (num * 0.3048).toInt()
            "yd" -> (num * 0.9144).toInt()
            else -> -1
        }
    }

    fun fromResource(name: String): Maneuver? {
        if (!name.startsWith("maneuver_")) return null
        val left = name.endsWith("_left")
        return when {
            "destination" in name -> Maneuver.DESTINATION_REACHED
            "roundabout" in name -> if ("_ccw" in name) Maneuver.ROUNDABOUT_LEFT else Maneuver.ROUNDABOUT_RIGHT
            name == "maneuver_straight" -> Maneuver.STRAIGHT
            !left && !name.endsWith("_right") -> null
            "u_turn" in name -> if (left) Maneuver.U_TURN_LEFT else Maneuver.U_TURN_RIGHT
            "sharp" in name -> if (left) Maneuver.TURN_SHARP_LEFT else Maneuver.TURN_SHARP_RIGHT
            "slight" in name -> if (left) Maneuver.TURN_SLIGHT_LEFT else Maneuver.TURN_SLIGHT_RIGHT
            "keep" in name || "fork" in name || "merge" in name -> if (left) Maneuver.KEEP_LEFT else Maneuver.KEEP_RIGHT
            "normal" in name || "turn_" in name -> if (left) Maneuver.TURN_LEFT else Maneuver.TURN_RIGHT
            else -> null
        }
    }
}
