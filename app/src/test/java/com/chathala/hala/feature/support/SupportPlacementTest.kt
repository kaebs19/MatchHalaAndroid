package com.chathala.hala.feature.support

import com.chathala.hala.feature.chats.data.Conversation
import com.chathala.hala.feature.chats.data.LastMessage
import org.junit.Assert.assertEquals
import org.junit.Test

class SupportPlacementTest {
    private fun conv(id: String, at: String?) = Conversation(id = id, lastMessage = at?.let { LastMessage(createdAt = it) })
    private val list = listOf(
        conv("p", "2026-12-01T10:00:00.000Z"),   // مثبّتة وأقدم — لا تُتجاوز
        conv("a", "2026-12-12T10:00:00.000Z"),
        conv("b", "2026-12-10T10:00:00.000Z"),
        conv("c", "2026-12-05T10:00:00.000Z")
    )
    private val pinned = setOf("p")

    @Test fun betweenByDate() = assertEquals(2, supportInsertIndex(list, pinned, "2026-12-11T00:00:00.000Z"))
    @Test fun newestGoesAfterPinned() = assertEquals(1, supportInsertIndex(list, pinned, "2026-12-12T11:00:00.000Z"))
    @Test fun oldestGoesLast() = assertEquals(4, supportInsertIndex(list, pinned, "2026-11-01T00:00:00.000Z"))
    @Test fun noConversations() = assertEquals(0, supportInsertIndex(emptyList(), emptySet(), "2026-11-01T00:00:00.000Z"))
    @Test fun unknownSupportDateOnTop() = assertEquals(0, supportInsertIndex(list, pinned, null))
    @Test fun conversationWithoutDateComesAfter() =
        assertEquals(1, supportInsertIndex(listOf(conv("p", null), conv("x", null)), pinned, "2026-11-01T00:00:00.000Z"))
}
