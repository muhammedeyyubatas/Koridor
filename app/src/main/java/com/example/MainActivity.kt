package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FirestoreRepository
import com.example.data.UserPreferencesRepository
import com.example.data.attemptAutoSignIn
import com.example.ui.KoridorScreen
import com.example.ui.KoridorViewModel
import com.example.ui.screens.GameScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.OnlineSetupScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.KoridorTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private var incomingInviteRoomCode by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        incomingInviteRoomCode = extractRoomCodeFromIntent(intent)
        setContent {
            KoridorRootApp(
                incomingInviteRoomCode = incomingInviteRoomCode,
                onConsumeInviteRoomCode = { incomingInviteRoomCode = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractRoomCodeFromIntent(intent)?.let { code ->
            incomingInviteRoomCode = code
        }
    }
}

private fun extractRoomCodeFromIntent(intent: Intent?): String? {
    val uri: Uri = intent?.data ?: return null
    val queryRoom = uri.getQueryParameter("room")
    if (!queryRoom.isNullOrBlank()) {
        return queryRoom.trim().uppercase().filter { it.isLetterOrDigit() }.take(10).takeIf { it.length >= 4 }
    }
    val segments = uri.pathSegments.orEmpty()
    val candidate = when {
        uri.scheme.equals("koridor", ignoreCase = true) && segments.isNotEmpty() -> segments.first()
        segments.size >= 2 && (segments[0].equals("room", ignoreCase = true) || segments[0].equals("game", ignoreCase = true)) -> segments[1]
        segments.size == 1 -> segments[0]
        else -> null
    }
    return candidate?.trim()?.uppercase()?.filter { it.isLetterOrDigit() }?.take(10)?.takeIf { it.length >= 4 }
}

@Composable
private fun KoridorRootApp(
    incomingInviteRoomCode: String?,
    onConsumeInviteRoomCode: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {},
            scope = scope
        )
    }

    val viewModel: KoridorViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                KoridorViewModel(
                    prefsRepo = UserPreferencesRepository(appContext),
                    firestoreRepo = FirestoreRepository(appContext)
                )
            }
        }
    )

    LaunchedEffect(currentUser?.uid) {
        viewModel.onAuthStateChanged(currentUser?.uid, currentUser?.email)
    }

    LaunchedEffect(incomingInviteRoomCode) {
        val code = incomingInviteRoomCode
        if (!code.isNullOrBlank()) {
            viewModel.handleIncomingInviteLink(code)
            onConsumeInviteRoomCode()
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activeTheme = if (uiState.currentScreen == KoridorScreen.LOBBY || uiState.currentScreen == KoridorScreen.GAME) {
        uiState.gameState.theme
    } else {
        uiState.prefs.selectedTheme
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.errorMessage, uiState.infoMessage) {
        val msg = uiState.errorMessage ?: uiState.infoMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    KoridorTheme(boardTheme = activeTheme) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                when (uiState.currentScreen) {
                    KoridorScreen.HOME -> HomeScreen(
                        uiState = uiState,
                        onUpdateDisplayName = viewModel::updateDisplayName,
                        onSelectTheme = viewModel::updateBoardTheme,
                        onOpenOnlineSetup = { viewModel.navigateTo(KoridorScreen.ONLINE_SETUP) },
                        onStartBotGame = viewModel::startBotGame,
                        onOpenSettings = { viewModel.navigateTo(KoridorScreen.SETTINGS) }
                    )

                    KoridorScreen.ONLINE_SETUP -> OnlineSetupScreen(
                        uiState = uiState,
                        onBack = viewModel::navigateBack,
                        onSelectMode = viewModel::setOnlineMode,
                        onSelectTimeControl = viewModel::setTimeControl,
                        onCreateRoom = viewModel::createOnlineRoom,
                        onJoinCloudRoom = viewModel::joinCloudRoomByCode,
                        onAuthSuccess = {
                            currentUser = Firebase.auth.currentUser
                            viewModel.showInfo("Google hesabınla giriş yapıldı.")
                        },
                        onAuthError = viewModel::showError
                    )

                    KoridorScreen.LOBBY -> LobbyScreen(
                        uiState = uiState,
                        onBack = viewModel::navigateBack,
                        onToggleReady = viewModel::toggleReady,
                        onShareWhatsApp = {
                            shareToWhatsAppOrChooser(context, viewModel.buildWhatsAppInviteText())
                        },
                        onSwitchToLocalWifiAndShare = {
                            viewModel.switchActiveRoomToLocalWifi { inviteText ->
                                shareToWhatsAppOrChooser(context, inviteText)
                            }
                        },
                        onRefreshLocalWifiLink = viewModel::refreshLocalWifiLink,
                        onCopyLink = {
                            val directUrl = uiState.gameState.shareUrl.ifBlank {
                                viewModel.buildCloudShareUrl(uiState.gameState.roomCode)
                            }
                            val toCopy = directUrl.ifBlank { uiState.gameState.roomCode }
                            copyTextToClipboard(context, toCopy)
                            viewModel.showInfo(
                                if (directUrl.isNotBlank()) "Direkt davet linki panoya kopyalandı!" else "Oda kodu (${uiState.gameState.roomCode}) panoya kopyalandı!"
                            )
                        },
                        onSelectTheme = viewModel::updateBoardTheme
                    )

                    KoridorScreen.GAME -> GameScreen(
                        uiState = uiState,
                        onLeaveGame = viewModel::leaveCurrentSession,
                        onCellTap = viewModel::onCellTapped,
                        onWallIntersectionTap = viewModel::onWallIntersectionTapped,
                        onSelectInputMode = viewModel::setInputMode,
                        onConfirmWall = viewModel::confirmPendingWall,
                        onCancelWall = viewModel::cancelPendingWall,
                        onSendEmoji = viewModel::sendQuickReaction,
                        onRequestRematch = viewModel::requestRematch,
                        onResign = viewModel::resignMatch,
                        onSelectTheme = viewModel::updateBoardTheme,
                        onShareSpectatorLink = {
                            shareToWhatsAppOrChooser(context, viewModel.buildWhatsAppInviteText())
                        }
                    )

                    KoridorScreen.SETTINGS -> SettingsScreen(
                        uiState = uiState,
                        onBack = viewModel::navigateBack,
                        onSaveDisplayName = viewModel::updateDisplayName,
                        onSelectTheme = viewModel::updateBoardTheme,
                        onSaveHostedWebUrl = viewModel::updateHostedWebBaseUrl,
                        onAuthSuccess = {
                            currentUser = Firebase.auth.currentUser
                            viewModel.showInfo("Google hesabınla giriş yapıldı.")
                        },
                        onAuthError = viewModel::showError,
                        onSignedOut = {
                            currentUser = null
                            viewModel.showInfo("Google oturumu kapatıldı.")
                        }
                    )
                }
            }
        }
    }
}

private fun shareToWhatsAppOrChooser(context: Context, message: String) {
    if (message.isBlank()) return
    val whatsappIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        setPackage("com.whatsapp")
        putExtra(Intent.EXTRA_TEXT, message)
    }
    try {
        context.startActivity(whatsappIntent)
    } catch (_: Exception) {
        val fallback = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(Intent.createChooser(fallback, "Koridor Davetini Paylaş"))
    }
}

private fun copyTextToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Koridor Davet Linki", text))
}
