package com.saiful.vipremote.data.model

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class UserProfile(
    val uid: String,
    val username: String,
    val createdAt: Long = 0L
)

enum class PresenceState(val wireValue: String) {
    ONLINE("online"),
    OFFLINE("offline"),
    IN_SESSION("in_session");

    companion object {
        fun fromWire(value: String?): PresenceState =
            entries.firstOrNull { it.wireValue == value } ?: OFFLINE
    }
}

enum class RequestStatus(val wireValue: String) {
    PENDING("pending"),
    ACCEPTED("accepted"),
    REJECTED("rejected"),
    CANCELLED("cancelled"),
    DISCONNECTED("disconnected");

    companion object {
        fun fromWire(value: String?): RequestStatus =
            entries.firstOrNull { it.wireValue == value } ?: PENDING
    }
}

data class ConnectionRequest(
    val id: String,
    val fromUid: String,
    val fromUsername: String,
    val toUid: String,
    val toUsername: String,
    val status: RequestStatus,
    val createdAt: Long
)

data class ConnectedPeer(
    val peerUid: String,
    val peerUsername: String,
    val connectedAt: Long,
    val presence: PresenceState = PresenceState.OFFLINE,
    val lastSeen: Long = 0L
)

data class SearchUserResult(
    val uid: String,
    val username: String,
    val presence: PresenceState,
    val isAlreadyConnected: Boolean,
    val hasPendingRequest: Boolean
)

enum class SessionStatus(val wireValue: String) {
    REQUESTED("requested"),
    ACCEPTED("accepted"),
    ACTIVE("active"),
    REJECTED("rejected"),
    ENDED("ended");

    companion object {
        fun fromWire(value: String?): SessionStatus =
            entries.firstOrNull { it.wireValue == value } ?: ENDED
    }
}

enum class SessionRole {
    SHARER,
    VIEWER
}

data class SessionInvite(
    val sessionId: String,
    val sharerUid: String,
    val sharerUsername: String,
    val viewerUid: String,
    val viewerUsername: String,
    val initiatedByUid: String,
    val status: SessionStatus,
    val createdAt: Long
)

data class ScreenSession(
    val sessionId: String,
    val sharerUid: String,
    val sharerUsername: String,
    val viewerUid: String,
    val viewerUsername: String,
    val initiatedByUid: String,
    val status: SessionStatus,
    val remoteControlRequested: Boolean = false,
    val remoteControlApproved: Boolean = false,
    val createdAt: Long = 0L
) {
    fun roleFor(uid: String): SessionRole =
        if (uid == sharerUid) SessionRole.SHARER else SessionRole.VIEWER

    fun peerUsernameFor(uid: String): String =
        if (uid == sharerUid) viewerUsername else sharerUsername
}

data class TurnConfig(
    val turnUrl: String = "",
    val turnUsername: String = "",
    val turnCredential: String = "",
    val useCustomTurn: Boolean = false
)

enum class RemoteCommandType {
    TAP,
    SWIPE,
    GLOBAL_BACK,
    GLOBAL_HOME,
    GLOBAL_RECENTS
}

data class RemoteControlCommand(
    val type: RemoteCommandType,
    val startXNorm: Float = 0f,
    val startYNorm: Float = 0f,
    val endXNorm: Float = 0f,
    val endYNorm: Float = 0f,
    val durationMs: Long = 180L
)
