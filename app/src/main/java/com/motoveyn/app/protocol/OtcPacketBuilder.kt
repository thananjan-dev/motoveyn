package com.motoveyn.app.protocol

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
 * Clean-room OTC Engineering BLE packet encoder for Bajaj Pulsar NS200 (Segmented LCD).
 * Based on MIT-licensed PulsarNav protocol specification.
 */
object OtcPacketBuilder {

    const val TBT_PACKET_SIZE = 48
    const val GENERAL_LEGACY_SIZE = 55
    const val ALERT_PACKET_SIZE = 44

    private val heartbeatCounter = AtomicInteger(0)

    private fun nextHeartbeat(): Byte = (heartbeatCounter.incrementAndGet() and 0xFF).toByte()

    /**
     * 48-byte Turn-by-Turn Navigation frame (Characteristic 0110676e-...).
     * Adds +32 to maneuver opcode when <100m to trigger NS200 LCD hardware blink.
     */
    fun buildTbtPacket(
        maneuver: Maneuver,
        distanceMeters: Int,
        totalDistanceKm: Double,
        etaHour12: Int,
        etaMinute: Int,
        isPm: Boolean,
        streetName: String,
        roundaboutExit: Int = 0,
        enableBlinkUnder100m: Boolean = true
    ): ByteArray {
        val buf = ByteArray(TBT_PACKET_SIZE)
        val useMeters = distanceMeters < 1000
        var flags = 0x01 // bit0: active nav
        if (useMeters) flags = flags or 0x10
        if (isPm) flags = flags or 0x80
        buf[0] = flags.toByte()

        val shouldBlink = enableBlinkUnder100m && distanceMeters in 1..99
        val opcode = maneuver.opcode.toInt() + if (shouldBlink) 32 else 0
        buf[1] = opcode.toByte()

        val stepVal = if (useMeters) distanceMeters.toDouble() else distanceMeters / 1000.0
        writeFixedPoint4(buf, 2, stepVal)

        buf[6] = etaMinute.coerceIn(0, 59).toByte()
        buf[7] = ((etaHour12.coerceIn(1, 12) and 0x0F) or ((roundaboutExit.coerceIn(0, 15) and 0x0F) shl 4)).toByte()

        writeFixedPoint4(buf, 8, totalDistanceKm)
        buf[12] = 0x00 // km unit for total distance

        val cleanStreet = sanitizeAscii(streetName, 31)
        val streetBytes = cleanStreet.toByteArray(StandardCharsets.US_ASCII)
        buf[13] = streetBytes.size.toByte()
        if (streetBytes.isNotEmpty()) {
            System.arraycopy(streetBytes, 0, buf, 14, streetBytes.size)
        }
        buf[46] = nextHeartbeat()
        buf[47] = checksum(buf, 47)
        return buf
    }

    fun buildStopNavPacket(): ByteArray {
        val buf = ByteArray(TBT_PACKET_SIZE)
        buf[0] = 0x00
        buf[46] = nextHeartbeat()
        buf[47] = checksum(buf, 47)
        return buf
    }

    /**
     * 55-byte Legacy LCD General Telemetry + Caller ID frame (Characteristic 0210676e-...).
     */
    fun buildGeneralCallPacket(
        callState: CallState,
        callerDisplayName: String?,
        phoneBatteryPct: Int,
        signalBars: Int,
        missedCallCount: Int = 0
    ): ByteArray {
        val buf = ByteArray(GENERAL_LEGACY_SIZE)
        buf[0] = callState.value.toByte()
        buf[1] = phoneBatteryPct.coerceIn(0, 100).toByte()
        buf[2] = signalBars.coerceIn(0, 5).toByte()
        buf[3] = missedCallCount.coerceIn(0, 99).toByte()

        val cleanName = sanitizeAscii(callerDisplayName.orEmpty(), 32)
        val nameBytes = cleanName.toByteArray(StandardCharsets.US_ASCII)
        buf[4] = nameBytes.size.toByte()
        if (nameBytes.isNotEmpty()) {
            System.arraycopy(nameBytes, 0, buf, 5, nameBytes.size)
        }
        buf[53] = nextHeartbeat()
        buf[54] = checksum(buf, 54)
        return buf
    }

    /**
     * 44-byte WhatsApp / SMS Alert frame (Characteristic 0410676e-...).
     */
    fun buildAlertPacket(sender: String, alertType: AlertType): ByteArray {
        val buf = ByteArray(ALERT_PACKET_SIZE)
        buf[0] = alertType.value
        val clean = sanitizeAscii(sender, 32)
        val bytes = clean.toByteArray(StandardCharsets.US_ASCII)
        buf[1] = bytes.size.toByte()
        if (bytes.isNotEmpty()) {
            System.arraycopy(bytes, 0, buf, 2, bytes.size)
        }
        buf[42] = nextHeartbeat()
        buf[43] = checksum(buf, 43)
        return buf
    }

    fun redactName(name: String): String {
        val t = name.trim()
        if (t.length <= 2) return "***"
        return "${t.first()}***${t.last()}"
    }

    private fun writeFixedPoint4(dest: ByteArray, offset: Int, value: Double) {
        val clamped = value.coerceAtLeast(0.0)
        val intPart = clamped.toInt()
        val fracPart = ((clamped - intPart) * 100).toInt().coerceIn(0, 99)
        dest[offset] = (fracPart and 0xFF).toByte()
        dest[offset + 1] = ((fracPart ushr 8) and 0xFF).toByte()
        dest[offset + 2] = (intPart and 0xFF).toByte()
        dest[offset + 3] = ((intPart ushr 8) and 0xFF).toByte()
    }

    private fun sanitizeAscii(raw: String, maxLen: Int): String {
        val clean = raw.replace(Regex("[^\\x20-\\x7E]"), " ").trim()
        return if (clean.length > maxLen) clean.substring(0, maxLen) else clean
    }

    private fun checksum(buf: ByteArray, len: Int): Byte {
        var sum = 0
        for (i in 0 until len) sum = (sum + (buf[i].toInt() and 0xFF)) and 0xFF
        return sum.toByte()
    }
}
