package com.example.engine

import kotlin.random.Random

sealed class BotAction {
    data class MovePawn(val target: Position) : BotAction()
    data class PlaceWall(val wall: Wall) : BotAction()
}

/**
 * Pure on-device algorithmic Quoridor AI Bot with 3 difficulty tiers.
 * Bot plays as Player 2 (goalRow = 8); Human plays as Player 1 (goalRow = 0).
 */
object KoridorAiBot {

    fun chooseMove(state: GameState, difficulty: BotDifficulty): BotAction {
        val validMoves = KoridorEngine.getValidPawnMoves(state, player = 2)
        if (validMoves.isEmpty()) {
            return BotAction.MovePawn(state.p2Pos)
        }

        // Immediate winning move always wins
        validMoves.firstOrNull { it.row == 8 }?.let { return BotAction.MovePawn(it) }

        val botDistNow = KoridorEngine.shortestPathLength(state.p2Pos, 8, state.walls) ?: 99
        val oppDistNow = KoridorEngine.shortestPathLength(state.p1Pos, 0, state.walls) ?: 99

        val bestPawnMove = validMoves.minByOrNull { move ->
            val d = KoridorEngine.shortestPathLength(move, 8, state.walls) ?: 99
            // Small center-column tiebreaker
            d * 10 + kotlin.math.abs(move.col - 4)
        } ?: validMoves.first()

        val bestPawnDist = KoridorEngine.shortestPathLength(bestPawnMove, 8, state.walls) ?: 99

        return when (difficulty) {
            BotDifficulty.EASY -> {
                if (Random.nextFloat() < 0.25f) {
                    BotAction.MovePawn(validMoves.random())
                } else if (state.p2WallsLeft > 0 && oppDistNow <= 4 && Random.nextFloat() < 0.30f) {
                    findBestDefensiveWall(state, maxGainNeeded = 1)?.let { BotAction.PlaceWall(it) }
                        ?: BotAction.MovePawn(bestPawnMove)
                } else {
                    BotAction.MovePawn(bestPawnMove)
                }
            }

            BotDifficulty.MEDIUM -> {
                val shouldConsiderWall = state.p2WallsLeft > 0 &&
                    (oppDistNow <= botDistNow || oppDistNow <= 3) &&
                    Random.nextFloat() < 0.72f
                if (shouldConsiderWall) {
                    val wall = findBestDefensiveWall(state, maxGainNeeded = 2)
                    if (wall != null) return BotAction.PlaceWall(wall)
                }
                BotAction.MovePawn(bestPawnMove)
            }

            BotDifficulty.HARD -> {
                val baseScore = oppDistNow - bestPawnDist
                var bestAction: BotAction = BotAction.MovePawn(bestPawnMove)
                var bestScore = baseScore.toDouble()

                if (state.p2WallsLeft > 0 && (oppDistNow <= botDistNow + 1 || oppDistNow <= 4)) {
                    val candidates = collectCandidateWalls(state)
                    val wallCostPenalty = if (state.p2WallsLeft <= 2) 1.35 else 0.75
                    for (wall in candidates) {
                        val res = KoridorEngine.validateWallPlacement(state, 2, wall)
                        if (res != WallValidationResult.VALID) continue
                        val testWalls = state.walls + wall
                        val newOppDist = KoridorEngine.shortestPathLength(state.p1Pos, 0, testWalls) ?: continue
                        val newBotDist = KoridorEngine.shortestPathLength(state.p2Pos, 8, testWalls) ?: continue
                        // Score: how much further ahead bot gets relative to opponent after opponent's turn
                        val score = (newOppDist - newBotDist) - wallCostPenalty
                        if (score > bestScore && (newOppDist - oppDistNow) >= 2) {
                            bestScore = score
                            bestAction = BotAction.PlaceWall(wall)
                        }
                    }
                }
                bestAction
            }
        }
    }

    private fun findBestDefensiveWall(state: GameState, maxGainNeeded: Int): Wall? {
        val oppDistNow = KoridorEngine.shortestPathLength(state.p1Pos, 0, state.walls) ?: return null
        val botDistNow = KoridorEngine.shortestPathLength(state.p2Pos, 8, state.walls) ?: return null
        var bestWall: Wall? = null
        var bestGain = maxGainNeeded - 1

        for (wall in collectCandidateWalls(state)) {
            if (KoridorEngine.validateWallPlacement(state, 2, wall) != WallValidationResult.VALID) continue
            val testWalls = state.walls + wall
            val newOppDist = KoridorEngine.shortestPathLength(state.p1Pos, 0, testWalls) ?: continue
            val newBotDist = KoridorEngine.shortestPathLength(state.p2Pos, 8, testWalls) ?: continue
            val netGain = (newOppDist - oppDistNow) - (newBotDist - botDistNow)
            if (netGain > bestGain) {
                bestGain = netGain
                bestWall = wall
            }
        }
        return bestWall
    }

    private fun collectCandidateWalls(state: GameState): List<Wall> {
        val set = LinkedHashSet<Wall>()
        // Focus walls around opponent pawn and existing walls for high tactical relevance & fast runtime
        val pr = state.p1Pos.row
        val pc = state.p1Pos.col
        for (r in (pr - 2).coerceAtLeast(0)..(pr + 1).coerceAtMost(7)) {
            for (c in (pc - 2).coerceAtLeast(0)..(pc + 1).coerceAtMost(7)) {
                set.add(Wall(r, c, WallOrientation.H))
                set.add(Wall(r, c, WallOrientation.V))
            }
        }
        for (w in state.walls) {
            for (dr in -1..1) {
                for (dc in -1..1) {
                    val nr = (w.row + dr).coerceIn(0, 7)
                    val nc = (w.col + dc).coerceIn(0, 7)
                    set.add(Wall(nr, nc, WallOrientation.H))
                    set.add(Wall(nr, nc, WallOrientation.V))
                }
            }
        }
        return set.toList()
    }
}
