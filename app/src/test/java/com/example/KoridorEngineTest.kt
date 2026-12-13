package com.example

import com.example.engine.BotAction
import com.example.engine.BotDifficulty
import com.example.engine.GameState
import com.example.engine.KoridorAiBot
import com.example.engine.KoridorEngine
import com.example.engine.Position
import com.example.engine.RoomStatus
import com.example.engine.Wall
import com.example.engine.WallOrientation
import com.example.engine.WallValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KoridorEngineTest {

    @Test
    fun pawnStraightAndDiagonalJumpsWorkCorrectly() {
        // Straight jump over adjacent opponent
        val state = GameState(
            status = RoomStatus.PLAYING,
            p1Pos = Position(4, 4),
            p2Pos = Position(3, 4),
            currentTurn = 1
        )
        val straightMoves = KoridorEngine.getValidPawnMoves(state, player = 1)
        assertTrue(Position(2, 4) in straightMoves)
        assertFalse(Position(3, 4) in straightMoves)

        // Wall behind opponent forces diagonal jumps (3,3) and (3,5)
        val blockedBehind = state.copy(walls = listOf(Wall(2, 4, WallOrientation.H)))
        val diagMoves = KoridorEngine.getValidPawnMoves(blockedBehind, player = 1)
        assertFalse(Position(2, 4) in diagMoves)
        assertTrue(Position(3, 3) in diagMoves)
        assertTrue(Position(3, 5) in diagMoves)
    }

    @Test
    fun wallPlacementRejectsOverlapsAndTotalPathBlock() {
        val base = GameState(
            status = RoomStatus.PLAYING,
            p1Pos = Position(8, 4),
            p2Pos = Position(0, 4),
            walls = listOf(
                Wall(0, 0, WallOrientation.H),
                Wall(0, 2, WallOrientation.H),
                Wall(0, 4, WallOrientation.H),
                Wall(0, 6, WallOrientation.H)
            )
        )
        // Crossing perpendicular wall at (0, 4) must fail
        assertEquals(
            WallValidationResult.OVERLAPS_EXISTING,
            KoridorEngine.validateWallPlacement(base, 1, Wall(0, 4, WallOrientation.V))
        )
        // Sealing last gap at col 8 with a vertical wall at (0,7) traps P2 -> must fail BFS
        assertEquals(
            WallValidationResult.BLOCKS_ALL_PATHS,
            KoridorEngine.validateWallPlacement(base, 1, Wall(0, 7, WallOrientation.V))
        )
    }

    @Test
    fun aiBotReturnsValidMovesAcrossDifficulties() {
        val state = GameState(
            status = RoomStatus.PLAYING,
            p1Pos = Position(5, 4),
            p2Pos = Position(2, 4),
            currentTurn = 2
        )
        for (diff in BotDifficulty.entries) {
            val action = KoridorAiBot.chooseMove(state, diff)
            when (action) {
                is BotAction.MovePawn -> {
                    val next = KoridorEngine.applyPawnMove(state, 2, action.target, 1000L)
                    assertNotNull("Bot $diff returned invalid pawn move", next)
                }
                is BotAction.PlaceWall -> {
                    val (next, res) = KoridorEngine.applyWallPlacement(state, 2, action.wall, 1000L)
                    assertEquals("Bot $diff returned invalid wall", WallValidationResult.VALID, res)
                    assertNotNull(next)
                }
            }
        }
    }
}
