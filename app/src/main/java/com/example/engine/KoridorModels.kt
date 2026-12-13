package com.example.engine

enum class BoardTheme(
    val displayNameTr: String,
    val subtitleTr: String
) {
    CLASSIC_WOOD("Klasik Ahşap", "Ceviz tahta, fildişi & maun taşlar"),
    MARBLE_NIGHT("Mermer Gece", "Obsidyen mermer, altın & buz taşlar"),
    MINIMAL_NORDIC("Minimal İskandinav", "Huş zemin, terakota & çam taşlar");

    companion object {
        fun fromRaw(raw: String?): BoardTheme =
            entries.firstOrNull { it.name == raw } ?: CLASSIC_WOOD
    }
}

enum class TimeControl(
    val seconds: Int,
    val labelTr: String,
    val shortLabelTr: String
) {
    TWO_MIN(120, "2 Dakika", "2 dk"),
    FIVE_MIN(300, "5 Dakika", "5 dk"),
    UNLIMITED(0, "Süresiz", "Süresiz");

    val millis: Long get() = seconds * 1000L

    companion object {
        fun fromSeconds(sec: Int): TimeControl =
            entries.firstOrNull { it.seconds == sec } ?: TWO_MIN
    }
}

enum class BotDifficulty(val labelTr: String, val descTr: String) {
    EASY("Kolay", "Rahat başlangıç"),
    MEDIUM("Orta", "Dengeli strateji"),
    HARD("Zor", "Akıllı engel taktiği")
}

enum class WallOrientation {
    H, V;

    companion object {
        fun fromRaw(raw: String?): WallOrientation =
            if (raw == "V") V else H
    }
}

data class Position(val row: Int, val col: Int) {
    fun isInBounds(): Boolean = row in 0..8 && col in 0..8
}

data class Wall(
    val row: Int,
    val col: Int,
    val orientation: WallOrientation
) {
    fun encode(): String = "${orientation.name}:$row:$col"

    companion object {
        fun decode(encoded: String): Wall? {
            val parts = encoded.split(":")
            if (parts.size != 3) return null
            val orient = when (parts[0]) {
                "H" -> WallOrientation.H
                "V" -> WallOrientation.V
                else -> return null
            }
            val r = parts[1].toIntOrNull() ?: return null
            val c = parts[2].toIntOrNull() ?: return null
            if (r !in 0..7 || c !in 0..7) return null
            return Wall(r, c, orient)
        }
    }
}

enum class RoomStatus {
    WAITING, PLAYING, FINISHED;

    companion object {
        fun fromRaw(raw: String?): RoomStatus =
            entries.firstOrNull { it.name == raw } ?: WAITING
    }
}

enum class MoveType {
    NONE, PAWN, WALL;

    companion object {
        fun fromRaw(raw: String?): MoveType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class WinReason(val labelTr: String) {
    NONE(""),
    GOAL("Hedef çizgiye ulaştı"),
    TIMEOUT("Süre doldu"),
    RESIGN("Rakip oyundan çekildi");

    companion object {
        fun fromRaw(raw: String?): WinReason = when (raw) {
            "GOAL" -> GOAL
            "TIMEOUT" -> TIMEOUT
            "RESIGN" -> RESIGN
            else -> NONE
        }
    }
}

enum class ConnectionMode(val labelTr: String) {
    OFFLINE_BOT("Yapay Zeka Botu"),
    LOCAL_WIFI("Yerel Wi-Fi / Hotspot"),
    CLOUD_FIRESTORE("Bulut Online")
}

enum class PlayerRole {
    HOST,       // Player 1 (bottom -> top, row 8 -> 0)
    GUEST,      // Player 2 (top -> bottom, row 0 -> 8)
    SPECTATOR   // Live viewer
}

data class EmojiReaction(
    val id: Long,
    val emoji: String,
    val sender: String
)

enum class WallValidationResult(val errorTr: String?) {
    VALID(null),
    NO_WALLS_LEFT("Kalan engelin kalmadı!"),
    OUT_OF_BOUNDS("Engel tahta sınırları dışında."),
    OVERLAPS_EXISTING("Bu konumda zaten başka bir engel var."),
    BLOCKS_ALL_PATHS("Bu engel bir oyuncunun yolunu tamamen kapatıyor!")
}

data class GameState(
    val roomCode: String = "",
    val connectionMode: ConnectionMode = ConnectionMode.OFFLINE_BOT,
    val localRole: PlayerRole = PlayerRole.HOST,
    val status: RoomStatus = RoomStatus.WAITING,
    val timeControl: TimeControl = TimeControl.TWO_MIN,
    val theme: BoardTheme = BoardTheme.CLASSIC_WOOD,
    val botDifficulty: BotDifficulty = BotDifficulty.MEDIUM,
    val hostId: String = "",
    val hostName: String = "Oyuncu",
    val hostReady: Boolean = false,
    val guestId: String = "",
    val guestName: String = "",
    val guestReady: Boolean = false,
    val p1Pos: Position = Position(8, 4),
    val p1WallsLeft: Int = 10,
    val p1TimeLeftMs: Long = 120_000L,
    val p2Pos: Position = Position(0, 4),
    val p2WallsLeft: Int = 10,
    val p2TimeLeftMs: Long = 120_000L,
    val walls: List<Wall> = emptyList(),
    val currentTurn: Int = 1,
    val startingTurn: Int = 1,
    val turnStartedAtMs: Long = 0L,
    val lastMoveType: MoveType = MoveType.NONE,
    val lastMoveDetail: String = "",
    val moveCount: Int = 0,
    val winner: Int = 0,
    val winReason: WinReason = WinReason.NONE,
    val rematchHostRequested: Boolean = false,
    val rematchGuestRequested: Boolean = false,
    val spectatorCount: Int = 0,
    val lastReaction: EmojiReaction? = null,
    val shareUrl: String = ""
) {
    val myPlayerNumber: Int
        get() = when (localRole) {
            PlayerRole.HOST -> 1
            PlayerRole.GUEST -> 2
            PlayerRole.SPECTATOR -> 0
        }

    val isMyTurn: Boolean
        get() = status == RoomStatus.PLAYING && myPlayerNumber == currentTurn

    val myWallsLeft: Int
        get() = when (localRole) {
            PlayerRole.HOST -> p1WallsLeft
            PlayerRole.GUEST -> p2WallsLeft
            PlayerRole.SPECTATOR -> 0
        }
}
