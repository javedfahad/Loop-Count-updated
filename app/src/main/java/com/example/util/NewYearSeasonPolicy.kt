package com.example.util

import com.example.ui.components.BrandStyle
import java.time.LocalDate

/**
 * Controls the seasonal New Year 2027 logo and opening animation window.
 *
 * - Active through January 7, 2027 (inclusive) in the device's local date.
 * - Defaults both fresh installs and upgrades to [BrandStyle.NEW_YEAR] while active,
 *   unless the user explicitly switches to another style during the window.
 * - Starting January 8, 2027, automatically reverts back to the user's saved normal
 *   style (defaulting to [BrandStyle.ENHANCED]) with no app update required.
 */
object NewYearSeasonPolicy {
    val END_DATE_INCLUSIVE: LocalDate = LocalDate.of(2027, 1, 7)

    // Guard against far-past misconfigured device clocks turning the theme on unexpectedly
    val START_DATE_INCLUSIVE: LocalDate = LocalDate.of(2026, 12, 25)

    fun isNewYearActive(today: LocalDate = LocalDate.now()): Boolean {
        return !today.isBefore(START_DATE_INCLUSIVE) && !today.isAfter(END_DATE_INCLUSIVE)
    }

    /**
     * Resolves the effective [BrandStyle] to display and apply to the launcher icon.
     *
     * @param savedNormalStyle The user's underlying non-seasonal brand style preference.
     * @param userOverrodeNewYear True if the user explicitly picked a non-seasonal style
     *                            during the New Year 2027 window.
     * @param today Date used for evaluating the seasonal window.
     */
    fun resolveEffectiveStyle(
        savedNormalStyle: BrandStyle,
        userOverrodeNewYear: Boolean,
        today: LocalDate = LocalDate.now()
    ): BrandStyle {
        val safeNormal = if (savedNormalStyle == BrandStyle.NEW_YEAR) {
            BrandStyle.ENHANCED
        } else {
            savedNormalStyle
        }
        return if (isNewYearActive(today) && !userOverrodeNewYear) {
            BrandStyle.NEW_YEAR
        } else {
            safeNormal
        }
    }

    /**
     * Returns the ordered list of brand styles available in Appearance settings.
     * Hides [BrandStyle.NEW_YEAR] once the seasonal window ends after January 7, 2027.
     */
    fun availableStyles(today: LocalDate = LocalDate.now()): List<BrandStyle> {
        return if (isNewYearActive(today)) {
            listOf(
                BrandStyle.NEW_YEAR,
                BrandStyle.ENHANCED,
                BrandStyle.CLASSIC,
                BrandStyle.AURORA_PULSE,
                BrandStyle.GOLDEN_VINYL
            )
        } else {
            listOf(
                BrandStyle.ENHANCED,
                BrandStyle.CLASSIC,
                BrandStyle.AURORA_PULSE,
                BrandStyle.GOLDEN_VINYL
            )
        }
    }
}
