package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.engine.BoardTheme
import com.example.engine.ConnectionMode
import com.example.engine.PlayerRole
import com.example.engine.RoomStatus
import com.example.ui.BoardInputMode
import com.example.ui.KoridorUiState
import com.example.ui.components.BoardControlsPanel
import com.example.ui.components.KoridorBoardCanvas
import com.example.ui.components.PlayerHudCard
import com.example.ui.components.QuickEmojiReactionBar
import com.example.ui.components.SpectatorCountPill
import com.example.ui.components.ThemeMiniPreviewRow
import com.example.ui.components.VictoryRematchCard
import com.example.ui.theme.LocalBoardPalette

@Composable
fun GameScreen(
    uiState: KoridorUiState,
    onLeaveGame: () -> Unit,
    onCellTap: (Int, Int) -> Unit,
    onWallIntersectionTap: (Int, Int) -> Unit,
    onSelectInputMode: (BoardInputMode) -> Unit,
    onConfirmWall: () -> Unit,
    onCancelWall: () -> Unit,
    onSendEmoji: (String) -> Unit,
    onRequestRematch: () -> Unit,
    onResign: () -> Unit,
    onSelectTheme: (BoardTheme) -> Unit,
    onShareSpectatorLink: () -> Unit
) {
    val palette = LocalBoardPalette.current
    val st = uiState.gameState
    var showExitConfirm by remember { mutableStateOf(false) }
    var showResignConfirm by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }

    BackHandler {
        if (st.status == RoomStatus.PLAYING && st.localRole != PlayerRole.SPECTATOR) {
            showExitConfirm = true
        } else {
            onLeaveGame()
        }
    }

    val flip = st.localRole == PlayerRole.GUEST
    val topIsP1 = flip
    val topName = if (topIsP1) st.hostName else st.guestName.ifBlank { "Rakip" }
    val botName = if (topIsP1) st.guestName.ifBlank { "Oyuncu 2" } else st.hostName
    val topWalls = if (topIsP1) st.p1WallsLeft else st.p2WallsLeft
    val botWalls = if (topIsP1) st.p2WallsLeft else st.p1WallsLeft
    val topTime = if (topIsP1) uiState.displayP1TimeMs else uiState.displayP2TimeMs
    val botTime = if (topIsP1) uiState.displayP2TimeMs else uiState.displayP1TimeMs
    val topActive = st.status == RoomStatus.PLAYING && st.currentTurn == (if (topIsP1) 1 else 2)
    val botActive = st.status == RoomStatus.PLAYING && st.currentTurn == (if (topIsP1) 2 else 1)

    val turnBannerText = when {
        st.status == RoomStatus.FINISHED -> ""
        uiState.isBotThinking -> "🤖 Yapay zeka düşünüyor..."
        st.localRole == PlayerRole.SPECTATOR -> "👁 Canlı İzleme • Sıra: ${if (st.currentTurn == 1) st.hostName else st.guestName}"
        st.isMyTurn -> when (uiState.inputMode) {
            BoardInputMode.PAWN -> "✨ Sıra Sende! Parlayan karelere dokun veya engel seç."
            BoardInputMode.WALL_H -> "➖ Yatay engel koymak için iki karenin arasına dokun."
            BoardInputMode.WALL_V -> "❙ Dikey engel koymak için iki karenin arasına dokun."
        }
        else -> "⏳ Rakibin hamlesi bekleniyor..."
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.screenBgTop, palette.screenBgBottom)))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            val isWideLayout = maxWidth >= 680.dp || (maxWidth > maxHeight && maxWidth >= 560.dp)

            if (isWideLayout) {
                // Canonical Wide-Screen / Tablet / Foldable Two-Pane Layout
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left/Center: Maximized Square Board
                    Box(
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        KoridorBoardCanvas(
                            gameState = st,
                            inputMode = uiState.inputMode,
                            pendingWall = uiState.pendingWall,
                            pendingWallValidation = uiState.pendingWallValidation,
                            floatingReactions = uiState.floatingReactions,
                            onCellTap = onCellTap,
                            onWallIntersectionTap = onWallIntersectionTap,
                            modifier = Modifier.padding(4.dp)
                        )
                    }

                    // Right: Dedicated Command & Match HUD Pane
                    Column(
                        modifier = Modifier
                            .weight(0.85f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GameTopActionBar(
                            connectionMode = st.connectionMode,
                            spectatorCount = st.spectatorCount,
                            onBack = {
                                if (st.status == RoomStatus.PLAYING && st.localRole != PlayerRole.SPECTATOR) showExitConfirm = true
                                else onLeaveGame()
                            },
                            onOpenThemes = { showThemeDialog = true },
                            onShareLink = onShareSpectatorLink
                        )

                        PlayerHudCard(
                            name = topName,
                            subtitle = if (topIsP1) "(1. Oyuncu)" else "(2. Oyuncu)",
                            pawnBaseColor = if (topIsP1) palette.p1Base else palette.p2Base,
                            pawnHighlightColor = if (topIsP1) palette.p1Highlight else palette.p2Highlight,
                            wallsLeft = topWalls,
                            timeLeftMs = topTime,
                            timeControl = st.timeControl,
                            isActiveTurn = topActive
                        )

                        PlayerHudCard(
                            name = botName,
                            subtitle = if (st.localRole == PlayerRole.SPECTATOR) "(1. Oyuncu)" else "(Sen)",
                            pawnBaseColor = if (topIsP1) palette.p2Base else palette.p1Base,
                            pawnHighlightColor = if (topIsP1) palette.p2Highlight else palette.p1Highlight,
                            wallsLeft = botWalls,
                            timeLeftMs = botTime,
                            timeControl = st.timeControl,
                            isActiveTurn = botActive
                        )

                        if (turnBannerText.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.accentSoft
                            ) {
                                Text(
                                    text = turnBannerText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.accent,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        if (st.status == RoomStatus.FINISHED) {
                            VictoryRematchCard(
                                gameState = st,
                                onRequestRematch = onRequestRematch,
                                onBackHome = onLeaveGame
                            )
                        } else if (st.localRole != PlayerRole.SPECTATOR) {
                            BoardControlsPanel(
                                isMyTurn = st.isMyTurn && !uiState.isBotThinking,
                                myWallsLeft = st.myWallsLeft,
                                inputMode = uiState.inputMode,
                                pendingWall = uiState.pendingWall,
                                pendingValidation = uiState.pendingWallValidation,
                                onSelectMode = onSelectInputMode,
                                onConfirmWall = onConfirmWall,
                                onCancelWall = onCancelWall
                            )
                            OutlinedButton(
                                onClick = { showResignConfirm = true },
                                border = BorderStroke(1.dp, palette.previewInvalid.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("resign_button")
                            ) {
                                Icon(Icons.Filled.Flag, contentDescription = null, tint = palette.previewInvalid, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Oyundan Çekil", color = palette.previewInvalid)
                            }
                        }

                        Text("Hızlı Emoji Tepkisi", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                        QuickEmojiReactionBar(onEmojiTap = onSendEmoji)
                    }
                }
            } else {
                // Compact Mobile Portrait Layout
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    GameTopActionBar(
                        connectionMode = st.connectionMode,
                        spectatorCount = st.spectatorCount,
                        onBack = {
                            if (st.status == RoomStatus.PLAYING && st.localRole != PlayerRole.SPECTATOR) showExitConfirm = true
                            else onLeaveGame()
                        },
                        onOpenThemes = { showThemeDialog = true },
                        onShareLink = onShareSpectatorLink
                    )

                    PlayerHudCard(
                        name = topName,
                        subtitle = if (topIsP1) "(1. Oyuncu)" else "(2. Oyuncu)",
                        pawnBaseColor = if (topIsP1) palette.p1Base else palette.p2Base,
                        pawnHighlightColor = if (topIsP1) palette.p1Highlight else palette.p2Highlight,
                        wallsLeft = topWalls,
                        timeLeftMs = topTime,
                        timeControl = st.timeControl,
                        isActiveTurn = topActive
                    )

                    KoridorBoardCanvas(
                        gameState = st,
                        inputMode = uiState.inputMode,
                        pendingWall = uiState.pendingWall,
                        pendingWallValidation = uiState.pendingWallValidation,
                        floatingReactions = uiState.floatingReactions,
                        onCellTap = onCellTap,
                        onWallIntersectionTap = onWallIntersectionTap,
                        modifier = Modifier.fillMaxWidth()
                    )

                    PlayerHudCard(
                        name = botName,
                        subtitle = if (st.localRole == PlayerRole.SPECTATOR) "(1. Oyuncu)" else "(Sen)",
                        pawnBaseColor = if (topIsP1) palette.p2Base else palette.p1Base,
                        pawnHighlightColor = if (topIsP1) palette.p2Highlight else palette.p1Highlight,
                        wallsLeft = botWalls,
                        timeLeftMs = botTime,
                        timeControl = st.timeControl,
                        isActiveTurn = botActive
                    )

                    if (turnBannerText.isNotBlank()) {
                        Text(
                            text = turnBannerText,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        )
                    }

                    if (st.status == RoomStatus.FINISHED) {
                        VictoryRematchCard(
                            gameState = st,
                            onRequestRematch = onRequestRematch,
                            onBackHome = onLeaveGame
                        )
                    } else if (st.localRole != PlayerRole.SPECTATOR) {
                        BoardControlsPanel(
                            isMyTurn = st.isMyTurn && !uiState.isBotThinking,
                            myWallsLeft = st.myWallsLeft,
                            inputMode = uiState.inputMode,
                            pendingWall = uiState.pendingWall,
                            pendingValidation = uiState.pendingWallValidation,
                            onSelectMode = onSelectInputMode,
                            onConfirmWall = onConfirmWall,
                            onCancelWall = onCancelWall
                        )
                    }

                    QuickEmojiReactionBar(onEmojiTap = onSendEmoji)

                    if (st.status == RoomStatus.PLAYING && st.localRole != PlayerRole.SPECTATOR) {
                        TextButton(
                            onClick = { showResignConfirm = true },
                            modifier = Modifier.testTag("resign_button")
                        ) {
                            Icon(Icons.Filled.Flag, contentDescription = null, tint = palette.previewInvalid, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Oyundan Çekil", color = palette.previewInvalid)
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Tahta Temasını Değiştir") },
            text = {
                ThemeMiniPreviewRow(
                    selectedTheme = st.theme,
                    onSelectTheme = {
                        onSelectTheme(it)
                        showThemeDialog = false
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Kapat") }
            }
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Maçtan Çıkılsın mı?") },
            text = { Text("Devam eden oyundan ayrılmak istediğine emin misin?") },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirm = false
                        onLeaveGame()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.previewInvalid, contentColor = Color.White)
                ) { Text("Evet, Çık") }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) { Text("Devam Et") }
            }
        )
    }

    if (showResignConfirm) {
        AlertDialog(
            onDismissRequest = { showResignConfirm = false },
            title = { Text("Oyundan Çekil") },
            text = { Text("Teslim olmak istediğine emin misin? Rakibin galip sayılacak.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResignConfirm = false
                        onResign()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.previewInvalid, contentColor = Color.White)
                ) { Text("Çekil") }
            },
            dismissButton = {
                TextButton(onClick = { showResignConfirm = false }) { Text("Vazgeç") }
            }
        )
    }
}

@Composable
private fun GameTopActionBar(
    connectionMode: ConnectionMode,
    spectatorCount: Int,
    onBack: () -> Unit,
    onOpenThemes: () -> Unit,
    onShareLink: () -> Unit
) {
    val palette = LocalBoardPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("game_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Çık", tint = palette.textPrimary)
            }
            if (connectionMode != ConnectionMode.OFFLINE_BOT) {
                SpectatorCountPill(count = spectatorCount)
            } else {
                Text(
                    "Yapay Zeka Maçı",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (connectionMode != ConnectionMode.OFFLINE_BOT) {
                IconButton(
                    onClick = onShareLink,
                    modifier = Modifier.size(48.dp).testTag("share_live_spectator_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = "Canlı izleme linki paylaş", tint = palette.accent)
                }
            }
            IconButton(
                onClick = onOpenThemes,
                modifier = Modifier.size(48.dp).testTag("ingame_theme_button")
            ) {
                Icon(Icons.Filled.Palette, contentDescription = "Tahta teması değiştir", tint = palette.textPrimary)
            }
        }
    }
}
