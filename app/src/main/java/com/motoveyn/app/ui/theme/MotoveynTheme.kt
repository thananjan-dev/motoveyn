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
    val isDark: Boolean,
    val action: Color = Color(0xFFFF8D4D),
    val onAction: Color = Color(0xFF241508),
    val dock: Color = if (isDark) Color(0xFF282A2E) else Color(0xFFF4F3F0),
    val errorContainer: Color = Color(0xFFFCE8E6),
    val onErrorContainer: Color = Color(0xFF7A1C16)
)

val LocalMotoveynColors = staticCompositionLocalOf {
    MotoveynColors(
        canvas = Color(0xFFFFFFFF),
        sheet = Color(0xFFFFFFFF),
        bento = Color(0xFFF4F3EF),
        card = Color(0xFFFFFFFF),
        strokeSubtle = Color(0xFFE6E5E0),
        inkPrimary = Color(0xFF1F1F1D),
        onInkPrimary = Color(0xFFFFFFFF),
        inkSecondary = Color(0xFF595954),
        inkMuted = Color(0xFF6B6B65),
        accent = Color(0xFFA4400C),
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
            primary = Color(0xFFFF995F),
            onPrimary = Color(0xFF401600),
            background = Color(0xFF000000),
            surface = Color(0xFF101113)
        )
        else -> lightColorScheme(
            primary = Color(0xFFA4400C),
            onPrimary = Color.White,
            background = Color(0xFFFFFFFF),
            surface = Color(0xFFFFFFFF)
        )
    }

    val customColors = if (useDynamic) {
        with(m3Scheme) {
            MotoveynColors(
                canvas = if (darkTheme) Color.Black else surface,
                sheet = surfaceContainerLow,
                bento = surfaceContainer,
                card = surfaceContainer,
                dock = surfaceContainerHigh,
                strokeSubtle = outlineVariant,
                inkPrimary = onSurface,
                onInkPrimary = surface,
                inkSecondary = onSurfaceVariant,
                inkMuted = onSurfaceVariant,
                accent = primary,
                onAccent = onPrimary,
                accentContainer = primaryContainer,
                onAccentContainer = onPrimaryContainer,
                action = primary,
                onAction = onPrimary,
                ringTrack = surfaceContainerHighest,
                lcdBg = if (darkTheme) Color(0xFF0B0C0D) else Color(0xFF242625),
                isDark = darkTheme,
                errorContainer = errorContainer,
                onErrorContainer = onErrorContainer
            )
        }
    } else if (darkTheme) {
        MotoveynColors(
            canvas = Color(0xFF000000),
            sheet = Color(0xFF101113),
            bento = Color(0xFF1E2023),
            card = Color(0xFF1E2023),
            strokeSubtle = Color(0xFF303236),
            inkPrimary = Color(0xFFFFFFFF),
            onInkPrimary = Color(0xFF0E0E11),
            inkSecondary = Color(0xFFB3B5BB),
            inkMuted = Color(0xFF8E8E96),
            accent = m3Scheme.primary,
            onAccent = m3Scheme.onPrimary,
            accentContainer = Color(0xFF58311F),
            onAccentContainer = Color(0xFFFFBC94),
            ringTrack = Color(0xFF2E2E34),
            lcdBg = Color(0xFF0B0C0D),
            isDark = true,
            errorContainer = Color(0xFF3B1214),
            onErrorContainer = Color(0xFFFFB4AB)
        )
    } else {
        MotoveynColors(
            canvas = Color(0xFFFFFFFF),
            sheet = Color(0xFFFFFFFF),
            bento = Color(0xFFF4F3EF),
            card = Color(0xFFFFFFFF),
            strokeSubtle = Color(0xFFE6E5E0),
            inkPrimary = Color(0xFF1F1F1D),
            onInkPrimary = Color(0xFFFFFFFF),
            inkSecondary = Color(0xFF595954),
            inkMuted = Color(0xFF6B6B65),
            accent = m3Scheme.primary,
            onAccent = m3Scheme.onPrimary,
            accentContainer = Color(0xFFFFDFCA),
            onAccentContainer = Color(0xFF833108),
            ringTrack = Color(0xFFFFFFFF),
            lcdBg = Color(0xFF242625),
            isDark = false,
            errorContainer = Color(0xFFFCE8E6),
            onErrorContainer = Color(0xFF7A1C16)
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
