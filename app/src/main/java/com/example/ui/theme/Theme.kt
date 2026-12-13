package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.engine.BoardTheme

val LocalBoardPalette = staticCompositionLocalOf { KoridorPalettes.ClassicWood }

@Composable
fun KoridorTheme(
    boardTheme: BoardTheme = BoardTheme.CLASSIC_WOOD,
    content: @Composable () -> Unit
) {
    val palette = KoridorPalettes.forTheme(boardTheme)
    val colorScheme = if (palette.isDarkUi) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.cardSurfaceElevated,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.p2Base,
            onSecondary = Color.White,
            background = palette.screenBgTop,
            onBackground = palette.textPrimary,
            surface = palette.cardSurface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.cardSurfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.cardBorder,
            error = palette.previewInvalid,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.p2Base,
            onSecondary = Color.White,
            background = palette.screenBgTop,
            onBackground = palette.textPrimary,
            surface = palette.cardSurface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.cardSurfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.cardBorder,
            error = palette.previewInvalid,
            onError = Color.White
        )
    }

    CompositionLocalProvider(LocalBoardPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
