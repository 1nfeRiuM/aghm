package infer.aghm.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import infer.aghm.data.model.UiPreferences
import top.yukonga.miuix.kmp.squircle.LocalSquircleEnabled
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

@Composable
fun AghmTheme(
    uiPrefs: UiPreferences,
    content: @Composable () -> Unit,
) {
    val mode = when (uiPrefs.colorMode) {
        1 -> ColorSchemeMode.Light
        2 -> ColorSchemeMode.Dark
        3 -> ColorSchemeMode.MonetSystem
        4 -> ColorSchemeMode.MonetLight
        5 -> ColorSchemeMode.MonetDark
        else -> ColorSchemeMode.System
    }

    val controller = remember(mode) {
        ThemeController(
            colorSchemeMode = mode,
            keyColor = if (mode == ColorSchemeMode.MonetSystem ||
                mode == ColorSchemeMode.MonetLight ||
                mode == ColorSchemeMode.MonetDark
            ) {
                null
            } else {
                Color(0xFF1E6BFF)
            },
            colorSpec = ThemeColorSpec.Spec2025,
            paletteStyle = ThemePaletteStyle.TonalSpot,
        )
    }

    CompositionLocalProvider(LocalSquircleEnabled provides uiPrefs.enableSquircle) {
        MiuixTheme(
            controller = controller,
            content = content,
        )
    }
}

@Composable
fun isAghmDarkTheme(colorMode: Int): Boolean = when (colorMode) {
    1, 4 -> false
    2, 5 -> true
    else -> isSystemInDarkTheme()
}
