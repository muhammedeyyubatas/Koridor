package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.engine.BoardTheme
import com.example.engine.BotDifficulty
import com.example.engine.TimeControl
import com.example.ui.KoridorUiState
import com.example.ui.components.ThemeMiniPreviewRow
import com.example.ui.theme.LocalBoardPalette

@Composable
fun HomeScreen(
    uiState: KoridorUiState,
    onUpdateDisplayName: (String) -> Unit,
    onSelectTheme: (BoardTheme) -> Unit,
    onOpenOnlineSetup: () -> Unit,
    onStartBotGame: (BotDifficulty, TimeControl) -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalBoardPalette.current
    var showNameDialog by remember { mutableStateOf(false) }
    var botDiff by remember { mutableStateOf(uiState.selectedBotDifficulty) }
    var botTime by remember { mutableStateOf(uiState.selectedTimeControl) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.screenBgTop, palette.screenBgBottom)))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            val isWide = maxWidth >= 680.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1040.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "KORİDOR",
                            style = MaterialTheme.typography.displaySmall,
                            color = palette.textPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "Strateji, Engel ve Zeka Düellosu",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = palette.accentSoft,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("home_version_badge")
                        ) {
                            Text(
                                text = stringResource(R.string.app_version_label, BuildConfig.VERSION_NAME),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { showNameDialog = true }
                                .testTag("edit_username_pill"),
                            shape = RoundedCornerShape(999.dp),
                            color = palette.cardSurface,
                            border = BorderStroke(1.dp, palette.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Person,
                                    contentDescription = "Kullanıcı adı",
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = uiState.prefs.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary
                                )
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = "Adı düzenle",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.size(48.dp).testTag("open_settings_button")
                        ) {
                            Icon(
                                Icons.Filled.Settings,
                                contentDescription = "Ayarlar",
                                tint = palette.textPrimary
                            )
                        }
                    }
                }

                // Adaptive Content Area
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1.1f),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            OnlinePlayHeroCard(onClick = onOpenOnlineSetup)
                            ThemeSelectorCard(
                                selectedTheme = uiState.prefs.selectedTheme,
                                onSelectTheme = onSelectTheme
                            )
                        }
                        BotPlayCard(
                            selectedDiff = botDiff,
                            selectedTime = botTime,
                            onSelectDiff = { botDiff = it },
                            onSelectTime = { botTime = it },
                            onStart = { onStartBotGame(botDiff, botTime) },
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                } else {
                    OnlinePlayHeroCard(onClick = onOpenOnlineSetup)
                    ThemeSelectorCard(
                        selectedTheme = uiState.prefs.selectedTheme,
                        onSelectTheme = onSelectTheme
                    )
                    BotPlayCard(
                        selectedDiff = botDiff,
                        selectedTime = botTime,
                        onSelectDiff = { botDiff = it },
                        onSelectTime = { botTime = it },
                        onStart = { onStartBotGame(botDiff, botTime) }
                    )
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showNameDialog) {
        var draft by remember(uiState.prefs.displayName) { mutableStateOf(uiState.prefs.displayName) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            title = { Text("Oyundaki Kullanıcı Adın") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Online oda kurduğunda bu isim otomatik olarak kullanılır.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 24) draft = it },
                        singleLine = true,
                        label = { Text("Kullanıcı adı") },
                        modifier = Modifier.fillMaxWidth().testTag("username_dialog_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateDisplayName(draft)
                        showNameDialog = false
                    },
                    modifier = Modifier.testTag("save_username_button")
                ) {
                    Text("Kaydet")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun OnlinePlayHeroCard(onClick: () -> Unit) {
    val palette = LocalBoardPalette.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("play_together_card"),
        shape = RoundedCornerShape(22.dp),
        color = palette.cardSurfaceElevated,
        border = BorderStroke(1.5.dp, palette.accent.copy(alpha = 0.7f)),
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(palette.accentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Groups,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Birlikte Oyna (Online)",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "WhatsApp linki oluştur • Arkadaşların tarayıcıdan hesapsız katılsın veya canlı izlesin",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }

            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("play_together_button")
            ) {
                Text("Yeni Online Oyun Kur", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ThemeSelectorCard(
    selectedTheme: BoardTheme,
    onSelectTheme: (BoardTheme) -> Unit
) {
    val palette = LocalBoardPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Filled.Palette,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Oyun Tahtası & Taş Teması",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = selectedTheme.subtitleTr,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }

            ThemeMiniPreviewRow(
                selectedTheme = selectedTheme,
                onSelectTheme = onSelectTheme
            )
        }
    }
}

@Composable
private fun BotPlayCard(
    selectedDiff: BotDifficulty,
    selectedTime: TimeControl,
    onSelectDiff: (BotDifficulty) -> Unit,
    onSelectTime: (TimeControl) -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalBoardPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(palette.p2Base.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.SmartToy,
                        contentDescription = null,
                        tint = palette.p2Highlight,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column {
                    Text(
                        text = "Yapay Zekaya Karşı",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Çevrimdışı strateji antrenmanı",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }

            Text(
                text = "Zorluk Seviyesi",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BotDifficulty.entries.forEach { diff ->
                    FilterChip(
                        selected = diff == selectedDiff,
                        onClick = { onSelectDiff(diff) },
                        label = { Text(diff.labelTr) },
                        modifier = Modifier.weight(1f).testTag("bot_diff_${diff.name.lowercase()}")
                    )
                }
            }

            Text(
                text = "Süre Seçimi",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimeControl.entries.forEach { tc ->
                    FilterChip(
                        selected = tc == selectedTime,
                        onClick = { onSelectTime(tc) },
                        label = { Text(tc.shortLabelTr) },
                        modifier = Modifier.weight(1f).testTag("bot_time_${tc.seconds}")
                    )
                }
            }

            Button(
                onClick = onStart,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("start_bot_game_button")
            ) {
                Text("Botla Maça Başla", fontWeight = FontWeight.Bold)
            }
        }
    }
}
