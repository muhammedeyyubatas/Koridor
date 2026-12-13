package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.BuildConfig
import com.example.R
import com.example.data.onGoogleSignInClicked
import com.example.data.signOutGoogle
import com.example.engine.BoardTheme
import com.example.ui.KoridorUiState
import com.example.ui.components.ThemeMiniPreviewRow
import com.example.ui.theme.LocalBoardPalette

@Composable
fun SettingsScreen(
    uiState: KoridorUiState,
    onBack: () -> Unit,
    onSaveDisplayName: (String) -> Unit,
    onSelectTheme: (BoardTheme) -> Unit,
    onSaveHostedWebUrl: (String) -> Unit,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onSignedOut: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalBoardPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var nameDraft by remember(uiState.prefs.displayName) { mutableStateOf(uiState.prefs.displayName) }
    var webUrlDraft by remember(uiState.prefs.hostedWebBaseUrl) { mutableStateOf(uiState.prefs.hostedWebBaseUrl) }
    var isSigningIn by remember { mutableStateOf(false) }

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
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("settings_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri", tint = palette.textPrimary)
                }
                Spacer(Modifier.width(4.dp))
                Text("Ayarlar & Profil", style = MaterialTheme.typography.headlineMedium, color = palette.textPrimary)
            }

            // Display Name Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.cardSurface,
                border = BorderStroke(1.dp, palette.cardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = palette.accent)
                        Text("Oyundaki Kullanıcı Adın", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    }
                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { if (it.length <= 24) nameDraft = it },
                        singleLine = true,
                        label = { Text("Görünen ad") },
                        modifier = Modifier.fillMaxWidth().testTag("settings_name_input")
                    )
                    Button(
                        onClick = { onSaveDisplayName(nameDraft) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_save_name_button")
                    ) {
                        Text("Adı Kaydet")
                    }
                }
            }

            // Default Theme Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.cardSurface,
                border = BorderStroke(1.dp, palette.cardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Varsayılan Tahta Teması", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    ThemeMiniPreviewRow(selectedTheme = uiState.prefs.selectedTheme, onSelectTheme = onSelectTheme)
                }
            }

            // Cloud Hosted Web URL Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.cardSurface,
                border = BorderStroke(1.dp, palette.cardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Link, contentDescription = null, tint = palette.accent)
                        Text("Bulut Tarayıcı Link Adresi", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    }
                    Text(
                        "Uzaktaki arkadaşlarının uygulama indirmeden tarayıcıdan katılması için projedeki web-client/index.html dosyasını Firebase Hosting (ders-programi-9c578.web.app), GitHub Pages veya Netlify'a yükleyip canlı https:// adresini buraya kaydet. Boş bırakırsan Bulut Online modunda Oda Kodu ile paylaşılır.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    OutlinedTextField(
                        value = webUrlDraft,
                        onValueChange = { if (it.length <= 300) webUrlDraft = it },
                        singleLine = true,
                        placeholder = { Text("https://ders-programi-9c578.web.app") },
                        label = { Text("Yayınlanan web adresi (opsiyonel)") },
                        modifier = Modifier.fillMaxWidth().testTag("settings_web_url_input")
                    )
                    Button(
                        onClick = { onSaveHostedWebUrl(webUrlDraft) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_save_url_button")
                    ) {
                        Text("Web Adresini Kaydet")
                    }
                }
            }

            // Google Cloud Account Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.cardSurface,
                border = BorderStroke(1.dp, palette.cardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.CloudDone, contentDescription = null, tint = palette.accent)
                        Text("Bulut Hesabı (Firebase)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    }
                    if (!uiState.signedInUid.isNullOrBlank()) {
                        Text(
                            "Bağlı hesap: ${uiState.signedInEmail ?: uiState.signedInUid}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        OutlinedButton(
                            onClick = {
                                signOutGoogle(credentialManager, scope, onSignOutComplete = onSignedOut)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Google Oturumunu Kapat")
                        }
                    } else {
                        Text(
                            "Uzaktan Bulut Online maçlar için Google hesabınla oturum açabilirsin.",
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
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_google_sign_in_button")
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Google ile Giriş Yap")
                            }
                        }
                    }
                }
            }

            Text(
                text = "Koridor • ${stringResource(R.string.app_version_label, BuildConfig.VERSION_NAME)}",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 16.dp)
                    .testTag("settings_version_text")
            )
        }
    }
}
