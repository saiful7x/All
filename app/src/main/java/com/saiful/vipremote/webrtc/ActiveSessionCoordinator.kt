package com.saiful.vipremote.webrtc

import android.content.Context
import android.content.Intent
import com.saiful.vipremote.data.firebase.RemoteDatabaseRepository
import com.saiful.vipremote.data.model.PresenceState
import com.saiful.vipremote.data.model.RemoteControlCommand
import com.saiful.vipremote.data.model.ScreenSession
import com.saiful.vipremote.data.model.SessionRole
import com.saiful.vipremote.data.model.SessionStatus
import com.saiful.vipremote.data.model.TurnConfig
import com.saiful.vipremote.service.RemoteControlAccessibilityService
import com.saiful.vipremote.service.ScreenShareService
import com.saiful.vipremote.service.ScreenShareServiceBridge
import com.saiful.vipremote.service.ScreenShareServiceEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Application-scoped session coordinator so active MediaProjection screen sharing,
 * WebRTC signaling, and notification STOP actions survive screen rotation or app backgrounding.
 */
class ActiveSessionCoordinator(
    private val appContext: Context,
    private val dbRepo: RemoteDatabaseRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val webRtc = WebRtcSessionManager(appContext)

    private val _activeSession = MutableStateFlow<ScreenSession?>(null)
    val activeSession: StateFlow<ScreenSession?> = _activeSession.asStateFlow()

    private val _sessionError = MutableStateFlow<String?>(null)
    val sessionError: StateFlow<String?> = _sessionError.asStateFlow()

    private val _awaitingProjectionConsent = MutableStateFlow(false)
    val awaitingProjectionConsent: StateFlow<Boolean> = _awaitingProjectionConsent.asStateFlow()

    private var currentUid: String? = null
    private var currentUsername: String? = null
    private var currentTurnConfig: TurnConfig = TurnConfig()

    private var sessionWatchJob: Job? = null
    private var offerWatchJob: Job? = null
    private var answerWatchJob: Job? = null
    private var iceWatchJob: Job? = null
    private var localIceJob: Job? = null
    private var commandJob: Job? = null

    private var hasStartedWebRtcForSessionId: String? = null
    private var sentOfferForSessionId: String? = null
    private var handledOfferForSessionId: String? = null

    init {
        scope.launch {
            ScreenShareServiceBridge.events.collect { event ->
                when (event) {
                    is ScreenShareServiceEvent.StartCaptureRequested -> {
                        startSharerWebRtcCapture(event.permissionData)
                    }
                    is ScreenShareServiceEvent.StopSharingRequested -> {
                        stopActiveSession()
                    }
                    is ScreenShareServiceEvent.StopControlRequested -> {
                        revokeRemoteControl()
                    }
                }
            }
        }

        scope.launch {
            webRtc.systemProjectionStopped.collect {
                stopActiveSession()
            }
        }

        scope.launch {
            webRtc.errors.collect { msg ->
                _sessionError.value = msg
            }
        }
    }

    fun updateIdentity(uid: String?, username: String?) {
        currentUid = uid
        currentUsername = username
    }

    fun updateTurnConfig(turnConfig: TurnConfig) {
        currentTurnConfig = turnConfig
    }

    fun clearSessionError() {
        _sessionError.value = null
    }

    fun attachToSession(sessionId: String) {
        val uid = currentUid ?: return
        if (_activeSession.value?.sessionId == sessionId && sessionWatchJob?.isActive == true) return

        cancelSignalingJobs()
        hasStartedWebRtcForSessionId = null
        sentOfferForSessionId = null
        handledOfferForSessionId = null
        _sessionError.value = null
        RemoteControlAccessibilityService.setSessionControlApproved(false)

        sessionWatchJob = scope.launch {
            dbRepo.observeSession(sessionId).collectLatest { session ->
                if (session == null) {
                    teardownLocalMediaOnly()
                    _activeSession.value = null
                    return@collectLatest
                }

                _activeSession.value = session
                val role = session.roleFor(uid)

                // Sync Accessibility gesture gate strictly with sharer approval
                if (role == SessionRole.SHARER) {
                    val approved = session.status == SessionStatus.ACTIVE &&
                        session.remoteControlApproved &&
                        RemoteControlAccessibilityService.isServiceBound.value
                    RemoteControlAccessibilityService.setSessionControlApproved(approved)
                    ScreenShareService.updateNotification(
                        appContext,
                        session.viewerUsername,
                        approved
                    )
                }

                when (session.status) {
                    SessionStatus.REQUESTED -> {
                        _awaitingProjectionConsent.value = false
                    }
                    SessionStatus.ACCEPTED -> {
                        if (role == SessionRole.SHARER && hasStartedWebRtcForSessionId != session.sessionId) {
                            _awaitingProjectionConsent.value = true
                        } else if (role == SessionRole.VIEWER && hasStartedWebRtcForSessionId != session.sessionId) {
                            startViewerWebRtc(session)
                        }
                    }
                    SessionStatus.ACTIVE -> {
                        _awaitingProjectionConsent.value = false
                        if (role == SessionRole.VIEWER && hasStartedWebRtcForSessionId != session.sessionId) {
                            startViewerWebRtc(session)
                        }
                    }
                    SessionStatus.REJECTED, SessionStatus.ENDED -> {
                        _awaitingProjectionConsent.value = false
                        teardownLocalMediaOnly()
                        currentUsername?.let { uname ->
                            dbRepo.updatePresenceState(uid, uname, PresenceState.ONLINE)
                        }
                    }
                }
            }
        }
    }

    fun onMediaProjectionGranted(resultCode: Int, data: Intent) {
        val session = _activeSession.value ?: return
        _awaitingProjectionConsent.value = false
        ScreenShareService.start(appContext, resultCode, data, session.viewerUsername)
    }

    fun onMediaProjectionDenied() {
        _awaitingProjectionConsent.value = false
        _sessionError.value = "Screen-capture permission was declined. Session ended."
        stopActiveSession()
    }

    private fun startSharerWebRtcCapture(permissionData: Intent) {
        val session = _activeSession.value ?: return
        val uid = currentUid ?: return
        if (hasStartedWebRtcForSessionId == session.sessionId) return
        hasStartedWebRtcForSessionId = session.sessionId

        if (!webRtc.initPeerConnection(currentTurnConfig, isSharer = true)) {
            stopActiveSession()
            return
        }
        if (!webRtc.startScreenCapture(permissionData)) {
            stopActiveSession()
            return
        }

        startCommonSignaling(session.sessionId, localRoleKey = "sharer", peerRoleKey = "viewer")

        commandJob = scope.launch {
            webRtc.incomingCommands.collect { command ->
                val latest = _activeSession.value
                if (latest?.status == SessionStatus.ACTIVE && latest.remoteControlApproved) {
                    RemoteControlAccessibilityService.executeCommand(command)
                }
            }
        }

        answerWatchJob = scope.launch {
            dbRepo.observeSdpAnswer(session.sessionId).collect { answer ->
                if (answer != null) {
                    webRtc.setRemoteAnswer(answer)
                }
            }
        }

        if (sentOfferForSessionId != session.sessionId) {
            sentOfferForSessionId = session.sessionId
            webRtc.createOffer { offer ->
                scope.launch {
                    dbRepo.sendSdpOffer(session.sessionId, offer)
                    dbRepo.markSessionActive(session.sessionId, session.sharerUid, session.viewerUid)
                    currentUsername?.let { uname ->
                        dbRepo.updatePresenceState(uid, uname, PresenceState.IN_SESSION)
                    }
                }
            }
        }
    }

    private fun startViewerWebRtc(session: ScreenSession) {
        val uid = currentUid ?: return
        if (hasStartedWebRtcForSessionId == session.sessionId) return
        hasStartedWebRtcForSessionId = session.sessionId

        if (!webRtc.initPeerConnection(currentTurnConfig, isSharer = false)) {
            stopActiveSession()
            return
        }

        startCommonSignaling(session.sessionId, localRoleKey = "viewer", peerRoleKey = "sharer")

        offerWatchJob = scope.launch {
            dbRepo.observeSdpOffer(session.sessionId).collect { offer ->
                if (offer != null && handledOfferForSessionId != session.sessionId) {
                    handledOfferForSessionId = session.sessionId
                    webRtc.handleRemoteOfferAndCreateAnswer(offer) { answer ->
                        scope.launch {
                            dbRepo.sendSdpAnswer(session.sessionId, answer)
                            currentUsername?.let { uname ->
                                dbRepo.updatePresenceState(uid, uname, PresenceState.IN_SESSION)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startCommonSignaling(sessionId: String, localRoleKey: String, peerRoleKey: String) {
        localIceJob = scope.launch {
            webRtc.localIceCandidates.collect { candidate ->
                dbRepo.addIceCandidate(sessionId, localRoleKey, candidate)
            }
        }
        iceWatchJob = scope.launch {
            dbRepo.observeIceCandidates(sessionId, peerRoleKey).collect { candidate ->
                webRtc.addRemoteIceCandidate(candidate)
            }
        }
    }

    fun sendRemoteCommand(command: RemoteControlCommand) {
        val session = _activeSession.value ?: return
        val uid = currentUid ?: return
        if (session.roleFor(uid) != SessionRole.VIEWER) return
        if (!session.remoteControlApproved) return
        webRtc.sendRemoteCommand(command)
    }

    fun requestRemoteControl() {
        val session = _activeSession.value ?: return
        scope.launch {
            dbRepo.setRemoteControlRequested(session.sessionId, true)
        }
    }

    fun setRemoteControlApproved(approved: Boolean) {
        val session = _activeSession.value ?: return
        val uid = currentUid ?: return
        if (session.roleFor(uid) != SessionRole.SHARER) return
        if (approved && !RemoteControlAccessibilityService.isServiceBound.value) {
            _sessionError.value = "Enable SAIFUL VIP Remote Control in Accessibility Settings first."
            return
        }
        RemoteControlAccessibilityService.setSessionControlApproved(approved)
        ScreenShareService.updateNotification(appContext, session.viewerUsername, approved)
        scope.launch {
            dbRepo.setRemoteControlApproved(session.sessionId, approved)
        }
    }

    fun revokeRemoteControl() {
        setRemoteControlApproved(false)
    }

    fun stopActiveSession() {
        val session = _activeSession.value
        val uid = currentUid
        val uname = currentUsername

        teardownLocalMediaOnly()

        if (session != null) {
            scope.launch {
                dbRepo.endSession(session.sessionId, session.sharerUid, session.viewerUid)
                if (uid != null && uname != null) {
                    dbRepo.updatePresenceState(uid, uname, PresenceState.ONLINE)
                }
            }
        }
    }

    fun dismissEndedSession() {
        if (_activeSession.value?.status == SessionStatus.ENDED ||
            _activeSession.value?.status == SessionStatus.REJECTED
        ) {
            cancelSignalingJobs()
            _activeSession.value = null
        }
    }

    private fun teardownLocalMediaOnly() {
        RemoteControlAccessibilityService.setSessionControlApproved(false)
        _awaitingProjectionConsent.value = false
        hasStartedWebRtcForSessionId = null
        sentOfferForSessionId = null
        handledOfferForSessionId = null
        offerWatchJob?.cancel()
        answerWatchJob?.cancel()
        iceWatchJob?.cancel()
        localIceJob?.cancel()
        commandJob?.cancel()
        webRtc.release()
        ScreenShareService.stop(appContext)
    }

    private fun cancelSignalingJobs() {
        sessionWatchJob?.cancel()
        offerWatchJob?.cancel()
        answerWatchJob?.cancel()
        iceWatchJob?.cancel()
        localIceJob?.cancel()
        commandJob?.cancel()
    }
}
