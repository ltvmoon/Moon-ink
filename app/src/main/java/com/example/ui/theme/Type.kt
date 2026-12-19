package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val NotoSansFamily = FontFamily(
    Font(R.font.noto_sans, FontWeight.Normal)
)

val ArimoFamily = FontFamily(
    Font(R.font.arimo, FontWeight.Normal)
)

val LiberationCjkFamily = FontFamily(
    Font(R.font.noto_sans_jp, FontWeight.Normal)
)

val LiterataFamily = FontFamily(
    Font(R.font.literata, FontWeight.Normal)
)

val NotoSerifFamily = FontFamily(
    Font(R.font.noto_serif, FontWeight.Normal)
)

enum class ReaderFontChoice(
    val id: String,
    val label: String,
    val fontFamily: FontFamily
) {
    NOTO_SANS("noto_sans", "Noto Sans (+ CJK)", NotoSansFamily),
    ARIMO("arimo", "Arimo (+ Noto CJK)", ArimoFamily),
    LIBERATION_SANS("liberation_sans", "Liberation Sans", LiberationCjkFamily),
    ROBOTO_SYSTEM("roboto", "Roboto (Hệ thống)", FontFamily.SansSerif),
    LITERATA("literata", "Literata (Serif)", LiterataFamily),
    NOTO_SERIF("noto_serif", "Noto Serif", NotoSerifFamily);

    companion object {
        fun fromId(id: String): ReaderFontChoice =
            entries.firstOrNull { it.id == id } ?: LITERATA
    }
}

val MoonInkTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = LiterataFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = LiterataFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = LiterataFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleLarge = TextStyle(
        fontFamily = LiterataFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontFamily = NotoSansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = NotoSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = LiterataFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = NotoSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = NotoSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = NotoSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = NotoSansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = NotoSansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)
