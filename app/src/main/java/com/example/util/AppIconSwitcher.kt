package com.example.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.example.ui.components.BrandStyle

/**
 * Dynamically switches the Android home-screen launcher icon using manifest
 * `<activity-alias>` entries so the outside app icon matches the selected Logo & Opening preset.
 */
object AppIconSwitcher {
    private val aliasMap = mapOf(
        BrandStyle.ENHANCED to "com.example.MainActivityEnhanced",
        BrandStyle.CLASSIC to "com.example.MainActivityClassic",
        BrandStyle.AURORA_PULSE to "com.example.MainActivityAurora",
        BrandStyle.GOLDEN_VINYL to "com.example.MainActivityGold"
    )

    fun applyBrandIcon(context: Context, style: BrandStyle) {
        val pm = context.packageManager
        val pkg = context.packageName
        val targetAlias = aliasMap[style] ?: aliasMap.getValue(BrandStyle.ENHANCED)
        val targetComponent = ComponentName(pkg, targetAlias)

        try {
            val currentState = pm.getComponentEnabledSetting(targetComponent)
            val alreadyTargetEnabled = currentState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (style == BrandStyle.ENHANCED && currentState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)

            val otherAnyEnabled = aliasMap.any { (otherStyle, otherAlias) ->
                if (otherStyle == style) return@any false
                val st = pm.getComponentEnabledSetting(ComponentName(pkg, otherAlias))
                st == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                    (otherStyle == BrandStyle.ENHANCED && st == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            }

            if (alreadyTargetEnabled && !otherAnyEnabled) return

            // Enable the target alias FIRST so the device always has at least one active launcher icon
            pm.setComponentEnabledSetting(
                targetComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )

            // Disable the other aliases
            aliasMap.forEach { (otherStyle, otherAlias) ->
                if (otherStyle != style) {
                    val otherComponent = ComponentName(pkg, otherAlias)
                    val st = pm.getComponentEnabledSetting(otherComponent)
                    if (st != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                        pm.setComponentEnabledSetting(
                            otherComponent,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP
                        )
                    }
                }
            }
        } catch (_: Exception) {
            // Gracefully ignore on restricted environments/launchers
        }
    }
}
