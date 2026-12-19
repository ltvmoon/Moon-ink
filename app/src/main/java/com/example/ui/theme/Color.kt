package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 4 calibrated E-Ink paper tone palettes.
 * Strictly avoids pure white (#FFFFFF) and pure black (#000000).
 */
enum class EInkPaperTone(
    val id: String,
    val label: String,
    val paperBaseHex: Long,
    val surfaceElevatedHex: Long,
    val inkPrimaryHex: Long,
    val inkSecondaryHex: Long,
    val hairlineHex: Long,
    val isDark: Boolean
) {
    WARM_PAPER(
        id = "warm_paper",
        label = "E-Ink Warm",
        paperBaseHex = 0xFFE8E6E1L,
        surfaceElevatedHex = 0xFFDFDDD6L,
        inkPrimaryHex = 0xFF222222L,
        inkSecondaryHex = 0xFF56534DL,
        hairlineHex = 0xFFC7C3BAL,
        isDark = false
    ),
    CARTA_STANDARD(
        id = "carta_standard",
        label = "Carta 1200",
        paperBaseHex = 0xFFE3E5E4L,
        surfaceElevatedHex = 0xFFD9DCD9L,
        inkPrimaryHex = 0xFF222222L,
        inkSecondaryHex = 0xFF505452L,
        hairlineHex = 0xFFBFC4C1L,
        isDark = false
    ),
    AGED_BOOK(
        id = "aged_book",
        label = "Vintage Folio",
        paperBaseHex = 0xFFDFDDD7L,
        surfaceElevatedHex = 0xFFD5D2CAL,
        inkPrimaryHex = 0xFF2B2B2BL,
        inkSecondaryHex = 0xFF5C5850L,
        hairlineHex = 0xFFBBB6ACL,
        isDark = false
    ),
    DARK_EINK(
        id = "dark_eink",
        label = "Night Ink",
        paperBaseHex = 0xFF1A1A1AL,
        surfaceElevatedHex = 0xFF242424L,
        inkPrimaryHex = 0xFFB8B8B8L,
        inkSecondaryHex = 0xFF848484L,
        hairlineHex = 0xFF343434L,
        isDark = true
    );

    val paperBase: Color get() = Color(paperBaseHex)
    val surfaceElevated: Color get() = Color(surfaceElevatedHex)
    val inkPrimary: Color get() = Color(inkPrimaryHex)
    val inkSecondary: Color get() = Color(inkSecondaryHex)
    val hairline: Color get() = Color(hairlineHex)

    companion object {
        fun fromId(id: String): EInkPaperTone =
            entries.firstOrNull { it.id == id } ?: WARM_PAPER
    }
}
