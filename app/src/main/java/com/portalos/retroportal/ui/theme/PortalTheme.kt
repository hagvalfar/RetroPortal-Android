package com.portalos.retroportal.ui.theme

import androidx.compose.ui.graphics.Color

data class PortalThemePalette(
    val id: String,
    val name: String,
    val background: Color,
    val surface: Color,
    val surfaceSelected: Color,
    val text: Color,
    val dim: Color,
    val accents: List<Color>,
)

object PortalThemes {
    val midnight = PortalThemePalette(
        id = "midnight",
        name = "Portal Midnight",
        background = Color(0xFF0D111A),
        surface = Color(0xFF161E2E),
        surfaceSelected = Color(0xFF233454),
        text = Color(0xFFF1F5F9),
        dim = Color(0xFF94A3B8),
        accents = listOf(Color(0xFFEF4444), Color(0xFFF59E0B), Color(0xFF10B981), Color(0xFF38BDF8)),
    )

    val gameboyOlive = PortalThemePalette(
        id = "olive",
        name = "Pocket Olive",
        background = Color(0xFF1B2318),
        surface = Color(0xFF273322),
        surfaceSelected = Color(0xFF3B4F33),
        text = Color(0xFFE7F2D9),
        dim = Color(0xFF98AD89),
        accents = listOf(Color(0xFF9BBC0F), Color(0xFF8BAC0F), Color(0xFF306230), Color(0xFFCADC9F)),
    )

    val synthwave = PortalThemePalette(
        id = "synthwave",
        name = "Outrun 84",
        background = Color(0xFF140B24),
        surface = Color(0xFF22133B),
        surfaceSelected = Color(0xFF3A1E63),
        text = Color(0xFFFFF1FA),
        dim = Color(0xFFC4A6DC),
        accents = listOf(Color(0xFFFF2E97), Color(0xFFFF9F1C), Color(0xFF2EC4B6), Color(0xFF7B2CBF)),
    )

    val all = listOf(midnight, gameboyOlive, synthwave)
}
