package com.example.sthanik_panchang.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.sp
import com.example.sthanik_panchang.R

val provider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

// Default font for labels and IAST
val NotoSansFontFamily = FontFamily(
    Font(googleFont = GoogleFont("Noto Sans"), fontProvider = provider),
    Font(googleFont = GoogleFont("Noto Sans"), fontProvider = provider, weight = FontWeight.Bold),
    Font(googleFont = GoogleFont("Noto Sans"), fontProvider = provider, weight = FontWeight.Medium)
)

// Indian script Serif fonts
val DevanagariSerifFontFamily = FontFamily(
    Font(googleFont = GoogleFont("Noto Serif Devanagari"), fontProvider = provider),
    Font(googleFont = GoogleFont("Noto Serif Devanagari"), fontProvider = provider, weight = FontWeight.Bold)
)

val TamilSerifFontFamily = FontFamily(
    Font(googleFont = GoogleFont("Noto Serif Tamil"), fontProvider = provider),
    Font(googleFont = GoogleFont("Noto Serif Tamil"), fontProvider = provider, weight = FontWeight.Bold)
)

val TeluguSerifFontFamily = FontFamily(
    Font(googleFont = GoogleFont("Noto Serif Telugu"), fontProvider = provider),
    Font(googleFont = GoogleFont("Noto Serif Telugu"), fontProvider = provider, weight = FontWeight.Bold)
)

fun getTypography(fontFamily: FontFamily = NotoSansFontFamily): Typography {
    val defaultStyle = TextStyle(
        fontFamily = fontFamily,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )

    return Typography(
        displayLarge = defaultStyle.copy(
            fontWeight = FontWeight.Normal,
            fontSize = 57.sp,
            lineHeight = 64.sp,
            letterSpacing = (-0.25).sp
        ),
        displayMedium = defaultStyle.copy(
            fontWeight = FontWeight.Normal,
            fontSize = 45.sp,
            lineHeight = 52.sp,
            letterSpacing = 0.sp
        ),
        displaySmall = defaultStyle.copy(
            fontWeight = FontWeight.Normal,
            fontSize = 36.sp,
            lineHeight = 44.sp,
            letterSpacing = 0.sp
        ),
        headlineLarge = defaultStyle.copy(
            fontWeight = FontWeight.Normal,
            fontSize = 32.sp,
            lineHeight = 40.sp,
            letterSpacing = 0.sp
        ),
        headlineMedium = defaultStyle.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 28.sp,
            lineHeight = 36.sp,
            letterSpacing = 0.sp
        ),
        headlineSmall = defaultStyle.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 32.sp,
            letterSpacing = 0.sp
        ),
        titleLarge = defaultStyle.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = 0.sp
        ),
        titleMedium = defaultStyle.copy(
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.15.sp
        ),
        titleSmall = defaultStyle.copy(
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp
        ),
        bodyLarge = defaultStyle.copy(
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.5.sp
        ),
        bodyMedium = defaultStyle.copy(
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.25.sp
        ),
        bodySmall = defaultStyle.copy(
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.4.sp
        ),
        labelLarge = defaultStyle.copy(
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp
        ),
        labelMedium = defaultStyle.copy(
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp
        ),
        labelSmall = defaultStyle.copy(
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.5.sp
        )
    )
}
