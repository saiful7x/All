package com.saiful.vipremote.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saiful.vipremote.data.model.PresenceState
import com.saiful.vipremote.data.model.ScreenSession
import com.saiful.vipremote.data.model.SessionRole
import com.saiful.vipremote.data.model.SessionStatus
import com.saiful.vipremote.ui.theme.AmberSurface
import com.saiful.vipremote.ui.theme.AmberWarning
import com.saiful.vipremote.ui.theme.CardHighlight
import com.saiful.vipremote.ui.theme.DeepViolet
import com.saiful.vipremote.ui.theme.ElectricPurple
import com.saiful.vipremote.ui.theme.ElevatedPanel
import com.saiful.vipremote.ui.theme.EmeraldSuccess
import com.saiful.vipremote.ui.theme.EmeraldSurface
import com.saiful.vipremote.ui.theme.PurpleBorder
import com.saiful.vipremote.ui.theme.RoseAlert
import com.saiful.vipremote.ui.theme.RoseSurface
import com.saiful.vipremote.ui.theme.SoftLilac
import com.saiful.vipremote.ui.theme.TextMuted
import com.saiful.vipremote.ui.theme.TextPrimary

@Composable
fun vipFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ElectricPurple,
    unfocusedBorderColor = PurpleBorder,
    focusedLabelColor = SoftLilac,
    unfocusedLabelColor = TextMuted,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = SoftLilac,
    focusedLeadingIconColor = SoftLilac,
    unfocusedLeadingIconColor = TextMuted,
    focusedTrailingIconColor = SoftLilac,
    unfocusedTrailingIconColor = TextMuted
)

@Composable
fun VipCard(
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) CardHighlight else ElevatedPanel
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (highlight) ElectricPurple.copy(alpha = 0.55f) else PurpleBorder
        ),
        content = {
            Column(
                modifier = Modifier.padding(18.dp),
                content = content
            )
        }
    )
}

@Composable
fun StatusPill(
    label: String,
    dotColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = dotColor
            )
        }
    }
}

@Composable
fun PresenceBadge(state: PresenceState) {
    val (label, dot, bg) = when (state) {
        PresenceState.ONLINE -> Triple("ONLINE", EmeraldSuccess, EmeraldSurface)
        PresenceState.IN_SESSION -> Triple("IN SESSION", AmberWarning, AmberSurface)
        PresenceState.OFFLINE -> Triple("OFFLINE", TextMuted, ElevatedPanel)
    }
    StatusPill(label = label, dotColor = dot, containerColor = bg)
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    VipCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(DeepViolet.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SoftLilac,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }
    }
}

@Composable
fun OfflineWarningBanner(visible: Boolean) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically(),
        exit = fadeOut() + slideOutVertically()
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            shape = RoundedCornerShape(14.dp),
            color = AmberSurface,
            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.WifiOff,
                    contentDescription = "Offline",
                    tint = AmberWarning,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Reconnecting to Firebase Realtime Database...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AmberWarning
                )
            }
        }
    }
}

@Composable
fun ActiveSessionTopBanner(
    session: ScreenSession?,
    myUid: String,
    isControlApproved: Boolean,
    onOpenSession: () -> Unit,
    onStopSharing: () -> Unit
) {
    val show = session != null && (session.status == SessionStatus.ACTIVE || session.status == SessionStatus.ACCEPTED)
    AnimatedVisibility(
        visible = show,
        enter = fadeIn() + slideInVertically(),
        exit = fadeOut() + slideOutVertically()
    ) {
        if (session == null) return@AnimatedVisibility
        val role = session.roleFor(myUid)
        val peerName = session.peerUsernameFor(myUid)
        val bannerBrush = Brush.horizontalGradient(
            listOf(DeepViolet, Color(0xFF4C1D95))
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenSession)
                .testTag("active_session_banner"),
            color = Color.Transparent,
            border = BorderStroke(1.dp, ElectricPurple)
        ) {
            Row(
                modifier = Modifier
                    .background(bannerBrush)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.FiberManualRecord,
                    contentDescription = "Active session",
                    tint = if (isControlApproved) AmberWarning else EmeraldSuccess,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (role == SessionRole.SHARER) {
                            "Sharing screen with @$peerName"
                        } else {
                            "Viewing @$peerName's screen"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isControlApproved) {
                            "Remote interaction ACTIVE • Tap to manage"
                        } else {
                            "Tap to open live session controls"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftLilac
                    )
                }
                IconButton(
                    onClick = onStopSharing,
                    modifier = Modifier.testTag("banner_stop_sharing_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.StopCircle,
                        contentDescription = "Stop sharing",
                        tint = RoseAlert
                    )
                }
            }
        }
    }
}

@Composable
fun FeedbackBanner(
    message: String?,
    isError: Boolean,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn() + slideInVertically(),
        exit = fadeOut() + slideOutVertically()
    ) {
        if (message.isNullOrBlank()) return@AnimatedVisibility
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            shape = RoundedCornerShape(14.dp),
            color = if (isError) RoseSurface else EmeraldSurface,
            border = BorderStroke(
                1.dp,
                if (isError) RoseAlert.copy(alpha = 0.6f) else EmeraldSuccess.copy(alpha = 0.55f)
            )
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isError) RoseAlert else EmeraldSuccess,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss message",
                        tint = if (isError) RoseAlert else EmeraldSuccess,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AccessibilityConsentDialog(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedPanel,
        icon = {
            Icon(
                imageVector = Icons.Default.AccessibilityNew,
                contentDescription = null,
                tint = SoftLilac
            )
        },
        title = {
            Text(
                text = "Optional Remote Interaction Permission",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "SAIFUL VIP REMOTE only uses Android Accessibility Service to perform taps, swipes, and Back/Home/Recents actions sent by your connected helper.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CardHighlight,
                    border = BorderStroke(1.dp, PurpleBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "• Disabled by default on every session\n• Never reads screen text or passwords\n• You can tap STOP CONTROL or STOP SHARING at any instant",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftLilac
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenSettings,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple),
                modifier = Modifier.testTag("open_accessibility_settings_button")
            ) {
                Text("Open Accessibility Settings")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, PurpleBorder)
            ) {
                Text("Not Now", color = SoftLilac)
            }
        }
    )
}
