package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.onGoogleSignInClicked
import com.example.engine.BoardTheme
import com.example.engine.ConnectionMode
import com.example.engine.PlayerRole
import com.example.engine.TimeControl
import com.example.ui.KoridorUiState
import com.example.ui.components.SpectatorCountPill
import com.example.ui.components.ThemeMiniPreviewRow
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBoardPalette

@Composable
fun OnlineSetupScreen(
    uiState: KoridorUiState,
    onBack: () -> Unit,
    onSelectMode: (ConnectionMode) -> Unit,
    onSelectTimeControl: (TimeControl) -> Unit,
    onCreateRoom: () -> Unit,
    onJoinCloudRoom: (String) -> Unit,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalBoardPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isSigningIn by remember { mutableStateOf(false) }
    var roomCodeInput by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.screenBgTop, palette.screenBgBottom)))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp).testTag("online_setup_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri", tint = palette.textPrimary)
                }
                Spacer(Modifier.width(4.dp))
                Column {
                    Text("Birlikte Oyna", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
                    Text("Arkadaşını tarayıcı linkiyle masaya davet et", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                }
            }

            // Hybrid Connection Mode Picker
            Text("Bağlantı Yöntemi", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)

            ConnectionModeOptionCard(
                title = "Anında Yerel Wi-Fi / Hotspot",
                subtitle = "Aynı Wi-Fi veya telefon internet paylaşımında telefonundan direkt çalışan canlı tarayıcı linki üretir. Arkadaşın uygulama indirmeden tıklar ve oynar.",
                icon = Icons.Filled.Wifi,
                badge = "Tarayıcı Direkt Linki",
                selected = uiState.selectedOnlineMode == ConnectionMode.LOCAL_WIFI,
                onClick = { onSelectMode(ConnectionMode.LOCAL_WIFI) },
                modifier = Modifier.testTag("mode_local_wifi_card")
            )

            ConnectionModeOptionCard(
                title = "Bulut Online (Uzaktan)",
                subtitle = if (uiState.prefs.hostedWebBaseUrl.isNotBlank()) {
                    "Farklı şehir veya mobil verideki arkadaşlarınla kayıtlı web linkin ve oda koduyla canlı maç yap."
                } else {
                    "Farklı şehir veya mobil verideki arkadaşlarınla 6 haneli Oda Koduyla Koridor uygulamasından anlık maç yap."
                },
                icon = Icons.Filled.Cloud,
                badge = if (uiState.prefs.hostedWebBaseUrl.isNotBlank()) "Web Linki Hazır" else "Oda Koduyla Uzaktan",
                selected = uiState.selectedOnlineMode == ConnectionMode.CLOUD_FIRESTORE,
                onClick = { onSelectMode(ConnectionMode.CLOUD_FIRESTORE) },
                modifier = Modifier.testTag("mode_cloud_firestore_card")
            )

            if (!uiState.pendingDeepLinkRoomCode.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.accentSoft,
                    border = BorderStroke(1.5.dp, palette.accent)
                ) {
                    Text(
                        text = "🔗 Davet linki algılandı (Oda: ${uiState.pendingDeepLinkRoomCode}). Aşağıdan Google ile giriş yaptığında odaya otomatik katılacaksın.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // Cloud Auth Gate Card when Cloud is chosen and user is not signed in
            if (uiState.selectedOnlineMode == ConnectionMode.CLOUD_FIRESTORE && uiState.signedInUid.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.cardSurfaceElevated,
                    border = BorderStroke(1.5.dp, palette.accent)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Bulut Modu İçin Google Girişi Gerekir",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            "Firebase bulut senkronizasyonu güvenlik kuralları gereği ev sahibi oturumunu doğrular. Oyunda yine kendi seçtiğin \"${uiState.prefs.displayName}\" adın görünür.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        Button(
                            onClick = {
                                isSigningIn = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isSigningIn = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isSigningIn = false
                                        onAuthError(msg)
                                    },
                                    scope = scope,
                                    onAuthCancelled = { isSigningIn = false }
                                )
                            },
                            enabled = !isSigningIn,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("google_sign_in_button")
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = palette.onAccent,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Google ile Giriş Yap", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Time Control Selector (2dk, 5dk, Süresiz)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.cardSurface,
                border = BorderStroke(1.dp, palette.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Timer, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                        Text("Oyun Süresi", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TimeControl.entries.forEach { tc ->
                            FilterChip(
                                selected = uiState.selectedTimeControl == tc,
                                onClick = { onSelectTimeControl(tc) },
                                label = { Text(tc.labelTr) },
                                modifier = Modifier.weight(1f).testTag("online_time_${tc.seconds}")
                            )
                        }
                    }
                }
            }

            // Create Room Button
            val canCreate = uiState.selectedOnlineMode == ConnectionMode.LOCAL_WIFI || !uiState.signedInUid.isNullOrBlank()
            Button(
                onClick = onCreateRoom,
                enabled = canCreate && !uiState.isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("create_room_button")
            ) {
                if (uiState.isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = palette.onAccent, strokeWidth = 2.dp)
                } else {
                    Text("Yeni Oyun & Davet Linki Oluştur", fontWeight = FontWeight.Bold)
                }
            }

            // Join existing Cloud Room by code or pasted WhatsApp invite
            if (uiState.selectedOnlineMode == ConnectionMode.CLOUD_FIRESTORE) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.cardSurface,
                    border = BorderStroke(1.dp, palette.cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Oda Koduyla Katıl veya Canlı İzle",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                    val extracted = com.example.ui.KoridorViewModel.extractRoomCodeFromInvite(clipText)
                                    if (extracted.length >= 4) {
                                        roomCodeInput = extracted
                                        onJoinCloudRoom(extracted)
                                    } else {
                                        onAuthError("Panoda geçerli bir oda kodu bulunamadı.")
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("paste_join_code_button")
                            ) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Panodan Yapıştır", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = roomCodeInput,
                                onValueChange = { if (it.length <= 10) roomCodeInput = it.uppercase() },
                                placeholder = { Text("Örn. K7M9XP") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("join_room_code_input")
                            )
                            Button(
                                onClick = { onJoinCloudRoom(roomCodeInput) },
                                enabled = roomCodeInput.length >= 4 && !uiState.isBusy,
                                modifier = Modifier.heightIn(min = 52.dp).testTag("join_room_code_button")
                            ) {
                                Text("Katıl")
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ConnectionModeOptionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badge: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalBoardPalette.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) palette.cardSurfaceElevated else palette.cardSurface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) palette.accent else palette.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) palette.accent else palette.textSecondary,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) palette.screenBgBottom else palette.cardBorder.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.cardBorder)
                    ) {
                        Text(
                            badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) palette.accent else palette.textPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            }
        }
    }
}

@Composable
fun LobbyScreen(
    uiState: KoridorUiState,
    onBack: () -> Unit,
    onToggleReady: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onSwitchToLocalWifiAndShare: () -> Unit,
    onRefreshLocalWifiLink: () -> Unit,
    onCopyLink: () -> Unit,
    onSelectTheme: (BoardTheme) -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalBoardPalette.current
    val st = uiState.gameState
    val myReady = if (st.localRole == PlayerRole.HOST) st.hostReady else st.guestReady

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.screenBgTop, palette.screenBgBottom)))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("lobby_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Odadan çık", tint = palette.textPrimary)
                    }
                    Column {
                        Text("Bekleme Odası", style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary)
                        Text(
                            "${st.connectionMode.labelTr} • ${st.timeControl.labelTr}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
                SpectatorCountPill(count = st.spectatorCount)
            }

            // Invite & WhatsApp Share Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.cardSurfaceElevated,
                border = BorderStroke(1.5.dp, palette.accent.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Arkadaşını Davet Et", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.screenBgBottom
                        ) {
                            Text(
                                text = "KOD: ${st.roomCode}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val hasLiveUrl = st.shareUrl.isNotBlank()
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.screenBgBottom.copy(alpha = 0.7f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (hasLiveUrl) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = st.shareUrl,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (st.connectionMode == ConnectionMode.LOCAL_WIFI) {
                                        IconButton(
                                            onClick = onRefreshLocalWifiLink,
                                            modifier = Modifier.size(48.dp).testTag("refresh_wifi_link_button")
                                        ) {
                                            Icon(
                                                Icons.Filled.Refresh,
                                                contentDescription = "Wi-Fi linkini yenile",
                                                tint = palette.accent
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (st.connectionMode == ConnectionMode.LOCAL_WIFI) {
                                        if (uiState.isLocalWifiIpDetected) {
                                            "Bu link telefonundaki canlı oyun sunucusuna gider. Aynı Wi-Fi veya Hotspot'taki arkadaşın tarayıcıdan direkt katılır."
                                        } else {
                                            "⚠️ Wi-Fi veya İnternet Paylaşımı (Hotspot) kapalı görünüyor. Hotspot/Wi-Fi açtıktan sonra sağdaki yenile ikonuna dokun."
                                        }
                                    } else {
                                        "Arkadaşın bu web linkine tıklayarak veya oda kodunu girerek katılabilir."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (st.connectionMode == ConnectionMode.LOCAL_WIFI && !uiState.isLocalWifiIpDetected) palette.accent else palette.textSecondary
                                )
                            } else {
                                Text(
                                    text = "Oda Kodu: ${st.roomCode}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent
                                )
                                Text(
                                    text = "Uzaktaki arkadaşın Koridor uygulamasından bu kodu girerek (veya WhatsApp mesajını kopyalayıp Panodan Yapıştır'a dokunarak) anında katılabilir. Tarayıcıdan direkt tıklanabilir link için aşağıdan Wi-Fi / Hotspot moduna geçebilirsin.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onShareWhatsApp,
                            enabled = !uiState.isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF25D366),
                                contentColor = Color(0xFF0A2414)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("share_whatsapp_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (hasLiveUrl) "WhatsApp'tan Link Gönder" else "WhatsApp'tan Kodu Gönder",
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = onCopyLink,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("copy_link_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Kopyala", modifier = Modifier.size(18.dp))
                        }
                    }

                    if (st.connectionMode == ConnectionMode.CLOUD_FIRESTORE && !hasLiveUrl) {
                        OutlinedButton(
                            onClick = onSwitchToLocalWifiAndShare,
                            enabled = !uiState.isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("lobby_switch_wifi_direct_button")
                        ) {
                            Icon(Icons.Filled.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Aynı Wi-Fi / Hotspot'ta Tarayıcı Direkt Linki Aç", fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            // Two Player Ready Seats
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.cardSurface,
                border = BorderStroke(1.dp, palette.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Masadaki Oyuncular (2 Kişilik)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    Text(
                        "İlk katılan kişi rakibin olur; ikiniz de Hazır verdiğinde maç başlar. Sonradan linke tıklayanlar canlı izleyici olur.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )

                    LobbySeatRow(
                        label = "1. Oyuncu (Ev Sahibi)",
                        playerName = st.hostName,
                        isReady = st.hostReady,
                        isOccupied = true
                    )

                    LobbySeatRow(
                        label = "2. Oyuncu (Tarayıcı / Misafir)",
                        playerName = st.guestName.ifBlank { "Linkten katılım bekleniyor..." },
                        isReady = st.guestReady,
                        isOccupied = st.guestName.isNotBlank()
                    )
                }
            }

            // Live Board Theme Picker inside Lobby
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.cardSurface,
                border = BorderStroke(1.dp, palette.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Tahta Teması", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    ThemeMiniPreviewRow(selectedTheme = st.theme, onSelectTheme = onSelectTheme)
                }
            }

            // Ready Button
            if (st.localRole != PlayerRole.SPECTATOR) {
                Button(
                    onClick = onToggleReady,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (myReady) palette.cardSurfaceElevated else palette.accent,
                        contentColor = if (myReady) palette.textPrimary else palette.onAccent
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("lobby_ready_button")
                ) {
                    Text(
                        text = if (myReady) "Hazırsın ✓ (İptal Etmek İçin Dokun)" else "Hazırım! Oyunu Başlat",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun LobbySeatRow(
    label: String,
    playerName: String,
    isReady: Boolean,
    isOccupied: Boolean
) {
    val palette = LocalBoardPalette.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.screenBgBottom.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, if (isReady) Color(0xFF2D9C6A) else palette.cardBorder)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Text(
                    playerName,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isOccupied) palette.textPrimary else palette.textSecondary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(
                    imageVector = if (isReady) Icons.Filled.CheckCircle else Icons.Filled.HourglassEmpty,
                    contentDescription = null,
                    tint = if (isReady) Color(0xFF35C784) else palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isReady) "Hazır" else "Bekliyor",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isReady) Color(0xFF35C784) else palette.textSecondary
                )
            }
        }
    }
}
