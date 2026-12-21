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

enum class ThemeCategory(val label: String) {
    CONSOLE("Console"),
    MODERN("Modern"),
    OLED("OLED"),
    COZY("Cozy"),
}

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
    val category: ThemeCategory = ThemeCategory.CONSOLE,
    val description: String = "Built-in PortalRetro palette",
    val isStoreItem: Boolean = false,
)

/**
 * Audited PortalRetro & modern themes with verified RG477M 4.7" 4:3 contrast.
 * Built-in (17) + Theme Store (8) = 25 cohesive themes.
 */
object PortalThemes {
    val all: List<PortalThemePalette> = listOf(
        PortalThemePalette(
            "portal", "Portal", "Portal",
            Color(0xFF0A0D14), Color(0xFF121826), Color(0xFF192030), Color(0xFF263148),
            Color(0xFFF4F8FF), Color(0xFF9EC8F0), Color(0xFF8393AD),
            listOf(Color(0xFFE63946), Color(0xFFF4A261), Color(0xFF2A9D8F), Color(0xFF4895EF)),
            Color(0xFF0A0D14), 12f, 0.08f, false,
            ThemeCategory.CONSOLE, "Signature dark PortalRetro palette with 4-color stripe.",
        ),
        PortalThemePalette(
            "pixel", "Pixel 16", "Pixel 16",
            Color(0xFF1A1C2C), Color(0xFF29366F), Color(0xFF333C57), Color(0xFF566C86),
            Color(0xFFF4F4F4), Color(0xFFB5CCE0), Color(0xFF93AAC2),
            listOf(Color(0xFFB13E53), Color(0xFFEF7D57), Color(0xFF38B764), Color(0xFF41A6F6)),
            Color(0xFF1A1C2C), 0f, 0.10f, true,
            ThemeCategory.CONSOLE, "Sharp 16-bit pixel corners with bundled PixelifySans font.",
        ),
        PortalThemePalette(
            "lcd", "Green LCD", "LCD-Grün",
            Color(0xFF9BBC0F), Color(0xFF8BAC0F), Color(0xFFA2C21C), Color(0xFF7D9E0D),
            Color(0xFF0F380F), Color(0xFF244F24), Color(0xFF305C30),
            listOf(Color(0xFF0F380F), Color(0xFF306230), Color(0xFF1E4C1E), Color(0xFF0F380F)),
            Color(0xFF9BBC0F), 4f, 0.06f, false,
            ThemeCategory.CONSOLE, "Classic olive dot-matrix handheld contrast (audited surfaces).",
        ),
        PortalThemePalette(
            "pocket", "Pocket Grey", "Pocket-Grau",
            Color(0xFFCBCBC3), Color(0xFFB2B2AA), Color(0xFFD6D6CE), Color(0xFFAEAEA6),
            Color(0xFF1A1A1A), Color(0xFF363636), Color(0xFF525252),
            listOf(Color(0xFF8B1E3F), Color(0xFF3A3A8C), Color(0xFF202020), Color(0xFF8B1E3F)),
            Color(0xFFF6F6F0), 10f, 0.04f, false,
            ThemeCategory.CONSOLE, "Warm grey pocket handheld with high-contrast burgundy focus.",
        ),
        PortalThemePalette(
            "redcream", "Red & Cream", "Rot & Creme",
            Color(0xFFF1E9D2), Color(0xFFE4D9BC), Color(0xFFF7F0DE), Color(0xFFD6C7A3),
            Color(0xFF3A2A1E), Color(0xFF7D2424), Color(0xFF766652),
            listOf(Color(0xFFB22222), Color(0xFFC9A227), Color(0xFF3A2A1E), Color(0xFF8B1E1E)),
            Color(0xFFFDF8EE), 6f, 0.04f, false,
            ThemeCategory.CONSOLE, "Classic Japanese cream & crimson retro console look.",
        ),
        PortalThemePalette(
            "super", "Super Lilac", "Super-Lila",
            Color(0xFF2B2540), Color(0xFF3D3359), Color(0xFF3A3254), Color(0xFF524778),
            Color(0xFFF4F2FB), Color(0xFFCFC8E8), Color(0xFFA096C2),
            listOf(Color(0xFFD2322D), Color(0xFFF5C518), Color(0xFF2E9E4B), Color(0xFF4D72EE)),
            Color(0xFFFFFFFF), 14f, 0.06f, false,
            ThemeCategory.CONSOLE, "16-bit lilac & primary buttons with crisp white focus text.",
        ),
        PortalThemePalette(
            "mega", "Mega Black", "Mega-Schwarz",
            Color(0xFF0B0B0B), Color(0xFF1A1A1A), Color(0xFF1E1E1E), Color(0xFF303030),
            Color(0xFFF5F5F5), Color(0xFFCFCFCF), Color(0xFF969696),
            listOf(Color(0xFFE4002B), Color(0xFFFFB81C), Color(0xFFB8B8B8), Color(0xFF2A7AE2)),
            Color(0xFFFFFFFF), 4f, 0.08f, false,
            ThemeCategory.CONSOLE, "Bold black & arcade blue/red (fixed white text on accent).",
        ),
        PortalThemePalette(
            "disc", "Grey Disc", "Graue Disc",
            Color(0xFF2E3138), Color(0xFF3B3F48), Color(0xFF444955), Color(0xFF5B6273),
            Color(0xFFF5F5F5), Color(0xFFC6CDDB), Color(0xFF99A1B2),
            listOf(Color(0xFF3EB489), Color(0xFFE0443E), Color(0xFF5B8DEF), Color(0xFFE68FC2)),
            Color(0xFF1A1C22), 8f, 0.05f, false,
            ThemeCategory.CONSOLE, "Neutral 32-bit grey with iconic 4-button symbol accents.",
        ),
        PortalThemePalette(
            "swirl", "Swirl Orange", "Swirl-Orange",
            Color(0xFF0E1A2B), Color(0xFF14263D), Color(0xFF1B2F4A), Color(0xFF294673),
            Color(0xFFF7F9FC), Color(0xFFF5B87D), Color(0xFF9CB0CC),
            listOf(Color(0xFFF57C20), Color(0xFFFFB067), Color(0xFFE85D04), Color(0xFF4AA3DF)),
            Color(0xFF0E1A2B), 16f, 0.05f, false,
            ThemeCategory.CONSOLE, "Late-90s navy & swirl orange tribute.",
        ),
        PortalThemePalette(
            "redvision", "Red Vision", "Rote Brille",
            Color(0xFF000000), Color(0xFF0C0000), Color(0xFF1A0000), Color(0xFF3A0000),
            Color(0xFFFF3B3B), Color(0xFFD92626), Color(0xFFB52222),
            listOf(Color(0xFFFF2A2A), Color(0xFFC41818), Color(0xFFFF5C5C), Color(0xFFFF2A2A)),
            Color(0xFF000000), 2f, 0.14f, false,
            ThemeCategory.OLED, "Pure black red-monochrome LED aesthetic (boosted readability).",
        ),
        PortalThemePalette(
            "neon", "Arcade Neon", "Arcade-Neon",
            Color(0xFF07010F), Color(0xFF12021F), Color(0xFF1B0830), Color(0xFF301254),
            Color(0xFFFFFFFF), Color(0xFF7FF5FF), Color(0xFFB096D6),
            listOf(Color(0xFFFF2BD6), Color(0xFF00E5FF), Color(0xFFFFE600), Color(0xFF7CFF4F)),
            Color(0xFF07010F), 12f, 0.10f, false,
            ThemeCategory.OLED, "Electric midnight arcade cabinet glow.",
        ),
        PortalThemePalette(
            "outrun", "Outrun", "Outrun",
            Color(0xFF1B0B3A), Color(0xFF4A1450), Color(0xFF2A1150), Color(0xFF481D75),
            Color(0xFFFFF3E6), Color(0xFFFFC17C), Color(0xFFC2A0E0),
            listOf(Color(0xFFFF3D7F), Color(0xFFFF9E3D), Color(0xFFFFD23F), Color(0xFF3DD9FF)),
            Color(0xFF1B0B3A), 12f, 0.08f, false,
            ThemeCategory.OLED, "Sunset purple gradient with magenta & cyan highlights.",
        ),
        PortalThemePalette(
            "amber", "CRT Amber", "CRT-Bernstein",
            Color(0xFF0D0700), Color(0xFF150B00), Color(0xFF1E1200), Color(0xFF3A2500),
            Color(0xFFFFB726), Color(0xFFE69F19), Color(0xFFB07814),
            listOf(Color(0xFFFFB000), Color(0xFFCC8C00), Color(0xFFFFCC4D), Color(0xFFFFB000)),
            Color(0xFF0D0700), 2f, 0.14f, false,
            ThemeCategory.OLED, "Warm monochrome amber CRT monitor.",
        ),
        PortalThemePalette(
            "phosphor", "CRT Phosphor", "CRT-Phosphor",
            Color(0xFF000A02), Color(0xFF001405), Color(0xFF00200A), Color(0xFF003B16),
            Color(0xFF3CFF6E), Color(0xFF28D158), Color(0xFF1E9E43),
            listOf(Color(0xFF33FF66), Color(0xFF22CC52), Color(0xFF99FFB3), Color(0xFF33FF66)),
            Color(0xFF000A02), 2f, 0.14f, false,
            ThemeCategory.OLED, "Terminal green phosphor glow on deep black.",
        ),
        PortalThemePalette(
            "wood", "Woodgrain", "Holzdekor",
            Color(0xFF2A1A10), Color(0xFF3A2416), Color(0xFF4A2F1C), Color(0xFF66452E),
            Color(0xFFF6EBDC), Color(0xFFECC18C), Color(0xFFC2A382),
            listOf(Color(0xFFD9542B), Color(0xFFE8A33C), Color(0xFFC08040), Color(0xFFF3E6D3)),
            Color(0xFF2A1A10), 8f, 0.05f, false,
            ThemeCategory.COZY, "70s walnut living-room console cabinet.",
        ),
        PortalThemePalette(
            "portal_clean", "Portal Clean", "Portal Clean",
            Color(0xFFF2F5FA), Color(0xFFE2E8F0), Color(0xFFFFFFFF), Color(0xFFDBEAFE),
            Color(0xFF0F172A), Color(0xFF475569), Color(0xFF64748B),
            listOf(Color(0xFF0EA5E9), Color(0xFF38BDF8), Color(0xFF6366F1), Color(0xFF0284C7)),
            Color(0xFFFFFFFF), 18f, 0.0f, false,
            ThemeCategory.MODERN, "Bright, airy modern console interface.",
        ),
        PortalThemePalette(
            "sky_breeze", "Sky Breeze", "Himmel Brise",
            Color(0xFF0B1F3A), Color(0xFF163A63), Color(0xFF1B4575), Color(0xFF2563EB),
            Color(0xFFF8FAFC), Color(0xFFBAE6FD), Color(0xFF93C5FD),
            listOf(Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFF34D399), Color(0xFF60A5FA)),
            Color(0xFF0B1F3A), 20f, 0.0f, false,
            ThemeCategory.MODERN, "Deep sky blue with soft rounded cards.",
        ),
    )

    val store: List<PortalThemePalette> = listOf(
        PortalThemePalette(
            "store_ember", "Ember Lounge", "Ember Lounge",
            Color(0xFF1A120F), Color(0xFF2C1B14), Color(0xFF332018), Color(0xFF4A2E22),
            Color(0xFFFFF1E6), Color(0xFFF2B891), Color(0xFFBD8D71),
            listOf(Color(0xFFFF6B35), Color(0xFFFFB627), Color(0xFFE63946), Color(0xFFFF8C42)),
            Color(0xFF1A120F), 14f, 0.0f, false,
            ThemeCategory.COZY, "Warm fireplace espresso & glowing ember accents.", true,
        ),
        PortalThemePalette(
            "store_synthwave", "Synthwave 84", "Synthwave 84",
            Color(0xFF160829), Color(0xFF2C104A), Color(0xFF24103B), Color(0xFF3E1B63),
            Color(0xFFFDF2F8), Color(0xFFF9A8D4), Color(0xFFC4B5FD),
            listOf(Color(0xFFEC4899), Color(0xFF22D3EE), Color(0xFFFACC15), Color(0xFF06B6D4)),
            Color(0xFF160829), 12f, 0.08f, false,
            ThemeCategory.OLED, "Neon palm grid with crisp pink & cyan contrast.", true,
        ),
        PortalThemePalette(
            "store_midnight_oled", "Midnight OLED", "Midnight OLED",
            Color(0xFF000000), Color(0xFF05070B), Color(0xFF0E131D), Color(0xFF1C2538),
            Color(0xFFF8FAFC), Color(0xFF94A3B8), Color(0xFF64748B),
            listOf(Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFF34D399), Color(0xFF60A5FA)),
            Color(0xFF000000), 14f, 0.0f, false,
            ThemeCategory.OLED, "True black battery-saving canvas with cool blue accents.", true,
        ),
        PortalThemePalette(
            "store_matcha", "Matcha Cozy", "Matcha Gemütlich",
            Color(0xFFEDF3EC), Color(0xFFDAE6D8), Color(0xFFF8FBF7), Color(0xFFC9DEC6),
            Color(0xFF1F3322), Color(0xFF3E6143), Color(0xFF5D7D61),
            listOf(Color(0xFF4F8A5B), Color(0xFFD99B26), Color(0xFF8C5E58), Color(0xFF2F6F4E)),
            Color(0xFFFFFFFF), 18f, 0.0f, false,
            ThemeCategory.COZY, "Calm matcha green daylight aesthetic.", true,
        ),
        PortalThemePalette(
            "store_paper", "Paper E-Ink", "Papier E-Ink",
            Color(0xFFF4F1EA), Color(0xFFE7E2D7), Color(0xFFFBF9F4), Color(0xFFDAD4C5),
            Color(0xFF1C1917), Color(0xFF44403C), Color(0xFF6B655E),
            listOf(Color(0xFF1C1917), Color(0xFFB45309), Color(0xFF57534E), Color(0xFF292524)),
            Color(0xFFFBF9F4), 6f, 0.0f, false,
            ThemeCategory.MODERN, "Minimal distraction-free warm paper reading style.", true,
        ),
        PortalThemePalette(
            "store_frost", "Frost Glass", "Eisglas",
            Color(0xFF0E1B2A), Color(0xFF1E3A5F), Color(0xFF223C59), Color(0xFF33557A),
            Color(0xFFF0F9FF), Color(0xFFBAE6FD), Color(0xFF7DD3FC),
            listOf(Color(0xFF7DD3FC), Color(0xFFA5B4FC), Color(0xFF5EEAD4), Color(0xFF38BDF8)),
            Color(0xFF0E1B2A), 20f, 0.0f, false,
            ThemeCategory.MODERN, "Glacial translucent slate with arctic cyan glow.", true,
        ),
        PortalThemePalette(
            "store_famicom_gold", "Famicom Gold", "Famicom Gold",
            Color(0xFF240B0B), Color(0xFF3B1212), Color(0xFF471616), Color(0xFF662020),
            Color(0xFFFFF8E7), Color(0xFFF3CF86), Color(0xFFCFA563),
            listOf(Color(0xFFE63946), Color(0xFFF4C430), Color(0xFFD97706), Color(0xFFF4C430)),
            Color(0xFF240B0B), 8f, 0.06f, false,
            ThemeCategory.CONSOLE, "Anniversary burgundy & brushed gold tribute.", true,
        ),
        PortalThemePalette(
            "store_cyber_mint", "Cyber Mint", "Cyber Minze",
            Color(0xFF061616), Color(0xFF0C2A2A), Color(0xFF113535), Color(0xFF1A4F4F),
            Color(0xFFECFEFF), Color(0xFF6EE7B7), Color(0xFF5EA89C),
            listOf(Color(0xFF10B981), Color(0xFF2DD4BF), Color(0xFFF59E0B), Color(0xFF34D399)),
            Color(0xFF061616), 10f, 0.04f, false,
            ThemeCategory.MODERN, "Teal dark cockpit with vivid mint highlights.", true,
        ),
    )

    fun allWithInstalled(installedIds: Set<String>): List<PortalThemePalette> =
        all + store.filter { it.id in installedIds }

    fun findById(id: String?): PortalThemePalette? {
        val normalized = when (id) {
            "iisu_clean" -> "portal_clean"
            "wiisu_sky" -> "sky_breeze"
            else -> id
        }
        return all.firstOrNull { it.id == normalized } ?: store.firstOrNull { it.id == normalized }
    }

    fun byId(id: String?): PortalThemePalette = findById(id) ?: all.first()
}
