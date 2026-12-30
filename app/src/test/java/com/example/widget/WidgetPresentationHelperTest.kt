package com.example.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetPresentationHelperTest {

    @Test
    fun nextRepeatCount_cyclesOffThreeFiveInfiniteOff() {
        assertEquals(3, WidgetPresentationHelper.nextRepeatCount(0))
        assertEquals(5, WidgetPresentationHelper.nextRepeatCount(3))
        assertEquals(Int.MAX_VALUE, WidgetPresentationHelper.nextRepeatCount(5))
        assertEquals(0, WidgetPresentationHelper.nextRepeatCount(Int.MAX_VALUE))
    }

    @Test
    fun nextSpeed_cyclesOneThroughFourAndWraps() {
        assertEquals(2.0f, WidgetPresentationHelper.nextSpeed(1.0f), 0.001f)
        assertEquals(3.0f, WidgetPresentationHelper.nextSpeed(2.0f), 0.001f)
        assertEquals(4.0f, WidgetPresentationHelper.nextSpeed(3.0f), 0.001f)
        assertEquals(1.0f, WidgetPresentationHelper.nextSpeed(4.0f), 0.001f)
    }

    @Test
    fun formatLoopBadge_prioritizesActiveModes() {
        val idle = WidgetSnapshot(hasTrack = false)
        assertEquals("Tuny Music", WidgetPresentationHelper.formatLoopBadge(idle))

        val infinite = WidgetSnapshot(hasTrack = true, repeatCountTotal = Int.MAX_VALUE)
        assertEquals("∞ Loop", WidgetPresentationHelper.formatLoopBadge(infinite))

        val counted = WidgetSnapshot(hasTrack = true, repeatCountTotal = 5, remainingCount = 3)
        assertEquals("3x Left", WidgetPresentationHelper.formatLoopBadge(counted))

        val timer = WidgetSnapshot(hasTrack = true, timerActive = true, timerLabel = "12:00")
        assertEquals("Timer 12:00", WidgetPresentationHelper.formatLoopBadge(timer))

        val magic = WidgetSnapshot(hasTrack = true, magicRemixActive = true, timerActive = true)
        assertEquals("Magic Remix", WidgetPresentationHelper.formatLoopBadge(magic))
    }

    @Test
    fun computeMixStops_clampsExtremeRatiosSafely() {
        val (lowStart, lowEnd) = WidgetPresentationHelper.computeMixStops(-1.0f)
        assertTrue(lowStart in 0.01f..0.94f)
        assertTrue(lowEnd > lowStart && lowEnd <= 0.99f)

        val (highStart, highEnd) = WidgetPresentationHelper.computeMixStops(2.5f)
        assertTrue(highStart in 0.01f..0.94f)
        assertTrue(highEnd > highStart && highEnd <= 0.99f)
    }

    @Test
    fun destinationFromKey_parsesValidKeysAndRejectsUnknown() {
        assertEquals(WidgetDestination.SEARCH, WidgetDestination.fromKey("search"))
        assertEquals(WidgetDestination.FOLDERS, WidgetDestination.fromKey("folders"))
        assertEquals(WidgetDestination.RECORDINGS, WidgetDestination.fromKey("recordings"))
        // DISABLED (Voice Commands removed)
        // assertEquals(WidgetDestination.VOICE, WidgetDestination.fromKey("voice"))
        assertEquals(WidgetDestination.NOW_PLAYING, WidgetDestination.fromKey("now_playing"))
        assertNull(WidgetDestination.fromKey("unknown_key"))
        assertNull(WidgetDestination.fromKey(null))
    }
}
