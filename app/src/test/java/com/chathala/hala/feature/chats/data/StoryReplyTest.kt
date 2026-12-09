package com.chathala.hala.feature.chats.data

import com.chathala.hala.feature.stories.data.StoryReplySender
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryReplyTest {
    private fun conv(id: String, status: String, user: String, active: Boolean? = true) =
        Conversation(id = id, status = status, isActive = active, participants = listOf(Participant("me"), Participant(user)))

    @Test fun onlyAcceptedActiveConversationIsReused() {
        val list = listOf(conv("1", "cancelled", "sara"), conv("2", "accepted", "sara", active = false), conv("3", "accepted", "sara"))
        assertEquals("3", StoryReplySender.acceptedConversationWith(list, "sara"))
        assertNull(StoryReplySender.acceptedConversationWith(list.take(2), "sara"))
        assertNull(StoryReplySender.acceptedConversationWith(list, "lana"))
    }

    @Test fun storyRefExpires() {
        val ref = StoryRef(expiresAt = "2026-12-10T10:00:00.000Z")
        val end = java.time.Instant.parse("2026-12-10T10:00:00.000Z").toEpochMilli()
        assertFalse(ref.isExpired(end - 1))
        assertTrue(ref.isExpired(end))
    }

    @Test fun pendingRequestTakesStoryFromMessages() {
        val ref = StoryRef(story = "s1")
        val messages = listOf(InitialMessage(content = "hi", storyRef = ref))
        assertEquals(ref, PendingRequest(id = "1", origin = "story_reply", initialMessages = messages).storyRef)
        assertNull(PendingRequest(id = "1", initialMessages = messages).storyRef)
    }

    @Test fun stickerRequestIsRecognisedByPath() {
        val sticker = InitialMessage(content = "", type = "image", mediaUrl = "https://x/uploads/stickers/a.webp")
        val photo = InitialMessage(content = "", type = "image", mediaUrl = "https://x/uploads/messages/a.jpg")
        assertEquals(sticker.mediaUrl, PendingRequest(id = "1", initialMessages = listOf(photo, sticker)).stickerUrl)
        assertNull(PendingRequest(id = "1", initialMessages = listOf(photo)).stickerUrl)
    }
}
