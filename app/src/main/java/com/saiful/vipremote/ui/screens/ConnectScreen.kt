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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.saiful.vipremote.data.model.ConnectedPeer
import com.saiful.vipremote.data.model.ConnectionRequest
import com.saiful.vipremote.data.model.RequestStatus
import com.saiful.vipremote.data.model.SearchUserResult
import com.saiful.vipremote.data.model.UiState
import com.saiful.vipremote.ui.components.EmptyStateCard
import com.saiful.vipremote.ui.components.PresenceBadge
import com.saiful.vipremote.ui.components.StatusPill
import com.saiful.vipremote.ui.components.VipCard
import com.saiful.vipremote.ui.components.vipFieldColors
import com.saiful.vipremote.ui.theme.AmberSurface
import com.saiful.vipremote.ui.theme.AmberWarning
import com.saiful.vipremote.ui.theme.CardHighlight
import com.saiful.vipremote.ui.theme.DeepViolet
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

@Composable
fun ConnectScreen(
    uiState: MainUiState,
    onSearchQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onSendRequest: (String, String) -> Unit,
    onRespondRequest: (ConnectionRequest, Boolean) -> Unit,
    onCancelOutgoingRequest: (String) -> Unit,
    onDisconnectPeer: (ConnectedPeer) -> Unit,
    onShareMyScreen: (ConnectedPeer) -> Unit,
    onRequestPeerScreen: (ConnectedPeer) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var peerToDisconnect by remember { mutableStateOf<ConnectedPeer?>(null) }

    val pendingIncoming = uiState.incomingRequests.count { it.status == RequestStatus.PENDING }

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
                text = "Connections",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val tabs = listOf(
                    "Search",
                    if (pendingIncoming > 0) "Requests ($pendingIncoming)" else "Requests",
                    "Peers (${uiState.connectedPeers.size})"
                )
                tabs.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = DeepViolet,
                            activeContentColor = TextPrimary,
                            inactiveContainerColor = ElevatedPanel,
                            inactiveContentColor = TextMuted
                        ),
                        modifier = Modifier.testTag("connect_tab_$index")
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }

            when (selectedTab) {
                0 -> SearchSection(
                    query = uiState.searchQuery,
                    searchState = uiState.searchState,
                    onQueryChange = onSearchQueryChange,
                    onSearch = onSearch,
                    onSendRequest = onSendRequest
                )
                1 -> RequestsSection(
                    incoming = uiState.incomingRequests,
                    outgoing = uiState.outgoingRequests,
                    onRespond = onRespondRequest,
                    onCancelOutgoing = onCancelOutgoingRequest
                )
                else -> ConnectedPeersSection(
                    peers = uiState.connectedPeers,
                    hasActiveSession = uiState.activeSession != null,
                    onShareMyScreen = onShareMyScreen,
                    onRequestPeerScreen = onRequestPeerScreen,
                    onRequestDisconnect = { peerToDisconnect = it }
                )
            }
        }
    }

    peerToDisconnect?.let { peer ->
        AlertDialog(
            onDismissRequest = { peerToDisconnect = null },
            containerColor = ElevatedPanel,
            title = {
                Text(
                    text = "Disconnect @${peer.peerUsername}?",
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "This removes the mutual connection and ends any active screen-sharing session with @${peer.peerUsername}.",
                    color = TextMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDisconnectPeer(peer)
                        peerToDisconnect = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseAlert),
                    modifier = Modifier.testTag("disconnect_confirm_button")
                ) {
                    Text("Disconnect", color = TextPrimary)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { peerToDisconnect = null }) {
                    Text("Cancel", color = SoftLilac)
                }
            }
        )
    }
}

@Composable
private fun SearchSection(
    query: String,
    searchState: UiState<SearchUserResult>,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onSendRequest: (String, String) -> Unit
) {
    VipCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Find User by Unique Username",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Enter the exact lowercase username (3–20 characters).",
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = {
                    onQueryChange(it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' })
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("search_user_input"),
                singleLine = true,
                label = { Text("Username") },
                prefix = { Text("@", color = SoftLilac) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                shape = RoundedCornerShape(14.dp),
                colors = vipFieldColors()
            )
            Button(
                onClick = onSearch,
                modifier = Modifier
                    .height(54.dp)
                    .testTag("search_user_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricPurple,
                    contentColor = ObsidianBg
                )
            ) {
                Text("Find", fontWeight = FontWeight.Bold)
            }
        }
    }

    when (searchState) {
        UiState.Idle -> {
            EmptyStateCard(
                icon = Icons.Default.PersonSearch,
                title = "Search for a Peer",
                subtitle = "Users must accept your request before any screen share can begin."
            )
        }
        UiState.Loading -> {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = ElectricPurple,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Text("Looking up username...", color = SoftLilac)
                }
            }
        }
        is UiState.Error -> {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = RoseSurface,
                border = BorderStroke(1.dp, RoseAlert.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = searchState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = RoseAlert,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        is UiState.Success -> {
            val user = searchState.data
            VipCard(highlight = true, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "@${user.username}",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        PresenceBadge(state = user.presence)
                    }

                    when {
                        user.isAlreadyConnected -> {
                            StatusPill(
                                label = "CONNECTED",
                                dotColor = EmeraldSuccess,
                                containerColor = EmeraldSurface
                            )
                        }
                        user.hasPendingRequest -> {
                            StatusPill(
                                label = "PENDING",
                                dotColor = AmberWarning,
                                containerColor = AmberSurface
                            )
                        }
                        else -> {
                            Button(
                                onClick = { onSendRequest(user.uid, user.username) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("send_request_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricPurple,
                                    contentColor = ObsidianBg
                                )
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Connect", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestsSection(
    incoming: List<ConnectionRequest>,
    outgoing: List<ConnectionRequest>,
    onRespond: (ConnectionRequest, Boolean) -> Unit,
    onCancelOutgoing: (String) -> Unit
) {
    Text(
        text = "INCOMING REQUESTS",
        style = MaterialTheme.typography.labelMedium,
        color = SoftLilac
    )
    if (incoming.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Default.PersonAdd,
            title = "No Incoming Requests",
            subtitle = "Requests sent to your username appear here in real time."
        )
    } else {
        incoming.forEach { request ->
            VipCard(highlight = request.status == RequestStatus.PENDING, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "@${request.fromUsername}",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Wants to connect with you",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    }
                    RequestStatusBadge(request.status)
                }

                if (request.status == RequestStatus.PENDING) {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onRespond(request, true) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("accept_request_${request.fromUid}"),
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
                            onClick = { onRespond(request, false) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("reject_request_${request.fromUid}"),
                            border = BorderStroke(1.dp, RoseAlert.copy(alpha = 0.7f))
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, tint = RoseAlert, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reject", color = RoseAlert)
                        }
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(8.dp))
    Text(
        text = "OUTGOING REQUESTS",
        style = MaterialTheme.typography.labelMedium,
        color = SoftLilac
    )
    if (outgoing.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Default.Search,
            title = "No Outgoing Requests",
            subtitle = "Use Search to invite another user by their username."
        )
    } else {
        outgoing.forEach { request ->
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "@${request.toUsername}",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Connection invite",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    }
                    RequestStatusBadge(request.status)
                }
                if (request.status == RequestStatus.PENDING) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { onCancelOutgoing(request.toUid) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("cancel_outgoing_${request.toUid}"),
                        border = BorderStroke(1.dp, PurpleBorder)
                    ) {
                        Text("Cancel Request", color = SoftLilac)
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestStatusBadge(status: RequestStatus) {
    val (label, color, bg) = when (status) {
        RequestStatus.PENDING -> Triple("PENDING", AmberWarning, AmberSurface)
        RequestStatus.ACCEPTED -> Triple("ACCEPTED", EmeraldSuccess, EmeraldSurface)
        RequestStatus.REJECTED -> Triple("REJECTED", RoseAlert, RoseSurface)
        RequestStatus.CANCELLED -> Triple("CANCELLED", TextMuted, ElevatedPanel)
        RequestStatus.DISCONNECTED -> Triple("DISCONNECTED", TextMuted, ElevatedPanel)
    }
    StatusPill(label = label, dotColor = color, containerColor = bg)
}

@Composable
private fun ConnectedPeersSection(
    peers: List<ConnectedPeer>,
    hasActiveSession: Boolean,
    onShareMyScreen: (ConnectedPeer) -> Unit,
    onRequestPeerScreen: (ConnectedPeer) -> Unit,
    onRequestDisconnect: (ConnectedPeer) -> Unit
) {
    if (peers.isEmpty()) {
        EmptyStateCard(
            icon = Icons.Default.Group,
            title = "No Connected Peers",
            subtitle = "Once a connection request is accepted, the user appears here."
        )
        return
    }

    peers.forEach { peer ->
        VipCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(CardHighlight),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = peer.peerUsername.take(2).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = SoftLilac
                        )
                    }
                    Column {
                        Text(
                            text = "@${peer.peerUsername}",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        PresenceBadge(state = peer.presence)
                    }
                }
                OutlinedButton(
                    onClick = { onRequestDisconnect(peer) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("disconnect_peer_${peer.peerUid}"),
                    border = BorderStroke(1.dp, RoseAlert.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Default.LinkOff, contentDescription = "Disconnect", tint = RoseAlert, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Disconnect", color = RoseAlert)
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onShareMyScreen(peer) },
                    enabled = !hasActiveSession,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("share_screen_${peer.peerUid}"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricPurple,
                        contentColor = ObsidianBg
                    )
                ) {
                    Icon(Icons.Default.ScreenShare, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share Screen", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onRequestPeerScreen(peer) },
                    enabled = !hasActiveSession,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("request_view_${peer.peerUid}"),
                    border = BorderStroke(1.dp, ElectricPurple)
                ) {
                    Icon(Icons.Default.Cast, contentDescription = null, tint = SoftLilac, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Request View", color = SoftLilac)
                }
            }
        }
    }
}
