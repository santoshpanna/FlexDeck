package dev.flexdeck.client

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SaverTest {

    private val minute = 60_000L
    private val idleAfterFive = ScreenCare(saverAfter = 5)
    private val lostOn = ScreenCare(saverWhenLost = true)

    @Test
    fun `the idle saver comes on only once the timeout has passed`() {
        assertEquals(SaverMode.OFF, Saver.mode(connected = true, charging = false, idleMillis = 5 * minute - 1, care = idleAfterFive))
        assertEquals(SaverMode.IDLE, Saver.mode(connected = true, charging = false, idleMillis = 5 * minute, care = idleAfterFive))
        assertEquals(SaverMode.OFF, Saver.mode(connected = true, charging = true, idleMillis = 60 * minute, care = ScreenCare()), "off when no timeout is set")
    }

    @Test
    fun `a lost PC shows the saver only while charging and asked for`() {
        assertEquals(SaverMode.LOST, Saver.mode(connected = false, charging = true, idleMillis = 0, care = lostOn))
        assertEquals(SaverMode.OFF, Saver.mode(connected = false, charging = false, idleMillis = 0, care = lostOn))
        assertEquals(SaverMode.OFF, Saver.mode(connected = false, charging = true, idleMillis = 0, care = ScreenCare()))
        assertEquals(SaverMode.OFF, Saver.mode(connected = false, charging = true, idleMillis = 60 * minute, care = idleAfterFive), "idle needs a PC")
    }

    @Test
    fun `the screen stays on while connected, or charging with a lost saver`() {
        assertTrue(Saver.keepScreenOn(connected = true, charging = false, care = ScreenCare()))
        assertTrue(Saver.keepScreenOn(connected = false, charging = true, care = lostOn))
        assertFalse(Saver.keepScreenOn(connected = false, charging = false, care = lostOn))
        assertFalse(Saver.keepScreenOn(connected = false, charging = true, care = ScreenCare()))
    }

    @Test
    fun `it says how long until the idle saver is due`() {
        assertEquals(5 * minute, Saver.idleDueIn(0, idleAfterFive))
        assertEquals(0, Saver.idleDueIn(9 * minute, idleAfterFive))
        assertNull(Saver.idleDueIn(0, ScreenCare()))
    }
}
