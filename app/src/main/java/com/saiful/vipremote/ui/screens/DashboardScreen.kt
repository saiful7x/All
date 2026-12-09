package com.saiful.vipremote.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saiful.vipremote.data.model.PresenceState
import com.saiful.vipremote.data.model.RequestStatus
import com.saiful.vipremote.data.model.SessionInvite
import com.saiful.vipremote.ui.components.EmptyStateCard
import com.saiful.vipremote.ui.components.PresenceBadge
import com.saiful.vipremote.ui.components.StatusPill
import com.saiful.vipremote.ui.components.VipCard
import com.saiful.vipremote.ui.theme.AmberSurface
import com.saiful.vipremote.ui.theme.AmberWarning
import com.saiful.vipremote.ui.theme.CardHighlight
import com.saiful.vipremote.ui.theme.DeepViolet
import com.saiful.vipremote.ui.theme.ElectricPurple
import com.saiful.vipremote.ui.theme.EmeraldSuccess
import com.saiful.vipremote.ui.theme.EmeraldSurface
import com.saiful.vipremote.ui.theme.ObsidianBg
import com.saiful.vipremote.ui.theme.PurpleBorder
import com.saiful.vipremote.ui.theme.RoseAlert
import com.saiful.vipremote.ui.theme.SoftLilac
import com.saiful.vipremote.ui.theme.TextMuted
import com.saiful.vipremote.ui.theme.TextPrimary
import com.saiful.vipremote.ui.viewmodel.MainUiState

@Composable
fun DashboardScreen(
    uiState: MainUiState,
    onNavigateToConnect: () -> Unit,
    onNavigateToSession: () -> Unit,
    onRespondToSessionInvite: (SessionInvite, Boolean) -> Unit,
    onOpenAccessibilityExplainer: () -> Unit
) {
    val me = uiState.currentUser ?: return
    val pendingIncomingCount = uiState.incomingRequests.count { it.status == RequestStatus.PENDING }
    val pendingSessionInvites = uiState.sessionInvites.filter {
        it.initiatedByUid != me.uid && it.status.name == "REQUESTED"
    }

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
            // Identity Hero Card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, ElectricPurple.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF28164A), Color(0xFF150E24))
                            )
                        )
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SAIFUL VIP REMOTE",
                            style = MaterialTheme.typography.labelMedium,
                            color = SoftLilac
                        )
                        PresenceBadge(
                            state = when {
                                uiState.activeSession != null -> PresenceState.IN_SESSION
                                uiState.isRtdbConnected -> PresenceState.ONLINE
                                else -> PresenceState.OFFLINE
                            }
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "@${me.username}",
                        style = MaterialTheme.typography.displaySmall,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Every screen share and remote action requires your explicit approval.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftLilac.copy(alpha = 0.85f)
                    )
                }
            }

            // Pending Incoming Screen-Share Consent Requests
            if (pendingSessionInvites.isNotEmpty()) {
                Text(
                    text = "INCOMING SCREEN-SHARE REQUESTS",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmberWarning
                )
                pendingSessionInvites.forEach { invite ->
                    val isBeingAskedToShare = invite.sharerUid == me.uid
                    val peerName = if (isBeingAskedToShare) invite.viewerUsername else invite.sharerUsername
                    VipCard(highlight = true) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(AmberSurface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Cast,
                                    contentDescription = null,
                                    tint = AmberWarning
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBeingAskedToShare) {
                                        "@$peerName requests to view your screen"
                                    } else {
                                        "@$peerName invites you to view their screen"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (isBeingAskedToShare) {
                                        "Accepting will open Android's official screen-capture dialog."
                                    } else {
                                        "Accept to open the live WebRTC screen viewer."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    onRespondToSessionInvite(invite, true)
                                    onNavigateToSession()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("accept_session_invite_${invite.sessionId}"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldSuccess,
                                    contentColor = ObsidianBg
                                )
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Accept", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onRespondToSessionInvite(invite, false) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("decline_session_invite_${invite.sessionId}"),
                                border = BorderStroke(1.dp, RoseAlert.copy(alpha = 0.7f))
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = RoseAlert, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Decline", color = RoseAlert)
                            }
                        }
                    }
                }
            }

            // Quick Metrics Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VipCard(modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Group, contentDescription = null, tint = SoftLilac)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "${uiState.connectedPeers.size}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Connected Peers",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
                VipCard(modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = if (pendingIncomingCount > 0) AmberWarning else SoftLilac
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "$pendingIncomingCount",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Pending Requests",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
            }

            // Device Readiness Card
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Remote Assistance Readiness",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    StatusPill(
                        label = if (uiState.isAccessibilityEnabledInOs) "READY" else "VIEW ONLY",
                        dotColor = if (uiState.isAccessibilityEnabledInOs) EmeraldSuccess else SoftLilac,
                        containerColor = if (uiState.isAccessibilityEnabledInOs) EmeraldSurface else CardHighlight
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (uiState.isAccessibilityEnabledInOs) {
                        "Accessibility gesture service is enabled on this device, and remains OFF until you approve control inside an active session."
                    } else {
                        "Screen sharing works right away. Remote touch/navigation is optional and requires enabling Accessibility Service with your explicit consent."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
                if (!uiState.isAccessibilityEnabledInOs) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onOpenAccessibilityExplainer,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("dashboard_accessibility_setup_button"),
                        border = BorderStroke(1.dp, ElectricPurple)
                    ) {
                        Icon(Icons.Default.AccessibilityNew, contentDescription = null, tint = SoftLilac)
                        Spacer(Modifier.width(8.dp))
                        Text("Review Remote Control Permission", color = SoftLilac)
                    }
                }
            }

            // Quick Actions
            if (uiState.connectedPeers.isEmpty() && pendingIncomingCount == 0) {
                EmptyStateCard(
                    icon = Icons.Default.PersonSearch,
                    title = "No Connected Users Yet",
                    subtitle = "Search a peer by their unique @username to send a connection request."
                )
            }

            Button(
                onClick = onNavigateToConnect,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("dashboard_find_users_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricPurple,
                    contentColor = ObsidianBg
                )
            ) {
                Icon(Icons.Default.PersonSearch, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Find Users & Manage Connections", fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }

            // Privacy & Consent Reminder
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CardHighlight.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, PurpleBorder)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = EmeraldSuccess)
                    Text(
                        text = "No hidden capture: Android shows a system capture dialog and persistent status notification on every session.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
            }
        }
    }
}
