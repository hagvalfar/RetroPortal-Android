package com.portalos.retroportal.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.portalos.retroportal.R

val PixelFontFamily: FontFamily = FontFamily(
    Font(R.font.pixelify_sans, FontWeight.Normal),
    Font(R.font.pixelify_sans, FontWeight.Medium),
    Font(R.font.pixelify_sans, FontWeight.SemiBold),
    Font(R.font.pixelify_sans, FontWeight.Bold),
)

data class PortalThemePalette(
    val id: String,
    val nameEn: String,
    val nameDe: String,
    val bgTop: Color,
    val bgBottom: Color,
    val surface: Color,
    val surfaceSelected: Color,
    val text: Color,
    val sub: Color,
    val dim: Color,
    val accents: List<Color>,
    val onAccent: Color,
    val radiusDp: Float,
    val scanlines: Float,
    val pixel: Boolean,
)

/**
 * Exact 15 original PortalRetro themes ported from PortalOS src/ui/brick_theme.cpp.
 */
object PortalThemes {
    val all: List<PortalThemePalette> = listOf(
        PortalThemePalette(
            "portal", "Portal", "Portal",
            Color(0xFF0A0D14), Color(0xFF121826), Color(0xFF192030), Color(0xFF263148),
            Color(0xFFF4F8FF), Color(0xFF9EC8F0), Color(0xFF7A89A1),
            listOf(Color(0xFFE63946), Color(0xFFF4A261), Color(0xFF2A9D8F), Color(0xFF4895EF)),
            Color(0xFF0A0D14), 12f, 0.10f, false,
        ),
        PortalThemePalette(
            "pixel", "Pixel 16", "Pixel 16",
            Color(0xFF1A1C2C), Color(0xFF29366F), Color(0xFF333C57), Color(0xFF566C86),
            Color(0xFFF4F4F4), Color(0xFF94B0C2), Color(0xFF8398B0),
            listOf(Color(0xFFB13E53), Color(0xFFEF7D57), Color(0xFF38B764), Color(0xFF41A6F6)),
            Color(0xFF1A1C2C), 0f, 0.12f, true,
        ),
        PortalThemePalette(
            "lcd", "Green LCD", "LCD-Grün",
            Color(0xFF9BBC0F), Color(0xFF8BAC0F), Color(0xFF8BAC0F), Color(0xFF6F8F0B),
            Color(0xFF0F380F), Color(0xFF306230), Color(0xCC306230),
            listOf(Color(0xFF0F380F), Color(0xFF306230), Color(0xFF0F380F), Color(0xFF306230)),
            Color(0xFF9BBC0F), 4f, 0.06f, false,
        ),
        PortalThemePalette(
            "pocket", "Pocket Grey", "Pocket-Grau",
            Color(0xFFCBCBC3), Color(0xFFB2B2AA), Color(0xFFBDBDB5), Color(0xFFA4A49C),
            Color(0xFF202020), Color(0xFF3E3E3E), Color(0xFF5E5E5E),
            listOf(Color(0xFF8B1E3F), Color(0xFF3A3A8C), Color(0xFF202020), Color(0xFF6E6E6E)),
            Color(0xFFF0F0E8), 10f, 0.04f, false,
        ),
        PortalThemePalette(
            "redcream", "Red & Cream", "Rot & Creme",
            Color(0xFFF1E9D2), Color(0xFFE4D9BC), Color(0xFFE8DDC2), Color(0xFFD6C7A3),
            Color(0xFF3A2A1E), Color(0xFF8E2C2C), Color(0xFF8A7A66),
            listOf(Color(0xFFB22222), Color(0xFFC9A227), Color(0xFF3A2A1E), Color(0xFF7A1F1F)),
            Color(0xFFF1E9D2), 6f, 0.04f, false,
        ),
        PortalThemePalette(
            "super", "Super Lilac", "Super-Lila",
            Color(0xFF2B2540), Color(0xFF3D3359), Color(0xFF3A3254), Color(0xFF4E4470),
            Color(0xFFF0EEF7), Color(0xFFC9C2E0), Color(0xFF8F86AD),
            listOf(Color(0xFFD2322D), Color(0xFFF5C518), Color(0xFF2E9E4B), Color(0xFF3C5EC9)),
            Color(0xFF1E1A2E), 14f, 0.08f, false,
        ),
        PortalThemePalette(
            "mega", "Mega Black", "Mega-Schwarz",
            Color(0xFF0B0B0B), Color(0xFF1A1A1A), Color(0xFF1E1E1E), Color(0xFF2E2E2E),
            Color(0xFFF2F2F2), Color(0xFFC9C9C9), Color(0xFF8A8A8A),
            listOf(Color(0xFFE4002B), Color(0xFFFFB81C), Color(0xFFB8B8B8), Color(0xFF1E64C8)),
            Color(0xFF0B0B0B), 4f, 0.10f, false,
        ),
        PortalThemePalette(
            "disc", "Grey Disc", "Graue Disc",
            Color(0xFF2E3138), Color(0xFF3B3F48), Color(0xFF444955), Color(0xFF585E6D),
            Color(0xFFF5F5F5), Color(0xFFBFC6D4), Color(0xFF8D94A3),
            listOf(Color(0xFF3EB489), Color(0xFFE0443E), Color(0xFF5B8DEF), Color(0xFFE68FC2)),
            Color(0xFF1E2026), 8f, 0.06f, false,
        ),
        PortalThemePalette(
            "swirl", "Swirl Orange", "Swirl-Orange",
            Color(0xFF0E1A2B), Color(0xFF14263D), Color(0xFF1B2F4A), Color(0xFF25406A),
            Color(0xFFF7F9FC), Color(0xFFF5B070), Color(0xFF8CA0BD),
            listOf(Color(0xFFF57C20), Color(0xFFFFB067), Color(0xFFE85D04), Color(0xFF4AA3DF)),
            Color(0xFF0E1A2B), 16f, 0.06f, false,
        ),
        PortalThemePalette(
            "redvision", "Red Vision", "Rote Brille",
            Color(0xFF000000), Color(0xFF0C0000), Color(0xFF1A0000), Color(0xFF360000),
            Color(0xFFFF2A2A), Color(0xFFCC1E1E), Color(0xFF8A1414),
            listOf(Color(0xFFFF0000), Color(0xFFB00000), Color(0xFFFF5050), Color(0xFF800000)),
            Color(0xFF000000), 2f, 0.16f, false,
        ),
        PortalThemePalette(
            "neon", "Arcade Neon", "Arcade-Neon",
            Color(0xFF07010F), Color(0xFF12021F), Color(0xFF1B0830), Color(0xFF2C0F4D),
            Color(0xFFFFFFFF), Color(0xFF6EF3FF), Color(0xFF9A7FC2),
            listOf(Color(0xFFFF2BD6), Color(0xFF00E5FF), Color(0xFFFFE600), Color(0xFF7CFF4F)),
            Color(0xFF07010F), 12f, 0.12f, false,
        ),
        PortalThemePalette(
            "outrun", "Outrun", "Outrun",
            Color(0xFF1B0B3A), Color(0xFF4A1450), Color(0xFF2A1150), Color(0xFF431A6E),
            Color(0xFFFFF3E6), Color(0xFFFFB86B), Color(0xFFB08BD0),
            listOf(Color(0xFFFF3D7F), Color(0xFFFF9E3D), Color(0xFFFFD23F), Color(0xFF3DD9FF)),
            Color(0xFF1B0B3A), 12f, 0.10f, false,
        ),
        PortalThemePalette(
            "amber", "CRT Amber", "CRT-Bernstein",
            Color(0xFF0D0700), Color(0xFF150B00), Color(0xFF1E1200), Color(0xFF352200),
            Color(0xFFFFB000), Color(0xFFE09A00), Color(0xFF8A5E00),
            listOf(Color(0xFFFFB000), Color(0xFFCC8C00), Color(0xFFFFCC4D), Color(0xFF996900)),
            Color(0xFF0D0700), 2f, 0.18f, false,
        ),
        PortalThemePalette(
            "phosphor", "CRT Phosphor", "CRT-Phosphor",
            Color(0xFF000A02), Color(0xFF001405), Color(0xFF00200A), Color(0xFF003814),
            Color(0xFF33FF66), Color(0xFF22CC52), Color(0xFF117A33),
            listOf(Color(0xFF33FF66), Color(0xFF22CC52), Color(0xFF99FFB3), Color(0xFF117A33)),
            Color(0xFF000A02), 2f, 0.18f, false,
        ),
        PortalThemePalette(
            "wood", "Woodgrain", "Holzdekor",
            Color(0xFF2A1A10), Color(0xFF3A2416), Color(0xFF4A2F1C), Color(0xFF60402A),
            Color(0xFFF3E6D3), Color(0xFFE8B77C), Color(0xFFA8896B),
            listOf(Color(0xFFD9542B), Color(0xFFE8A33C), Color(0xFFC08040), Color(0xFFF3E6D3)),
            Color(0xFF2A1A10), 8f, 0.06f, false,
        ),
        // Clean modern console aesthetic
        PortalThemePalette(
            "portal_clean", "Portal Clean", "Portal Clean",
            Color(0xFFF2F5FA), Color(0xFFE2E8F0), Color(0xFFFFFFFF), Color(0xFFDBEAFE),
            Color(0xFF0F172A), Color(0xFF475569), Color(0xFF64748B),
            listOf(Color(0xFF0EA5E9), Color(0xFF38BDF8), Color(0xFF6366F1), Color(0xFF0284C7)),
            Color(0xFFFFFFFF), 18f, 0.0f, false,
        ),
        PortalThemePalette(
            "sky_breeze", "Sky Breeze", "Himmel Brise",
            Color(0xFF0B1F3A), Color(0xFF163A63), Color(0xFF1B4575), Color(0xFF2563EB),
            Color(0xFFF8FAFC), Color(0xFFBAE6FD), Color(0xFF7DD3FC),
            listOf(Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFF34D399), Color(0xFF60A5FA)),
            Color(0xFF0B1F3A), 20f, 0.0f, false,
        ),
    )

    fun byId(id: String?): PortalThemePalette {
        val normalized = when (id) {
            "iisu_clean" -> "portal_clean"
            "wiisu_sky" -> "sky_breeze"
            else -> id
        }
        return all.firstOrNull { it.id == normalized } ?: all.first()
    }
}
