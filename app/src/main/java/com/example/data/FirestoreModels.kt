package com.example.data

import androidx.annotation.Keep
import com.example.engine.BoardTheme
import com.example.engine.ConnectionMode
import com.example.engine.EmojiReaction
import com.example.engine.GameState
import com.example.engine.MoveType
import com.example.engine.PlayerRole
import com.example.engine.Position
import com.example.engine.RoomStatus
import com.example.engine.TimeControl
import com.example.engine.Wall
import com.example.engine.WinReason
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Oyuncu",
    val selectedTheme: String = BoardTheme.CLASSIC_WOOD.name,
    val hostedWebBaseUrl: String = "",
    val wins: Long = 0L,
    val gamesPlayed: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GameRoomDoc(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val status: String = RoomStatus.WAITING.name,
    val timeControlSeconds: Long = 120L,
    val theme: String = BoardTheme.CLASSIC_WOOD.name,
    val hostId: String = "",
    val hostName: String = "Oyuncu",
    val hostReady: Boolean = false,
    val guestId: String = "",
    val guestName: String = "",
    val guestReady: Boolean = false,
    val p1Row: Long = 8L,
    val p1Col: Long = 4L,
    val p1WallsLeft: Long = 10L,
    val p1TimeLeftMs: Long = 120_000L,
    val p2Row: Long = 0L,
    val p2Col: Long = 4L,
    val p2WallsLeft: Long = 10L,
    val p2TimeLeftMs: Long = 120_000L,
    val walls: List<String> = emptyList(),
    val currentTurn: Long = 1L,
    val startingTurn: Long = 1L,
    val turnStartedAtMs: Long = 0L,
    val lastMoveType: String = MoveType.NONE.name,
    val lastMoveDetail: String = "",
    val moveCount: Long = 0L,
    val winner: Long = 0L,
    val winReason: String = "",
    val rematchHostRequested: Boolean = false,
    val rematchGuestRequested: Boolean = false,
    val spectatorCount: Long = 0L,
    val lastReactionEmoji: String = "",
    val lastReactionSender: String = "",
    val lastReactionId: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toGameState(localUid: String, shareUrl: String): GameState {
        val role = when {
            localUid.isNotBlank() && localUid == hostId -> PlayerRole.HOST
            localUid.isNotBlank() && localUid == guestId -> PlayerRole.GUEST
            else -> PlayerRole.SPECTATOR
        }
        val parsedWalls = walls.mapNotNull { Wall.decode(it) }
        val reaction = if (lastReactionId > 0L && lastReactionEmoji.isNotBlank()) {
            EmojiReaction(lastReactionId, lastReactionEmoji, lastReactionSender)
        } else null

        return GameState(
            roomCode = roomCode.ifBlank { id },
            connectionMode = ConnectionMode.CLOUD_FIRESTORE,
            localRole = role,
            status = RoomStatus.fromRaw(status),
            timeControl = TimeControl.fromSeconds(timeControlSeconds.toInt()),
            theme = BoardTheme.fromRaw(theme),
            hostId = hostId,
            hostName = hostName.ifBlank { "Oyuncu 1" },
            hostReady = hostReady,
            guestId = guestId,
            guestName = guestName,
            guestReady = guestReady,
            p1Pos = Position(p1Row.toInt().coerceIn(0, 8), p1Col.toInt().coerceIn(0, 8)),
            p1WallsLeft = p1WallsLeft.toInt().coerceIn(0, 10),
            p1TimeLeftMs = p1TimeLeftMs.coerceAtLeast(0L),
            p2Pos = Position(p2Row.toInt().coerceIn(0, 8), p2Col.toInt().coerceIn(0, 8)),
            p2WallsLeft = p2WallsLeft.toInt().coerceIn(0, 10),
            p2TimeLeftMs = p2TimeLeftMs.coerceAtLeast(0L),
            walls = parsedWalls,
            currentTurn = if (currentTurn == 2L) 2 else 1,
            startingTurn = if (startingTurn == 2L) 2 else 1,
            turnStartedAtMs = turnStartedAtMs,
            lastMoveType = MoveType.fromRaw(lastMoveType),
            lastMoveDetail = lastMoveDetail,
            moveCount = moveCount.toInt().coerceAtLeast(0),
            winner = winner.toInt().coerceIn(0, 2),
            winReason = WinReason.fromRaw(winReason),
            rematchHostRequested = rematchHostRequested,
            rematchGuestRequested = rematchGuestRequested,
            spectatorCount = spectatorCount.toInt().coerceAtLeast(0),
            lastReaction = reaction,
            shareUrl = shareUrl
        )
    }
}
