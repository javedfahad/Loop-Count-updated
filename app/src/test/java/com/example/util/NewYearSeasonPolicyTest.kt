package com.example.util

import com.example.ui.components.BrandStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NewYearSeasonPolicyTest {

    @Test
    fun activeWindow_includesDec30ThroughJan7Inclusive() {
        assertFalse(NewYearSeasonPolicy.isNewYearActive(LocalDate.of(2026, 12, 24)))
        assertTrue(NewYearSeasonPolicy.isNewYearActive(LocalDate.of(2026, 12, 25)))
        assertTrue(NewYearSeasonPolicy.isNewYearActive(LocalDate.of(2026, 12, 30)))
        assertTrue(NewYearSeasonPolicy.isNewYearActive(LocalDate.of(2026, 12, 31)))
        assertTrue(NewYearSeasonPolicy.isNewYearActive(LocalDate.of(2027, 1, 1)))
        assertTrue(NewYearSeasonPolicy.isNewYearActive(LocalDate.of(2027, 1, 7)))
    }

    @Test
    fun activeWindow_expiresStrictlyAfterJan7() {
        assertFalse(NewYearSeasonPolicy.isNewYearActive(LocalDate.of(2027, 1, 8)))
        assertFalse(NewYearSeasonPolicy.isNewYearActive(LocalDate.of(2027, 2, 1)))
        assertFalse(NewYearSeasonPolicy.isNewYearActive(LocalDate.of(2028, 1, 1)))
    }

    @Test
    fun resolveEffectiveStyle_defaultsToNewYearForFreshAndUpgradedInstallsDuringWindow() {
        val dec30 = LocalDate.of(2026, 12, 30)
        val jan7 = LocalDate.of(2027, 1, 7)

        // Fresh install (saved default = ENHANCED)
        assertEquals(
            BrandStyle.NEW_YEAR,
            NewYearSeasonPolicy.resolveEffectiveStyle(
                savedNormalStyle = BrandStyle.ENHANCED,
                userOverrodeNewYear = false,
                today = dec30
            )
        )
        // Upgrade from v2.5 where user previously used GOLDEN_VINYL
        assertEquals(
            BrandStyle.NEW_YEAR,
            NewYearSeasonPolicy.resolveEffectiveStyle(
                savedNormalStyle = BrandStyle.GOLDEN_VINYL,
                userOverrodeNewYear = false,
                today = jan7
            )
        )
    }

    @Test
    fun resolveEffectiveStyle_respectsManualUserOverrideDuringWindow() {
        val jan2 = LocalDate.of(2027, 1, 2)
        assertEquals(
            BrandStyle.AURORA_PULSE,
            NewYearSeasonPolicy.resolveEffectiveStyle(
                savedNormalStyle = BrandStyle.AURORA_PULSE,
                userOverrodeNewYear = true,
                today = jan2
            )
        )
        assertEquals(
            BrandStyle.ENHANCED,
            NewYearSeasonPolicy.resolveEffectiveStyle(
                savedNormalStyle = BrandStyle.ENHANCED,
                userOverrodeNewYear = true,
                today = jan2
            )
        )
    }

    @Test
    fun resolveEffectiveStyle_revertsAutomaticallyToPreviousNormalStyleAfterJan7() {
        val jan8 = LocalDate.of(2027, 1, 8)
        assertEquals(
            BrandStyle.GOLDEN_VINYL,
            NewYearSeasonPolicy.resolveEffectiveStyle(
                savedNormalStyle = BrandStyle.GOLDEN_VINYL,
                userOverrodeNewYear = false,
                today = jan8
            )
        )
        assertEquals(
            BrandStyle.CLASSIC,
            NewYearSeasonPolicy.resolveEffectiveStyle(
                savedNormalStyle = BrandStyle.CLASSIC,
                userOverrodeNewYear = true,
                today = jan8
            )
        )
        // Defensive guard if savedNormalStyle somehow held NEW_YEAR
        assertEquals(
            BrandStyle.ENHANCED,
            NewYearSeasonPolicy.resolveEffectiveStyle(
                savedNormalStyle = BrandStyle.NEW_YEAR,
                userOverrodeNewYear = false,
                today = jan8
            )
        )
    }

    @Test
    fun availableStyles_includesNewYearOnlyWhileActive() {
        val during = NewYearSeasonPolicy.availableStyles(LocalDate.of(2027, 1, 1))
        assertTrue(during.contains(BrandStyle.NEW_YEAR))
        assertEquals(BrandStyle.NEW_YEAR, during.first())

        val after = NewYearSeasonPolicy.availableStyles(LocalDate.of(2027, 1, 8))
        assertFalse(after.contains(BrandStyle.NEW_YEAR))
        assertEquals(BrandStyle.ENHANCED, after.first())
    }
}
