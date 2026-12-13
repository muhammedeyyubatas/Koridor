package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.engine.BoardTheme

data class BoardPalette(
    val theme: BoardTheme,
    val isDarkUi: Boolean,
    val screenBgTop: Color,
    val screenBgBottom: Color,
    val cardSurface: Color,
    val cardSurfaceElevated: Color,
    val cardBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    // Board craft colors
    val frameOuter: Color,
    val frameInner: Color,
    val grooveBg: Color,
    val tileLight: Color,
    val tileDark: Color,
    val tileGoalP1: Color,
    val tileGoalP2: Color,
    // Pawn 1 (Host - bottom -> top)
    val p1Base: Color,
    val p1Highlight: Color,
    val p1Rim: Color,
    // Pawn 2 (Guest/Bot - top -> bottom)
    val p2Base: Color,
    val p2Highlight: Color,
    val p2Rim: Color,
    // Walls
    val wallFill: Color,
    val wallBevel: Color,
    val wallShadow: Color,
    // Highlights
    val validMoveDot: Color,
    val lastMoveHalo: Color,
    val previewValid: Color,
    val previewInvalid: Color
)

object KoridorPalettes {

    val ClassicWood = BoardPalette(
        theme = BoardTheme.CLASSIC_WOOD,
        isDarkUi = true,
        screenBgTop = Color(0xFF24160E),
        screenBgBottom = Color(0xFF150C07),
        cardSurface = Color(0xFF2E1D13),
        cardSurfaceElevated = Color(0xFF3A2518),
        cardBorder = Color(0xFF5A3B26),
        textPrimary = Color(0xFFFAF1E4),
        textSecondary = Color(0xFFCBB49A),
        accent = Color(0xFFE5A447),
        accentSoft = Color(0x33E5A447),
        onAccent = Color(0xFF24150A),
        frameOuter = Color(0xFF3E2414),
        frameInner = Color(0xFF5A3620),
        grooveBg = Color(0xFF2A170C),
        tileLight = Color(0xFFEED8B5),
        tileDark = Color(0xFFDFC194),
        tileGoalP1 = Color(0xFFF3DEC0),
        tileGoalP2 = Color(0xFFE9CFA7),
        p1Base = Color(0xFFF8F0E3),
        p1Highlight = Color(0xFFFFFFFF),
        p1Rim = Color(0xFFBBA78B),
        p2Base = Color(0xFFC84B31),
        p2Highlight = Color(0xFFFF8869),
        p2Rim = Color(0xFF7D2312),
        wallFill = Color(0xFFD9943B),
        wallBevel = Color(0xFFFFCA7A),
        wallShadow = Color(0xFF6B3E0F),
        validMoveDot = Color(0xFF2D9C6A),
        lastMoveHalo = Color(0xFFF6B94E),
        previewValid = Color(0xCC35C784),
        previewInvalid = Color(0xCCE84855)
    )

    val MarbleNight = BoardPalette(
        theme = BoardTheme.MARBLE_NIGHT,
        isDarkUi = true,
        screenBgTop = Color(0xFF0E1320),
        screenBgBottom = Color(0xFF070A12),
        cardSurface = Color(0xFF161D2F),
        cardSurfaceElevated = Color(0xFF1E273E),
        cardBorder = Color(0xFF2F3D5E),
        textPrimary = Color(0xFFF2F5FC),
        textSecondary = Color(0xFF9AA8C7),
        accent = Color(0xFFE8C167),
        accentSoft = Color(0x33E8C167),
        onAccent = Color(0xFF121622),
        frameOuter = Color(0xFF101625),
        frameInner = Color(0xFF1F2B44),
        grooveBg = Color(0xFF0B101C),
        tileLight = Color(0xFF27334D),
        tileDark = Color(0xFF1E283E),
        tileGoalP1 = Color(0xFF2D3B59),
        tileGoalP2 = Color(0xFF24314A),
        p1Base = Color(0xFFEBC56A),
        p1Highlight = Color(0xFFFFEBB0),
        p1Rim = Color(0xFF9A782A),
        p2Base = Color(0xFF45D0E6),
        p2Highlight = Color(0xFFB5F5FF),
        p2Rim = Color(0xFF187C8F),
        wallFill = Color(0xFFD4AC54),
        wallBevel = Color(0xFFFFE6A3),
        wallShadow = Color(0xFF705319),
        validMoveDot = Color(0xFF56E39F),
        lastMoveHalo = Color(0xFF63D9F7),
        previewValid = Color(0xCC56E39F),
        previewInvalid = Color(0xCCFF5A6E)
    )

    val MinimalNordic = BoardPalette(
        theme = BoardTheme.MINIMAL_NORDIC,
        isDarkUi = false,
        screenBgTop = Color(0xFFF6F3EC),
        screenBgBottom = Color(0xFFEBE5D9),
        cardSurface = Color(0xFFFFFFFF),
        cardSurfaceElevated = Color(0xFFF9F6F0),
        cardBorder = Color(0xFFDDD5C7),
        textPrimary = Color(0xFF1F2421),
        textSecondary = Color(0xFF636B66),
        accent = Color(0xFFD4653E),
        accentSoft = Color(0x22D4653E),
        onAccent = Color(0xFFFFFFFF),
        frameOuter = Color(0xFFDCD4C6),
        frameInner = Color(0xFFECE6DA),
        grooveBg = Color(0xFFCFC6B6),
        tileLight = Color(0xFFFFFFFF),
        tileDark = Color(0xFFF2ECE2),
        tileGoalP1 = Color(0xFFFDF6F2),
        tileGoalP2 = Color(0xFFF0F6F5),
        p1Base = Color(0xFFD4653E),
        p1Highlight = Color(0xFFF29A79),
        p1Rim = Color(0xFF8C391C),
        p2Base = Color(0xFF2B6A68),
        p2Highlight = Color(0xFF64ADA9),
        p2Rim = Color(0xFF184241),
        wallFill = Color(0xFF39403C),
        wallBevel = Color(0xFF67726C),
        wallShadow = Color(0xFF1C211E),
        validMoveDot = Color(0xFF2E9E72),
        lastMoveHalo = Color(0xFFD4653E),
        previewValid = Color(0xCC2E9E72),
        previewInvalid = Color(0xCCD93B4B)
    )

    fun forTheme(theme: BoardTheme): BoardPalette = when (theme) {
        BoardTheme.CLASSIC_WOOD -> ClassicWood
        BoardTheme.MARBLE_NIGHT -> MarbleNight
        BoardTheme.MINIMAL_NORDIC -> MinimalNordic
    }
}
