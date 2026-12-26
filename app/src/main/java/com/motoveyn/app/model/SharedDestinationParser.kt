package com.motoveyn.app.model

import java.net.URLDecoder

internal object SharedDestinationParser {
    private val GEO_TOKEN_REGEX = Regex("""(?i)\bgeo:[^\s]+""")
    private val COORDS_WITH_LABEL_REGEX = Regex("""^(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)(?:\s*\(.*\))?$""")
    private val BARE_COORDS_REGEX = Regex("""^(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)$""")
    private val QUERY_PARAM_Q_REGEX = Regex("""(?:^|&)q=([^&]+)""", RegexOption.IGNORE_CASE)
    private val URL_AT_COORDS_REGEX = Regex("""@(-?\d+\.\d+),(-?\d+\.\d+)""")
    private val URL_PARAM_COORDS_REGEX = Regex("""[?&](?:q|query|ll)=(-?\d+(?:\.\d+)?)(?:%2C|,)\s*(-?\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
    private val URL_PARAM_TEXT_REGEX = Regex("""[?&](?:q|query)=([^&\s]+)""", RegexOption.IGNORE_CASE)

    fun parseGeoUri(rawUri: String?): String? {
        val trimmed = rawUri?.trim().orEmpty()
        if (trimmed.isEmpty() || !trimmed.startsWith("geo:", ignoreCase = true)) return null

        val body = trimmed.substring(4)
        val qIdx = body.indexOf('?')
        val coordsPart = (if (qIdx >= 0) body.substring(0, qIdx) else body).trim()
        val queryPart = if (qIdx >= 0) body.substring(qIdx + 1) else ""

        if (queryPart.isNotBlank()) {
            val qMatch = QUERY_PARAM_Q_REGEX.find(queryPart)
            if (qMatch != null) {
                val decoded = decodeUrlComponent(qMatch.groupValues[1]).trim()
                if (decoded.isNotEmpty()) {
                    val coordMatch = COORDS_WITH_LABEL_REGEX.matchEntire(decoded)
                    return if (coordMatch != null) {
                        "${coordMatch.groupValues[1]},${coordMatch.groupValues[2]}"
                    } else {
                        decoded
                    }
                }
            }
        }

        val bareMatch = BARE_COORDS_REGEX.matchEntire(coordsPart)
        if (bareMatch != null) {
            val lat = bareMatch.groupValues[1].toDoubleOrNull()
            val lon = bareMatch.groupValues[2].toDoubleOrNull()
            if (lat != null && lon != null && !(lat == 0.0 && lon == 0.0)) {
                return "${bareMatch.groupValues[1]},${bareMatch.groupValues[2]}"
            }
        }

        return null
    }

    fun parseSharedText(rawText: String?): String? {
        val trimmed = rawText?.trim().orEmpty()
        if (trimmed.isEmpty()) return null

        GEO_TOKEN_REGEX.find(trimmed)?.let { token ->
            parseGeoUri(token.value)?.let { return it }
        }

        URL_AT_COORDS_REGEX.find(trimmed)?.let { match ->
            return "${match.groupValues[1]},${match.groupValues[2]}"
        }

        URL_PARAM_COORDS_REGEX.find(trimmed)?.let { match ->
            return "${match.groupValues[1]},${match.groupValues[2]}"
        }

        URL_PARAM_TEXT_REGEX.find(trimmed)?.let { match ->
            val decoded = decodeUrlComponent(match.groupValues[1]).trim()
            if (decoded.isNotEmpty()) {
                val coordMatch = COORDS_WITH_LABEL_REGEX.matchEntire(decoded)
                return if (coordMatch != null) {
                    "${coordMatch.groupValues[1]},${coordMatch.groupValues[2]}"
                } else {
                    decoded
                }
            }
        }

        val nonUrlLines = trimmed.lines()
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() &&
                    !line.startsWith("http://", ignoreCase = true) &&
                    !line.startsWith("https://", ignoreCase = true)
            }
        if (nonUrlLines.isNotEmpty()) {
            return nonUrlLines.joinToString(", ")
        }

        return trimmed
    }

    private fun decodeUrlComponent(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
}
