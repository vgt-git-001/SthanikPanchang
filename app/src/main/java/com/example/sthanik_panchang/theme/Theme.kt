package com.example.sthanik_panchang.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.example.sthanik_panchang.model.LanguageScript
import com.example.sthanik_panchang.ui.theme.DevanagariSerifFontFamily
import com.example.sthanik_panchang.ui.theme.NotoSansFontFamily
import com.example.sthanik_panchang.ui.theme.TamilSerifFontFamily
import com.example.sthanik_panchang.ui.theme.TeluguSerifFontFamily
import com.example.sthanik_panchang.ui.theme.WarmBrown40
import com.example.sthanik_panchang.ui.theme.WarmBrown80
import com.example.sthanik_panchang.ui.theme.WarmGold40
import com.example.sthanik_panchang.ui.theme.WarmGold80
import com.example.sthanik_panchang.ui.theme.WarmOrange40
import com.example.sthanik_panchang.ui.theme.WarmOrange80
import com.example.sthanik_panchang.ui.theme.getTypography

private val DarkColorScheme = darkColorScheme(
    primary = WarmOrange80,
    secondary = WarmBrown80,
    tertiary = WarmGold80
)

private val LightColorScheme = lightColorScheme(
    primary = WarmOrange40,
    secondary = WarmBrown40,
    tertiary = WarmGold40
)

@Composable
fun SthanikPanchangTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    languageScript: LanguageScript = LanguageScript.SANSKRIT_IAST,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val fontFamily = when (languageScript) {
        LanguageScript.SANSKRIT_DEVANAGARI,
        LanguageScript.HINDI_DEVANAGARI,
        LanguageScript.MARATHI_DEVANAGARI -> DevanagariSerifFontFamily
        LanguageScript.TAMIL -> TamilSerifFontFamily
        LanguageScript.TELUGU -> TeluguSerifFontFamily
        else -> NotoSansFontFamily
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = getTypography(fontFamily),
        content = content
    )
}
