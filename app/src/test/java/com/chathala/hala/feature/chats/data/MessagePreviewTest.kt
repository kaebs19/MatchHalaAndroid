package com.chathala.hala.feature.chats.data

import com.chathala.hala.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessagePreviewTest {

    @Test fun `only text is hidden`() {
        assertTrue(hidesMessageText("text", "سرّ", showText = false))
        assertTrue(hidesMessageText(null, "سرّ", showText = false))
        assertFalse(hidesMessageText("text", "سرّ", showText = true))
        listOf("image", "voice", "audio", "video", "file", "game", "system")
            .forEach { assertFalse(it, hidesMessageText(it, "x", showText = false)) }
        assertFalse(hidesMessageText("text", "📍 الرياض|24.7,46.6", showText = false))
    }

    @Test fun `label follows sender and status`() {
        val m = LastMessage(type = "text", content = "x")
        assertEquals(R.string.chats_new_message, hiddenMessageLabel(m, mine = false, unread = 1))
        assertEquals(R.string.chats_new_messages, hiddenMessageLabel(m, mine = false, unread = 3))
        assertEquals(R.string.chats_received, hiddenMessageLabel(m, mine = false, unread = 0))
        assertEquals(R.string.chats_sent, hiddenMessageLabel(m, mine = true, unread = 0))
        assertEquals(R.string.chats_delivered, hiddenMessageLabel(m.copy(isDelivered = true), mine = true, unread = 0))
        assertEquals(R.string.chats_opened, hiddenMessageLabel(m.copy(isDelivered = true, isRead = true), mine = true, unread = 0))
    }
}
