package com.saiful.vipremote

import com.saiful.vipremote.data.model.PresenceState
import com.saiful.vipremote.data.model.RemoteCommandType
import com.saiful.vipremote.data.model.RemoteControlCommand
import com.saiful.vipremote.data.model.RequestStatus
import com.saiful.vipremote.data.model.ScreenSession
import com.saiful.vipremote.data.model.SessionRole
import com.saiful.vipremote.data.model.SessionStatus
import com.saiful.vipremote.service.RemoteControlAccessibilityService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SaifulVipRemoteUnitTest {

    @Test
    fun `remote accessibility control defaults to locked and blocks commands`() {
        RemoteControlAccessibilityService.setSessionControlApproved(false)
        assertFalse(RemoteControlAccessibilityService.isControlApproved.value)
        val executed = RemoteControlAccessibilityService.executeCommand(
            RemoteControlCommand(RemoteCommandType.TAP, 0.5f, 0.5f)
        )
        assertFalse(executed)
    }

    @Test
    fun `screen session resolves roles and peer usernames accurately`() {
        val session = ScreenSession(
            sessionId = "sess_1",
            sharerUid = "uid_sharer",
            sharerUsername = "alice",
            viewerUid = "uid_viewer",
            viewerUsername = "bob",
            initiatedByUid = "uid_viewer",
            status = SessionStatus.ACTIVE
        )

        assertEquals(SessionRole.SHARER, session.roleFor("uid_sharer"))
        assertEquals(SessionRole.VIEWER, session.roleFor("uid_viewer"))
        assertEquals("bob", session.peerUsernameFor("uid_sharer"))
        assertEquals("alice", session.peerUsernameFor("uid_viewer"))
    }

    @Test
    fun `wire enum mappings fall back safely on unknown values`() {
        assertEquals(PresenceState.ONLINE, PresenceState.fromWire("online"))
        assertEquals(PresenceState.IN_SESSION, PresenceState.fromWire("in_session"))
        assertEquals(PresenceState.OFFLINE, PresenceState.fromWire("invalid"))

        assertEquals(RequestStatus.ACCEPTED, RequestStatus.fromWire("accepted"))
        assertEquals(RequestStatus.REJECTED, RequestStatus.fromWire("rejected"))
        assertEquals(RequestStatus.PENDING, RequestStatus.fromWire(null))

        assertEquals(SessionStatus.ACTIVE, SessionStatus.fromWire("active"))
        assertEquals(SessionStatus.ENDED, SessionStatus.fromWire("unknown"))
    }
}
