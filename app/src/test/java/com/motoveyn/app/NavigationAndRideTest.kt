package com.motoveyn.app

import com.motoveyn.app.model.Maneuver
import com.motoveyn.app.model.NavigationShortcut
import com.motoveyn.app.model.SharedDestinationParser
import com.motoveyn.app.model.formatSosLocationMessage
import com.motoveyn.app.protocol.AlertType
import com.motoveyn.app.protocol.CallState
import com.motoveyn.app.protocol.OtcPacketBuilder
import com.motoveyn.app.service.shouldDeferRingingBroadcast
import com.motoveyn.app.service.WhatsAppEvent
import com.motoveyn.app.service.Direction
import com.motoveyn.app.service.IconMask
import com.motoveyn.app.tracking.RideProgress
import org.junit.Assert.*
import org.junit.Test

class NavigationAndRideTest {
    @Test fun shortcutsOnlyMatchStandaloneLabels() {
        assertEquals(NavigationShortcut.HOME, NavigationShortcut.fromQuery(" home "))
        assertEquals(NavigationShortcut.WORK, NavigationShortcut.fromQuery("WORK"))
        assertNull(NavigationShortcut.fromQuery("14 Home Road"))
        assertNull(NavigationShortcut.fromQuery("6.9271,79.8612"))
    }

    @Test fun phoneStatusUsesNearestBarAndClearsCaller() {
        for ((pct, bars) in listOf(0 to 0, 20 to 1, 49 to 1, 50 to 2, 75 to 2, 85 to 3, 100 to 3)) {
            val status = OtcPacketBuilder.buildGeneralPacketV2(pct, callState = CallState.NO_CALL,
                callerDisplayName = "Old name", missedCallCount = 1)
            assertEquals(bars shl 4, status[1].toInt())
            assertEquals(0, status[18].toInt())
            assertEquals(1, status[13].toInt())
        }
        val legacy = OtcPacketBuilder.buildGeneralPacketLegacy(75, callState = CallState.INCOMING_CALL)
        assertEquals((3 shl 3) or 1, legacy[1].toInt())
    }

    @Test fun whatsappMessagesAndCompletedCallsDoNotRing() {
        assertEquals(WhatsAppEvent.MESSAGE, WhatsAppEvent.classify("msg", "Sam", "Incoming video call"))
        assertEquals(WhatsAppEvent.MESSAGE, WhatsAppEvent.classify(null, "Sam", "Incoming delivery"))
        assertEquals(WhatsAppEvent.CALL, WhatsAppEvent.classify("call", "Sam", "Incoming voice call"))
        assertEquals(WhatsAppEvent.ENDED, WhatsAppEvent.classify("call", "Sam", "Call ended"))
        assertEquals(WhatsAppEvent.MISSED, WhatsAppEvent.classify(null, "Sam", "Missed video call"))
        val alert = OtcPacketBuilder.buildAlertPacket("\u0d85", AlertType.WHATSAPP)
        assertTrue(alert[1] > 0)
    }

    @Test fun upcomingDestinationsAreNotArrivals() {
        assertNull(Direction.fromText("Arrive at Main Street", 20))
        assertEquals(Maneuver.TURN_LEFT, Direction.fromText("Turn left, then arrive at Home", 30))
        assertEquals(Maneuver.DESTINATION_REACHED, Direction.fromText("You have arrived", 0))
        assertEquals(Maneuver.KEEP_LEFT, Direction.fromText("Keep to the left", 80))
        assertEquals(Maneuver.TURN_RIGHT, Direction.fromResource("maneuver_off_ramp_normal_right"))
    }

    @Test fun iconAloneCannotAnnounceArrival() {
        val destination = Maneuver.DESTINATION_REACHED
        assertEquals(Maneuver.UNKNOWN, Direction.select(destination, null, -1))
        assertEquals(Maneuver.UNKNOWN, Direction.select(destination, null, 0))
        assertEquals(Maneuver.UNKNOWN, Direction.select(destination, destination, 2400))
        assertEquals(destination, Direction.select(destination, destination, 10))
        assertEquals(Maneuver.TURN_RIGHT, Direction.select(Maneuver.TURN_LEFT, Maneuver.TURN_RIGHT, 600))
        assertEquals(Maneuver.ROUNDABOUT_LEFT, Direction.select(Maneuver.ROUNDABOUT_LEFT, Maneuver.ROUNDABOUT_RIGHT, 120))
    }

    @Test fun readsMapsResources() {
        for ((key, expected) in mapOf(
            "turn_normal_left" to Maneuver.TURN_LEFT, "turn_normal_right" to Maneuver.TURN_RIGHT,
            "turn_slight_left" to Maneuver.TURN_SLIGHT_LEFT, "turn_sharp_right" to Maneuver.TURN_SHARP_RIGHT,
            "keep_left" to Maneuver.KEEP_LEFT, "fork_right" to Maneuver.KEEP_RIGHT,
            "u_turn_left" to Maneuver.U_TURN_LEFT, "u_turn_right" to Maneuver.U_TURN_RIGHT,
            "roundabout_enter_and_exit_cw_normal_left" to Maneuver.ROUNDABOUT_RIGHT,
            "roundabout_enter_and_exit_ccw_straight" to Maneuver.ROUNDABOUT_LEFT,
            "destination_right" to Maneuver.DESTINATION_REACHED, "straight" to Maneuver.STRAIGHT
        )) assertEquals(key, expected, Direction.fromResource("maneuver_$key"))
        assertNull(Direction.fromResource("logo"))
    }

    @Test fun parsesInstructionsWithoutMatchingStreetNames() {
        assertEquals(Maneuver.TURN_RIGHT, Direction.fromText("Turn right, then turn left", 90))
        assertEquals(Maneuver.TURN_SLIGHT_LEFT, Direction.fromText("Slight left onto Main Rd", 250))
        assertEquals(Maneuver.U_TURN_RIGHT, Direction.fromText("Make a U‑turn", 10))
        assertEquals(Maneuver.DESTINATION_REACHED, Direction.fromText("Your destination is on the left", 20))
        assertEquals(Maneuver.STRAIGHT, Direction.fromText("Continue straight", 100))
        assertNull(Direction.fromText("Bright Street · 12 min left", 230))
        assertNull(Direction.fromText("Colombo Road", 0))
    }

    @Test fun unknownNeverGeneratesStraightOrBlink() {
        val blank = OtcPacketBuilder.buildTbtPacket(Maneuver.UNKNOWN, 80, 4200, 10, 35)
        val left = OtcPacketBuilder.buildTbtPacket(Maneuver.TURN_LEFT, 80, 4200, 10, 35)
        assertEquals(0, blank[1].toInt())
        assertEquals(105, left[1].toInt())
        assertArrayEquals(left.copyOfRange(2, 13), blank.copyOfRange(2, 13))
        assertEquals(74, OtcPacketBuilder.buildTbtPacket(Maneuver.TURN_RIGHT, 180)[1].toInt())
    }

    @Test fun rejectsJitterAndImpossibleJumps() {
        val ride = RideProgress(1000)
        assertFalse(ride.add(1.0, 3.0, 0.0, 4.0))
        assertFalse(ride.add(9.0, 5.0, 0.0, 15.0))
        assertFalse(ride.add(800.0, 2.0, 0.0, 4.0))
        ride.add(1100.0, 120.0, 22.0, 5.0)
        assertNull(ride.snapshot(121000))
        assertFalse(ride.shouldCheckpoint(121000))
    }

    @Test fun recoveryAndDisconnectShareOneRideId() {
        val ride = RideProgress(1000)
        ride.add(200.0, 20.0, 36.0, 4.0)
        assertTrue(ride.shouldCheckpoint(21000))
        val checkpoint = ride.snapshot(21000)!!
        assertFalse(ride.shouldCheckpoint(22500))
        ride.add(600.0, 40.0, 54.0, 4.0)
        assertTrue(ride.shouldCheckpoint(61000))
        val trip = ride.snapshot(61000)!!
        assertEquals(checkpoint.id, trip.id)
        assertEquals(0.8, trip.distanceKm, 0.0001)
        assertEquals(48.0, trip.avgSpeedKmh, 0.01)
        assertEquals(54.0, trip.topSpeedKmh, 0.01)
    }

    @Test fun parsesThousandsAndDecimalDistancesAccurately() {
        assertEquals(365, Direction.parseDistanceMeters("1,200 ft"))
        assertEquals(1000, Direction.parseDistanceMeters("1,000 m"))
        assertEquals(1200000, Direction.parseDistanceMeters("1,200 km"))
        assertEquals(1200, Direction.parseDistanceMeters("1,2 km"))
        assertEquals(1234500, Direction.parseDistanceMeters("1,234.5 km"))
        assertEquals(1234500, Direction.parseDistanceMeters("1.234,5 km"))
        assertEquals(80, Direction.parseDistanceMeters("80\u00A0m"))
        assertEquals(482, Direction.parseDistanceMeters("0.3 mi"))
        assertEquals(-1, Direction.parseDistanceMeters(""))
        assertEquals(-1, Direction.parseDistanceMeters("Colombo Road"))
    }

    @Test fun parsesSharedGeoUrisAndMapsLinks() {
        assertEquals("6.9271,79.8612", SharedDestinationParser.parseGeoUri("geo:6.9271,79.8612"))
        assertEquals("6.9271,79.8612", SharedDestinationParser.parseGeoUri("geo:0,0?q=6.9271,79.8612(Colombo)"))
        assertEquals("Colombo Fort", SharedDestinationParser.parseGeoUri("geo:0,0?q=Colombo+Fort"))
        assertNull(SharedDestinationParser.parseGeoUri("geo:0,0"))
        assertNull(SharedDestinationParser.parseGeoUri("https://example.com"))

        assertEquals(
            "Galle Face Green, Colombo",
            SharedDestinationParser.parseSharedText("Galle Face Green\nColombo\nhttps://maps.app.goo.gl/abc123")
        )
        assertEquals(
            "6.9271,79.8612",
            SharedDestinationParser.parseSharedText("https://www.google.com/maps/@6.9271,79.8612,15z")
        )
        assertEquals(
            "6.9271,79.8612",
            SharedDestinationParser.parseSharedText("https://maps.google.com/?q=6.9271%2C79.8612")
        )
        assertEquals("Bajaj Service Center", SharedDestinationParser.parseSharedText("  Bajaj Service Center  "))
        assertNull(SharedDestinationParser.parseSharedText("   "))
    }

    @Test fun defersInitialEmptyRingingBroadcastOnAndroid9PlusWithCallLogPermission() {
        assertTrue(shouldDeferRingingBroadcast(28, hasCallLogPermission = true, hasIncomingNumberExtra = false))
        assertFalse(shouldDeferRingingBroadcast(28, hasCallLogPermission = true, hasIncomingNumberExtra = true))
        assertFalse(shouldDeferRingingBroadcast(28, hasCallLogPermission = false, hasIncomingNumberExtra = false))
        assertFalse(shouldDeferRingingBroadcast(27, hasCallLogPermission = true, hasIncomingNumberExtra = false))
    }

    @Test fun formatsSosLocationMessageWithMapsLink() {
        val msg = formatSosLocationMessage(6.9271234, 79.8612345)
        assertTrue(msg.contains("https://maps.google.com/?q=6.927123,79.861235"))
        assertTrue(msg.contains("(6.927123, 79.861235)"))
    }

    @Test fun bitPackedIconMaskMatchesReferenceIoUAndMargins() {
        fun rectBits(size: Int, x0: Int, y0: Int, x1: Int, y1: Int) = BooleanArray(size * size) { idx ->
            val x = idx % size
            val y = idx / size
            x in x0 until x1 && y in y0 until y1
        }

        // Empty mask always returns null
        val emptyMask = IconMask.fromBooleans(BooleanArray(4096))
        val sampleBits = BooleanArray(4096) { it < 1000 }
        val sampleMask = IconMask.fromBooleans(sampleBits)
        assertNull(IconMask.matchIconMask(emptyMask, listOf(Maneuver.TURN_LEFT to sampleMask)))

        // Exact match returns maneuver and popcount/IoU equals reference boolean loop
        val leftBits = BooleanArray(4096) { it in 0 until 1000 }
        val rightBits = BooleanArray(4096) { it in 2000 until 3000 }
        val leftMask = IconMask.fromBooleans(leftBits)
        val rightMask = IconMask.fromBooleans(rightBits)
        assertEquals(1000, leftMask.popcount)
        assertEquals(
            Maneuver.TURN_LEFT,
            IconMask.matchIconMask(leftMask, listOf(Maneuver.TURN_LEFT to leftMask, Maneuver.TURN_RIGHT to rightMask))
        )

        // Low IoU (< 0.72) returns null: 700 / 1000 = 0.70
        val lowBits = BooleanArray(4096) { it in 0 until 700 }
        assertNull(IconMask.matchIconMask(IconMask.fromBooleans(lowBits), listOf(Maneuver.TURN_LEFT to leftMask)))

        // Ambiguous close scores within 0.045 margin (< 0.93) return null: 820 vs 800 on 1000-bit shape
        val tA = BooleanArray(4096) { it in 0 until 820 }
        val tB = BooleanArray(4096) { it in 0 until 800 }
        assertNull(
            IconMask.matchIconMask(
                leftMask,
                listOf(Maneuver.TURN_LEFT to IconMask.fromBooleans(tA), Maneuver.TURN_RIGHT to IconMask.fromBooleans(tB))
            )
        )

        // High-confidence (>= 0.93) uses tighter 0.035 margin: 980 vs 940 passes (diff 0.04 > 0.035)
        val highA = BooleanArray(4096) { it in 0 until 980 }
        val highB = BooleanArray(4096) { it in 0 until 940 }
        assertEquals(
            Maneuver.TURN_LEFT,
            IconMask.matchIconMask(
                leftMask,
                listOf(Maneuver.TURN_LEFT to IconMask.fromBooleans(highA), Maneuver.TURN_RIGHT to IconMask.fromBooleans(highB))
            )
        )

        // High-confidence within 0.035 margin fails: 980 vs 950 (diff 0.03 < 0.035)
        val highCloseB = BooleanArray(4096) { it in 0 until 950 }
        assertNull(
            IconMask.matchIconMask(
                leftMask,
                listOf(Maneuver.TURN_LEFT to IconMask.fromBooleans(highA), Maneuver.TURN_RIGHT to IconMask.fromBooleans(highCloseB))
            )
        )

        // Multiple templates for the SAME maneuver do not reject each other as ambiguous
        val dupLeft1 = IconMask.fromBooleans(rectBits(64, 0, 0, 32, 30)) // 960
        val dupLeft2 = IconMask.fromBooleans(rectBits(64, 0, 0, 32, 31)) // 992
        val targetLeft = IconMask.fromBooleans(rectBits(64, 0, 0, 32, 32)) // 1024
        assertEquals(
            Maneuver.TURN_LEFT,
            IconMask.matchIconMask(
                targetLeft,
                listOf(Maneuver.TURN_LEFT to dupLeft1, Maneuver.TURN_LEFT to dupLeft2, Maneuver.TURN_RIGHT to rightMask)
            )
        )

        // Higher score from a different maneuver arriving later still checks previous best
        assertNull(
            IconMask.matchIconMask(
                leftMask,
                listOf(Maneuver.TURN_LEFT to IconMask.fromBooleans(tB), Maneuver.TURN_RIGHT to IconMask.fromBooleans(tA))
            )
        )
    }
}
