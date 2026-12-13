package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FirestoreRepository
import com.example.data.LocalUserPrefs
import com.example.data.UserPreferencesRepository
import com.example.engine.BoardTheme
import com.example.engine.BotAction
import com.example.engine.BotDifficulty
import com.example.engine.ConnectionMode
import com.example.engine.EmojiReaction
import com.example.engine.GameState
import com.example.engine.KoridorAiBot
import com.example.engine.KoridorEngine
import com.example.engine.PlayerRole
import com.example.engine.Position
import com.example.engine.RoomStatus
import com.example.engine.TimeControl
import com.example.engine.Wall
import com.example.engine.WallOrientation
import com.example.engine.WallValidationResult
import com.example.engine.WinReason
import com.example.server.LocalKoridorServer
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

enum class KoridorScreen {
    HOME,
    ONLINE_SETUP,
    LOBBY,
    GAME,
    SETTINGS
}

enum class BoardInputMode {
    PAWN,
    WALL_H,
    WALL_V
}

data class KoridorUiState(
    val currentScreen: KoridorScreen = KoridorScreen.HOME,
    val prefs: LocalUserPrefs = LocalUserPrefs(),
    val signedInUid: String? = null,
    val signedInEmail: String? = null,
    val selectedOnlineMode: ConnectionMode = ConnectionMode.LOCAL_WIFI,
    val selectedTimeControl: TimeControl = TimeControl.TWO_MIN,
    val selectedBotDifficulty: BotDifficulty = BotDifficulty.MEDIUM,
    val gameState: GameState = GameState(),
    val displayP1TimeMs: Long = 120_000L,
    val displayP2TimeMs: Long = 120_000L,
    val inputMode: BoardInputMode = BoardInputMode.PAWN,
    val pendingWall: Wall? = null,
    val pendingWallValidation: WallValidationResult = WallValidationResult.VALID,
    val floatingReactions: List<EmojiReaction> = emptyList(),
    val isBusy: Boolean = false,
    val isBotThinking: Boolean = false,
    val pendingDeepLinkRoomCode: String? = null,
    val isLocalWifiIpDetected: Boolean = true,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

class KoridorViewModel(
    private val prefsRepo: UserPreferencesRepository,
    private val firestoreRepo: FirestoreRepository
) : ViewModel() {

    private val localServer = LocalKoridorServer()

    private val _uiState = MutableStateFlow(KoridorUiState())
    val uiState: StateFlow<KoridorUiState> = _uiState.asStateFlow()

    private var roomObserveJob: Job? = null
    private var localServerObserveJob: Job? = null
    private var clockJob: Job? = null
    private var botJob: Job? = null
    private var lastDisplayedReactionId: Long = 0L
    private var localReactionCounter: Long = 0L

    init {
        viewModelScope.launch {
            prefsRepo.prefsFlow.collect { prefs ->
                _uiState.update { it.copy(prefs = prefs) }
            }
        }
        startClockTicker()
    }

    fun onAuthStateChanged(uid: String?, email: String?) {
        val prevUid = _uiState.value.signedInUid
        _uiState.update { it.copy(signedInUid = uid, signedInEmail = email) }
        if (uid != null && uid.isNotBlank() && uid != prevUid) {
            viewModelScope.launch {
                val p = _uiState.value.prefs
                val res = firestoreRepo.ensureUserProfile(p.displayName, p.selectedTheme, p.hostedWebBaseUrl)
                res.onSuccess { doc ->
                    if (doc.displayName.isNotBlank() && p.displayName == "Oyuncu") {
                        prefsRepo.setDisplayName(doc.displayName)
                    }
                    if (doc.hostedWebBaseUrl.isNotBlank() && p.hostedWebBaseUrl.isBlank()) {
                        prefsRepo.setHostedWebBaseUrl(doc.hostedWebBaseUrl)
                    }
                }
            }
            val pendingCode = _uiState.value.pendingDeepLinkRoomCode
            if (!pendingCode.isNullOrBlank()) {
                _uiState.update { it.copy(pendingDeepLinkRoomCode = null) }
                joinCloudRoomByCode(pendingCode)
            }
        } else if (uid == null && _uiState.value.gameState.connectionMode == ConnectionMode.CLOUD_FIRESTORE) {
            leaveCurrentSession()
        }
    }

    fun handleIncomingInviteLink(rawRoomCode: String) {
        val clean = rawRoomCode.trim().uppercase().filter { it.isLetterOrDigit() }.take(10)
        if (clean.length < 4) return
        if (!_uiState.value.signedInUid.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    selectedOnlineMode = ConnectionMode.CLOUD_FIRESTORE,
                    pendingDeepLinkRoomCode = null
                )
            }
            joinCloudRoomByCode(clean)
        } else {
            _uiState.update {
                it.copy(
                    selectedOnlineMode = ConnectionMode.CLOUD_FIRESTORE,
                    currentScreen = KoridorScreen.ONLINE_SETUP,
                    pendingDeepLinkRoomCode = clean,
                    infoMessage = "Davet linki açıldı (Oda: $clean). Otomatik katılmak için Google ile giriş yap."
                )
            }
        }
    }

    // --- Navigation & Preferences ---

    fun navigateTo(screen: KoridorScreen) {
        _uiState.update { it.copy(currentScreen = screen, errorMessage = null) }
    }

    fun navigateBack() {
        when (_uiState.value.currentScreen) {
            KoridorScreen.ONLINE_SETUP, KoridorScreen.SETTINGS -> navigateTo(KoridorScreen.HOME)
            KoridorScreen.LOBBY, KoridorScreen.GAME -> leaveCurrentSession()
            KoridorScreen.HOME -> Unit
        }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            val clean = name.trim().take(24).ifBlank { "Oyuncu" }
            prefsRepo.setDisplayName(clean)
            if (!_uiState.value.signedInUid.isNullOrBlank()) {
                firestoreRepo.updateUserProfile(displayName = clean)
            }
            showInfo("Kullanıcı adın \"$clean\" olarak kaydedildi.")
        }
    }

    fun updateBoardTheme(theme: BoardTheme) {
        viewModelScope.launch {
            prefsRepo.setSelectedTheme(theme)
            val gs = _uiState.value.gameState
            if (_uiState.value.currentScreen == KoridorScreen.LOBBY || _uiState.value.currentScreen == KoridorScreen.GAME) {
                when (gs.connectionMode) {
                    ConnectionMode.OFFLINE_BOT -> {
                        _uiState.update { it.copy(gameState = it.gameState.copy(theme = theme)) }
                    }
                    ConnectionMode.LOCAL_WIFI -> {
                        localServer.hostSetTheme(theme)
                    }
                    ConnectionMode.CLOUD_FIRESTORE -> {
                        if (gs.localRole == PlayerRole.HOST || gs.localRole == PlayerRole.GUEST) {
                            firestoreRepo.updateRoomTheme(gs.roomCode, theme)
                        }
                    }
                }
            }
            if (!_uiState.value.signedInUid.isNullOrBlank()) {
                firestoreRepo.updateUserProfile(selectedTheme = theme)
            }
        }
    }

    fun updateHostedWebBaseUrl(url: String) {
        viewModelScope.launch {
            val clean = url.trim().trimEnd('/').take(300)
            prefsRepo.setHostedWebBaseUrl(clean)
            if (!_uiState.value.signedInUid.isNullOrBlank()) {
                firestoreRepo.updateUserProfile(hostedWebBaseUrl = clean)
            }
            if (clean.isBlank()) {
                showInfo("Varsayılan tarayıcı linki ($DEFAULT_CLOUD_WEB_BASE_URL) kullanılacak.")
            } else {
                showInfo("Bulut web adresi kaydedildi.")
            }
        }
    }

    fun setOnlineMode(mode: ConnectionMode) {
        _uiState.update { it.copy(selectedOnlineMode = mode, errorMessage = null) }
    }

    fun setTimeControl(tc: TimeControl) {
        _uiState.update { it.copy(selectedTimeControl = tc) }
    }

    fun setBotDifficulty(diff: BotDifficulty) {
        _uiState.update { it.copy(selectedBotDifficulty = diff) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun showInfo(msg: String) {
        _uiState.update { it.copy(infoMessage = msg) }
    }

    fun showError(msg: String) {
        _uiState.update { it.copy(errorMessage = msg) }
    }

    // --- Offline AI Bot Game ---

    fun startBotGame(difficulty: BotDifficulty, timeControl: TimeControl) {
        stopActiveNetworkJobs()
        val prefs = _uiState.value.prefs
        val now = System.currentTimeMillis()
        val botName = "Koridor Bot (${difficulty.labelTr})"
        val initial = GameState(
            roomCode = "BOT",
            connectionMode = ConnectionMode.OFFLINE_BOT,
            localRole = PlayerRole.HOST,
            status = RoomStatus.PLAYING,
            timeControl = timeControl,
            theme = prefs.selectedTheme,
            botDifficulty = difficulty,
            hostId = "local",
            hostName = prefs.displayName,
            hostReady = true,
            guestId = "bot",
            guestName = botName,
            guestReady = true,
            p1TimeLeftMs = timeControl.millis,
            p2TimeLeftMs = timeControl.millis,
            currentTurn = 1,
            startingTurn = 1,
            turnStartedAtMs = now
        )
        lastDisplayedReactionId = 0L
        _uiState.update {
            it.copy(
                currentScreen = KoridorScreen.GAME,
                selectedBotDifficulty = difficulty,
                selectedTimeControl = timeControl,
                gameState = initial,
                displayP1TimeMs = initial.p1TimeLeftMs,
                displayP2TimeMs = initial.p2TimeLeftMs,
                inputMode = BoardInputMode.PAWN,
                pendingWall = null,
                isBotThinking = false,
                floatingReactions = emptyList(),
                errorMessage = null
            )
        }
    }

    private fun triggerBotTurnIfNeeded() {
        val state = _uiState.value.gameState
        if (state.connectionMode != ConnectionMode.OFFLINE_BOT ||
            state.status != RoomStatus.PLAYING ||
            state.currentTurn != 2
        ) return

        botJob?.cancel()
        botJob = viewModelScope.launch {
            _uiState.update { it.copy(isBotThinking = true) }
            delay(520L)
            val current = _uiState.value.gameState
            if (current.status != RoomStatus.PLAYING || current.currentTurn != 2) {
                _uiState.update { it.copy(isBotThinking = false) }
                return@launch
            }
            val action = withContext(Dispatchers.Default) {
                KoridorAiBot.chooseMove(current, current.botDifficulty)
            }
            val now = System.currentTimeMillis()
            val next = when (action) {
                is BotAction.MovePawn -> KoridorEngine.applyPawnMove(current, 2, action.target, now)
                is BotAction.PlaceWall -> KoridorEngine.applyWallPlacement(current, 2, action.wall, now).first
            }
            _uiState.update {
                it.copy(
                    gameState = next ?: current,
                    displayP1TimeMs = (next ?: current).p1TimeLeftMs,
                    displayP2TimeMs = (next ?: current).p2TimeLeftMs,
                    isBotThinking = false
                )
            }
        }
    }

    // --- Hybrid Online Multiplayer: Create & Join ---

    fun createOnlineRoom() {
        val mode = _uiState.value.selectedOnlineMode
        val tc = _uiState.value.selectedTimeControl
        val prefs = _uiState.value.prefs
        val roomCode = generateRoomCode()

        if (mode == ConnectionMode.LOCAL_WIFI) {
            stopActiveNetworkJobs()
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            viewModelScope.launch {
                val res = withContext(Dispatchers.IO) {
                    localServer.startRoom(roomCode, prefs.displayName, tc, prefs.selectedTheme)
                }
                res.onSuccess { initial ->
                    val (_, detected) = LocalKoridorServer.detectLocalIpAddressWithStatus()
                    lastDisplayedReactionId = 0L
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            currentScreen = KoridorScreen.LOBBY,
                            gameState = initial,
                            displayP1TimeMs = initial.p1TimeLeftMs,
                            displayP2TimeMs = initial.p2TimeLeftMs,
                            inputMode = BoardInputMode.PAWN,
                            pendingWall = null,
                            floatingReactions = emptyList(),
                            isLocalWifiIpDetected = detected
                        )
                    }
                    observeLocalServer()
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(isBusy = false, errorMessage = "Yerel Wi-Fi sunucusu başlatılamadı: ${err.localizedMessage}")
                    }
                }
            }
        } else {
            // Cloud Firestore Mode
            val uid = _uiState.value.signedInUid
            if (uid.isNullOrBlank()) {
                showError("Bulut Online modu için önce Google ile giriş yapmalısın.")
                return
            }
            stopActiveNetworkJobs()
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            viewModelScope.launch {
                val res = firestoreRepo.createRoom(roomCode, prefs.displayName, tc, prefs.selectedTheme)
                res.onSuccess { createdCode ->
                    lastDisplayedReactionId = 0L
                    val directUrl = buildCloudShareUrl(createdCode)
                    val initialCloudState = GameState(
                        roomCode = createdCode,
                        connectionMode = ConnectionMode.CLOUD_FIRESTORE,
                        localRole = PlayerRole.HOST,
                        status = RoomStatus.WAITING,
                        timeControl = tc,
                        theme = prefs.selectedTheme,
                        hostId = uid,
                        hostName = prefs.displayName,
                        p1TimeLeftMs = tc.millis,
                        p2TimeLeftMs = tc.millis,
                        shareUrl = directUrl
                    )
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            currentScreen = KoridorScreen.LOBBY,
                            gameState = initialCloudState,
                            displayP1TimeMs = tc.millis,
                            displayP2TimeMs = tc.millis
                        )
                    }
                    observeCloudRoom(createdCode)
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "Bulut odası oluşturulamadı.")
                    }
                }
            }
        }
    }

    fun joinCloudRoomByCode(codeInput: String) {
        val clean = extractRoomCodeFromInvite(codeInput)
        if (clean.length < 4) {
            showError("Geçerli bir oda kodu bulunamadı. Örnek: K7M9XP")
            return
        }
        val uid = _uiState.value.signedInUid
        if (uid.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    selectedOnlineMode = ConnectionMode.CLOUD_FIRESTORE,
                    pendingDeepLinkRoomCode = clean,
                    infoMessage = "Oda kodu ($clean) hazır. Katılmak için önce Google ile giriş yap."
                )
            }
            return
        }
        stopActiveNetworkJobs()
        _uiState.update { it.copy(isBusy = true, errorMessage = null, pendingDeepLinkRoomCode = null) }
        viewModelScope.launch {
            val res = firestoreRepo.joinOrSpectateRoom(clean, _uiState.value.prefs.displayName)
            res.onSuccess { doc ->
                lastDisplayedReactionId = doc.lastReactionId
                val nextScreen = if (doc.status == RoomStatus.WAITING.name) KoridorScreen.LOBBY else KoridorScreen.GAME
                _uiState.update { it.copy(isBusy = false, currentScreen = nextScreen) }
                observeCloudRoom(clean)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "Odaya katılınamadı.")
                }
            }
        }
    }

    fun refreshLocalWifiLink() {
        val (url, detected) = localServer.refreshLocalShareUrl()
        _uiState.update { it.copy(isLocalWifiIpDetected = detected) }
        if (url.isNotBlank()) {
            if (detected) {
                showInfo("Wi-Fi linki güncellendi: $url")
            } else {
                showError("Wi-Fi veya Hotspot bağlantısı algılanamadı. Önce Wi-Fi'ye bağlan veya İnternet Paylaşımı aç.")
            }
        }
    }

    private fun observeLocalServer() {
        localServerObserveJob?.cancel()
        localServerObserveJob = viewModelScope.launch {
            localServer.roomState.collect { st ->
                if (st != null) applyRemoteState(st)
            }
        }
    }

    private fun observeCloudRoom(roomCode: String) {
        roomObserveJob?.cancel()
        roomObserveJob = viewModelScope.launch {
            firestoreRepo.observeRoom(roomCode)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val msg = firestoreError?.localizedMessage ?: error.localizedMessage ?: "Bağlantı hatası"
                    _uiState.update { it.copy(errorMessage = "Canlı bağlantı kesildi: $msg") }
                }
                .collect { doc ->
                    if (doc == null) {
                        _uiState.update {
                            it.copy(
                                currentScreen = KoridorScreen.HOME,
                                errorMessage = "Oda ev sahibi tarafından kapatıldı."
                            )
                        }
                        stopActiveNetworkJobs()
                    } else {
                        val uid = _uiState.value.signedInUid.orEmpty()
                        val shareUrl = buildCloudShareUrl(doc.roomCode.ifBlank { roomCode })
                        applyRemoteState(doc.toGameState(uid, shareUrl))
                    }
                }
        }
    }

    private fun applyRemoteState(st: GameState) {
        val nextScreen = when {
            _uiState.value.currentScreen == KoridorScreen.HOME -> KoridorScreen.HOME
            st.status == RoomStatus.WAITING -> KoridorScreen.LOBBY
            else -> KoridorScreen.GAME
        }
        val reaction = st.lastReaction
        if (reaction != null && reaction.id > lastDisplayedReactionId) {
            lastDisplayedReactionId = reaction.id
            enqueueFloatingReaction(reaction)
        }
        _uiState.update { cur ->
            val clearPending = cur.gameState.moveCount != st.moveCount || st.status != RoomStatus.PLAYING
            cur.copy(
                currentScreen = nextScreen,
                gameState = st,
                displayP1TimeMs = st.p1TimeLeftMs,
                displayP2TimeMs = st.p2TimeLeftMs,
                pendingWall = if (clearPending) null else cur.pendingWall,
                inputMode = if (clearPending && st.currentTurn != st.myPlayerNumber) BoardInputMode.PAWN else cur.inputMode
            )
        }
    }

    // --- Lobby & Gameplay Actions ---

    fun toggleReady() {
        val st = _uiState.value.gameState
        when (st.connectionMode) {
            ConnectionMode.LOCAL_WIFI -> localServer.hostToggleReady()
            ConnectionMode.CLOUD_FIRESTORE -> {
                viewModelScope.launch {
                    firestoreRepo.toggleReady(st).onFailure { err ->
                        showError(err.localizedMessage ?: "Hazır durumu güncellenemedi.")
                    }
                }
            }
            ConnectionMode.OFFLINE_BOT -> Unit
        }
    }

    fun setInputMode(mode: BoardInputMode) {
        _uiState.update {
            it.copy(
                inputMode = mode,
                pendingWall = null,
                pendingWallValidation = WallValidationResult.VALID,
                errorMessage = null
            )
        }
    }

    fun cancelPendingWall() {
        _uiState.update { it.copy(pendingWall = null, pendingWallValidation = WallValidationResult.VALID) }
    }

    fun onCellTapped(row: Int, col: Int) {
        val ui = _uiState.value
        val st = ui.gameState
        if (!st.isMyTurn || ui.isBotThinking) return
        if (ui.inputMode != BoardInputMode.PAWN) return

        val target = Position(row, col)
        val valid = KoridorEngine.getValidPawnMoves(st, st.myPlayerNumber)
        if (target !in valid) return

        when (st.connectionMode) {
            ConnectionMode.OFFLINE_BOT -> {
                val next = KoridorEngine.applyPawnMove(st, 1, target, System.currentTimeMillis()) ?: return
                _uiState.update {
                    it.copy(
                        gameState = next,
                        displayP1TimeMs = next.p1TimeLeftMs,
                        displayP2TimeMs = next.p2TimeLeftMs,
                        errorMessage = null
                    )
                }
                triggerBotTurnIfNeeded()
            }
            ConnectionMode.LOCAL_WIFI -> {
                localServer.hostMovePawn(target)
            }
            ConnectionMode.CLOUD_FIRESTORE -> {
                val next = KoridorEngine.applyPawnMove(st, st.myPlayerNumber, target, System.currentTimeMillis()) ?: return
                _uiState.update { it.copy(gameState = next) }
                viewModelScope.launch {
                    firestoreRepo.pushGameplayState(next).onFailure { err ->
                        showError(err.localizedMessage ?: "Hamle gönderilemedi.")
                    }
                }
            }
        }
    }

    fun onWallIntersectionTapped(row: Int, col: Int) {
        val ui = _uiState.value
        val st = ui.gameState
        if (!st.isMyTurn || ui.isBotThinking) return
        val orient = when (ui.inputMode) {
            BoardInputMode.WALL_H -> WallOrientation.H
            BoardInputMode.WALL_V -> WallOrientation.V
            BoardInputMode.PAWN -> return
        }
        val wall = Wall(row.coerceIn(0, 7), col.coerceIn(0, 7), orient)

        // Second tap on same valid preview confirms placement immediately
        if (ui.pendingWall == wall && ui.pendingWallValidation == WallValidationResult.VALID) {
            confirmPendingWall()
            return
        }

        val validation = KoridorEngine.validateWallPlacement(st, st.myPlayerNumber, wall)
        _uiState.update {
            it.copy(
                pendingWall = wall,
                pendingWallValidation = validation,
                errorMessage = validation.errorTr
            )
        }
    }

    fun confirmPendingWall() {
        val ui = _uiState.value
        val st = ui.gameState
        val wall = ui.pendingWall ?: return
        if (!st.isMyTurn || ui.isBotThinking) return

        val check = KoridorEngine.validateWallPlacement(st, st.myPlayerNumber, wall)
        if (check != WallValidationResult.VALID) {
            showError(check.errorTr ?: "Geçersiz engel.")
            return
        }

        when (st.connectionMode) {
            ConnectionMode.OFFLINE_BOT -> {
                val (next, _) = KoridorEngine.applyWallPlacement(st, 1, wall, System.currentTimeMillis())
                if (next != null) {
                    _uiState.update {
                        it.copy(
                            gameState = next,
                            displayP1TimeMs = next.p1TimeLeftMs,
                            displayP2TimeMs = next.p2TimeLeftMs,
                            inputMode = BoardInputMode.PAWN,
                            pendingWall = null,
                            errorMessage = null
                        )
                    }
                    triggerBotTurnIfNeeded()
                }
            }
            ConnectionMode.LOCAL_WIFI -> {
                val res = localServer.hostPlaceWall(wall)
                if (res == WallValidationResult.VALID) {
                    _uiState.update { it.copy(inputMode = BoardInputMode.PAWN, pendingWall = null, errorMessage = null) }
                } else {
                    showError(res.errorTr ?: "Engel yerleştirilemedi.")
                }
            }
            ConnectionMode.CLOUD_FIRESTORE -> {
                val (next, _) = KoridorEngine.applyWallPlacement(st, st.myPlayerNumber, wall, System.currentTimeMillis())
                if (next != null) {
                    _uiState.update { it.copy(gameState = next, inputMode = BoardInputMode.PAWN, pendingWall = null, errorMessage = null) }
                    viewModelScope.launch {
                        firestoreRepo.pushGameplayState(next).onFailure { err ->
                            showError(err.localizedMessage ?: "Engel gönderilemedi.")
                        }
                    }
                }
            }
        }
    }

    fun sendQuickReaction(emoji: String) {
        val st = _uiState.value.gameState
        val sender = _uiState.value.prefs.displayName
        when (st.connectionMode) {
            ConnectionMode.OFFLINE_BOT -> {
                localReactionCounter++
                enqueueFloatingReaction(EmojiReaction(localReactionCounter, emoji, sender))
            }
            ConnectionMode.LOCAL_WIFI -> {
                localServer.hostSendReaction(emoji, sender)
            }
            ConnectionMode.CLOUD_FIRESTORE -> {
                viewModelScope.launch {
                    firestoreRepo.sendReaction(st, emoji, sender)
                }
            }
        }
    }

    fun requestRematch() {
        val st = _uiState.value.gameState
        if (st.status != RoomStatus.FINISHED) return
        when (st.connectionMode) {
            ConnectionMode.OFFLINE_BOT -> {
                val reset = KoridorEngine.resetForRematch(st, System.currentTimeMillis())
                _uiState.update {
                    it.copy(
                        gameState = reset,
                        displayP1TimeMs = reset.p1TimeLeftMs,
                        displayP2TimeMs = reset.p2TimeLeftMs,
                        inputMode = BoardInputMode.PAWN,
                        pendingWall = null
                    )
                }
                triggerBotTurnIfNeeded()
            }
            ConnectionMode.LOCAL_WIFI -> {
                localServer.hostRequestRematch()
            }
            ConnectionMode.CLOUD_FIRESTORE -> {
                viewModelScope.launch {
                    firestoreRepo.requestOrAcceptRematch(st).onFailure { err ->
                        showError(err.localizedMessage ?: "Rövanş isteği gönderilemedi.")
                    }
                }
            }
        }
    }

    fun resignMatch() {
        val st = _uiState.value.gameState
        if (st.status != RoomStatus.PLAYING || st.localRole == PlayerRole.SPECTATOR) return
        when (st.connectionMode) {
            ConnectionMode.OFFLINE_BOT -> {
                botJob?.cancel()
                _uiState.update {
                    it.copy(
                        gameState = st.copy(status = RoomStatus.FINISHED, winner = 2, winReason = WinReason.RESIGN),
                        isBotThinking = false
                    )
                }
            }
            ConnectionMode.LOCAL_WIFI -> localServer.hostResign()
            ConnectionMode.CLOUD_FIRESTORE -> {
                val winner = if (st.localRole == PlayerRole.HOST) 2 else 1
                val finished = st.copy(status = RoomStatus.FINISHED, winner = winner, winReason = WinReason.RESIGN)
                viewModelScope.launch {
                    firestoreRepo.pushGameplayState(finished)
                }
            }
        }
    }

    fun leaveCurrentSession() {
        val st = _uiState.value.gameState
        if (st.connectionMode == ConnectionMode.CLOUD_FIRESTORE &&
            st.localRole == PlayerRole.SPECTATOR &&
            st.roomCode.isNotBlank() &&
            !_uiState.value.signedInUid.isNullOrBlank()
        ) {
            viewModelScope.launch {
                firestoreRepo.decrementSpectator(st.roomCode, st.spectatorCount)
            }
        }
        stopActiveNetworkJobs()
        _uiState.update {
            it.copy(
                currentScreen = KoridorScreen.HOME,
                pendingWall = null,
                inputMode = BoardInputMode.PAWN,
                isBotThinking = false,
                floatingReactions = emptyList(),
                errorMessage = null
            )
        }
    }

    fun hasDirectShareUrl(): Boolean {
        val st = _uiState.value.gameState
        return when (st.connectionMode) {
            ConnectionMode.LOCAL_WIFI -> st.shareUrl.isNotBlank()
            ConnectionMode.CLOUD_FIRESTORE -> buildCloudShareUrl(st.roomCode).isNotBlank()
            ConnectionMode.OFFLINE_BOT -> false
        }
    }

    fun switchActiveRoomToLocalWifi(onReadyToShare: (String) -> Unit) {
        val cur = _uiState.value.gameState
        val roomCode = cur.roomCode.ifBlank { generateRoomCode() }
        val prefs = _uiState.value.prefs
        stopActiveNetworkJobs()
        _uiState.update { it.copy(isBusy = true, selectedOnlineMode = ConnectionMode.LOCAL_WIFI, errorMessage = null) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                localServer.startRoom(roomCode, prefs.displayName, cur.timeControl, cur.theme)
            }
            res.onSuccess { initial ->
                val (_, detected) = LocalKoridorServer.detectLocalIpAddressWithStatus()
                lastDisplayedReactionId = 0L
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        currentScreen = KoridorScreen.LOBBY,
                        gameState = initial,
                        displayP1TimeMs = initial.p1TimeLeftMs,
                        displayP2TimeMs = initial.p2TimeLeftMs,
                        isLocalWifiIpDetected = detected
                    )
                }
                observeLocalServer()
                onReadyToShare(buildWhatsAppInviteText())
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isBusy = false, errorMessage = "Yerel Wi-Fi sunucusu başlatılamadı: ${err.localizedMessage}")
                }
            }
        }
    }

    fun saveHostedUrlAndBuildInvite(rawUrl: String, onReadyToShare: (String) -> Unit) {
        val clean = normalizeWebUrl(rawUrl)
        if (clean.isBlank()) {
            showError("Lütfen geçerli bir https:// adresi gir.")
            return
        }
        viewModelScope.launch {
            prefsRepo.setHostedWebBaseUrl(clean)
            if (!_uiState.value.signedInUid.isNullOrBlank()) {
                firestoreRepo.updateUserProfile(hostedWebBaseUrl = clean)
            }
            val code = _uiState.value.gameState.roomCode
            val fullUrl = formatCloudRoomUrl(clean, code)
            _uiState.update { cur ->
                cur.copy(
                    prefs = cur.prefs.copy(hostedWebBaseUrl = clean),
                    gameState = cur.gameState.copy(shareUrl = fullUrl)
                )
            }
            onReadyToShare(buildWhatsAppInviteText())
        }
    }

    fun buildWhatsAppInviteText(): String {
        val st = _uiState.value.gameState
        val timeLabel = st.timeControl.labelTr
        return when (st.connectionMode) {
            ConnectionMode.LOCAL_WIFI -> buildString {
                append("♟️ Koridor maçına davetlisin!\n")
                append("Ev Sahibi: ${st.hostName} | Süre: $timeLabel\n")
                append("Hiçbir uygulama indirmeden tarayıcıdan hemen katıl (maç başladıysa canlı izle):\n")
                append(st.shareUrl)
            }
            ConnectionMode.CLOUD_FIRESTORE -> {
                val url = st.shareUrl.ifBlank { buildCloudShareUrl(st.roomCode) }
                buildString {
                    append("♟️ Koridor maçına davetlisin!\n")
                    append("Ev Sahibi: ${st.hostName} | Süre: $timeLabel\n")
                    append("🔑 Oda Kodu: ${st.roomCode}\n")
                    if (url.isNotBlank()) {
                        append("Tarayıcıdan hemen katıl veya canlı izle:\n")
                        append(url)
                    } else {
                        append("Koridor uygulamasını aç → Birlikte Oyna → Bulut Online → Oda Koduyla Katıl bölümüne ${st.roomCode} yaz (veya bu mesajı kopyalayıp Panodan Yapıştır'a dokun).")
                    }
                }
            }
            ConnectionMode.OFFLINE_BOT -> ""
        }
    }

    fun buildCloudShareUrl(roomCode: String): String {
        val cleanCode = roomCode.trim().uppercase()
        if (cleanCode.isBlank()) return ""
        val effectiveBase = normalizeWebUrl(_uiState.value.prefs.hostedWebBaseUrl)
            .ifBlank { DEFAULT_CLOUD_WEB_BASE_URL }
        return formatCloudRoomUrl(effectiveBase, cleanCode)
    }

    private fun formatCloudRoomUrl(baseUrl: String, roomCode: String): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        if (trimmed.isBlank() || roomCode.isBlank()) return ""
        return when {
            trimmed.contains("?") -> "$trimmed&room=$roomCode"
            trimmed.endsWith(".html", ignoreCase = true) -> "$trimmed?room=$roomCode"
            else -> "$trimmed/?room=$roomCode"
        }
    }

    private fun normalizeWebUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/').take(300)
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed
        else "https://$trimmed"
    }

    // --- Internals ---

    private fun enqueueFloatingReaction(reaction: EmojiReaction) {
        _uiState.update { it.copy(floatingReactions = (it.floatingReactions + reaction).takeLast(5)) }
        viewModelScope.launch {
            delay(2600L)
            _uiState.update { cur ->
                cur.copy(floatingReactions = cur.floatingReactions.filterNot { it.id == reaction.id })
            }
        }
    }

    private fun startClockTicker() {
        clockJob?.cancel()
        clockJob = viewModelScope.launch {
            while (isActive) {
                delay(250L)
                val ui = _uiState.value
                val st = ui.gameState
                if (st.status == RoomStatus.PLAYING &&
                    st.timeControl != TimeControl.UNLIMITED &&
                    st.turnStartedAtMs > 0L
                ) {
                    val now = System.currentTimeMillis()
                    val (p1Ms, p2Ms) = KoridorEngine.deductElapsedTime(st, st.currentTurn, now)
                    _uiState.update { it.copy(displayP1TimeMs = p1Ms, displayP2TimeMs = p2Ms) }

                    // Trigger timeout on active player's expiry
                    if (st.currentTurn == 1 && p1Ms <= 0L) {
                        triggerTimeout(loserPlayer = 1)
                    } else if (st.currentTurn == 2 && p2Ms <= 0L) {
                        triggerTimeout(loserPlayer = 2)
                    }
                }
            }
        }
    }

    private fun triggerTimeout(loserPlayer: Int) {
        val st = _uiState.value.gameState
        if (st.status != RoomStatus.PLAYING) return
        val winner = if (loserPlayer == 1) 2 else 1
        when (st.connectionMode) {
            ConnectionMode.OFFLINE_BOT -> {
                botJob?.cancel()
                _uiState.update {
                    it.copy(
                        gameState = st.copy(
                            p1TimeLeftMs = if (loserPlayer == 1) 0L else st.p1TimeLeftMs,
                            p2TimeLeftMs = if (loserPlayer == 2) 0L else st.p2TimeLeftMs,
                            status = RoomStatus.FINISHED,
                            winner = winner,
                            winReason = WinReason.TIMEOUT
                        ),
                        isBotThinking = false
                    )
                }
            }
            ConnectionMode.LOCAL_WIFI -> localServer.handleTimeout(loserPlayer)
            ConnectionMode.CLOUD_FIRESTORE -> {
                if (st.localRole == PlayerRole.HOST || st.localRole == PlayerRole.GUEST) {
                    val finished = st.copy(
                        p1TimeLeftMs = if (loserPlayer == 1) 0L else st.p1TimeLeftMs,
                        p2TimeLeftMs = if (loserPlayer == 2) 0L else st.p2TimeLeftMs,
                        status = RoomStatus.FINISHED,
                        winner = winner,
                        winReason = WinReason.TIMEOUT
                    )
                    _uiState.update { it.copy(gameState = finished) }
                    viewModelScope.launch { firestoreRepo.pushGameplayState(finished) }
                }
            }
        }
    }

    private fun stopActiveNetworkJobs() {
        roomObserveJob?.cancel()
        roomObserveJob = null
        localServerObserveJob?.cancel()
        localServerObserveJob = null
        botJob?.cancel()
        botJob = null
        localServer.stop()
    }

    override fun onCleared() {
        super.onCleared()
        clockJob?.cancel()
        stopActiveNetworkJobs()
    }

    companion object {
        const val DEFAULT_CLOUD_WEB_BASE_URL = "https://muhammedeyyubatas.github.io/Koridor"
        private const val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private val ROOM_PARAM_REGEX = Regex("[?&]room=([A-Za-z0-9]{4,10})", RegexOption.IGNORE_CASE)
        private val ROOM_LABEL_REGEX = Regex("(?:Oda\\s*Kodu|KOD)\\s*[:=]?\\s*([A-Za-z0-9]{4,10})", RegexOption.IGNORE_CASE)
        private val PATH_ROOM_REGEX = Regex("/(?:game|room)/([A-Za-z0-9]{4,10})", RegexOption.IGNORE_CASE)

        private fun generateRoomCode(): String =
            (1..6).map { CODE_CHARS[Random.nextInt(CODE_CHARS.length)] }.joinToString("")

        fun extractRoomCodeFromInvite(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return ""
            ROOM_PARAM_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.uppercase() }
            ROOM_LABEL_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.uppercase() }
            PATH_ROOM_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it.uppercase() }
            return trimmed.uppercase().filter { it.isLetterOrDigit() }.take(10)
        }
    }
}
