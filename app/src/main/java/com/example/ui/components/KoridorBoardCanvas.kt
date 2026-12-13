package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.EmojiReaction
import com.example.engine.GameState
import com.example.engine.KoridorEngine
import com.example.engine.PlayerRole
import com.example.engine.RoomStatus
import com.example.engine.Wall
import com.example.engine.WallOrientation
import com.example.engine.WallValidationResult
import com.example.ui.BoardInputMode
import com.example.ui.theme.BoardPalette
import com.example.ui.theme.LocalBoardPalette
import kotlin.math.roundToInt

@Composable
fun KoridorBoardCanvas(
    gameState: GameState,
    inputMode: BoardInputMode,
    pendingWall: Wall?,
    pendingWallValidation: WallValidationResult,
    floatingReactions: List<EmojiReaction>,
    onCellTap: (row: Int, col: Int) -> Unit,
    onWallIntersectionTap: (row: Int, col: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalBoardPalette.current
    val flip = gameState.localRole == PlayerRole.GUEST

    val validMoves = remember(
        gameState.p1Pos, gameState.p2Pos, gameState.walls,
        gameState.currentTurn, gameState.status, gameState.localRole, inputMode
    ) {
        if (gameState.isMyTurn && inputMode == BoardInputMode.PAWN) {
            KoridorEngine.getValidPawnMoves(gameState, gameState.myPlayerNumber)
        } else emptyList()
    }

    val lastPawnOrigin = remember(gameState.lastMoveType, gameState.lastMoveDetail) {
        KoridorEngine.parseLastPawnOrigin(gameState)
    }
    val lastWall = remember(gameState.lastMoveType, gameState.lastMoveDetail) {
        KoridorEngine.parseLastWall(gameState)
    }

    // Spring-animated pawn coordinates for silky smooth tabletop glide
    val p1AnimRow by animateFloatAsState(
        targetValue = gameState.p1Pos.row.toFloat(),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "p1Row"
    )
    val p1AnimCol by animateFloatAsState(
        targetValue = gameState.p1Pos.col.toFloat(),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "p1Col"
    )
    val p2AnimRow by animateFloatAsState(
        targetValue = gameState.p2Pos.row.toFloat(),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "p2Row"
    )
    val p2AnimCol by animateFloatAsState(
        targetValue = gameState.p2Pos.col.toFloat(),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "p2Col"
    )

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .shadow(16.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(palette.frameOuter)
            .testTag("koridor_board_canvas")
            .semantics { contentDescription = "9x9 Koridor oyun tahtası" }
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(inputMode, flip, gameState.isMyTurn, gameState.status) {
                    detectTapGestures { offset ->
                        if (!gameState.isMyTurn || gameState.status != RoomStatus.PLAYING) return@detectTapGestures
                        val w = size.width.toFloat()
                        val pad = w * 0.046f
                        val inner = w - pad * 2f
                        val gap = inner * 0.024f
                        val cell = (inner - gap * 8f) / 9f
                        val step = cell + gap

                        if (inputMode == BoardInputMode.PAWN) {
                            val sc = ((offset.x - pad) / step).toInt()
                            val sr = ((offset.y - pad) / step).toInt()
                            if (sr in 0..8 && sc in 0..8) {
                                val r = if (flip) 8 - sr else sr
                                val c = if (flip) 8 - sc else sc
                                onCellTap(r, c)
                            }
                        } else {
                            val sc = ((offset.x - pad - cell) / step).roundToInt().coerceIn(0, 7)
                            val sr = ((offset.y - pad - cell) / step).roundToInt().coerceIn(0, 7)
                            val r = if (flip) 7 - sr else sr
                            val c = if (flip) 7 - sc else sc
                            onWallIntersectionTap(r, c)
                        }
                    }
                }
        ) {
            val w = size.minDimension
            val pad = w * 0.046f
            val inner = w - pad * 2f
            val gap = inner * 0.024f
            val cell = (inner - gap * 8f) / 9f
            val step = cell + gap

            fun screenRow(r: Float) = if (flip) 8f - r else r
            fun screenCol(c: Float) = if (flip) 8f - c else c
            fun cellTopLeft(r: Float, c: Float) = Offset(
                pad + screenCol(c) * step,
                pad + screenRow(r) * step
            )

            // Outer sculpted wooden/marble/nordic bevel frame
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(palette.frameInner, palette.frameOuter),
                    start = Offset.Zero,
                    end = Offset(w, w)
                ),
                size = Size(w, w)
            )

            // Recessed groove tray
            drawRoundRect(
                color = palette.grooveBg,
                topLeft = Offset(pad - 6f, pad - 6f),
                size = Size(inner + 12f, inner + 12f),
                cornerRadius = CornerRadius(14f, 14f)
            )

            // 9x9 tiles
            for (r in 0..8) {
                for (c in 0..8) {
                    val tl = cellTopLeft(r.toFloat(), c.toFloat())
                    val tileColor = when {
                        r == 0 -> palette.tileGoalP1
                        r == 8 -> palette.tileGoalP2
                        (r + c) % 2 == 0 -> palette.tileLight
                        else -> palette.tileDark
                    }
                    drawRoundRect(
                        color = tileColor,
                        topLeft = tl,
                        size = Size(cell, cell),
                        cornerRadius = CornerRadius(cell * 0.14f, cell * 0.14f)
                    )

                    // Subtle goal row indicator strip
                    if (r == 0) {
                        val barY = if (flip) tl.y + cell - 5f else tl.y + 2f
                        drawRoundRect(
                            color = palette.p1Base.copy(alpha = 0.35f),
                            topLeft = Offset(tl.x + cell * 0.18f, barY),
                            size = Size(cell * 0.64f, 3.5f),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                    } else if (r == 8) {
                        val barY = if (flip) tl.y + 2f else tl.y + cell - 5f
                        drawRoundRect(
                            color = palette.p2Base.copy(alpha = 0.35f),
                            topLeft = Offset(tl.x + cell * 0.18f, barY),
                            size = Size(cell * 0.64f, 3.5f),
                            cornerRadius = CornerRadius(2f, 2f)
                        )
                    }

                    // Last pawn move origin halo
                    if (lastPawnOrigin != null && lastPawnOrigin.row == r && lastPawnOrigin.col == c) {
                        drawRoundRect(
                            color = palette.lastMoveHalo,
                            topLeft = Offset(tl.x + 2.5f, tl.y + 2.5f),
                            size = Size(cell - 5f, cell - 5f),
                            cornerRadius = CornerRadius(cell * 0.12f, cell * 0.12f),
                            style = Stroke(width = 3.5f)
                        )
                    }
                }
            }

            // Wall intersection guide dots when in wall mode
            if (gameState.isMyTurn && inputMode != BoardInputMode.PAWN) {
                for (r in 0..7) {
                    for (c in 0..7) {
                        val sr = if (flip) 7 - r else r
                        val sc = if (flip) 7 - c else c
                        val cx = pad + sc * step + cell + gap / 2f
                        val cy = pad + sr * step + cell + gap / 2f
                        drawCircle(
                            color = palette.accent.copy(alpha = 0.32f),
                            radius = (gap * 0.36f).coerceAtLeast(3f),
                            center = Offset(cx, cy)
                        )
                    }
                }
            }

            // Valid pawn move highlights
            for (move in validMoves) {
                val tl = cellTopLeft(move.row.toFloat(), move.col.toFloat())
                drawRoundRect(
                    color = palette.validMoveDot.copy(alpha = 0.22f),
                    topLeft = Offset(tl.x + 1.5f, tl.y + 1.5f),
                    size = Size(cell - 3f, cell - 3f),
                    cornerRadius = CornerRadius(cell * 0.14f, cell * 0.14f)
                )
                drawCircle(
                    color = palette.validMoveDot,
                    radius = cell * 0.20f,
                    center = Offset(tl.x + cell / 2f, tl.y + cell / 2f)
                )
            }

            // Placed walls
            for (wall in gameState.walls) {
                val isLast = lastWall == wall
                drawWallBar(
                    wall = wall,
                    flip = flip,
                    pad = pad,
                    cell = cell,
                    gap = gap,
                    fill = if (isLast) palette.wallBevel else palette.wallFill,
                    border = if (isLast) palette.lastMoveHalo else palette.wallShadow,
                    isHighlighted = isLast
                )
            }

            // Ghost preview wall
            if (pendingWall != null && inputMode != BoardInputMode.PAWN) {
                val valid = pendingWallValidation == WallValidationResult.VALID
                drawWallBar(
                    wall = pendingWall,
                    flip = flip,
                    pad = pad,
                    cell = cell,
                    gap = gap,
                    fill = if (valid) palette.previewValid else palette.previewInvalid,
                    border = Color.White.copy(alpha = 0.85f),
                    isHighlighted = true
                )
            }

            // Pawns with 3D specular shading
            drawCraftPawn(
                topLeft = cellTopLeft(p1AnimRow, p1AnimCol),
                cell = cell,
                base = palette.p1Base,
                highlight = palette.p1Highlight,
                rim = palette.p1Rim,
                isActive = gameState.status == RoomStatus.PLAYING && gameState.currentTurn == 1,
                accentRing = palette.accent
            )
            drawCraftPawn(
                topLeft = cellTopLeft(p2AnimRow, p2AnimCol),
                cell = cell,
                base = palette.p2Base,
                highlight = palette.p2Highlight,
                rim = palette.p2Rim,
                isActive = gameState.status == RoomStatus.PLAYING && gameState.currentTurn == 2,
                accentRing = palette.accent
            )
        }

        // Floating Emoji Reactions Overlay
        if (floatingReactions.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                val latest = floatingReactions.last()
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.75f),
                    shadowElevation = 6.dp
                ) {
                    Text(
                        text = "${latest.emoji}  ${latest.sender}",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawWallBar(
    wall: Wall,
    flip: Boolean,
    pad: Float,
    cell: Float,
    gap: Float,
    fill: Color,
    border: Color,
    isHighlighted: Boolean
) {
    val step = cell + gap
    val sr = if (flip) 7 - wall.row else wall.row
    val sc = if (flip) 7 - wall.col else wall.col
    val tl: Offset
    val sz: Size
    if (wall.orientation == WallOrientation.H) {
        tl = Offset(pad + sc * step, pad + sr * step + cell + 1f)
        sz = Size(cell * 2f + gap, (gap - 2f).coerceAtLeast(5f))
    } else {
        tl = Offset(pad + sc * step + cell + 1f, pad + sr * step)
        sz = Size((gap - 2f).coerceAtLeast(5f), cell * 2f + gap)
    }

    // Subtle drop shadow
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.35f),
        topLeft = Offset(tl.x + 1.5f, tl.y + 2.5f),
        size = sz,
        cornerRadius = CornerRadius(5f, 5f)
    )
    drawRoundRect(
        color = fill,
        topLeft = tl,
        size = sz,
        cornerRadius = CornerRadius(5f, 5f)
    )
    drawRoundRect(
        color = border,
        topLeft = tl,
        size = sz,
        cornerRadius = CornerRadius(5f, 5f),
        style = Stroke(width = if (isHighlighted) 2.5f else 1.2f)
    )
}

private fun DrawScope.drawCraftPawn(
    topLeft: Offset,
    cell: Float,
    base: Color,
    highlight: Color,
    rim: Color,
    isActive: Boolean,
    accentRing: Color
) {
    val center = Offset(topLeft.x + cell / 2f, topLeft.y + cell / 2f)
    val radius = cell * 0.35f

    if (isActive) {
        drawCircle(
            color = accentRing,
            radius = radius + cell * 0.09f,
            center = center,
            style = Stroke(width = 3.5f)
        )
    }

    // Ground shadow
    drawCircle(
        color = Color.Black.copy(alpha = 0.36f),
        radius = radius * 1.02f,
        center = Offset(center.x, center.y + cell * 0.055f)
    )

    // Sculpted 3D sphere gradient
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(highlight, base, rim),
            center = Offset(center.x - radius * 0.28f, center.y - radius * 0.28f),
            radius = radius * 1.35f
        ),
        radius = radius,
        center = center
    )

    // Crisp rim outline
    drawCircle(
        color = rim.copy(alpha = 0.7f),
        radius = radius,
        center = center,
        style = Stroke(width = 1.6f)
    )
}
