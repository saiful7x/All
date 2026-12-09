package com.saiful.vipremote.data.firebase

import android.util.Log
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import com.saiful.vipremote.data.model.ConnectedPeer
import com.saiful.vipremote.data.model.ConnectionRequest
import com.saiful.vipremote.data.model.PresenceState
import com.saiful.vipremote.data.model.RequestStatus
import com.saiful.vipremote.data.model.ScreenSession
import com.saiful.vipremote.data.model.SearchUserResult
import com.saiful.vipremote.data.model.SessionInvite
import com.saiful.vipremote.data.model.SessionStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await
import org.webrtc.IceCandidate
import org.webrtc.SessionDescription

class RemoteDatabaseRepository(
    private val database: FirebaseDatabase = FirebaseDatabase.getInstance()
) {
    private val rootRef: DatabaseReference = database.reference

    companion object {
        private const val TAG = "SaifulRtdbRepo"
    }

    fun observeNetworkConnection(uid: String, username: String): Flow<Boolean> = callbackFlow {
        val connectedRef = database.getReference(".info/connected")
        val presenceRef = rootRef.child("presence").child(uid)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val connected = snapshot.getValue(Boolean::class.java) ?: false
                trySend(connected)
                if (connected) {
                    presenceRef.onDisconnect().updateChildren(
                        mapOf(
                            "username" to username,
                            "state" to PresenceState.OFFLINE.wireValue,
                            "lastSeen" to ServerValue.TIMESTAMP
                        )
                    )
                    presenceRef.updateChildren(
                        mapOf(
                            "username" to username,
                            "state" to PresenceState.ONLINE.wireValue,
                            "lastSeen" to ServerValue.TIMESTAMP
                        )
                    )
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Connection observer cancelled: ${error.code}")
                trySend(false)
            }
        }
        connectedRef.addValueEventListener(listener)
        awaitClose { connectedRef.removeEventListener(listener) }
    }

    suspend fun updatePresenceState(uid: String, username: String, state: PresenceState) {
        runCatching {
            rootRef.child("presence").child(uid).updateChildren(
                mapOf(
                    "username" to username,
                    "state" to state.wireValue,
                    "lastSeen" to ServerValue.TIMESTAMP
                )
            ).await()
        }
    }

    suspend fun searchUserByUsername(myUid: String, rawQuery: String): Result<SearchUserResult> {
        val errorMsg = UsernameValidator.validateUsername(rawQuery)
        if (errorMsg != null) return Result.failure(IllegalArgumentException(errorMsg))

        val clean = UsernameValidator.normalize(rawQuery)
        return try {
            val targetUid = rootRef.child("usernameIndex").child(clean).get().await()
                .getValue(String::class.java)
                ?: return Result.failure(IllegalStateException("No user found with username @$clean."))

            if (targetUid == myUid) {
                return Result.failure(IllegalArgumentException("That is your own username."))
            }

            val presenceSnap = rootRef.child("presence").child(targetUid).get().await()
            val presence = PresenceState.fromWire(presenceSnap.child("state").getValue(String::class.java))
            val isConnected = rootRef.child("connections").child(myUid).child(targetUid).get().await().exists()

            val outgoingStatus = rootRef.child("requests").child(targetUid).child(myUid)
                .child("status").get().await().getValue(String::class.java)
            val incomingStatus = rootRef.child("requests").child(myUid).child(targetUid)
                .child("status").get().await().getValue(String::class.java)

            val hasPending = outgoingStatus == RequestStatus.PENDING.wireValue ||
                incomingStatus == RequestStatus.PENDING.wireValue

            Result.success(
                SearchUserResult(
                    uid = targetUid,
                    username = clean,
                    presence = presence,
                    isAlreadyConnected = isConnected,
                    hasPendingRequest = hasPending
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "User search failed: ${e.javaClass.simpleName}")
            Result.failure(IllegalStateException(e.message ?: "Search failed. Check your connection."))
        }
    }

    suspend fun sendConnectionRequest(
        myUid: String,
        myUsername: String,
        targetUid: String,
        targetUsername: String
    ): Result<Unit> {
        if (myUid == targetUid) {
            return Result.failure(IllegalArgumentException("You cannot send a request to yourself."))
        }
        return try {
            val alreadyConnected = rootRef.child("connections").child(myUid).child(targetUid).get().await().exists()
            if (alreadyConnected) {
                return Result.failure(IllegalStateException("You are already connected with @$targetUsername."))
            }

            val existingOutgoing = rootRef.child("requests").child(targetUid).child(myUid)
                .child("status").get().await().getValue(String::class.java)
            if (existingOutgoing == RequestStatus.PENDING.wireValue) {
                return Result.failure(IllegalStateException("A request to @$targetUsername is already pending."))
            }
            if (existingOutgoing == RequestStatus.ACCEPTED.wireValue) {
                return Result.failure(IllegalStateException("You are already connected with @$targetUsername."))
            }

            val existingIncoming = rootRef.child("requests").child(myUid).child(targetUid)
                .child("status").get().await().getValue(String::class.java)
            if (existingIncoming == RequestStatus.PENDING.wireValue) {
                return Result.failure(IllegalStateException("@$targetUsername already sent you a pending request. Check Incoming Requests."))
            }

            val payload = mapOf(
                "fromUid" to myUid,
                "fromUsername" to myUsername,
                "toUid" to targetUid,
                "toUsername" to targetUsername,
                "status" to RequestStatus.PENDING.wireValue,
                "createdAt" to ServerValue.TIMESTAMP
            )

            rootRef.child("requests").child(targetUid).child(myUid).setValue(payload).await()
            rootRef.child("outgoingRequests").child(myUid).child(targetUid).setValue(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Send request failed: ${e.javaClass.simpleName}")
            Result.failure(IllegalStateException(e.message ?: "Could not send connection request."))
        }
    }

    fun observeIncomingRequests(myUid: String): Flow<List<ConnectionRequest>> = callbackFlow {
        val ref = rootRef.child("requests").child(myUid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { parseRequest(it) }
                    .sortedByDescending { it.createdAt }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Incoming requests cancelled: ${error.code}")
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeOutgoingRequests(myUid: String): Flow<List<ConnectionRequest>> = callbackFlow {
        val ref = rootRef.child("outgoingRequests").child(myUid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { parseRequest(it) }
                    .sortedByDescending { it.createdAt }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Outgoing requests cancelled: ${error.code}")
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun respondToRequest(
        myUid: String,
        myUsername: String,
        request: ConnectionRequest,
        accept: Boolean
    ): Result<Unit> {
        return try {
            val newStatus = if (accept) RequestStatus.ACCEPTED.wireValue else RequestStatus.REJECTED.wireValue
            rootRef.child("requests").child(myUid).child(request.fromUid)
                .child("status").setValue(newStatus).await()

            runCatching {
                rootRef.child("outgoingRequests").child(request.fromUid).child(myUid)
                    .child("status").setValue(newStatus).await()
            }

            if (accept) {
                val now = ServerValue.TIMESTAMP
                rootRef.child("connections").child(myUid).child(request.fromUid).setValue(
                    mapOf(
                        "peerUid" to request.fromUid,
                        "peerUsername" to request.fromUsername,
                        "connectedAt" to now
                    )
                ).await()
                rootRef.child("connections").child(request.fromUid).child(myUid).setValue(
                    mapOf(
                        "peerUid" to myUid,
                        "peerUsername" to myUsername,
                        "connectedAt" to now
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Respond to request failed: ${e.javaClass.simpleName}")
            Result.failure(IllegalStateException(e.message ?: "Could not update request."))
        }
    }

    suspend fun cancelOutgoingRequest(myUid: String, receiverUid: String): Result<Unit> {
        return try {
            val cancelled = RequestStatus.CANCELLED.wireValue
            runCatching {
                rootRef.child("requests").child(receiverUid).child(myUid)
                    .child("status").setValue(cancelled).await()
            }
            rootRef.child("outgoingRequests").child(myUid).child(receiverUid)
                .child("status").setValue(cancelled).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Could not cancel request."))
        }
    }

    fun observeConnectedPeers(myUid: String): Flow<List<ConnectedPeer>> {
        val connectionsFlow: Flow<List<ConnectedPeer>> = callbackFlow {
            val ref = rootRef.child("connections").child(myUid)
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val peers = snapshot.children.mapNotNull { child ->
                        val peerUid = child.child("peerUid").getValue(String::class.java) ?: child.key ?: return@mapNotNull null
                        val peerUsername = child.child("peerUsername").getValue(String::class.java) ?: "user"
                        val connectedAt = child.child("connectedAt").getValue(Long::class.java) ?: 0L
                        ConnectedPeer(peerUid = peerUid, peerUsername = peerUsername, connectedAt = connectedAt)
                    }
                    trySend(peers)
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.w(TAG, "Connections observer cancelled: ${error.code}")
                }
            }
            ref.addValueEventListener(listener)
            awaitClose { ref.removeEventListener(listener) }
        }

        val presenceMapFlow: Flow<Map<String, Pair<PresenceState, Long>>> = callbackFlow {
            val ref = rootRef.child("presence")
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val map = buildMap {
                        snapshot.children.forEach { child ->
                            val uid = child.key ?: return@forEach
                            val state = PresenceState.fromWire(child.child("state").getValue(String::class.java))
                            val lastSeen = child.child("lastSeen").getValue(Long::class.java) ?: 0L
                            put(uid, state to lastSeen)
                        }
                    }
                    trySend(map)
                }

                override fun onCancelled(error: DatabaseError) {}
            }
            ref.addValueEventListener(listener)
            awaitClose { ref.removeEventListener(listener) }
        }

        return combine(connectionsFlow, presenceMapFlow) { peers, presenceMap ->
            peers.map { peer ->
                val info = presenceMap[peer.peerUid]
                peer.copy(
                    presence = info?.first ?: PresenceState.OFFLINE,
                    lastSeen = info?.second ?: 0L
                )
            }.sortedByDescending { it.presence == PresenceState.ONLINE }
        }
    }

    suspend fun disconnectPeer(myUid: String, peerUid: String): Result<Unit> {
        return try {
            rootRef.child("connections").child(myUid).child(peerUid).removeValue().await()
            runCatching { rootRef.child("connections").child(peerUid).child(myUid).removeValue().await() }

            val disconnected = RequestStatus.DISCONNECTED.wireValue
            runCatching {
                val req1 = rootRef.child("requests").child(myUid).child(peerUid)
                if (req1.get().await().exists()) req1.child("status").setValue(disconnected).await()
            }
            runCatching {
                val req2 = rootRef.child("requests").child(peerUid).child(myUid)
                if (req2.get().await().exists()) req2.child("status").setValue(disconnected).await()
            }
            runCatching {
                val out1 = rootRef.child("outgoingRequests").child(myUid).child(peerUid)
                if (out1.get().await().exists()) out1.child("status").setValue(disconnected).await()
            }
            runCatching {
                val out2 = rootRef.child("outgoingRequests").child(peerUid).child(myUid)
                if (out2.get().await().exists()) out2.child("status").setValue(disconnected).await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Failed to disconnect peer."))
        }
    }

    suspend fun createSessionInvite(
        sharerUid: String,
        sharerUsername: String,
        viewerUid: String,
        viewerUsername: String,
        initiatedByUid: String
    ): Result<String> {
        return try {
            val sessionId = rootRef.child("sessions").push().key
                ?: return Result.failure(IllegalStateException("Failed to allocate session ID."))

            val sessionData = mapOf(
                "sessionId" to sessionId,
                "sharerUid" to sharerUid,
                "sharerUsername" to sharerUsername,
                "viewerUid" to viewerUid,
                "viewerUsername" to viewerUsername,
                "initiatedByUid" to initiatedByUid,
                "status" to SessionStatus.REQUESTED.wireValue,
                "remoteControlRequested" to false,
                "remoteControlApproved" to false,
                "createdAt" to ServerValue.TIMESTAMP
            )
            rootRef.child("sessions").child(sessionId).setValue(sessionData).await()

            val inviteData = mapOf(
                "sessionId" to sessionId,
                "sharerUid" to sharerUid,
                "sharerUsername" to sharerUsername,
                "viewerUid" to viewerUid,
                "viewerUsername" to viewerUsername,
                "initiatedByUid" to initiatedByUid,
                "status" to SessionStatus.REQUESTED.wireValue,
                "createdAt" to ServerValue.TIMESTAMP
            )
            rootRef.child("sessionInvites").child(sharerUid).child(sessionId).setValue(inviteData).await()
            rootRef.child("sessionInvites").child(viewerUid).child(sessionId).setValue(inviteData).await()

            Result.success(sessionId)
        } catch (e: Exception) {
            Log.e(TAG, "Create session invite failed: ${e.javaClass.simpleName}")
            Result.failure(IllegalStateException(e.message ?: "Could not create screen-sharing session."))
        }
    }

    fun observeSessionInvites(myUid: String): Flow<List<SessionInvite>> = callbackFlow {
        val ref = rootRef.child("sessionInvites").child(myUid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val invites = snapshot.children.mapNotNull { child ->
                    val sessionId = child.child("sessionId").getValue(String::class.java) ?: child.key ?: return@mapNotNull null
                    val sharerUid = child.child("sharerUid").getValue(String::class.java) ?: return@mapNotNull null
                    val sharerUsername = child.child("sharerUsername").getValue(String::class.java) ?: "sharer"
                    val viewerUid = child.child("viewerUid").getValue(String::class.java) ?: return@mapNotNull null
                    val viewerUsername = child.child("viewerUsername").getValue(String::class.java) ?: "viewer"
                    val initiatedByUid = child.child("initiatedByUid").getValue(String::class.java) ?: return@mapNotNull null
                    val status = SessionStatus.fromWire(child.child("status").getValue(String::class.java))
                    val createdAt = child.child("createdAt").getValue(Long::class.java) ?: 0L
                    if (status == SessionStatus.ENDED || status == SessionStatus.REJECTED) return@mapNotNull null
                    SessionInvite(
                        sessionId = sessionId,
                        sharerUid = sharerUid,
                        sharerUsername = sharerUsername,
                        viewerUid = viewerUid,
                        viewerUsername = viewerUsername,
                        initiatedByUid = initiatedByUid,
                        status = status,
                        createdAt = createdAt
                    )
                }.sortedByDescending { it.createdAt }
                trySend(invites)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Session invites observer cancelled: ${error.code}")
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeSession(sessionId: String): Flow<ScreenSession?> = callbackFlow {
        val ref = rootRef.child("sessions").child(sessionId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    trySend(null)
                    return
                }
                val sharerUid = snapshot.child("sharerUid").getValue(String::class.java) ?: return
                val sharerUsername = snapshot.child("sharerUsername").getValue(String::class.java) ?: "sharer"
                val viewerUid = snapshot.child("viewerUid").getValue(String::class.java) ?: return
                val viewerUsername = snapshot.child("viewerUsername").getValue(String::class.java) ?: "viewer"
                val initiatedByUid = snapshot.child("initiatedByUid").getValue(String::class.java) ?: sharerUid
                val status = SessionStatus.fromWire(snapshot.child("status").getValue(String::class.java))
                val remoteControlRequested = snapshot.child("remoteControlRequested").getValue(Boolean::class.java) ?: false
                val remoteControlApproved = snapshot.child("remoteControlApproved").getValue(Boolean::class.java) ?: false
                val createdAt = snapshot.child("createdAt").getValue(Long::class.java) ?: 0L

                trySend(
                    ScreenSession(
                        sessionId = sessionId,
                        sharerUid = sharerUid,
                        sharerUsername = sharerUsername,
                        viewerUid = viewerUid,
                        viewerUsername = viewerUsername,
                        initiatedByUid = initiatedByUid,
                        status = status,
                        remoteControlRequested = remoteControlRequested,
                        remoteControlApproved = remoteControlApproved,
                        createdAt = createdAt
                    )
                )
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Session observer cancelled: ${error.code}")
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun respondToSessionInvite(invite: SessionInvite, accept: Boolean): Result<Unit> {
        return try {
            val newStatus = if (accept) SessionStatus.ACCEPTED.wireValue else SessionStatus.REJECTED.wireValue
            rootRef.child("sessions").child(invite.sessionId).child("status").setValue(newStatus).await()
            if (accept) {
                rootRef.child("sessionInvites").child(invite.sharerUid).child(invite.sessionId)
                    .child("status").setValue(newStatus).await()
                rootRef.child("sessionInvites").child(invite.viewerUid).child(invite.sessionId)
                    .child("status").setValue(newStatus).await()
            } else {
                runCatching { rootRef.child("sessionInvites").child(invite.sharerUid).child(invite.sessionId).removeValue().await() }
                runCatching { rootRef.child("sessionInvites").child(invite.viewerUid).child(invite.sessionId).removeValue().await() }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Failed to respond to session request."))
        }
    }

    suspend fun markSessionActive(sessionId: String, sharerUid: String, viewerUid: String) {
        runCatching {
            rootRef.child("sessions").child(sessionId).child("status")
                .setValue(SessionStatus.ACTIVE.wireValue).await()
            rootRef.child("sessionInvites").child(sharerUid).child(sessionId)
                .child("status").setValue(SessionStatus.ACTIVE.wireValue).await()
            rootRef.child("sessionInvites").child(viewerUid).child(sessionId)
                .child("status").setValue(SessionStatus.ACTIVE.wireValue).await()
        }
    }

    suspend fun endSession(sessionId: String, sharerUid: String, viewerUid: String) {
        runCatching {
            rootRef.child("sessions").child(sessionId).updateChildren(
                mapOf(
                    "status" to SessionStatus.ENDED.wireValue,
                    "remoteControlApproved" to false,
                    "remoteControlRequested" to false
                )
            ).await()
        }
        runCatching { rootRef.child("sessionInvites").child(sharerUid).child(sessionId).removeValue().await() }
        runCatching { rootRef.child("sessionInvites").child(viewerUid).child(sessionId).removeValue().await() }
    }

    suspend fun setRemoteControlRequested(sessionId: String, requested: Boolean) {
        runCatching {
            rootRef.child("sessions").child(sessionId).child("remoteControlRequested")
                .setValue(requested).await()
        }
    }

    suspend fun setRemoteControlApproved(sessionId: String, approved: Boolean) {
        runCatching {
            rootRef.child("sessions").child(sessionId).updateChildren(
                mapOf(
                    "remoteControlApproved" to approved,
                    "remoteControlRequested" to if (approved) false else false
                )
            ).await()
        }
    }

    suspend fun sendSdpOffer(sessionId: String, sdp: SessionDescription) {
        runCatching {
            rootRef.child("sessions").child(sessionId).child("offer").setValue(
                mapOf("type" to sdp.type.canonicalForm(), "sdp" to sdp.description)
            ).await()
        }
    }

    suspend fun sendSdpAnswer(sessionId: String, sdp: SessionDescription) {
        runCatching {
            rootRef.child("sessions").child(sessionId).child("answer").setValue(
                mapOf("type" to sdp.type.canonicalForm(), "sdp" to sdp.description)
            ).await()
        }
    }

    suspend fun addIceCandidate(sessionId: String, senderRoleKey: String, candidate: IceCandidate) {
        runCatching {
            rootRef.child("sessions").child(sessionId).child("iceCandidates").child(senderRoleKey)
                .push().setValue(
                    mapOf(
                        "sdpMid" to candidate.sdpMid,
                        "sdpMLineIndex" to candidate.sdpMLineIndex,
                        "sdp" to candidate.sdp
                    )
                ).await()
        }
    }

    fun observeSdpOffer(sessionId: String): Flow<SessionDescription?> = callbackFlow {
        val ref = rootRef.child("sessions").child(sessionId).child("offer")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val typeStr = snapshot.child("type").getValue(String::class.java)
                val sdpStr = snapshot.child("sdp").getValue(String::class.java)
                if (typeStr != null && sdpStr != null) {
                    trySend(SessionDescription(SessionDescription.Type.fromCanonicalForm(typeStr), sdpStr))
                }
            }

            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeSdpAnswer(sessionId: String): Flow<SessionDescription?> = callbackFlow {
        val ref = rootRef.child("sessions").child(sessionId).child("answer")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val typeStr = snapshot.child("type").getValue(String::class.java)
                val sdpStr = snapshot.child("sdp").getValue(String::class.java)
                if (typeStr != null && sdpStr != null) {
                    trySend(SessionDescription(SessionDescription.Type.fromCanonicalForm(typeStr), sdpStr))
                }
            }

            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeIceCandidates(sessionId: String, peerRoleKey: String): Flow<IceCandidate> = callbackFlow {
        val ref = rootRef.child("sessions").child(sessionId).child("iceCandidates").child(peerRoleKey)
        val listener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                val sdpMid = snapshot.child("sdpMid").getValue(String::class.java) ?: return
                val sdpMLineIndex = snapshot.child("sdpMLineIndex").getValue(Int::class.java) ?: return
                val sdp = snapshot.child("sdp").getValue(String::class.java) ?: return
                trySend(IceCandidate(sdpMid, sdpMLineIndex, sdp))
            }

            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {}
            override fun onChildRemoved(snapshot: DataSnapshot) {}
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) {}
            override fun onCancelled(error: DatabaseError) {}
        }
        ref.addChildEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    private fun parseRequest(snapshot: DataSnapshot): ConnectionRequest? {
        val id = snapshot.key ?: return null
        val fromUid = snapshot.child("fromUid").getValue(String::class.java) ?: return null
        val fromUsername = snapshot.child("fromUsername").getValue(String::class.java) ?: "unknown"
        val toUid = snapshot.child("toUid").getValue(String::class.java) ?: return null
        val toUsername = snapshot.child("toUsername").getValue(String::class.java) ?: "unknown"
        val status = RequestStatus.fromWire(snapshot.child("status").getValue(String::class.java))
        val createdAt = snapshot.child("createdAt").getValue(Long::class.java) ?: 0L
        return ConnectionRequest(
            id = id,
            fromUid = fromUid,
            fromUsername = fromUsername,
            toUid = toUid,
            toUsername = toUsername,
            status = status,
            createdAt = createdAt
        )
    }
}
