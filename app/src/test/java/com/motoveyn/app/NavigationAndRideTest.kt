package com.motoveyn.app

import com.motoveyn.app.model.Maneuver
import com.motoveyn.app.protocol.OtcPacketBuilder
import com.motoveyn.app.service.Direction
import com.motoveyn.app.tracking.RideProgress
import org.junit.Assert.*
import org.junit.Test

class NavigationAndRideTest {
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
}
