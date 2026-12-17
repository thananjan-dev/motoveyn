package com.motoveyn.app.service

import com.motoveyn.app.model.Maneuver

internal object Direction {
    private val instruction = Regex(
        """\b(?:(u[\s-]?turn|sharp|slight|bear|keep|turn|take a|fork|stay|merge)\s+(?:to the )?(left|right)|""" +
            """(left|right) (?:onto|at)\b|(?:continue |go |head )?straight(?: ahead)?\b|u[\s-]?turn\b|roundabout|rotary)\b"""
    )

    fun fromText(raw: String, meters: Int): Maneuver? {
        val text = raw.lowercase().replace('‑', '-').replace('–', '-').replace('\u00a0', ' ')
        if (meters in 0..50 && Regex("""\b(arrived|you have arrived|your destination is|arrive at)\b""").containsMatchIn(text))
            return Maneuver.DESTINATION_REACHED
        val match = instruction.find(text)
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
