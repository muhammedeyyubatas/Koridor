package com.example.engine

import java.util.ArrayDeque

/**
 * Pure deterministic 9x9 Koridor (Quoridor) rules engine with BFS pathfinding validation.
 * - Board rows: 0 (top) .. 8 (bottom), cols: 0 (left) .. 8 (right)
 * - Player 1 (Host) starts at (8, 4) and wins at row == 0
 * - Player 2 (Guest/Bot) starts at (0, 4) and wins at row == 8
 * - Wall (r, c, H) blocks vertical movement between rows r and r+1 across columns c and c+1
 * - Wall (r, c, V) blocks horizontal movement between cols c and c+1 across rows r and r+1
 */
object KoridorEngine {

    const val BOARD_SIZE = 9
    const val WALL_GRID_SIZE = 8
    const val INITIAL_WALLS = 10

    fun isStepBlocked(r1: Int, c1: Int, r2: Int, c2: Int, walls: List<Wall>): Boolean {
        if (r2 !in 0 until BOARD_SIZE || c2 !in 0 until BOARD_SIZE) return true
        val dr = r2 - r1
        val dc = c2 - c1
        if (kotlin.math.abs(dr) + kotlin.math.abs(dc) != 1) return true

        if (dr == -1) {
            // Moving UP from r1 to r1 - 1
            val wr = r1 - 1
            return walls.any { w ->
                w.orientation == WallOrientation.H && w.row == wr && (w.col == c1 || w.col == c1 - 1)
            }
        }
        if (dr == 1) {
            // Moving DOWN from r1 to r1 + 1
            val wr = r1
            return walls.any { w ->
                w.orientation == WallOrientation.H && w.row == wr && (w.col == c1 || w.col == c1 - 1)
            }
        }
        if (dc == -1) {
            // Moving LEFT from c1 to c1 - 1
            val wc = c1 - 1
            return walls.any { w ->
                w.orientation == WallOrientation.V && w.col == wc && (w.row == r1 || w.row == r1 - 1)
            }
        }
        // Moving RIGHT from c1 to c1 + 1
        val wc = c1
        return walls.any { w ->
            w.orientation == WallOrientation.V && w.col == wc && (w.row == r1 || w.row == r1 - 1)
        }
    }

    fun getValidPawnMoves(state: GameState, player: Int): List<Position> {
        val myPos = if (player == 1) state.p1Pos else state.p2Pos
        val oppPos = if (player == 1) state.p2Pos else state.p1Pos
        return getValidPawnMoves(myPos, oppPos, state.walls)
    }

    fun getValidPawnMoves(myPos: Position, oppPos: Position, walls: List<Wall>): List<Position> {
        val result = mutableListOf<Position>()
        val dirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)

        for ((dr, dc) in dirs) {
            val nr = myPos.row + dr
            val nc = myPos.col + dc
            if (isStepBlocked(myPos.row, myPos.col, nr, nc, walls)) continue

            if (nr == oppPos.row && nc == oppPos.col) {
                // Opponent is directly adjacent -> check straight jump first
                val jr = nr + dr
                val jc = nc + dc
                if (!isStepBlocked(nr, nc, jr, jc, walls)) {
                    result.add(Position(jr, jc))
                } else {
                    // Straight jump blocked by wall or board edge -> allow diagonal side-steps
                    val sideDirs = if (dr != 0) listOf(0 to -1, 0 to 1) else listOf(-1 to 0, 1 to 0)
                    for ((sdr, sdc) in sideDirs) {
                        val sr = nr + sdr
                        val sc = nc + sdc
                        if (!isStepBlocked(nr, nc, sr, sc, walls)) {
                            result.add(Position(sr, sc))
                        }
                    }
                }
            } else {
                result.add(Position(nr, nc))
            }
        }
        return result
    }

    fun validateWallPlacement(state: GameState, player: Int, wall: Wall): WallValidationResult {
        val wallsLeft = if (player == 1) state.p1WallsLeft else state.p2WallsLeft
        if (wallsLeft <= 0) return WallValidationResult.NO_WALLS_LEFT
        return validateWallGeometryAndPaths(wall, state.p1Pos, state.p2Pos, state.walls)
    }

    fun validateWallGeometryAndPaths(
        wall: Wall,
        p1Pos: Position,
        p2Pos: Position,
        existingWalls: List<Wall>
    ): WallValidationResult {
        if (wall.row !in 0 until WALL_GRID_SIZE || wall.col !in 0 until WALL_GRID_SIZE) {
            return WallValidationResult.OUT_OF_BOUNDS
        }

        for (w in existingWalls) {
            // Exact overlap or perpendicular crossing at same intersection
            if (w.row == wall.row && w.col == wall.col) {
                return WallValidationResult.OVERLAPS_EXISTING
            }
            // Partial collinear overlap
            if (w.orientation == wall.orientation) {
                if (wall.orientation == WallOrientation.H && w.row == wall.row && kotlin.math.abs(w.col - wall.col) == 1) {
                    return WallValidationResult.OVERLAPS_EXISTING
                }
                if (wall.orientation == WallOrientation.V && w.col == wall.col && kotlin.math.abs(w.row - wall.row) == 1) {
                    return WallValidationResult.OVERLAPS_EXISTING
                }
            }
        }

        val testWalls = existingWalls + wall
        val p1CanReach = shortestPathLength(p1Pos, goalRow = 0, walls = testWalls) != null
        if (!p1CanReach) return WallValidationResult.BLOCKS_ALL_PATHS

        val p2CanReach = shortestPathLength(p2Pos, goalRow = 8, walls = testWalls) != null
        if (!p2CanReach) return WallValidationResult.BLOCKS_ALL_PATHS

        return WallValidationResult.VALID
    }

    /**
     * BFS shortest path distance from [start] to any square in [goalRow], ignoring opponent pawn.
     * Returns null if completely walled off.
     */
    fun shortestPathLength(start: Position, goalRow: Int, walls: List<Wall>): Int? {
        if (start.row == goalRow) return 0
        val visited = Array(BOARD_SIZE) { BooleanArray(BOARD_SIZE) }
        val queue = ArrayDeque<Triple<Int, Int, Int>>()
        visited[start.row][start.col] = true
        queue.add(Triple(start.row, start.col, 0))
        val dirs = arrayOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)

        while (queue.isNotEmpty()) {
            val (r, c, dist) = queue.removeFirst()
            for ((dr, dc) in dirs) {
                val nr = r + dr
                val nc = c + dc
                if (nr in 0 until BOARD_SIZE && nc in 0 until BOARD_SIZE && !visited[nr][nc]) {
                    if (!isStepBlocked(r, c, nr, nc, walls)) {
                        if (nr == goalRow) return dist + 1
                        visited[nr][nc] = true
                        queue.add(Triple(nr, nc, dist + 1))
                    }
                }
            }
        }
        return null
    }

    fun applyPawnMove(
        state: GameState,
        player: Int,
        target: Position,
        nowMs: Long
    ): GameState? {
        if (state.status != RoomStatus.PLAYING || state.currentTurn != player) return null
        val validMoves = getValidPawnMoves(state, player)
        if (target !in validMoves) return null

        val (newP1Time, newP2Time) = deductElapsedTime(state, player, nowMs)
        val oldPos = if (player == 1) state.p1Pos else state.p2Pos
        val newP1Pos = if (player == 1) target else state.p1Pos
        val newP2Pos = if (player == 2) target else state.p2Pos

        val won = (player == 1 && target.row == 0) || (player == 2 && target.row == 8)
        val detail = "$player:${oldPos.row},${oldPos.col}->${target.row},${target.col}"

        return state.copy(
            p1Pos = newP1Pos,
            p2Pos = newP2Pos,
            p1TimeLeftMs = newP1Time,
            p2TimeLeftMs = newP2Time,
            currentTurn = if (won) player else (if (player == 1) 2 else 1),
            turnStartedAtMs = nowMs,
            lastMoveType = MoveType.PAWN,
            lastMoveDetail = detail,
            moveCount = state.moveCount + 1,
            status = if (won) RoomStatus.FINISHED else RoomStatus.PLAYING,
            winner = if (won) player else 0,
            winReason = if (won) WinReason.GOAL else WinReason.NONE
        )
    }

    fun applyWallPlacement(
        state: GameState,
        player: Int,
        wall: Wall,
        nowMs: Long
    ): Pair<GameState?, WallValidationResult> {
        if (state.status != RoomStatus.PLAYING || state.currentTurn != player) {
            return null to WallValidationResult.OUT_OF_BOUNDS
        }
        val check = validateWallPlacement(state, player, wall)
        if (check != WallValidationResult.VALID) return null to check

        val (newP1Time, newP2Time) = deductElapsedTime(state, player, nowMs)
        val nextState = state.copy(
            p1WallsLeft = if (player == 1) state.p1WallsLeft - 1 else state.p1WallsLeft,
            p2WallsLeft = if (player == 2) state.p2WallsLeft - 1 else state.p2WallsLeft,
            p1TimeLeftMs = newP1Time,
            p2TimeLeftMs = newP2Time,
            walls = state.walls + wall,
            currentTurn = if (player == 1) 2 else 1,
            turnStartedAtMs = nowMs,
            lastMoveType = MoveType.WALL,
            lastMoveDetail = "$player:${wall.encode()}",
            moveCount = state.moveCount + 1
        )
        return nextState to WallValidationResult.VALID
    }

    fun deductElapsedTime(state: GameState, activePlayer: Int, nowMs: Long): Pair<Long, Long> {
        if (state.timeControl == TimeControl.UNLIMITED || state.turnStartedAtMs <= 0L) {
            return state.p1TimeLeftMs to state.p2TimeLeftMs
        }
        val elapsed = (nowMs - state.turnStartedAtMs).coerceAtLeast(0L)
        return if (activePlayer == 1) {
            (state.p1TimeLeftMs - elapsed).coerceAtLeast(0L) to state.p2TimeLeftMs
        } else {
            state.p1TimeLeftMs to (state.p2TimeLeftMs - elapsed).coerceAtLeast(0L)
        }
    }

    fun resetForRematch(state: GameState, nowMs: Long): GameState {
        val nextStarter = if (state.startingTurn == 1) 2 else 1
        return state.copy(
            status = RoomStatus.PLAYING,
            p1Pos = Position(8, 4),
            p2Pos = Position(0, 4),
            p1WallsLeft = INITIAL_WALLS,
            p2WallsLeft = INITIAL_WALLS,
            p1TimeLeftMs = state.timeControl.millis,
            p2TimeLeftMs = state.timeControl.millis,
            walls = emptyList(),
            currentTurn = nextStarter,
            startingTurn = nextStarter,
            turnStartedAtMs = nowMs,
            lastMoveType = MoveType.NONE,
            lastMoveDetail = "",
            moveCount = 0,
            winner = 0,
            winReason = WinReason.NONE,
            rematchHostRequested = false,
            rematchGuestRequested = false
        )
    }

    /**
     * Parses lastMoveDetail for pawn origin/dest or wall highlight.
     */
    fun parseLastPawnOrigin(state: GameState): Position? {
        if (state.lastMoveType != MoveType.PAWN) return null
        val arrowParts = state.lastMoveDetail.substringAfter(":").split("->")
        if (arrowParts.size != 2) return null
        val coords = arrowParts[0].split(",")
        if (coords.size != 2) return null
        val r = coords[0].toIntOrNull() ?: return null
        val c = coords[1].toIntOrNull() ?: return null
        return Position(r, c)
    }

    fun parseLastWall(state: GameState): Wall? {
        if (state.lastMoveType != MoveType.WALL) return null
        val encoded = state.lastMoveDetail.substringAfter(":")
        return Wall.decode(encoded)
    }
}
