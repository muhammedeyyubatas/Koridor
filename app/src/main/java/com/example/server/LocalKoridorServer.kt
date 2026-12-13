package com.example.server

import android.util.Log
import com.example.engine.BoardTheme
import com.example.engine.ConnectionMode
import com.example.engine.EmojiReaction
import com.example.engine.GameState
import com.example.engine.KoridorEngine
import com.example.engine.PlayerRole
import com.example.engine.Position
import com.example.engine.RoomStatus
import com.example.engine.TimeControl
import com.example.engine.Wall
import com.example.engine.WallOrientation
import com.example.engine.WallValidationResult
import com.example.engine.WinReason
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Pure-Kotlin lightweight embedded HTTP + SSE (Server-Sent Events) server for
 * zero-install, zero-login browser multiplayer over local Wi-Fi or mobile Hotspot.
 */
class LocalKoridorServer {

    private val lock = Any()
    private var serverSocket: ServerSocket? = null
    private var scope: CoroutineScope? = null
    private var acceptJob: Job? = null

    private val sseClients = CopyOnWriteArrayList<SseClient>()
    private val spectatorHeartbeats = ConcurrentHashMap<String, Long>()
    private var guestClientId: String = ""
    private var reactionCounter: Long = 0L

    private val _roomState = MutableStateFlow<GameState?>(null)
    val roomState: StateFlow<GameState?> = _roomState.asStateFlow()

    var activePort: Int = 8080
        private set

    private data class SseClient(
        val clientId: String,
        val socket: Socket,
        val out: OutputStream
    )

    fun startRoom(
        roomCode: String,
        hostName: String,
        timeControl: TimeControl,
        theme: BoardTheme
    ): Result<GameState> {
        stop()
        return try {
            val socket = try {
                ServerSocket(8080)
            } catch (_: Exception) {
                ServerSocket(0)
            }
            serverSocket = socket
            activePort = socket.localPort
            guestClientId = ""
            spectatorHeartbeats.clear()
            reactionCounter = 0L

            val (ip, _) = detectLocalIpAddressWithStatus()
            val url = "http://$ip:$activePort/game/$roomCode"

            val initial = GameState(
                roomCode = roomCode,
                connectionMode = ConnectionMode.LOCAL_WIFI,
                localRole = PlayerRole.HOST,
                status = RoomStatus.WAITING,
                timeControl = timeControl,
                theme = theme,
                hostId = "local_host",
                hostName = hostName.trim().take(24).ifBlank { "Oyuncu 1" },
                hostReady = false,
                guestId = "",
                guestName = "",
                guestReady = false,
                p1TimeLeftMs = timeControl.millis,
                p2TimeLeftMs = timeControl.millis,
                shareUrl = url
            )
            _roomState.value = initial

            val serverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            scope = serverScope
            acceptJob = serverScope.launch {
                while (isActive && !socket.isClosed) {
                    try {
                        val client = socket.accept()
                        launch { handleConnection(client) }
                    } catch (e: Exception) {
                        if (isActive) Log.w("LocalKoridorServer", "Accept loop error: ${e.message}")
                    }
                }
            }
            Result.success(initial)
        } catch (e: Exception) {
            Log.e("LocalKoridorServer", "Failed to start server", e)
            Result.failure(e)
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        sseClients.forEach { runCatching { it.socket.close() } }
        sseClients.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
        scope?.cancel()
        scope = null
        _roomState.value = null
    }

    // --- Host Actions (from Android UI) ---

    fun hostToggleReady() {
        synchronized(lock) {
            val st = _roomState.value ?: return
            if (st.status != RoomStatus.WAITING) return
            val nextReady = !st.hostReady
            val startNow = nextReady && st.guestReady && st.guestName.isNotBlank()
            val updated = st.copy(
                hostReady = nextReady,
                status = if (startNow) RoomStatus.PLAYING else RoomStatus.WAITING,
                turnStartedAtMs = if (startNow) System.currentTimeMillis() else st.turnStartedAtMs
            )
            updateAndBroadcast(updated)
        }
    }

    fun hostMovePawn(target: Position): Boolean {
        synchronized(lock) {
            val st = _roomState.value ?: return false
            val next = KoridorEngine.applyPawnMove(st, player = 1, target = target, nowMs = System.currentTimeMillis())
                ?: return false
            updateAndBroadcast(next)
            return true
        }
    }

    fun hostPlaceWall(wall: Wall): WallValidationResult {
        synchronized(lock) {
            val st = _roomState.value ?: return WallValidationResult.OUT_OF_BOUNDS
            val (next, res) = KoridorEngine.applyWallPlacement(st, player = 1, wall = wall, nowMs = System.currentTimeMillis())
            if (next != null) updateAndBroadcast(next)
            return res
        }
    }

    fun hostSetTheme(theme: BoardTheme) {
        synchronized(lock) {
            val st = _roomState.value ?: return
            updateAndBroadcast(st.copy(theme = theme))
        }
    }

    fun refreshLocalShareUrl(): Pair<String, Boolean> {
        synchronized(lock) {
            val st = _roomState.value ?: return "" to false
            val (ip, detected) = detectLocalIpAddressWithStatus()
            val url = "http://$ip:$activePort/game/${st.roomCode}"
            if (st.shareUrl != url) {
                _roomState.value = st.copy(shareUrl = url)
            }
            return url to detected
        }
    }

    fun hostSendReaction(emoji: String, senderName: String) {
        synchronized(lock) {
            val st = _roomState.value ?: return
            reactionCounter++
            updateAndBroadcast(st.copy(lastReaction = EmojiReaction(reactionCounter, emoji, senderName)))
        }
    }

    fun hostRequestRematch() {
        synchronized(lock) {
            val st = _roomState.value ?: return
            if (st.status != RoomStatus.FINISHED) return
            val next = if (st.rematchGuestRequested) {
                KoridorEngine.resetForRematch(st, System.currentTimeMillis())
            } else {
                st.copy(rematchHostRequested = true)
            }
            updateAndBroadcast(next)
        }
    }

    fun hostResign() {
        synchronized(lock) {
            val st = _roomState.value ?: return
            if (st.status != RoomStatus.PLAYING) return
            updateAndBroadcast(st.copy(status = RoomStatus.FINISHED, winner = 2, winReason = WinReason.RESIGN))
        }
    }

    fun handleTimeout(loserPlayer: Int) {
        synchronized(lock) {
            val st = _roomState.value ?: return
            if (st.status != RoomStatus.PLAYING) return
            val winner = if (loserPlayer == 1) 2 else 1
            val updated = st.copy(
                p1TimeLeftMs = if (loserPlayer == 1) 0L else st.p1TimeLeftMs,
                p2TimeLeftMs = if (loserPlayer == 2) 0L else st.p2TimeLeftMs,
                status = RoomStatus.FINISHED,
                winner = winner,
                winReason = WinReason.TIMEOUT
            )
            updateAndBroadcast(updated)
        }
    }

    // --- HTTP & SSE Request Handler ---

    private fun handleConnection(socket: Socket) {
        try {
            socket.soTimeout = 15_000
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
            val requestLine = reader.readLine() ?: run { socket.close(); return }
            val parts = requestLine.split(" ")
            if (parts.size < 2) { socket.close(); return }
            val method = parts[0]
            val fullPath = parts[1]
            val path = fullPath.substringBefore("?")
            val query = parseQuery(fullPath.substringAfter("?", ""))

            var contentLength = 0
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                if (line.startsWith("Content-Length:", ignoreCase = true)) {
                    contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
                }
            }

            var bodyStr = ""
            if (contentLength > 0 && contentLength < 65_536) {
                val buf = CharArray(contentLength)
                var readTotal = 0
                while (readTotal < contentLength) {
                    val n = reader.read(buf, readTotal, contentLength - readTotal)
                    if (n == -1) break
                    readTotal += n
                }
                bodyStr = String(buf, 0, readTotal)
            }

            val out = socket.getOutputStream()

            if (method == "OPTIONS") {
                sendResponse(out, 204, "text/plain", "")
                socket.close()
                return
            }

            if (method == "GET" && (path == "/" || path.startsWith("/game/"))) {
                val code = _roomState.value?.roomCode ?: path.removePrefix("/game/").ifBlank { "KORIDOR" }
                val html = WebClientHtmlBuilder.buildHtml(code)
                sendResponse(out, 200, "text/html; charset=utf-8", html)
                socket.close()
                return
            }

            if (method == "GET" && path == "/api/events") {
                socket.soTimeout = 0
                val clientId = query["clientId"].orEmpty()
                val headers = buildString {
                    append("HTTP/1.1 200 OK\r\n")
                    append("Content-Type: text/event-stream; charset=utf-8\r\n")
                    append("Cache-Control: no-cache\r\n")
                    append("Connection: keep-alive\r\n")
                    append("Access-Control-Allow-Origin: *\r\n\r\n")
                }
                out.write(headers.toByteArray(StandardCharsets.UTF_8))
                val sse = SseClient(clientId, socket, out)
                sseClients.add(sse)
                _roomState.value?.let { st ->
                    val payload = "data: ${stateToJson(st)}\n\n"
                    runCatching {
                        out.write(payload.toByteArray(StandardCharsets.UTF_8))
                        out.flush()
                    }
                }
                // Keep socket alive until closed by client
                try {
                    while (!socket.isClosed && reader.read() != -1) {
                        // wait for EOF
                    }
                } catch (_: Exception) {
                } finally {
                    sseClients.remove(sse)
                    runCatching { socket.close() }
                }
                return
            }

            if (method == "GET" && path == "/api/state") {
                val clientId = query["clientId"].orEmpty()
                val resp = synchronized(lock) {
                    refreshSpectatorsLocked(clientId)
                    val st = _roomState.value
                    if (st == null) {
                        JSONObject().put("error", "Oda kapalı.").toString()
                    } else {
                        val role = when {
                            clientId.isNotBlank() && clientId == guestClientId -> "GUEST"
                            spectatorHeartbeats.containsKey(clientId) -> "SPECTATOR"
                            else -> "NONE"
                        }
                        JSONObject()
                            .put("role", role)
                            .put("state", stateToJson(st))
                            .toString()
                    }
                }
                sendResponse(out, 200, "application/json; charset=utf-8", resp)
                socket.close()
                return
            }

            if (method == "POST" && path == "/api/join") {
                val req = runCatching { JSONObject(bodyStr) }.getOrNull() ?: JSONObject()
                val cid = req.optString("clientId", "")
                val name = req.optString("name", "").trim().take(24)
                val resp = synchronized(lock) {
                    val st = _roomState.value
                    if (st == null) {
                        JSONObject().put("error", "Oda bulunamadı.").toString()
                    } else if (name.isBlank()) {
                        JSONObject().put("error", "Lütfen adını yaz.").toString()
                    } else if (st.status == RoomStatus.WAITING && (guestClientId.isBlank() || guestClientId == cid)) {
                        guestClientId = cid
                        spectatorHeartbeats.remove(cid)
                        val updated = st.copy(guestId = cid, guestName = name, guestReady = false)
                        updateAndBroadcast(updated)
                        JSONObject().put("role", "GUEST").put("state", stateToJson(updated)).toString()
                    } else if (cid == guestClientId) {
                        JSONObject().put("role", "GUEST").put("state", stateToJson(st)).toString()
                    } else {
                        // Live Spectator
                        spectatorHeartbeats[cid] = System.currentTimeMillis()
                        val updated = st.copy(spectatorCount = activeSpectatorCountLocked())
                        updateAndBroadcast(updated)
                        JSONObject().put("role", "SPECTATOR").put("state", stateToJson(updated)).toString()
                    }
                }
                sendResponse(out, 200, "application/json; charset=utf-8", resp)
                socket.close()
                return
            }

            if (method == "POST" && path == "/api/ready") {
                val req = runCatching { JSONObject(bodyStr) }.getOrNull() ?: JSONObject()
                val cid = req.optString("clientId", "")
                val resp = synchronized(lock) {
                    val st = _roomState.value
                    if (st == null || cid != guestClientId || st.status != RoomStatus.WAITING) {
                        JSONObject().put("error", "Hazır durumu güncellenemedi.").toString()
                    } else {
                        val nextReady = !st.guestReady
                        val startNow = nextReady && st.hostReady
                        val updated = st.copy(
                            guestReady = nextReady,
                            status = if (startNow) RoomStatus.PLAYING else RoomStatus.WAITING,
                            turnStartedAtMs = if (startNow) System.currentTimeMillis() else st.turnStartedAtMs
                        )
                        updateAndBroadcast(updated)
                        JSONObject().put("state", stateToJson(updated)).toString()
                    }
                }
                sendResponse(out, 200, "application/json; charset=utf-8", resp)
                socket.close()
                return
            }

            if (method == "POST" && path == "/api/move") {
                val req = runCatching { JSONObject(bodyStr) }.getOrNull() ?: JSONObject()
                val cid = req.optString("clientId", "")
                val type = req.optString("type", "")
                val row = req.optInt("row", -1)
                val col = req.optInt("col", -1)
                val orient = WallOrientation.fromRaw(req.optString("orientation", "H"))

                val resp = synchronized(lock) {
                    val st = _roomState.value
                    if (st == null || cid != guestClientId) {
                        JSONObject().put("error", "Hamle yetkin yok.").toString()
                    } else if (st.status != RoomStatus.PLAYING || st.currentTurn != 2) {
                        JSONObject().put("error", "Şu an senin sıran değil.").toString()
                    } else if (type == "PAWN") {
                        val next = KoridorEngine.applyPawnMove(st, player = 2, target = Position(row, col), nowMs = System.currentTimeMillis())
                        if (next == null) {
                            JSONObject().put("error", "Geçersiz piyon hamlesi.").toString()
                        } else {
                            updateAndBroadcast(next)
                            JSONObject().put("state", stateToJson(next)).toString()
                        }
                    } else if (type == "WALL") {
                        val (next, res) = KoridorEngine.applyWallPlacement(st, player = 2, wall = Wall(row, col, orient), nowMs = System.currentTimeMillis())
                        if (next == null) {
                            JSONObject().put("error", res.errorTr ?: "Geçersiz engel.").toString()
                        } else {
                            updateAndBroadcast(next)
                            JSONObject().put("state", stateToJson(next)).toString()
                        }
                    } else {
                        JSONObject().put("error", "Bilinmeyen hamle türü.").toString()
                    }
                }
                sendResponse(out, 200, "application/json; charset=utf-8", resp)
                socket.close()
                return
            }

            if (method == "POST" && path == "/api/react") {
                val req = runCatching { JSONObject(bodyStr) }.getOrNull() ?: JSONObject()
                val emoji = req.optString("emoji", "👏").take(16)
                val sender = req.optString("sender", "İzleyici").trim().take(24).ifBlank { "İzleyici" }
                val resp = synchronized(lock) {
                    val st = _roomState.value
                    if (st != null) {
                        reactionCounter++
                        val updated = st.copy(lastReaction = EmojiReaction(reactionCounter, emoji, sender))
                        updateAndBroadcast(updated)
                        JSONObject().put("ok", true).put("state", stateToJson(updated)).toString()
                    } else {
                        JSONObject().put("error", "Oda yok.").toString()
                    }
                }
                sendResponse(out, 200, "application/json; charset=utf-8", resp)
                socket.close()
                return
            }

            if (method == "POST" && path == "/api/rematch") {
                val req = runCatching { JSONObject(bodyStr) }.getOrNull() ?: JSONObject()
                val cid = req.optString("clientId", "")
                val resp = synchronized(lock) {
                    val st = _roomState.value
                    if (st == null || cid != guestClientId || st.status != RoomStatus.FINISHED) {
                        JSONObject().put("error", "Rövanş başlatılamadı.").toString()
                    } else {
                        val next = if (st.rematchHostRequested) {
                            KoridorEngine.resetForRematch(st, System.currentTimeMillis())
                        } else {
                            st.copy(rematchGuestRequested = true)
                        }
                        updateAndBroadcast(next)
                        JSONObject().put("state", stateToJson(next)).toString()
                    }
                }
                sendResponse(out, 200, "application/json; charset=utf-8", resp)
                socket.close()
                return
            }

            if (method == "POST" && path == "/api/resign") {
                val req = runCatching { JSONObject(bodyStr) }.getOrNull() ?: JSONObject()
                val cid = req.optString("clientId", "")
                val resp = synchronized(lock) {
                    val st = _roomState.value
                    if (st == null || cid != guestClientId || st.status != RoomStatus.PLAYING) {
                        JSONObject().put("error", "İşlem yapılamadı.").toString()
                    } else {
                        val updated = st.copy(status = RoomStatus.FINISHED, winner = 1, winReason = WinReason.RESIGN)
                        updateAndBroadcast(updated)
                        JSONObject().put("state", stateToJson(updated)).toString()
                    }
                }
                sendResponse(out, 200, "application/json; charset=utf-8", resp)
                socket.close()
                return
            }

            sendResponse(out, 404, "text/plain; charset=utf-8", "Not Found")
            socket.close()
        } catch (_: Exception) {
            runCatching { socket.close() }
        }
    }

    private fun refreshSpectatorsLocked(clientId: String) {
        val now = System.currentTimeMillis()
        if (clientId.isNotBlank() && spectatorHeartbeats.containsKey(clientId)) {
            spectatorHeartbeats[clientId] = now
        }
        val staleThreshold = now - 12_000L
        val removed = spectatorHeartbeats.entries.removeIf { it.value < staleThreshold }
        val st = _roomState.value ?: return
        val count = activeSpectatorCountLocked()
        if (removed || st.spectatorCount != count) {
            _roomState.value = st.copy(spectatorCount = count)
        }
    }

    private fun activeSpectatorCountLocked(): Int = spectatorHeartbeats.size

    private fun updateAndBroadcast(next: GameState) {
        _roomState.value = next
        val payload = "data: ${stateToJson(next)}\n\n".toByteArray(StandardCharsets.UTF_8)
        val dead = mutableListOf<SseClient>()
        for (client in sseClients) {
            try {
                client.out.write(payload)
                client.out.flush()
            } catch (_: Exception) {
                dead.add(client)
            }
        }
        dead.forEach {
            sseClients.remove(it)
            runCatching { it.socket.close() }
        }
    }

    private fun sendResponse(out: OutputStream, code: Int, contentType: String, body: String) {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        val statusText = when (code) {
            200 -> "OK"
            204 -> "No Content"
            else -> "Not Found"
        }
        val header = buildString {
            append("HTTP/1.1 $code $statusText\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
            append("Access-Control-Allow-Headers: Content-Type\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(header.toByteArray(StandardCharsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    private fun parseQuery(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        return query.split("&").mapNotNull { pair ->
            val idx = pair.indexOf("=")
            if (idx <= 0) null
            else pair.substring(0, idx) to java.net.URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
        }.toMap()
    }

    private fun stateToJson(st: GameState): JSONObject = JSONObject().apply {
        put("roomCode", st.roomCode)
        put("status", st.status.name)
        put("timeControlSeconds", st.timeControl.seconds)
        put("theme", st.theme.name)
        put("hostName", st.hostName)
        put("hostReady", st.hostReady)
        put("guestName", st.guestName)
        put("guestReady", st.guestReady)
        put("p1Row", st.p1Pos.row)
        put("p1Col", st.p1Pos.col)
        put("p1WallsLeft", st.p1WallsLeft)
        put("p1TimeLeftMs", st.p1TimeLeftMs)
        put("p2Row", st.p2Pos.row)
        put("p2Col", st.p2Pos.col)
        put("p2WallsLeft", st.p2WallsLeft)
        put("p2TimeLeftMs", st.p2TimeLeftMs)
        put("walls", JSONArray(st.walls.map { it.encode() }))
        put("currentTurn", st.currentTurn)
        put("startingTurn", st.startingTurn)
        put("turnStartedAtMs", st.turnStartedAtMs)
        put("lastMoveType", st.lastMoveType.name)
        put("lastMoveDetail", st.lastMoveDetail)
        put("moveCount", st.moveCount)
        put("winner", st.winner)
        put("winReason", if (st.winReason == WinReason.NONE) "" else st.winReason.name)
        put("rematchHostRequested", st.rematchHostRequested)
        put("rematchGuestRequested", st.rematchGuestRequested)
        put("spectatorCount", st.spectatorCount)
        put("lastReactionEmoji", st.lastReaction?.emoji.orEmpty())
        put("lastReactionSender", st.lastReaction?.sender.orEmpty())
        put("lastReactionId", st.lastReaction?.id ?: 0L)
        put("serverNowMs", System.currentTimeMillis())
    }

    companion object {
        fun detectLocalIpAddress(): String = detectLocalIpAddressWithStatus().first

        fun detectLocalIpAddressWithStatus(): Pair<String, Boolean> {
            return try {
                val interfaces = NetworkInterface.getNetworkInterfaces()
                var fallback: String? = null
                while (interfaces != null && interfaces.hasMoreElements()) {
                    val nif = interfaces.nextElement()
                    if (!nif.isUp || nif.isLoopback) continue
                    val name = nif.name.lowercase()
                    if (name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("dummy") || name.startsWith("tun")) {
                        continue
                    }
                    val addrs = nif.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            val host = addr.hostAddress ?: continue
                            if (host.startsWith("192.168.") || host.startsWith("10.") || host.startsWith("172.")) {
                                if (name.startsWith("wlan") || name.startsWith("ap") || name.startsWith("swlan") || name.startsWith("softap")) {
                                    return host to true
                                }
                                fallback = host
                            }
                        }
                    }
                }
                if (fallback != null) fallback to true else "192.168.43.1" to false
            } catch (_: Exception) {
                "192.168.43.1" to false
            }
        }
    }
}
