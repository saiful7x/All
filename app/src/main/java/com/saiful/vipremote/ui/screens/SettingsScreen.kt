package com.saiful.vipremote.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saiful.vipremote.data.model.TurnConfig
import com.saiful.vipremote.ui.components.StatusPill
import com.saiful.vipremote.ui.components.VipCard
import com.saiful.vipremote.ui.components.vipFieldColors
import com.saiful.vipremote.ui.theme.CardHighlight
import com.saiful.vipremote.ui.theme.ElectricPurple
import com.saiful.vipremote.ui.theme.ElevatedPanel
import com.saiful.vipremote.ui.theme.EmeraldSuccess
import com.saiful.vipremote.ui.theme.EmeraldSurface
import com.saiful.vipremote.ui.theme.ObsidianBg
import com.saiful.vipremote.ui.theme.RoseAlert
import com.saiful.vipremote.ui.theme.SoftLilac
import com.saiful.vipremote.ui.theme.TextMuted
import com.saiful.vipremote.ui.theme.TextPrimary
import com.saiful.vipremote.ui.viewmodel.MainUiState

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    notificationsGranted: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenAccessibilityExplainer: () -> Unit,
    onSaveTurnConfig: (TurnConfig) -> Unit,
    onLogout: () -> Unit
) {
    val me = uiState.currentUser ?: return
    var useCustomTurn by remember(uiState.turnConfig) { mutableStateOf(uiState.turnConfig.useCustomTurn) }
    var turnUrl by remember(uiState.turnConfig) { mutableStateOf(uiState.turnConfig.turnUrl) }
    var turnUser by remember(uiState.turnConfig) { mutableStateOf(uiState.turnConfig.turnUsername) }
    var turnPass by remember(uiState.turnConfig) { mutableStateOf(uiState.turnConfig.turnCredential) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Settings & Privacy",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )

            // Account Card
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = SoftLilac)
                    Text(
                        text = "Account & Authentication",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Signed in as @${me.username}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SoftLilac
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Firebase Auth UID: ${me.uid}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Note: Username sign-in uses an internal synthetic email alias (@saifulvip.example). Email verification and password-reset emails are not available in this mode.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
            }

            // Permissions & Accessibility Card
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.AccessibilityNew, contentDescription = null, tint = SoftLilac)
                        Text(
                            text = "Accessibility Remote Control",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    StatusPill(
                        label = if (uiState.isAccessibilityEnabledInOs) "ENABLED" else "OFF",
                        dotColor = if (uiState.isAccessibilityEnabledInOs) EmeraldSuccess else TextMuted,
                        containerColor = if (uiState.isAccessibilityEnabledInOs) EmeraldSurface else ElevatedPanel
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Optional permission used only to execute touch/navigation gestures when you explicitly approve control during an active session.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onOpenAccessibilityExplainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_accessibility_button"),
                    border = BorderStroke(1.dp, ElectricPurple)
                ) {
                    Text(
                        text = if (uiState.isAccessibilityEnabledInOs) "Manage Accessibility Setting" else "Review & Enable Accessibility",
                        color = SoftLilac
                    )
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = null, tint = SoftLilac)
                        Text(
                            text = "Foreground Notification",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary
                        )
                    }
                    StatusPill(
                        label = if (notificationsGranted) "GRANTED" else "NEEDED",
                        dotColor = if (notificationsGranted) EmeraldSuccess else SoftLilac,
                        containerColor = if (notificationsGranted) EmeraldSurface else CardHighlight
                    )
                }
                if (!notificationsGranted) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onRequestNotificationPermission,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        border = BorderStroke(1.dp, ElectricPurple)
                    ) {
                        Text("Allow Status Notifications", color = SoftLilac)
                    }
                }
            }

            // WebRTC STUN / TURN Configuration Card
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Dns, contentDescription = null, tint = SoftLilac)
                    Text(
                        text = "WebRTC STUN / TURN Servers",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Default STUN (stun.l.google.com:19302) is built-in. Add a TURN relay server for connections across strict mobile NATs or firewalls.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Use Custom TURN Server", color = TextPrimary)
                    Switch(
                        checked = useCustomTurn,
                        onCheckedChange = { useCustomTurn = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = ElectricPurple
                        )
                    )
                }
                if (useCustomTurn) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = turnUrl,
                        onValueChange = { turnUrl = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("TURN URI (e.g. turn:host:3478)") },
                        shape = RoundedCornerShape(14.dp),
                        colors = vipFieldColors()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = turnUser,
                        onValueChange = { turnUser = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("TURN Username") },
                        shape = RoundedCornerShape(14.dp),
                        colors = vipFieldColors()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = turnPass,
                        onValueChange = { turnPass = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("TURN Credential") },
                        shape = RoundedCornerShape(14.dp),
                        colors = vipFieldColors()
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        onSaveTurnConfig(
                            TurnConfig(
                                turnUrl = turnUrl,
                                turnUsername = turnUser,
                                turnCredential = turnPass,
                                useCustomTurn = useCustomTurn
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("save_turn_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricPurple,
                        contentColor = ObsidianBg
                    )
                ) {
                    Text("Save ICE Server Settings", fontWeight = FontWeight.Bold)
                }
            }

            // Logout
            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("logout_button"),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, RoseAlert)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = RoseAlert)
                Spacer(Modifier.width(8.dp))
                Text("Log Out", color = RoseAlert, fontWeight = FontWeight.Bold)
            }
        }
    }
}
