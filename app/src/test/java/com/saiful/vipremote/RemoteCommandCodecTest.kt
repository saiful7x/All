package com.saiful.vipremote

import com.saiful.vipremote.data.model.RemoteCommandType
import com.saiful.vipremote.data.model.RemoteControlCommand
import com.saiful.vipremote.webrtc.RemoteCommandCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteCommandCodecTest {

    @Test
    fun `round trip tap and swipe commands clamp coordinates safely`() {
        val tap = RemoteControlCommand(
            type = RemoteCommandType.TAP,
            startXNorm = 1.5f,
            startYNorm = -0.2f
        )
        val decodedTap = RemoteCommandCodec.decode(RemoteCommandCodec.encode(tap))
        assertNotNull(decodedTap)
        assertEquals(RemoteCommandType.TAP, decodedTap!!.type)
        assertEquals(1.0f, decodedTap.startXNorm, 0.001f)
        assertEquals(0.0f, decodedTap.startYNorm, 0.001f)

        val swipe = RemoteControlCommand(
            type = RemoteCommandType.SWIPE,
            startXNorm = 0.25f,
            startYNorm = 0.8f,
            endXNorm = 0.25f,
            endYNorm = 0.2f,
            durationMs = 5000L
        )
        val decodedSwipe = RemoteCommandCodec.decode(RemoteCommandCodec.encode(swipe))
        assertNotNull(decodedSwipe)
        assertEquals(RemoteCommandType.SWIPE, decodedSwipe!!.type)
        assertEquals(1500L, decodedSwipe.durationMs)
    }

    @Test
    fun `navigation commands encode and decode cleanly`() {
        listOf(
            RemoteCommandType.GLOBAL_BACK,
            RemoteCommandType.GLOBAL_HOME,
            RemoteCommandType.GLOBAL_RECENTS
        ).forEach { type ->
            val decoded = RemoteCommandCodec.decode(
                RemoteCommandCodec.encode(RemoteControlCommand(type = type))
            )
            assertNotNull(decoded)
            assertEquals(type, decoded!!.type)
        }
    }

    @Test
    fun `malformed or unknown commands decode safely to null`() {
        assertNull(RemoteCommandCodec.decode("not json"))
        assertNull(RemoteCommandCodec.decode("""{"type":"UNKNOWN_ACTION"}"""))
        assertNull(RemoteCommandCodec.decode("{}"))
    }
}
