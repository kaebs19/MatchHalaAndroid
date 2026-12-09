package com.chathala.hala.core

import com.chathala.hala.core.presence.PresenceEntry
import com.chathala.hala.core.presence.PresenceState
import com.chathala.hala.core.presence.parseServerTime
import com.chathala.hala.core.presence.stateOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PresenceStateTest {
    private val now = 1_800_000_000_000L
    private fun hoursAgo(h: Int) = now - h * 3_600_000L

    @Test fun `three states`() {
        assertEquals(PresenceState.Online, PresenceState.resolve("online", hoursAgo(5), now))
        assertEquals(PresenceState.Away, PresenceState.resolve("away", hoursAgo(5), now))
        assertEquals(PresenceState.Away, PresenceState.resolve("offline", now - 59 * 60_000L, now))
        assertEquals(PresenceState.Offline(hoursAgo(2)), PresenceState.resolve("offline", hoursAgo(2), now))
        assertEquals(PresenceState.Offline(null), PresenceState.resolve(null, null, now))
    }

    @Test fun `user hidden by server overrides conversation fallback`() {
        val map = mapOf("a" to PresenceEntry(null, null))
        assertEquals(PresenceState.Hidden, map.stateOf("a", isLive = true, lastLogin = "2026-12-10T01:00:10.123Z"))
        assertEquals(PresenceState.Online, map.stateOf("b", isLive = true, lastLogin = null))
        assertEquals(PresenceState.Hidden, map.stateOf(null, isLive = true, lastLogin = null))
    }

    @Test fun `server dates with and without fractions`() {
        assertEquals(123L, parseServerTime("2026-12-10T01:00:10.123Z")!! - parseServerTime("2026-12-10T01:00:10Z")!!)
        assertNull(parseServerTime(""))
        assertNull(parseServerTime("null"))
    }
}
