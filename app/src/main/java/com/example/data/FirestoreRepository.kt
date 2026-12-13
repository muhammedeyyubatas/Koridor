package com.example.data

import android.content.Context
import com.example.R
import com.example.engine.BoardTheme
import com.example.engine.GameState
import com.example.engine.RoomStatus
import com.example.engine.TimeControl
import com.example.engine.WinReason
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Bulut modu için önce Google ile giriş yapmalısın.")
    }

    fun currentUidOrNull(): String? = auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    suspend fun ensureUserProfile(
        displayName: String,
        selectedTheme: BoardTheme,
        hostedWebBaseUrl: String
    ): Result<UserProfileDoc> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Oturum açılmadı."))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(
                    UserProfileDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfileDoc(userId = uid, displayName = displayName)
                Result.success(existing)
            } else {
                val safeName = displayName.trim().take(24).ifBlank { "Oyuncu" }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "selectedTheme" to selectedTheme.name,
                    "hostedWebBaseUrl" to hostedWebBaseUrl.trim().take(300),
                    "wins" to 0L,
                    "gamesPlayed" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(
                    UserProfileDoc(
                        id = uid,
                        userId = uid,
                        displayName = safeName,
                        selectedTheme = selectedTheme.name,
                        hostedWebBaseUrl = hostedWebBaseUrl.trim().take(300)
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        displayName: String? = null,
        selectedTheme: BoardTheme? = null,
        hostedWebBaseUrl: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Oturum açılmadı."))
        val path = "users/$uid"
        return try {
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            displayName?.let { updates["displayName"] = it.trim().take(24).ifBlank { "Oyuncu" } }
            selectedTheme?.let { updates["selectedTheme"] = it.name }
            hostedWebBaseUrl?.let { updates["hostedWebBaseUrl"] = it.trim().trimEnd('/').take(300) }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createRoom(
        roomCode: String,
        hostName: String,
        timeControl: TimeControl,
        theme: BoardTheme
    ): Result<String> {
        val cleanCode = roomCode.uppercase().filter { it.isLetterOrDigit() }.take(10)
        val path = "rooms/$cleanCode"
        return try {
            val uid = requireUserId()
            require(cleanCode.length >= 4) { "Oda kodu en az 4 karakter olmalı." }
            val safeName = hostName.trim().take(24).ifBlank { "Oyuncu 1" }
            val initialTime = timeControl.millis
            val payload = mapOf(
                "roomCode" to cleanCode,
                "status" to RoomStatus.WAITING.name,
                "timeControlSeconds" to timeControl.seconds.toLong(),
                "theme" to theme.name,
                "hostId" to uid,
                "hostName" to safeName,
                "hostReady" to false,
                "guestId" to "",
                "guestName" to "",
                "guestReady" to false,
                "p1Row" to 8L,
                "p1Col" to 4L,
                "p1WallsLeft" to 10L,
                "p1TimeLeftMs" to initialTime,
                "p2Row" to 0L,
                "p2Col" to 4L,
                "p2WallsLeft" to 10L,
                "p2TimeLeftMs" to initialTime,
                "walls" to emptyList<String>(),
                "currentTurn" to 1L,
                "startingTurn" to 1L,
                "turnStartedAtMs" to 0L,
                "lastMoveType" to "NONE",
                "lastMoveDetail" to "",
                "moveCount" to 0L,
                "winner" to 0L,
                "winReason" to "",
                "rematchHostRequested" to false,
                "rematchGuestRequested" to false,
                "spectatorCount" to 0L,
                "lastReactionEmoji" to "",
                "lastReactionSender" to "",
                "lastReactionId" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(cleanCode).set(payload).await()
            Result.success(cleanCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinOrSpectateRoom(roomCode: String, playerName: String): Result<GameRoomDoc> {
        val cleanCode = roomCode.trim().uppercase().filter { it.isLetterOrDigit() }
        val path = "rooms/$cleanCode"
        return try {
            val uid = requireUserId()
            require(cleanCode.length in 4..12) { "Geçersiz oda kodu." }
            val docRef = db.collection("rooms").document(cleanCode)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("Bu koda sahip bir oda bulunamadı."))
            }
            val room = snap.toObject(
                GameRoomDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Oda verisi okunamadı."))

            val safeName = playerName.trim().take(24).ifBlank { "Oyuncu 2" }
            if (room.status == RoomStatus.WAITING.name && room.guestId.isBlank() && room.hostId != uid) {
                docRef.update(
                    mapOf(
                        "guestId" to uid,
                        "guestName" to safeName,
                        "guestReady" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(room.copy(guestId = uid, guestName = safeName, guestReady = false))
            } else if (room.hostId != uid && room.guestId != uid) {
                // Join as Live Spectator
                docRef.update(
                    mapOf(
                        "spectatorCount" to (room.spectatorCount + 1L).coerceAtMost(500L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(room.copy(spectatorCount = room.spectatorCount + 1L))
            } else {
                Result.success(room)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeRoom(roomCode: String): Flow<GameRoomDoc?> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomCode"
        emitAll(
            db.collection("rooms").document(roomCode)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        GameRoomDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun toggleReady(room: GameState): Result<Unit> {
        val path = "rooms/${room.roomCode}"
        return try {
            val uid = requireUserId()
            val isHost = uid == room.hostId
            val isGuest = room.guestId.isNotBlank() && uid == room.guestId
            if (!isHost && !isGuest) return Result.success(Unit)

            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val nowMs = System.currentTimeMillis()
            if (isHost) {
                val nextReady = !room.hostReady
                updates["hostReady"] = nextReady
                if (nextReady && room.guestReady && room.guestId.isNotBlank()) {
                    updates["status"] = RoomStatus.PLAYING.name
                    updates["turnStartedAtMs"] = nowMs
                }
            } else {
                val nextReady = !room.guestReady
                updates["guestReady"] = nextReady
                if (nextReady && room.hostReady) {
                    updates["status"] = RoomStatus.PLAYING.name
                    updates["turnStartedAtMs"] = nowMs
                }
            }
            db.collection("rooms").document(room.roomCode).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun pushGameplayState(nextState: GameState): Result<Unit> {
        val path = "rooms/${nextState.roomCode}"
        return try {
            requireUserId()
            val updates = mapOf(
                "p1Row" to nextState.p1Pos.row.toLong(),
                "p1Col" to nextState.p1Pos.col.toLong(),
                "p1WallsLeft" to nextState.p1WallsLeft.toLong(),
                "p1TimeLeftMs" to nextState.p1TimeLeftMs,
                "p2Row" to nextState.p2Pos.row.toLong(),
                "p2Col" to nextState.p2Pos.col.toLong(),
                "p2WallsLeft" to nextState.p2WallsLeft.toLong(),
                "p2TimeLeftMs" to nextState.p2TimeLeftMs,
                "walls" to nextState.walls.map { it.encode() },
                "currentTurn" to nextState.currentTurn.toLong(),
                "turnStartedAtMs" to nextState.turnStartedAtMs,
                "lastMoveType" to nextState.lastMoveType.name,
                "lastMoveDetail" to nextState.lastMoveDetail.take(40),
                "moveCount" to nextState.moveCount.toLong(),
                "status" to nextState.status.name,
                "winner" to nextState.winner.toLong(),
                "winReason" to if (nextState.winReason == WinReason.NONE) "" else nextState.winReason.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(nextState.roomCode).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomTheme(roomCode: String, theme: BoardTheme): Result<Unit> {
        val path = "rooms/$roomCode"
        return try {
            requireUserId()
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "theme" to theme.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendReaction(room: GameState, emoji: String, senderName: String): Result<Unit> {
        val path = "rooms/${room.roomCode}"
        return try {
            requireUserId()
            val nextId = (room.lastReaction?.id ?: 0L) + 1L
            db.collection("rooms").document(room.roomCode).update(
                mapOf(
                    "lastReactionEmoji" to emoji.take(16),
                    "lastReactionSender" to senderName.trim().take(24).ifBlank { "İzleyici" },
                    "lastReactionId" to nextId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun requestOrAcceptRematch(room: GameState): Result<Unit> {
        val path = "rooms/${room.roomCode}"
        return try {
            val uid = requireUserId()
            val isHost = uid == room.hostId
            val isGuest = room.guestId.isNotBlank() && uid == room.guestId
            if (!isHost && !isGuest) return Result.success(Unit)

            val opponentRequested = if (isHost) room.rematchGuestRequested else room.rematchHostRequested
            if (opponentRequested) {
                val nextStarter = if (room.startingTurn == 1) 2L else 1L
                val initialTime = room.timeControl.millis
                db.collection("rooms").document(room.roomCode).update(
                    mapOf(
                        "status" to RoomStatus.PLAYING.name,
                        "p1Row" to 8L,
                        "p1Col" to 4L,
                        "p1WallsLeft" to 10L,
                        "p1TimeLeftMs" to initialTime,
                        "p2Row" to 0L,
                        "p2Col" to 4L,
                        "p2WallsLeft" to 10L,
                        "p2TimeLeftMs" to initialTime,
                        "walls" to emptyList<String>(),
                        "currentTurn" to nextStarter,
                        "startingTurn" to nextStarter,
                        "turnStartedAtMs" to System.currentTimeMillis(),
                        "lastMoveType" to "NONE",
                        "lastMoveDetail" to "",
                        "moveCount" to 0L,
                        "winner" to 0L,
                        "winReason" to "",
                        "rematchHostRequested" to false,
                        "rematchGuestRequested" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val key = if (isHost) "rematchHostRequested" else "rematchGuestRequested"
                db.collection("rooms").document(room.roomCode).update(
                    mapOf(
                        key to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun decrementSpectator(roomCode: String, currentCount: Int): Result<Unit> {
        val path = "rooms/$roomCode"
        return try {
            requireUserId()
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "spectatorCount" to (currentCount - 1).coerceAtLeast(0).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMyHostedRooms(): Flow<List<GameRoomDoc>> = flow {
        val uid = requireUserId()
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereEqualTo("hostId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        GameRoomDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }
}
