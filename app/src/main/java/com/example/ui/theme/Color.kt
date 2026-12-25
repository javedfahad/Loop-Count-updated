package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Obsidian Studio Modern neutrals
val BentoBackgroundLight = Color(0xFFF8F9FC)
val BentoSurfaceLight = Color(0xFFFFFFFF)
val BentoSurfaceVariantLight = Color(0xFFEEF1F8)
val BentoBorderLight = Color(0xFFD6DBE7)
val BentoTextPrimaryLight = Color(0xFF111424)
val BentoTextSecondaryLight = Color(0xFF5A6275)

val BentoBackgroundDark = Color(0xFF0C0A14)
val BentoSurfaceDark = Color(0xFF151221)
val BentoSurfaceVariantDark = Color(0xFF1F1A30)
val BentoBorderDark = Color(0xFF2C2544)
val BentoTextPrimaryDark = Color(0xFFF3F2F8)
val BentoTextSecondaryDark = Color(0xFFA5A0B8)

// Bento Accent Containers
val BentoPurpleContainer = Color(0xFFE8E0FF)
val BentoBlueContainer = Color(0xFFD8EEFF)
val BentoGreenContainer = Color(0xFFDDF7DC)
val BentoRoseContainer = Color(0xFFFFDFE5)
val BentoYellowContainer = Color(0xFFFFF2C6)

enum class ThemeAccent(
    val displayName: String,
    val primaryColor: Color,
    val lightContainerColor: Color
) {
    PURPLE("Studio Purple", Color(0xFF8B5CF6), BentoPurpleContainer),
    BLUE("Neon Cyan", Color(0xFF00B4D8), BentoBlueContainer),
    GREEN("Emerald", Color(0xFF10B981), BentoGreenContainer),
    ROSE("Sunset Rose", Color(0xFFF43F5E), BentoRoseContainer),
    OCEAN("Ocean Blue", Color(0xFF2563EB), Color(0xFFDBEAFE)),
    INDIGO("Cosmic Indigo", Color(0xFF6366F1), Color(0xFFE0E7FF)),
    MAGENTA("Berry Magenta", Color(0xFFD946EF), Color(0xFFFAE8FF)),
    CORAL("Coral Orange", Color(0xFFF97316), Color(0xFFFFEDD5)),
    AMBER("Golden Amber", Color(0xFFF59E0B), Color(0xFFFEF3C7)),
    TEAL("Mint Teal", Color(0xFF14B8A6), Color(0xFFCCFBF1)),
    CRIMSON("Ruby Red", Color(0xFFE11D48), Color(0xFFFFE4E6)),
    SLATE("Graphite Slate", Color(0xFF475569), Color(0xFFE2E8F0)),
    NEON_LIME("Neon Lime", Color(0xFF84CC16), Color(0xFFECFCCB)),
    NEON_PINK("Neon Pink", Color(0xFFFF2D95), Color(0xFFFFE0EF)),
    ELECTRIC_BLUE("Electric Blue", Color(0xFF00D4FF), Color(0xFFD6F7FF)),
    CYBER_PURPLE("Cyber Violet", Color(0xFFB517FF), Color(0xFFF3DCFF)),
    NEON_YELLOW("Neon Yellow", Color(0xFFEAB308), Color(0xFFFEF9C3)),
    AQUA_MINT("Aqua Mint", Color(0xFF00E5A3), Color(0xFFD1FFF0)),
    SOLAR_FLARE("Solar Flare", Color(0xFFFF5E1A), Color(0xFFFFE5D9)),
    LAVENDER("Soft Lavender", Color(0xFFA78BFA), Color(0xFFEDE9FE)),
    NONE("None", Color(0xFF94A3B8), Color(0xFFE5E7EB))
}

enum class ThemeMode(val displayName: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    DARK("Dark")
}
