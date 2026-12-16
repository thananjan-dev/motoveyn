package com.motoveyn.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

data class MotoveynColors(
    val canvas: Color,
    val sheet: Color,
    val bento: Color,
    val card: Color,
    val strokeSubtle: Color,
    val inkPrimary: Color,
    val onInkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val ringTrack: Color,
    val lcdBg: Color,
    val isDark: Boolean
)

val LocalMotoveynColors = staticCompositionLocalOf {
    MotoveynColors(
        canvas = Color(0xFFF1F0EC),
        sheet = Color(0xFFFFFFFF),
        bento = Color(0xFFF3F2EE),
        card = Color(0xFFFFFFFF),
        strokeSubtle = Color(0xFFE6E5E0),
        inkPrimary = Color(0xFF1F1F1D),
        onInkPrimary = Color(0xFFFFFFFF),
        inkSecondary = Color(0xFF595954),
        inkMuted = Color(0xFF6B6B65),
        accent = Color(0xFFD95D1E),
        onAccent = Color(0xFFFFFFFF),
        accentContainer = Color(0xFFFBE4D6),
        onAccentContainer = Color(0xFF5C2205),
        ringTrack = Color(0xFFFFFFFF),
        lcdBg = Color(0xFF1B1D1C),
        isDark = false
    )
}

@Composable
fun MotoveynTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val m3Scheme = when {
        useDynamic && darkTheme -> dynamicDarkColorScheme(context)
        useDynamic && !darkTheme -> dynamicLightColorScheme(context)
        darkTheme -> darkColorScheme(
            primary = Color(0xFFE8702A),
            onPrimary = Color.White,
            background = Color(0xFF000000),
            surface = Color(0xFF121214)
        )
        else -> lightColorScheme(
            primary = Color(0xFFD95D1E),
            onPrimary = Color.White,
            background = Color(0xFFF1F0EC),
            surface = Color(0xFFFFFFFF)
        )
    }

    // Derive dynamic Material You accent while preserving the exact Warm Minimalist & OLED Dark surfaces
    val accentColor = if (useDynamic) m3Scheme.primary else Color(0xFFD95D1E)
    val onAccentColor = if (useDynamic) m3Scheme.onPrimary else Color.White
    val accentContainerColor = if (useDynamic) m3Scheme.primaryContainer else Color(0xFFFBE4D6)
    val onAccentContainerColor = if (useDynamic) m3Scheme.onPrimaryContainer else Color(0xFF5C2205)

    val customColors = if (darkTheme) {
        MotoveynColors(
            canvas = Color(0xFF000000),
            sheet = Color(0xFF121214),
            bento = Color(0xFF1C1C20),
            card = Color(0xFF18181B),
            strokeSubtle = Color(0xFF27272C),
            inkPrimary = Color(0xFFFFFFFF),
            onInkPrimary = Color(0xFF0E0E11),
            inkSecondary = Color(0xFFA8A8B2),
            inkMuted = Color(0xFF8E8E96),
            accent = accentColor,
            onAccent = onAccentColor,
            accentContainer = accentContainerColor,
            onAccentContainer = onAccentContainerColor,
            ringTrack = Color(0xFF2E2E34),
            lcdBg = Color(0xFF0B0C0D),
            isDark = true
        )
    } else {
        MotoveynColors(
            canvas = Color(0xFFF1F0EC),
            sheet = Color(0xFFFFFFFF),
            bento = Color(0xFFF3F2EE),
            card = Color(0xFFFFFFFF),
            strokeSubtle = Color(0xFFE6E5E0),
            inkPrimary = Color(0xFF1F1F1D),
            onInkPrimary = Color(0xFFFFFFFF),
            inkSecondary = Color(0xFF595954),
            inkMuted = Color(0xFF6B6B65),
            accent = accentColor,
            onAccent = onAccentColor,
            accentContainer = accentContainerColor,
            onAccentContainer = onAccentContainerColor,
            ringTrack = Color(0xFFFFFFFF),
            lcdBg = Color(0xFF242625),
            isDark = false
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalMotoveynColors provides customColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            content = content
        )
    }
}
