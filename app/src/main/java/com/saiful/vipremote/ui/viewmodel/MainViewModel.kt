package com.saiful.vipremote.ui.viewmodel

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saiful.vipremote.SaifulVipRemoteApp
import com.saiful.vipremote.data.firebase.UsernameValidator
import com.saiful.vipremote.data.model.ConnectedPeer
import com.saiful.vipremote.data.model.ConnectionRequest
import com.saiful.vipremote.data.model.RemoteControlCommand
import com.saiful.vipremote.data.model.ScreenSession
import com.saiful.vipremote.data.model.SearchUserResult
import com.saiful.vipremote.data.model.SessionInvite
import com.saiful.vipremote.data.model.TurnConfig
import com.saiful.vipremote.data.model.UiState
import com.saiful.vipremote.data.model.UserProfile
import com.saiful.vipremote.service.RemoteControlAccessibilityService
import com.saiful.vipremote.service.ScreenShareServiceBridge
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.PeerConnection
import org.webrtc.VideoTrack

data class MainUiState(
    val isAuthLoading: Boolean = false,
    val isSessionInitialized: Boolean = false,
    val currentUser: UserProfile? = null,
    val authError: String? = null,
    val isRtdbConnected: Boolean = true,
    val statusBanner: String? = null,
    val isStatusError: Boolean = false,
    val searchQuery: String = "",
    val searchState: UiState<SearchUserResult> = UiState.Idle,
    val incomingRequests: List<ConnectionRequest> = emptyList(),
    val outgoingRequests: List<ConnectionRequest> = emptyList(),
    val connectedPeers: List<ConnectedPeer> = emptyList(),
    val sessionInvites: List<SessionInvite> = emptyList(),
    val activeSession: ScreenSession? = null,
    val awaitingProjectionConsent: Boolean = false,
    val iceState: PeerConnection.IceConnectionState? = null,
    val isCapturing: Boolean = false,
    val isDataChannelOpen: Boolean = false,
    val isServiceForegroundRunning: Boolean = false,
    val isAccessibilityEnabledInOs: Boolean = false,
    val isAccessibilityServiceBound: Boolean = false,
    val isRemoteControlApproved: Boolean = false,
    val turnConfig: TurnConfig = TurnConfig()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SaifulVipRemoteApp
    private val authRepo = app.authRepository
    private val dbRepo = app.databaseRepository
    private val settingsRepo = app.settingsRepository
    private val coordinator = app.sessionCoordinator

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val remoteVideoTrack: StateFlow<VideoTrack?> = coordinator.webRtc.remoteVideoTrack
    val eglContext: EglBase.Context?
        get() = coordinator.webRtc.eglContext

    private var userDataJobs = mutableListOf<Job>()

    init {
        refreshAccessibilityOsStatus()
        observeSettings()
        observeSessionCoordinator()
        observeAuthSession()
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsRepo.turnConfigFlow.collectLatest { config ->
                coordinator.updateTurnConfig(config)
                _uiState.update { it.copy(turnConfig = config) }
            }
        }
    }

    private fun observeSessionCoordinator() {
        viewModelScope.launch {
            coordinator.activeSession.collectLatest { session ->
                _uiState.update { it.copy(activeSession = session) }
            }
        }
        viewModelScope.launch {
            coordinator.awaitingProjectionConsent.collectLatest { awaiting ->
                _uiState.update { it.copy(awaitingProjectionConsent = awaiting) }
            }
        }
        viewModelScope.launch {
            coordinator.sessionError.collectLatest { err ->
                if (!err.isNullOrBlank()) {
                    showBanner(err, isError = true)
                    coordinator.clearSessionError()
                }
            }
        }
        viewModelScope.launch {
            coordinator.webRtc.iceState.collectLatest { ice ->
                _uiState.update { it.copy(iceState = ice) }
            }
        }
        viewModelScope.launch {
            coordinator.webRtc.isCapturing.collectLatest { cap ->
                _uiState.update { it.copy(isCapturing = cap) }
            }
        }
        viewModelScope.launch {
            coordinator.webRtc.isDataChannelOpen.collectLatest { open ->
                _uiState.update { it.copy(isDataChannelOpen = open) }
            }
        }
        viewModelScope.launch {
            ScreenShareServiceBridge.isRunning.collectLatest { running ->
                _uiState.update { it.copy(isServiceForegroundRunning = running) }
            }
        }
        viewModelScope.launch {
            RemoteControlAccessibilityService.isServiceBound.collectLatest { bound ->
                _uiState.update { it.copy(isAccessibilityServiceBound = bound) }
                refreshAccessibilityOsStatus()
            }
        }
        viewModelScope.launch {
            RemoteControlAccessibilityService.isControlApproved.collectLatest { approved ->
                _uiState.update { it.copy(isRemoteControlApproved = approved) }
            }
        }
    }

    private fun observeAuthSession() {
        viewModelScope.launch {
            authRepo.authStateFlow.collectLatest { firebaseUser ->
                cancelUserObservers()
                if (firebaseUser == null) {
                    coordinator.updateIdentity(null, null)
                    _uiState.update {
                        it.copy(
                            isSessionInitialized = true,
                            currentUser = null,
                            incomingRequests = emptyList(),
                            outgoingRequests = emptyList(),
                            connectedPeers = emptyList(),
                            sessionInvites = emptyList(),
                            searchState = UiState.Idle,
                            searchQuery = ""
                        )
                    }
                } else {
                    val profile = authRepo.loadCurrentProfile(firebaseUser.uid)
                        ?: UserProfile(
                            uid = firebaseUser.uid,
                            username = firebaseUser.email?.substringBefore("@") ?: "user"
                        )
                    coordinator.updateIdentity(profile.uid, profile.username)
                    _uiState.update {
                        it.copy(
                            isSessionInitialized = true,
                            currentUser = profile,
                            authError = null
                        )
                    }
                    startUserObservers(profile)
                }
            }
        }
    }

    private fun startUserObservers(profile: UserProfile) {
        userDataJobs += viewModelScope.launch {
            dbRepo.observeNetworkConnection(profile.uid, profile.username).collectLatest { online ->
                _uiState.update { it.copy(isRtdbConnected = online) }
            }
        }
        userDataJobs += viewModelScope.launch {
            dbRepo.observeIncomingRequests(profile.uid).collectLatest { list ->
                _uiState.update { it.copy(incomingRequests = list) }
            }
        }
        userDataJobs += viewModelScope.launch {
            dbRepo.observeOutgoingRequests(profile.uid).collectLatest { list ->
                _uiState.update { it.copy(outgoingRequests = list) }
            }
        }
        userDataJobs += viewModelScope.launch {
            dbRepo.observeConnectedPeers(profile.uid).collectLatest { peers ->
                _uiState.update { it.copy(connectedPeers = peers) }
            }
        }
        userDataJobs += viewModelScope.launch {
            dbRepo.observeSessionInvites(profile.uid).collectLatest { invites ->
                _uiState.update { it.copy(sessionInvites = invites) }
                // Auto-attach if an initiated/accepted session isn't attached yet
                val activeId = _uiState.value.activeSession?.sessionId
                if (activeId == null && invites.isNotEmpty()) {
                    val myInitiatedOrAccepted = invites.firstOrNull {
                        it.initiatedByUid == profile.uid || it.status.name != "REQUESTED"
                    }
                    if (myInitiatedOrAccepted != null) {
                        coordinator.attachToSession(myInitiatedOrAccepted.sessionId)
                    }
                }
            }
        }
    }

    private fun cancelUserObservers() {
        userDataJobs.forEach { it.cancel() }
        userDataJobs.clear()
    }

    fun signIn(username: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authError = null) }
            val result = authRepo.signIn(username, password)
            _uiState.update { state ->
                state.copy(
                    isAuthLoading = false,
                    authError = result.exceptionOrNull()?.message
                )
            }
        }
    }

    fun register(username: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, authError = null) }
            val result = authRepo.register(username, password)
            _uiState.update { state ->
                state.copy(
                    isAuthLoading = false,
                    authError = result.exceptionOrNull()?.message
                )
            }
        }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    fun signOut() {
        val uid = _uiState.value.currentUser?.uid
        coordinator.stopActiveSession()
        viewModelScope.launch {
            authRepo.signOut(uid)
            _uiState.update { it.copy(statusBanner = null) }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun searchUser() {
        val me = _uiState.value.currentUser ?: return
        val query = _uiState.value.searchQuery
        val err = UsernameValidator.validateUsername(query)
        if (err != null) {
            _uiState.update { it.copy(searchState = UiState.Error(err)) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(searchState = UiState.Loading) }
            val result = dbRepo.searchUserByUsername(me.uid, query)
            _uiState.update { state ->
                state.copy(
                    searchState = result.fold(
                        onSuccess = { UiState.Success(it) },
                        onFailure = { UiState.Error(it.message ?: "User not found.") }
                    )
                )
            }
        }
    }

    fun sendConnectionRequest(targetUid: String, targetUsername: String) {
        val me = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            val result = dbRepo.sendConnectionRequest(me.uid, me.username, targetUid, targetUsername)
            result.fold(
                onSuccess = {
                    showBanner("Connection request sent to @$targetUsername.", isError = false)
                    searchUser()
                },
                onFailure = { err ->
                    showBanner(err.message ?: "Could not send request.", isError = true)
                }
            )
        }
    }

    fun respondToConnectionRequest(request: ConnectionRequest, accept: Boolean) {
        val me = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            val result = dbRepo.respondToRequest(me.uid, me.username, request, accept)
            result.fold(
                onSuccess = {
                    val label = if (accept) "Connected with @${request.fromUsername}." else "Declined @${request.fromUsername}."
                    showBanner(label, isError = false)
                },
                onFailure = { err ->
                    showBanner(err.message ?: "Failed to update request.", isError = true)
                }
            )
        }
    }

    fun cancelOutgoingRequest(receiverUid: String) {
        val me = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            val result = dbRepo.cancelOutgoingRequest(me.uid, receiverUid)
            result.fold(
                onSuccess = { showBanner("Outgoing request cancelled.", isError = false) },
                onFailure = { err -> showBanner(err.message ?: "Failed to cancel request.", isError = true) }
            )
        }
    }

    fun disconnectPeer(peer: ConnectedPeer) {
        val me = _uiState.value.currentUser ?: return
        if (_uiState.value.activeSession?.let {
                it.sharerUid == peer.peerUid || it.viewerUid == peer.peerUid
            } == true
        ) {
            coordinator.stopActiveSession()
        }
        viewModelScope.launch {
            val result = dbRepo.disconnectPeer(me.uid, peer.peerUid)
            result.fold(
                onSuccess = { showBanner("Disconnected from @${peer.peerUsername}.", isError = false) },
                onFailure = { err -> showBanner(err.message ?: "Failed to disconnect.", isError = true) }
            )
        }
    }

    fun startShareMyScreenInvite(peer: ConnectedPeer) {
        val me = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            val result = dbRepo.createSessionInvite(
                sharerUid = me.uid,
                sharerUsername = me.username,
                viewerUid = peer.peerUid,
                viewerUsername = peer.peerUsername,
                initiatedByUid = me.uid
            )
            result.fold(
                onSuccess = { sessionId ->
                    coordinator.attachToSession(sessionId)
                    showBanner("Screen-share invite sent to @${peer.peerUsername}.", isError = false)
                },
                onFailure = { err -> showBanner(err.message ?: "Could not start session.", isError = true) }
            )
        }
    }

    fun requestToViewPeerScreen(peer: ConnectedPeer) {
        val me = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            val result = dbRepo.createSessionInvite(
                sharerUid = peer.peerUid,
                sharerUsername = peer.peerUsername,
                viewerUid = me.uid,
                viewerUsername = me.username,
                initiatedByUid = me.uid
            )
            result.fold(
                onSuccess = { sessionId ->
                    coordinator.attachToSession(sessionId)
                    showBanner("Screen-view request sent to @${peer.peerUsername}.", isError = false)
                },
                onFailure = { err -> showBanner(err.message ?: "Could not request screen.", isError = true) }
            )
        }
    }

    fun respondToSessionInvite(invite: SessionInvite, accept: Boolean) {
        viewModelScope.launch {
            val result = dbRepo.respondToSessionInvite(invite, accept)
            result.fold(
                onSuccess = {
                    if (accept) {
                        coordinator.attachToSession(invite.sessionId)
                    } else {
                        showBanner("Session request declined.", isError = false)
                    }
                },
                onFailure = { err ->
                    showBanner(err.message ?: "Failed to respond to session.", isError = true)
                }
            )
        }
    }

    fun attachSession(sessionId: String) {
        coordinator.attachToSession(sessionId)
    }

    fun onMediaProjectionResult(resultCode: Int, data: Intent?) {
        if (resultCode == android.app.Activity.RESULT_OK && data != null) {
            coordinator.onMediaProjectionGranted(resultCode, data)
        } else {
            coordinator.onMediaProjectionDenied()
        }
    }

    fun stopActiveSession() {
        coordinator.stopActiveSession()
        showBanner("Screen-sharing session ended.", isError = false)
    }

    fun dismissEndedSession() {
        coordinator.dismissEndedSession()
    }

    fun requestRemoteControl() {
        coordinator.requestRemoteControl()
        showBanner("Remote control request sent. Waiting for sharer approval.", isError = false)
    }

    fun setRemoteControlApproved(approved: Boolean) {
        coordinator.setRemoteControlApproved(approved)
    }

    fun stopRemoteControl() {
        coordinator.revokeRemoteControl()
        showBanner("Remote control immediately stopped.", isError = false)
    }

    fun sendRemoteCommand(command: RemoteControlCommand) {
        coordinator.sendRemoteCommand(command)
    }

    fun saveTurnConfig(config: TurnConfig) {
        viewModelScope.launch {
            settingsRepo.saveTurnConfig(config)
            showBanner("ICE / TURN configuration saved.", isError = false)
        }
    }

    fun refreshAccessibilityOsStatus() {
        val enabled = RemoteControlAccessibilityService.isAccessibilityEnabledInSettings(app)
        _uiState.update { it.copy(isAccessibilityEnabledInOs = enabled) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private fun showBanner(message: String, isError: Boolean) {
        _uiState.update { it.copy(statusBanner = message, isStatusError = isError) }
    }
}
