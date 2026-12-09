package com.saiful.vipremote.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.saiful.vipremote.data.model.RemoteCommandType
import com.saiful.vipremote.data.model.RemoteControlCommand
import com.saiful.vipremote.data.model.ScreenSession
import com.saiful.vipremote.data.model.SessionInvite
import com.saiful.vipremote.data.model.SessionRole
import com.saiful.vipremote.data.model.SessionStatus
import com.saiful.vipremote.ui.components.EmptyStateCard
import com.saiful.vipremote.ui.components.StatusPill
import com.saiful.vipremote.ui.components.VipCard
import com.saiful.vipremote.ui.theme.AmberSurface
import com.saiful.vipremote.ui.theme.AmberWarning
import com.saiful.vipremote.ui.theme.CardHighlight
import com.saiful.vipremote.ui.theme.ElectricPurple
import com.saiful.vipremote.ui.theme.ElevatedPanel
import com.saiful.vipremote.ui.theme.EmeraldSuccess
import com.saiful.vipremote.ui.theme.EmeraldSurface
import com.saiful.vipremote.ui.theme.ObsidianBg
import com.saiful.vipremote.ui.theme.PurpleBorder
import com.saiful.vipremote.ui.theme.RoseAlert
import com.saiful.vipremote.ui.theme.RoseSurface
import com.saiful.vipremote.ui.theme.SoftLilac
import com.saiful.vipremote.ui.theme.TextMuted
import com.saiful.vipremote.ui.theme.TextPrimary
import com.saiful.vipremote.ui.viewmodel.MainUiState
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

@Composable
fun SessionScreen(
    uiState: MainUiState,
    remoteVideoTrack: VideoTrack?,
    eglContext: EglBase.Context?,
    onAttachSession: (String) -> Unit,
    onRespondToSessionInvite: (SessionInvite, Boolean) -> Unit,
    onRequestMediaProjectionNow: () -> Unit,
    onStopSharing: () -> Unit,
    onDismissEnded: () -> Unit,
    onRequestRemoteControl: () -> Unit,
    onSetRemoteControlApproved: (Boolean) -> Unit,
    onStopRemoteControl: () -> Unit,
    onSendRemoteCommand: (RemoteControlCommand) -> Unit,
    onOpenAccessibilityExplainer: () -> Unit,
    onNavigateToConnect: () -> Unit
) {
    val me = uiState.currentUser ?: return
    val session = uiState.activeSession

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Live Session",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )

            if (session == null) {
                NoActiveSessionContent(
                    myUid = me.uid,
                    invites = uiState.sessionInvites,
                    onAttachSession = onAttachSession,
                    onRespondToSessionInvite = onRespondToSessionInvite,
                    onNavigateToConnect = onNavigateToConnect
                )
            } else {
                val role = session.roleFor(me.uid)
                val peerName = session.peerUsernameFor(me.uid)

                when (session.status) {
                    SessionStatus.REQUESTED -> {
                        PendingSessionConsentCard(
                            session = session,
                            myUid = me.uid,
                            onAccept = {
                                onRespondToSessionInvite(
                                    SessionInvite(
                                        sessionId = session.sessionId,
                                        sharerUid = session.sharerUid,
                                        sharerUsername = session.sharerUsername,
                                        viewerUid = session.viewerUid,
                                        viewerUsername = session.viewerUsername,
                                        initiatedByUid = session.initiatedByUid,
                                        status = session.status,
                                        createdAt = session.createdAt
                                    ),
                                    true
                                )
                            },
                            onDeclineOrCancel = onStopSharing
                        )
                    }

                    SessionStatus.ACCEPTED, SessionStatus.ACTIVE -> {
                        if (role == SessionRole.SHARER) {
                            SharerSessionPanel(
                                session = session,
                                peerName = peerName,
                                uiState = uiState,
                                onRequestMediaProjectionNow = onRequestMediaProjectionNow,
                                onSetRemoteControlApproved = onSetRemoteControlApproved,
                                onStopRemoteControl = onStopRemoteControl,
                                onOpenAccessibilityExplainer = onOpenAccessibilityExplainer,
                                onStopSharing = onStopSharing
                            )
                        } else {
                            ViewerSessionPanel(
                                session = session,
                                peerName = peerName,
                                uiState = uiState,
                                remoteVideoTrack = remoteVideoTrack,
                                eglContext = eglContext,
                                onRequestRemoteControl = onRequestRemoteControl,
                                onSendRemoteCommand = onSendRemoteCommand,
                                onStopViewing = onStopSharing
                            )
                        }
                    }

                    SessionStatus.REJECTED, SessionStatus.ENDED -> {
                        VipCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (session.status == SessionStatus.REJECTED) {
                                    "Session Request Declined"
                                } else {
                                    "Session Ended"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Screen capture, WebRTC connection, and remote control have been stopped.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = onDismissEnded,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("session_done_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricPurple,
                                    contentColor = ObsidianBg
                                )
                            ) {
                                Text("Return to Ready State", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoActiveSessionContent(
    myUid: String,
    invites: List<SessionInvite>,
    onAttachSession: (String) -> Unit,
    onRespondToSessionInvite: (SessionInvite, Boolean) -> Unit,
    onNavigateToConnect: () -> Unit
) {
    if (invites.isNotEmpty()) {
        invites.forEach { invite ->
            val incoming = invite.initiatedByUid != myUid
            val peerName = if (invite.sharerUid == myUid) invite.viewerUsername else invite.sharerUsername
            VipCard(highlight = true, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (incoming) "Incoming Session from @$peerName" else "Pending Session with @$peerName",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (invite.sharerUid == myUid) {
                        "Your screen will be shared only after you accept and grant Android's screen-capture dialog."
                    } else {
                        "Waiting to view @$peerName's screen."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
                Spacer(Modifier.height(12.dp))
                if (incoming) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onRespondToSessionInvite(invite, true) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldSuccess,
                                contentColor = ObsidianBg
                            )
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Accept", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onRespondToSessionInvite(invite, false) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            border = BorderStroke(1.dp, RoseAlert)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, tint = RoseAlert)
                            Spacer(Modifier.width(6.dp))
                            Text("Decline", color = RoseAlert)
                        }
                    }
                } else {
                    Button(
                        onClick = { onAttachSession(invite.sessionId) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricPurple,
                            contentColor = ObsidianBg
                        )
                    ) {
                        Text("Open Pending Session", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    } else {
        EmptyStateCard(
            icon = Icons.Default.ScreenShare,
            title = "No Active Screen-Sharing Session",
            subtitle = "Choose a connected peer from the Connections tab to share your screen or request a screen view."
        )
        Button(
            onClick = onNavigateToConnect,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ElectricPurple,
                contentColor = ObsidianBg
            )
        ) {
            Text("Go to Connected Peers", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PendingSessionConsentCard(
    session: ScreenSession,
    myUid: String,
    onAccept: () -> Unit,
    onDeclineOrCancel: () -> Unit
) {
    val isReceiver = session.initiatedByUid != myUid
    val isSharer = session.sharerUid == myUid
    val peerName = session.peerUsernameFor(myUid)

    VipCard(highlight = true, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(AmberSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Cast, contentDescription = null, tint = AmberWarning)
            }
            Column {
                Text(
                    text = if (isReceiver) {
                        if (isSharer) "Share Screen with @$peerName?" else "Join @$peerName's Screen Share?"
                    } else {
                        "Waiting for @$peerName to Accept..."
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = if (isReceiver) {
                        "Explicit session consent is required every time."
                    } else {
                        "The peer must accept before any screen stream starts."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        if (isReceiver) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAccept,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("consent_accept_session_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldSuccess,
                        contentColor = ObsidianBg
                    )
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Accept", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onDeclineOrCancel,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("consent_decline_session_button"),
                    border = BorderStroke(1.dp, RoseAlert)
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = RoseAlert)
                    Spacer(Modifier.width(6.dp))
                    Text("Decline", color = RoseAlert)
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = ElectricPurple,
                    strokeWidth = 2.5.dp
                )
                Text("Awaiting explicit acceptance...", color = SoftLilac)
            }
            Spacer(Modifier.height(14.dp))
            OutlinedButton(
                onClick = onDeclineOrCancel,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("cancel_session_request_button"),
                border = BorderStroke(1.dp, RoseAlert.copy(alpha = 0.7f))
            ) {
                Text("Cancel Request", color = RoseAlert)
            }
        }
    }
}

@Composable
private fun SharerSessionPanel(
    session: ScreenSession,
    peerName: String,
    uiState: MainUiState,
    onRequestMediaProjectionNow: () -> Unit,
    onSetRemoteControlApproved: (Boolean) -> Unit,
    onStopRemoteControl: () -> Unit,
    onOpenAccessibilityExplainer: () -> Unit,
    onStopSharing: () -> Unit
) {
    VipCard(highlight = true, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                label = if (uiState.isCapturing) "SHARING LIVE" else "PREPARING",
                dotColor = if (uiState.isCapturing) EmeraldSuccess else AmberWarning,
                containerColor = if (uiState.isCapturing) EmeraldSurface else AmberSurface
            )
            Text(
                text = "ICE: ${uiState.iceState?.name ?: "NEGOTIATING"}",
                style = MaterialTheme.typography.labelMedium,
                color = SoftLilac
            )
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = "Sharing Screen with @$peerName",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (uiState.isServiceForegroundRunning) {
                "Persistent foreground notification is active. You can switch to other apps and stop anytime."
            } else {
                "Grant Android's system screen-capture dialog to begin streaming."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted
        )

        if (uiState.awaitingProjectionConsent && !uiState.isCapturing) {
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onRequestMediaProjectionNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("grant_screen_capture_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricPurple,
                    contentColor = ObsidianBg
                )
            ) {
                Icon(Icons.Default.ScreenShare, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Grant Screen-Capture Permission", fontWeight = FontWeight.Bold)
            }
        }
    }

    // Remote Interaction Consent & Emergency Stop Control Card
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
                Icon(
                    imageVector = Icons.Default.TouchApp,
                    contentDescription = null,
                    tint = if (uiState.isRemoteControlApproved) AmberWarning else SoftLilac
                )
                Text(
                    text = "Remote Touch & Navigation",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            StatusPill(
                label = if (uiState.isRemoteControlApproved) "ACTIVE" else "LOCKED",
                dotColor = if (uiState.isRemoteControlApproved) AmberWarning else TextMuted,
                containerColor = if (uiState.isRemoteControlApproved) AmberSurface else ElevatedPanel
            )
        }

        Spacer(Modifier.height(8.dp))

        if (session.remoteControlRequested && !uiState.isRemoteControlApproved) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = AmberSurface,
                border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f))
            ) {
                Text(
                    text = "@$peerName is asking for remote touch & navigation assistance. Enable below only if you trust them.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AmberWarning,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (!uiState.isAccessibilityServiceBound) {
            Text(
                text = "To allow approved taps, swipes, and Back/Home navigation, first enable SAIFUL VIP Remote Control in Android Accessibility Settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onOpenAccessibilityExplainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("session_enable_accessibility_button"),
                border = BorderStroke(1.dp, ElectricPurple)
            ) {
                Icon(Icons.Default.AccessibilityNew, contentDescription = null, tint = SoftLilac)
                Spacer(Modifier.width(8.dp))
                Text("Enable Accessibility Control", color = SoftLilac)
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (uiState.isRemoteControlApproved) {
                            "@$peerName can tap & navigate your device"
                        } else {
                            "Approve @$peerName to send gestures"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "DataChannel: ${if (uiState.isDataChannelOpen) "OPEN" else "CONNECTING"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Switch(
                    checked = uiState.isRemoteControlApproved,
                    onCheckedChange = onSetRemoteControlApproved,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianBg,
                        checkedTrackColor = AmberWarning
                    ),
                    modifier = Modifier.testTag("approve_remote_control_switch")
                )
            }

            if (uiState.isRemoteControlApproved) {
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onStopRemoteControl,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("stop_control_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberWarning,
                        contentColor = ObsidianBg
                    )
                ) {
                    Icon(Icons.Default.PanTool, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("STOP CONTROL IMMEDIATELY", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    Button(
        onClick = onStopSharing,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("stop_sharing_button"),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = RoseAlert,
            contentColor = TextPrimary
        )
    ) {
        Icon(Icons.Default.StopCircle, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("STOP SHARING", fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun ViewerSessionPanel(
    session: ScreenSession,
    peerName: String,
    uiState: MainUiState,
    remoteVideoTrack: VideoTrack?,
    eglContext: EglBase.Context?,
    onRequestRemoteControl: () -> Unit,
    onSendRemoteCommand: (RemoteControlCommand) -> Unit,
    onStopViewing: () -> Unit
) {
    val context = LocalContext.current
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragEnd by remember { mutableStateOf<Offset?>(null) }

    VipCard(highlight = true, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Viewing @$peerName",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            StatusPill(
                label = if (session.remoteControlApproved) "CONTROL APPROVED" else "VIEW ONLY",
                dotColor = if (session.remoteControlApproved) EmeraldSuccess else SoftLilac,
                containerColor = if (session.remoteControlApproved) EmeraldSurface else CardHighlight
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "WebRTC ICE: ${uiState.iceState?.name ?: "CONNECTING"} • Channel: ${if (uiState.isDataChannelOpen) "OPEN" else "WAIT"}",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
    }

    // Live WebRTC Video Viewport
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(9f / 16f)
            .clip(RoundedCornerShape(20.dp))
            .onSizeChanged { viewportSize = it }
            .pointerInput(session.remoteControlApproved, viewportSize) {
                if (!session.remoteControlApproved) return@pointerInput
                detectTapGestures { offset ->
                    if (viewportSize.width > 0 && viewportSize.height > 0) {
                        onSendRemoteCommand(
                            RemoteControlCommand(
                                type = RemoteCommandType.TAP,
                                startXNorm = (offset.x / viewportSize.width).coerceIn(0f, 1f),
                                startYNorm = (offset.y / viewportSize.height).coerceIn(0f, 1f)
                            )
                        )
                    }
                }
            }
            .pointerInput(session.remoteControlApproved, viewportSize) {
                if (!session.remoteControlApproved) return@pointerInput
                detectDragGestures(
                    onDragStart = { start ->
                        dragStart = start
                        dragEnd = start
                    },
                    onDrag = { change, _ ->
                        dragEnd = change.position
                    },
                    onDragEnd = {
                        val s = dragStart
                        val e = dragEnd
                        if (s != null && e != null && viewportSize.width > 0 && viewportSize.height > 0) {
                            onSendRemoteCommand(
                                RemoteControlCommand(
                                    type = RemoteCommandType.SWIPE,
                                    startXNorm = (s.x / viewportSize.width).coerceIn(0f, 1f),
                                    startYNorm = (s.y / viewportSize.height).coerceIn(0f, 1f),
                                    endXNorm = (e.x / viewportSize.width).coerceIn(0f, 1f),
                                    endYNorm = (e.y / viewportSize.height).coerceIn(0f, 1f),
                                    durationMs = 260L
                                )
                            )
                        }
                        dragStart = null
                        dragEnd = null
                    }
                )
            },
        color = Color.Black,
        border = BorderStroke(
            width = 1.5.dp,
            color = if (session.remoteControlApproved) EmeraldSuccess else PurpleBorder
        )
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (remoteVideoTrack != null && eglContext != null) {
                val renderer = remember {
                    SurfaceViewRenderer(context).apply {
                        init(eglContext, null)
                        setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FIT)
                        setMirror(false)
                        setEnableHardwareScaler(true)
                    }
                }
                DisposableEffect(remoteVideoTrack, renderer) {
                    remoteVideoTrack.addSink(renderer)
                    onDispose {
                        runCatching { remoteVideoTrack.removeSink(renderer) }
                        runCatching { renderer.release() }
                    }
                }
                AndroidView(
                    factory = { renderer },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    CircularProgressIndicator(color = ElectricPurple)
                    Text(
                        text = "Waiting for @$peerName's video stream...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftLilac
                    )
                }
            }
        }
    }

    if (session.remoteControlApproved) {
        VipCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Approved Remote Navigation",
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldSuccess
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onSendRemoteCommand(RemoteControlCommand(RemoteCommandType.GLOBAL_BACK)) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("remote_back_button"),
                    border = BorderStroke(1.dp, PurpleBorder)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("Back", color = TextPrimary)
                }
                OutlinedButton(
                    onClick = { onSendRemoteCommand(RemoteControlCommand(RemoteCommandType.GLOBAL_HOME)) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("remote_home_button"),
                    border = BorderStroke(1.dp, PurpleBorder)
                ) {
                    Icon(Icons.Default.Home, contentDescription = "Home", tint = TextPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("Home", color = TextPrimary)
                }
                OutlinedButton(
                    onClick = { onSendRemoteCommand(RemoteControlCommand(RemoteCommandType.GLOBAL_RECENTS)) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("remote_recents_button"),
                    border = BorderStroke(1.dp, PurpleBorder)
                ) {
                    Icon(Icons.Default.Apps, contentDescription = "Recents", tint = TextPrimary)
                    Spacer(Modifier.width(4.dp))
                    Text("Recents", color = TextPrimary)
                }
            }
        }
    } else {
        OutlinedButton(
            onClick = onRequestRemoteControl,
            enabled = !session.remoteControlRequested,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("request_control_button"),
            border = BorderStroke(1.dp, ElectricPurple)
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = SoftLilac)
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (session.remoteControlRequested) {
                    "Control Request Pending Approval..."
                } else {
                    "Request Remote Touch Control"
                },
                color = SoftLilac
            )
        }
    }

    Button(
        onClick = onStopViewing,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("stop_sharing_button"),
        colors = ButtonDefaults.buttonColors(
            containerColor = RoseAlert,
            contentColor = TextPrimary
        )
    ) {
        Icon(Icons.Default.StopCircle, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("END SESSION", fontWeight = FontWeight.Bold)
    }
}
