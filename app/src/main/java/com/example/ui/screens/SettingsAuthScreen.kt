package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettingsState
import com.example.data.local.ThemeMode
import com.example.data.remote.BridgeStatus
import com.example.ui.components.Bento3DCard
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.EmeraldOk
import com.example.ui.viewmodel.MarsUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAuthScreen(
    state: MarsUiState,
    onBack: () -> Unit,
    onLogin: (String, String) -> Unit,
    onLogout: () -> Unit,
    onUpdateUrl: (String) -> Unit,
    onSelectSyncInterval: (Int) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit
) {
    var username by remember(state.settings.username) { mutableStateOf(state.settings.username) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var urlInput by remember(state.settings.appsScriptUrl) { mutableStateOf(state.settings.appsScriptUrl) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Koneksi Apps Script & Akun", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Otentikasi MARS Area 6 & Konfigurasi Bridge",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Login / Session Card
            item {
                Bento3DCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    elevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (state.isAuthenticated) Icons.Rounded.CheckCircle else Icons.Rounded.Hub,
                                contentDescription = null,
                                tint = if (state.isAuthenticated) EmeraldOk else MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (state.isAuthenticated) {
                                        "Terhubung sebagai ${state.settings.username}"
                                    } else {
                                        "Masuk ke Dashboard MARS Area 6"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                val bridgeTxt = when (val b = state.bridgeStatus) {
                                    is BridgeStatus.Ready -> "RPC Bridge Siap"
                                    is BridgeStatus.Connecting -> "Menghubungkan Bridge…"
                                    is BridgeStatus.Error -> "Bridge Error: ${b.message}"
                                    BridgeStatus.Idle -> "Bridge Standby"
                                }
                                Text(
                                    text = bridgeTxt,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!state.isAuthenticated) {
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text("User MARS Area 6") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("login_username_input")
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Password") },
                                singleLine = true,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = "Tampilkan password"
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("login_password_input")
                            )

                            if (!state.authErrorMessage.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = CoralAccent.copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = state.authErrorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CoralAccent,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = { onLogin(username, password) },
                                enabled = !state.isAuthenticating && username.isNotBlank() && password.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("login_submit_button")
                            ) {
                                if (state.isAuthenticating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Memeriksa Sesi…")
                                } else {
                                    Icon(Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Masuk & Sinkronkan")
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = onLogout,
                                modifier = Modifier.fillMaxWidth().testTag("logout_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Keluar dari Sesi Server")
                            }
                        }
                    }
                }
            }

            // 2. Apps Script Endpoint URL Card
            item {
                Bento3DCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    elevation = 6.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Endpoint Google Apps Script (/exec)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            label = { Text("Web App URL") },
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("apps_script_url_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(
                                onClick = {
                                    urlInput = AppSettingsState.DEFAULT_APPS_SCRIPT_URL
                                    onUpdateUrl(AppSettingsState.DEFAULT_APPS_SCRIPT_URL)
                                }
                            ) {
                                Text("Reset Default")
                            }
                            Button(
                                onClick = { onUpdateUrl(urlInput) },
                                modifier = Modifier.testTag("save_url_button")
                            ) {
                                Text("Simpan URL")
                            }
                        }
                    }
                }
            }

            // 3. Auto-Sync Polling & Theme Preferences
            item {
                Bento3DCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    elevation = 6.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Interval Cek Pembaruan Real-Time",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(15 to "15 dtk", 30 to "30 dtk", 60 to "1 mnt", 180 to "3 mnt").forEach { (sec, lbl) ->
                                FilterChip(
                                    selected = state.settings.autoSyncIntervalSec == sec,
                                    onClick = { onSelectSyncInterval(sec) },
                                    label = { Text(lbl) }
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))

                        Text(
                            text = "Tema Tampilan",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                ThemeMode.SYSTEM to "Sistem",
                                ThemeMode.LIGHT to "Terang",
                                ThemeMode.DARK to "Gelap"
                            ).forEach { (mode, lbl) ->
                                FilterChip(
                                    selected = state.settings.themeMode == mode,
                                    onClick = { onSelectTheme(mode) },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
