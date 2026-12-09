package com.chathala.hala.feature.chats.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class PendingRequestsResponse(
    val success: Boolean,
    val data: PendingRequestsData? = null
)

@JsonClass(generateAdapter = true)
data class PendingRequestsData(
    val conversations: List<PendingRequest> = emptyList(),
    val total: Int = 0,
    val recentCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class PendingRequest(
    @Json(name = "_id") val id: String,
    val status: String? = null,
    val chatMode: String? = null,
    val isSuperLike: Boolean? = null,
    val creator: PendingRequestCreator? = null,
    val initialMessage: InitialMessage? = null,
    /** آخر 5 رسائل من المُرسل — وحدها تحمل القصة التي رُدّ عليها. */
    val initialMessages: List<InitialMessage>? = null,
    /** story_reply = بدأ الطلب بردّ على قصة. */
    val origin: String? = null,
    val createdAt: String? = null,
    // ── المُرسَلة فقط (من sent-requests) ──
    val expiresAt: String? = null,
    val reminderSent: Boolean? = null
) {
    val isStoryReply: Boolean get() = origin == "story_reply"

    /** طلب بدأ بملصق — الخادم لا يعيد imageSource هنا فيُعرف من مسار الملف. */
    val stickerUrl: String?
        get() = initialMessages?.firstOrNull { it.type == "image" && it.mediaUrl?.contains("/stickers/") == true }?.mediaUrl

    val storyRef: StoryRef?
        get() = if (!isStoryReply) null
        else initialMessages?.firstNotNullOfOrNull { it.storyRef } ?: initialMessage?.storyRef
}

@JsonClass(generateAdapter = true)
data class PendingRequestCreator(
    @Json(name = "_id") val id: String,
    val name: String? = null,
    val profileImage: String? = null,
    val isPremium: Boolean? = null,
    val isVerified: Boolean? = null,
    val isOnline: Boolean? = null
)

// ── sent-requests (طلباتي المُرسَلة) ──────────────────────────────

@JsonClass(generateAdapter = true)
data class SentRequestsResponse(
    val success: Boolean,
    val data: SentRequestsData? = null
)

@JsonClass(generateAdapter = true)
data class SentRequestsData(
    val requests: List<SentRequest> = emptyList(),
    val total: Int = 0
)

@JsonClass(generateAdapter = true)
data class SentRequest(
    @Json(name = "_id") val id: String,
    val requestedAt: String? = null,
    val expiresAt: String? = null,
    val reminderSent: Boolean? = null,
    // مستلم موقوف/محذوف — الخادم يُخفي بياناته
    val hidden: Boolean? = null,
    val user: PendingRequestCreator? = null
)

// ── accept-with-message ───────────────────────────────────────────

@JsonClass(generateAdapter = true)
data class AcceptWithMessageRequest(
    val greeting: String? = null
)

@JsonClass(generateAdapter = true)
data class AcceptWithMessageResponse(
    val success: Boolean,
    val data: AcceptWithMessageData? = null,
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class AcceptWithMessageData(
    val conversationId: String? = null,
    val welcomeMessage: Message? = null
)
