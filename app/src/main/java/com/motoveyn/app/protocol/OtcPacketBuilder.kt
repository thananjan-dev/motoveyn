package com.motoveyn.app.protocol

import android.os.Build
import com.motoveyn.app.model.Maneuver
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicInteger

enum class CallState(val value: Int) {
    NO_CALL(0),
    INCOMING_CALL(1),
    OUTGOING_CALL(2),
    ACTIVE_CALL(3),
    END_CALL(4)
}

enum class AlertType(val value: Byte) {
    SMS(1),
    WHATSAPP(2)
}

/**
 * Hardware-verified OTC Engineering BLE packet encoder for Bajaj Pulsar NS200 (Segmented LCD).
 * Based on MIT-licensed PulsarNav protocol specification (reverse-engineered from Bajaj Ride Connect).
 */
object OtcPacketBuilder {

    const val TBT_PACKET_SIZE = 48
    const val GENERAL_PACKET_SIZE = 89
    const val GENERAL_LEGACY_SIZE = 55
    const val ALERT_PACKET_SIZE = 44
    const val MISSED_CALL_PACKET_SIZE = 63

    private const val MAX_STREET_LEN = 31
    private const val MAX_NAME_LEN = 32
    private const val MAX_PHONE_LEN = 18

    private val NON_STREET_CHARS = Regex("[^0-9a-zA-Z. ]")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val NON_ASCII_REGEX = Regex("[^\\x20-\\x7E]")

    // Round to the closest representable fill level on each display.
    private fun batteryBars(percent: Int, segments: Int): Int =
        (percent.coerceIn(0, 100) * segments + 50) / 100

    private val heartbeatCounter = AtomicInteger(0)

    private fun nextHeartbeat(): Byte = (heartbeatCounter.incrementAndGet() and 0xFF).toByte()

    /**
     * 48-byte Turn-by-Turn Navigation frame (Characteristic 0110676e-...).
     *
     * Byte Layout:
     *  0     : bit0 = type (1=active, 0=stop) | bit4 = step unit (1=m, 0=km) | bit7 = PM flag (1=PM, 0=AM)
     *  1     : maneuver opcode (66..90 base; +32 = 98..122 blinking when < 100m, except destination reached)
     *  2-5   : step distance (fracLow, fracHigh, intLow, intHigh)
     *  6     : ETA minute (0-59)
     *  7     : ETA hour (1-12) | (roundabout exit << 4)
     *  8-11  : total remaining distance (fracLow, fracHigh, intLow, intHigh)
     *  12    : bit0 = total unit (1=m, 0=km) | bits2-3 = GPS active (1)
     *  13    : takeMeHome ack (0)
     *  14    : street text length (max 31)
     *  15-45 : street text ASCII (31 bytes)
     *  46    : unused (0)
     *  47    : checksum = sum(bytes[0..46]) & 0xFF
     */
    fun buildTbtPacket(
        maneuver: Maneuver,
        distanceMeters: Int,
        totalDistanceMeters: Int = distanceMeters,
        etaHour12: Int = 12,
        etaMinute: Int = 0,
        isPm: Boolean = false,
        streetName: String = "",
        roundaboutExit: Int = 0,
        enableBlinkUnder100m: Boolean = true,
        frameType: Int = 1
    ): ByteArray {
        val step = formatDistance(distanceMeters.coerceAtLeast(0).toDouble())
        val total = formatDistance(totalDistanceMeters.coerceAtLeast(0).toDouble())

        var cleanStreet = streetName.replace(NON_STREET_CHARS, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
        if (cleanStreet.length > MAX_STREET_LEN) {
            cleanStreet = cleanStreet.substring(0, MAX_STREET_LEN)
        }

        val buf = ByteArray(TBT_PACKET_SIZE)

        // Byte 0: frame type (bit0) | step unit (bit4: 1=m, 0=km) | PM flag (bit7)
        var b0 = frameType and 0x01
        b0 = b0 or ((step[0].toInt() and 0x01) shl 4)
        if (isPm) b0 = b0 or 0x80
        buf[0] = b0.toByte()

        // Byte 1: maneuver opcode (+32 for clusters supporting hardware blink when < 100m)
        var icon = if (frameType == 0) 0 else maneuver.opcode.toInt()
        if (frameType == 1 &&
            enableBlinkUnder100m &&
            distanceMeters in 0..99 &&
            icon != Maneuver.DESTINATION_REACHED.opcode.toInt() &&
            icon in 1..97
        ) {
            icon += 32
        }
        buf[1] = (icon and 0xFF).toByte()

        // Bytes 2-5: step distance (fracLow, fracHigh, intLow, intHigh)
        buf[2] = step[4]
        buf[3] = step[3]
        buf[4] = step[2]
        buf[5] = step[1]

        // Byte 6: ETA minute (0-59)
        buf[6] = etaMinute.coerceIn(0, 59).toByte()

        // Byte 7: ETA hour (1-12) | (roundabout exit << 4)
        val validHour = if (frameType == 0) 0 else etaHour12.coerceIn(1, 12)
        buf[7] = ((validHour and 0x0F) or ((roundaboutExit.coerceIn(0, 15) and 0x0F) shl 4)).toByte()

        // Bytes 8-11: total remaining distance
        buf[8] = total[4]
        buf[9] = total[3]
        buf[10] = total[2]
        buf[11] = total[1]

        // Byte 12: total-unit (bit0) | GPS active status (bits2-3 = 1)
        val gpsActive = 1
        buf[12] = ((total[0].toInt() and 0x01) or (gpsActive shl 2)).toByte()

        // Byte 13: takeMeHome ack (0)
        buf[13] = 0

        // Bytes 14-45: street length + ASCII content
        if (cleanStreet.isNotEmpty()) {
            val streetBytes = cleanStreet.toByteArray(StandardCharsets.US_ASCII)
            val len = streetBytes.size.coerceAtMost(MAX_STREET_LEN)
            buf[14] = len.toByte()
            System.arraycopy(streetBytes, 0, buf, 15, len)
        } else {
            buf[14] = 0
        }

        // Byte 46: unused (0)
        buf[46] = 0

        // Byte 47: checksum of bytes 0..46
        buf[47] = checksum(buf, 47)
        return buf
    }

    fun buildStopNavPacket(): ByteArray {
        return buildTbtPacket(
            maneuver = Maneuver.STRAIGHT,
            distanceMeters = 0,
            totalDistanceMeters = 0,
            etaHour12 = 0,
            etaMinute = 0,
            isPm = false,
            streetName = "",
            roundaboutExit = 0,
            enableBlinkUnder100m = false,
            frameType = 0
        )
    }

    /**
     * 89-byte General Status & Telemetry Packet (V2) for Characteristic 0210676e-...
     * Sent immediately after MTU negotiation and every 5 seconds as the link heartbeat.
     * Drives phone battery bars, signal bars, and incoming/active caller ID on the NS200 LCD.
     */
    fun buildGeneralPacketV2(
        phoneBatteryPct: Int,
        volumeLevel: Int = 8,
        signalBars: Int = 4,
        callState: CallState = CallState.NO_CALL,
        callerDisplayName: String? = null,
        callAcceptAck: Int = 0,
        callRejectAck: Int = 0,
        missedCallCount: Int = 0
    ): ByteArray {
        val hb = nextHeartbeat()
        val buf = ByteArray(GENERAL_PACKET_SIZE)

        // [0] Volume (low nibble 0..15) | 0xC0 header marker
        buf[0] = ((volumeLevel.coerceIn(0, 15) and 0x0F) or 0xC0).toByte()

        // [1] Battery coarse bars 0..3 (bits 4-5) | Call state (bits 0-3)
        val batBars = batteryBars(phoneBatteryPct, 3)
        buf[1] = (((batBars and 0x03) shl 4) or (callState.value and 0x0F)).toByte()

        // [2] Signal bars 0..7 (bits 0-2)
        buf[2] = (signalBars.coerceIn(0, 7) and 0x07).toByte()

        // [4..5] Handlebar M-button call accept/reject acknowledgements
        buf[4] = (callAcceptAck and 0xFF).toByte()
        buf[5] = (callRejectAck and 0xFF).toByte()

        // [13] Missed call count
        buf[13] = missedCallCount.coerceIn(0, 255).toByte()

        // [18..51] Caller ID
        val hasCaller = callState == CallState.INCOMING_CALL || callState == CallState.ACTIVE_CALL
        if (hasCaller && !callerDisplayName.isNullOrBlank()) {
            buf[18] = 1
            var clean = sanitizeAscii(callerDisplayName, MAX_NAME_LEN)
            if (clean.isNotEmpty() && clean.length <= 6) {
                clean = "$clean   "
            }
            val bytes = clean.toByteArray(StandardCharsets.UTF_8)
            val len = bytes.size.coerceAtMost(MAX_NAME_LEN)
            buf[19] = len.toByte()
            System.arraycopy(bytes, 0, buf, 20, len)
        } else {
            buf[18] = 0
        }

        // [54] Heartbeat counter
        buf[54] = hb

        // [55..87] Phone model string
        val model = sanitizeAscii(Build.MODEL ?: "Android", 32)
        val modelBytes = model.toByteArray(StandardCharsets.UTF_8)
        val modelLen = modelBytes.size.coerceAtMost(32)
        buf[55] = modelLen.toByte()
        System.arraycopy(modelBytes, 0, buf, 56, modelLen)

        // [88] Checksum = sum(0..87) & 0xFF
        buf[88] = checksum(buf, 88)
        return buf
    }

    /**
     * 55-byte Legacy General Status Packet for older Bajaj OTC cluster firmware.
     */
    fun buildGeneralPacketLegacy(
        phoneBatteryPct: Int,
        volumeLevel: Int = 8,
        signalBars: Int = 4,
        callState: CallState = CallState.NO_CALL,
        callerDisplayName: String? = null,
        callAcceptAck: Int = 0,
        callRejectAck: Int = 0,
        missedCallCount: Int = 0
    ): ByteArray {
        val hb = nextHeartbeat()
        val buf = ByteArray(GENERAL_LEGACY_SIZE)

        buf[0] = ((volumeLevel.coerceIn(0, 15) and 0x0F) or 0xC0).toByte()

        val batBars = batteryBars(phoneBatteryPct, 4)
        buf[1] = (((batBars and 0x07) shl 3) or (callState.value and 0x0F)).toByte()
        buf[2] = (signalBars.coerceIn(0, 7) and 0x07).toByte()
        buf[3] = if (callState == CallState.ACTIVE_CALL) 1 else 0
        buf[4] = if (callState == CallState.ACTIVE_CALL) 0 else 1
        buf[5] = (callAcceptAck and 0xFF).toByte()
        buf[6] = (callRejectAck and 0xFF).toByte()
        buf[13] = missedCallCount.coerceIn(0, 255).toByte()

        val hasCaller = callState == CallState.INCOMING_CALL || callState == CallState.ACTIVE_CALL
        if (hasCaller && !callerDisplayName.isNullOrBlank()) {
            buf[18] = 1
            var clean = sanitizeAscii(callerDisplayName, 30)
            if (clean.isNotEmpty() && clean.length <= 6) {
                clean = "$clean   "
            }
            val bytes = clean.toByteArray(StandardCharsets.UTF_8)
            val len = bytes.size.coerceAtMost(30)
            buf[20] = len.toByte()
            System.arraycopy(bytes, 0, buf, 21, len)
        } else {
            buf[18] = 0
        }

        buf[53] = hb
        return buf
    }

    /**
     * 44-byte WhatsApp / SMS Alert frame (Characteristic 0410676e-...).
     */
    fun buildAlertPacket(sender: String, alertType: AlertType): ByteArray {
        val buf = ByteArray(ALERT_PACKET_SIZE)
        buf[0] = alertType.value
        val clean = sanitizeAscii(sender, MAX_NAME_LEN).ifBlank { if (alertType == AlertType.WHATSAPP) "Message" else "SMS" }
        val bytes = clean.toByteArray(StandardCharsets.UTF_8)
        val len = bytes.size.coerceAtMost(MAX_NAME_LEN)
        buf[1] = len.toByte()
        if (len > 0) {
            System.arraycopy(bytes, 0, buf, 2, len)
        }
        val epochSec = System.currentTimeMillis() / 1000L
        buf[34] = ((epochSec shr 24) and 0xFF).toByte()
        buf[35] = ((epochSec shr 16) and 0xFF).toByte()
        buf[36] = ((epochSec shr 8) and 0xFF).toByte()
        buf[37] = (epochSec and 0xFF).toByte()
        return buf
    }

    /**
     * 40-byte Legacy Alert frame for older Bajaj NS200 segmented LCD firmware.
     */
    fun buildAlertLegacyPacket(sender: String, alertType: AlertType): ByteArray {
        val buf = ByteArray(40)
        buf[0] = alertType.value
        val clean = sanitizeAscii(sender, MAX_NAME_LEN).ifBlank { if (alertType == AlertType.WHATSAPP) "Message" else "SMS" }
        val bytes = clean.toByteArray(StandardCharsets.UTF_8)
        val len = bytes.size.coerceAtMost(MAX_NAME_LEN)
        buf[1] = len.toByte()
        if (len > 0) {
            System.arraycopy(bytes, 0, buf, 2, len)
        }
        return buf
    }

    /**
     * 63-byte Missed Call frame (Characteristic 0310676e-...).
     */
    fun buildMissedCallPacket(callerName: String, callerNumber: String): ByteArray {
        val buf = ByteArray(MISSED_CALL_PACKET_SIZE)
        buf[0] = 0x01

        val cleanName = sanitizeAscii(callerName.ifBlank { callerNumber }, MAX_NAME_LEN)
        val nameBytes = cleanName.toByteArray(StandardCharsets.UTF_8)
        val nameLen = nameBytes.size.coerceAtMost(MAX_NAME_LEN)
        buf[1] = nameLen.toByte()
        if (nameLen > 0) System.arraycopy(nameBytes, 0, buf, 2, nameLen)

        val cleanPhone = callerNumber.filter { it.isDigit() || it == '+' }.take(MAX_PHONE_LEN)
        val phoneBytes = cleanPhone.toByteArray(StandardCharsets.US_ASCII)
        val phoneLen = phoneBytes.size.coerceAtMost(MAX_PHONE_LEN)
        buf[34] = phoneLen.toByte()
        if (phoneLen > 0) System.arraycopy(phoneBytes, 0, buf, 35, phoneLen)

        val epochSec = System.currentTimeMillis() / 1000L
        buf[53] = ((epochSec shr 24) and 0xFF).toByte()
        buf[54] = ((epochSec shr 16) and 0xFF).toByte()
        buf[55] = ((epochSec shr 8) and 0xFF).toByte()
        buf[56] = (epochSec and 0xFF).toByte()
        return buf
    }

    fun redactName(name: String): String {
        val t = name.trim()
        if (t.length <= 2) return "***"
        return "${t.first()}***${t.last()}"
    }

    fun toHex(bytes: ByteArray): String = bytes.joinToString(" ") { "%02X".format(it) }

    /**
     * Encodes distance matching Bajaj OTC NavigationHelper.formatDistance:
     * Returns 5 bytes: [unit, iHigh, iLow, fracHigh, fracLow]
     *  - d < 1000m -> value in metres, unit = 1
     *  - d >= 1000m -> value in km (2 decimal places), unit = 0
     */
    private fun formatDistance(meters: Double): ByteArray {
        val value: Double
        val unit: Int
        if (meters < 1000.0) {
            value = meters.toInt().toDouble()
            unit = 1
        } else {
            value = meters / 1000.0
            unit = 0
        }
        val intPart = value.toInt()
        val fracPart = ((value - intPart) * 100.0).toInt().coerceIn(0, 99)
        return byteArrayOf(
            unit.toByte(),
            ((intPart shr 8) and 0xFF).toByte(),
            (intPart and 0xFF).toByte(),
            ((fracPart shr 8) and 0xFF).toByte(),
            (fracPart and 0xFF).toByte()
        )
    }

    private fun sanitizeAscii(raw: String, maxLen: Int): String {
        val clean = raw.replace(NON_ASCII_REGEX, " ").trim()
        return if (clean.length > maxLen) clean.substring(0, maxLen) else clean
    }

    private fun checksum(buf: ByteArray, len: Int): Byte {
        var sum = 0
        for (i in 0 until len) sum = (sum + (buf[i].toInt() and 0xFF)) and 0xFF
        return sum.toByte()
    }
}
