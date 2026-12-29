package com.example.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class TwinColorMixRatioTest {

    @Test
    fun `default ratio is 50 50`() {
        val cfg = TwinColorConfig(enabled = true)
        assertEquals(0.5f, cfg.safeMixRatio, 0.0001f)
        assertEquals(50, cfg.firstPercent)
        assertEquals(50, cfg.secondPercent)
    }

    @Test
    fun `clamps out-of-range and non-finite ratios safely`() {
        assertEquals(0.1f, TwinColorConfig.sanitizeRatio(-1f), 0.0001f)
        assertEquals(0.9f, TwinColorConfig.sanitizeRatio(2f), 0.0001f)
        assertEquals(0.5f, TwinColorConfig.sanitizeRatio(Float.NaN), 0.0001f)
        assertEquals(0.5f, TwinColorConfig.sanitizeRatio(Float.POSITIVE_INFINITY), 0.0001f)
    }

    @Test
    fun `computes complementary percentages accurately`() {
        val cfg75 = TwinColorConfig(enabled = true, mixRatio = 0.75f)
        assertEquals(75, cfg75.firstPercent)
        assertEquals(25, cfg75.secondPercent)

        val cfg20 = TwinColorConfig(enabled = true, mixRatio = 0.2f)
        assertEquals(20, cfg20.firstPercent)
        assertEquals(80, cfg20.secondPercent)
    }
}
