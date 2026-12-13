package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.BoardTheme
import com.example.engine.GameState
import com.example.engine.PlayerRole
import com.example.engine.TimeControl
import com.example.engine.Wall
import com.example.engine.WallValidationResult
import com.example.ui.BoardInputMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KoridorPalettes
import com.example.ui.theme.LocalBoardPalette

@Composable
fun PlayerHudCard(
    name: String,
    subtitle: String,
    pawnBaseColor: Color,
    pawnHighlightColor: Color,
    wallsLeft: Int,
    timeLeftMs: Long,
    timeControl: TimeControl,
    isActiveTurn: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalBoardPalette.current
    val isLowTime = timeControl != TimeControl.UNLIMITED && timeLeftMs <= 20_000L

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (isActiveTurn) palette.cardSurfaceElevated else palette.cardSurface,
        border = BorderStroke(
            width = if (isActiveTurn) 2.dp else 1.dp,
            color = if (isActiveTurn) palette.accent else palette.cardBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(listOf(pawnHighlightColor, pawnBaseColor))
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle.isNotBlank()) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    // 10-slot visual wall stock bar
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(10) { idx ->
                            Box(
                                modifier = Modifier
                                    .width(11.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        if (idx < wallsLeft) palette.wallFill
                                        else palette.cardBorder.copy(alpha = 0.45f)
                                    )
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "$wallsLeft",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            // Monospace countdown clock badge
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isLowTime) palette.previewInvalid.copy(alpha = 0.22f)
                else palette.screenBgBottom.copy(alpha = 0.65f)
            ) {
                Text(
                    text = formatClock(timeLeftMs, timeControl),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isLowTime) palette.previewInvalid else palette.textPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun SpectatorCountPill(count: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.testTag("spectator_count_pill"),
        shape = RoundedCornerShape(999.dp),
        color = Color(0xFF1E7E56)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Visibility,
                contentDescription = "Canlı izleyici sayısı",
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "$count izleyici",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun BoardControlsPanel(
    isMyTurn: Boolean,
    myWallsLeft: Int,
    inputMode: BoardInputMode,
    pendingWall: Wall?,
    pendingValidation: WallValidationResult,
    onSelectMode: (BoardInputMode) -> Unit,
    onConfirmWall: () -> Unit,
    onCancelWall: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalBoardPalette.current

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModeChipButton(
                label = "Piyon",
                selected = inputMode == BoardInputMode.PAWN,
                enabled = isMyTurn,
                onClick = { onSelectMode(BoardInputMode.PAWN) },
                modifier = Modifier.weight(1f).testTag("mode_pawn_button")
            )
            ModeChipButton(
                label = "Yatay —",
                selected = inputMode == BoardInputMode.WALL_H,
                enabled = isMyTurn && myWallsLeft > 0,
                onClick = { onSelectMode(BoardInputMode.WALL_H) },
                modifier = Modifier.weight(1f).testTag("mode_wall_h_button")
            )
            ModeChipButton(
                label = "Dikey |",
                selected = inputMode == BoardInputMode.WALL_V,
                enabled = isMyTurn && myWallsLeft > 0,
                onClick = { onSelectMode(BoardInputMode.WALL_V) },
                modifier = Modifier.weight(1f).testTag("mode_wall_v_button")
            )
        }

        if (pendingWall != null && inputMode != BoardInputMode.PAWN) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onConfirmWall,
                    enabled = pendingValidation == WallValidationResult.VALID,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.validMoveDot,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("confirm_wall_button")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Engeli Yerleştir")
                }
                OutlinedButton(
                    onClick = onCancelWall,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("cancel_wall_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "İptal", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ModeChipButton(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalBoardPalette.current
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = when {
            selected -> palette.accent
            enabled -> palette.cardSurfaceElevated
            else -> palette.cardSurface.copy(alpha = 0.5f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) palette.accent else palette.cardBorder
        )
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = when {
                    selected -> palette.onAccent
                    enabled -> palette.textPrimary
                    else -> palette.textSecondary.copy(alpha = 0.5f)
                }
            )
        }
    }
}

@Composable
fun QuickEmojiReactionBar(
    onEmojiTap: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalBoardPalette.current
    val emojis = listOf("🔥", "👏", "😮", "🤔", "😂", "🏆")
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        emojis.forEachIndexed { index, emoji ->
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onEmojiTap(emoji) }
                    .testTag("emoji_reaction_$index"),
                shape = RoundedCornerShape(12.dp),
                color = palette.cardSurface,
                border = BorderStroke(1.dp, palette.cardBorder)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(text = emoji, fontSize = 20.sp)
                }
            }
        }
    }
}

@Composable
fun VictoryRematchCard(
    gameState: GameState,
    onRequestRematch: () -> Unit,
    onBackHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalBoardPalette.current
    val winnerName = if (gameState.winner == 1) gameState.hostName else gameState.guestName.ifBlank { "Rakip" }
    val iRequested = when (gameState.localRole) {
        PlayerRole.HOST -> gameState.rematchHostRequested
        PlayerRole.GUEST -> gameState.rematchGuestRequested
        PlayerRole.SPECTATOR -> false
    }
    val oppRequested = when (gameState.localRole) {
        PlayerRole.HOST -> gameState.rematchGuestRequested
        PlayerRole.GUEST -> gameState.rematchHostRequested
        PlayerRole.SPECTATOR -> false
    }

    Surface(
        modifier = modifier.fillMaxWidth().testTag("victory_rematch_card"),
        shape = RoundedCornerShape(18.dp),
        color = palette.cardSurfaceElevated,
        border = BorderStroke(2.dp, palette.accent)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = "Kazanan",
                tint = palette.accent,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = "$winnerName Kazandı!",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary
            )
            Text(
                text = "${gameState.winReason.labelTr} • ${gameState.moveCount} hamle",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )

            if (gameState.localRole != PlayerRole.SPECTATOR) {
                if (oppRequested && !iRequested) {
                    Text(
                        text = "Rakibin rövanş istiyor!",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent
                    )
                }
                Button(
                    onClick = onRequestRematch,
                    enabled = !iRequested,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("rematch_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            iRequested -> "Rakibin Rövanş Onayı Bekleniyor..."
                            oppRequested -> "Rövanşı Kabul Et!"
                            else -> "Tekrar Oyna (Rövanş)"
                        }
                    )
                }
            } else {
                Text(
                    text = "Oyuncular rövanş başlatırsa canlı yayın otomatik devam eder.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }

            OutlinedButton(
                onClick = onBackHome,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("finish_back_home_button")
            ) {
                Text("Ana Ekrana Dön")
            }
        }
    }
}

@Composable
fun ThemeMiniPreviewRow(
    selectedTheme: BoardTheme,
    onSelectTheme: (BoardTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    val activePalette = LocalBoardPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BoardTheme.entries.forEach { theme ->
            val p = KoridorPalettes.forTheme(theme)
            val isSelected = theme == selectedTheme
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelectTheme(theme) }
                    .testTag("theme_option_${theme.name.lowercase()}"),
                shape = RoundedCornerShape(16.dp),
                color = p.frameOuter,
                border = BorderStroke(
                    width = if (isSelected) 2.5.dp else 1.dp,
                    color = if (isSelected) activePalette.accent else activePalette.cardBorder
                )
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Mini 2x2 swatch + two pawns + wall preview
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(18.dp).clip(CircleShape).background(p.p1Base)
                                .border(1.5.dp, p.p1Rim, CircleShape)
                        )
                        Box(
                            Modifier.width(18.dp).height(6.dp).clip(RoundedCornerShape(3.dp))
                                .background(p.wallFill)
                        )
                        Box(
                            Modifier.size(18.dp).clip(CircleShape).background(p.p2Base)
                                .border(1.5.dp, p.p2Rim, CircleShape)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(p.tileLight))
                        Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(p.tileDark))
                        Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(p.tileLight))
                    }
                    Text(
                        text = theme.displayNameTr,
                        style = MaterialTheme.typography.labelMedium,
                        color = p.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

fun formatClock(ms: Long, timeControl: TimeControl): String {
    if (timeControl == TimeControl.UNLIMITED) return "∞"
    val totalSeconds = ((ms.coerceAtLeast(0L) + 999L) / 1000L).toInt()
    val min = totalSeconds / 60
    val sec = totalSeconds % 60
    return "%02d:%02d".format(min, sec)
}
