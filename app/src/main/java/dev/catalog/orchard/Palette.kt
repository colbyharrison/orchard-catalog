package dev.catalog.orchard

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class Palette(
    val bg: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val accent: Color,
    val accentInk: Color,
    val leaf: Color,
    val leafSoft: Color,
)

val PaperPalette = Palette(
    bg = Color(0xFFF3ECDF),
    surface = Color(0xFFFFFAF3),
    ink = Color(0xFF241C16),
    muted = Color(0xFF7A6D60),
    line = Color(0xFFE4D8C8),
    accent = Color(0xFFD4532B),
    accentInk = Color(0xFFFFFAF3),
    leaf = Color(0xFF355E45),
    leafSoft = Color(0xFFE5EFE8),
)

val NightPalette = Palette(
    bg = Color(0xFF1C1916),
    surface = Color(0xFF2A2420),
    ink = Color(0xFFF3ECDF),
    muted = Color(0xFFB5A89C),
    line = Color(0xFF3D342C),
    accent = Color(0xFFE07A4C),
    accentInk = Color(0xFF1C1916),
    leaf = Color(0xFF9DCCB0),
    leafSoft = Color(0xFF24382E),
)

val LeafPalette = Palette(
    bg = Color(0xFFE7F0E4),
    surface = Color(0xFFF7FBF4),
    ink = Color(0xFF1C2A1F),
    muted = Color(0xFF5D6E60),
    line = Color(0xFFC9D9C4),
    accent = Color(0xFF2F6B4F),
    accentInk = Color(0xFFF7FBF4),
    leaf = Color(0xFF1E4A34),
    leafSoft = Color(0xFFD5E6D4),
)

val LocalPalette = staticCompositionLocalOf { PaperPalette }
