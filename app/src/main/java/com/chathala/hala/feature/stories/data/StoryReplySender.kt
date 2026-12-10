package com.chathala.hala.feature.stories.data

import com.chathala.hala.R
import com.chathala.hala.core.i18n.S
import com.chathala.hala.core.network.ErrorMessages
import com.chathala.hala.core.network.NetworkResult
import com.chathala.hala.feature.chats.data.ChatsCacheStorage
import com.chathala.hala.feature.chats.data.Conversation
import com.chathala.hala.feature.chats.data.ConversationsRepository
import com.chathala.hala.feature.chats.data.Message
import com.chathala.hala.feature.chats.data.MessagesRepository
import com.chathala.hala.feature.stickers.StickerItem
import com.chathala.hala.feature.stickers.StickerLibrary

sealed interface StoryReplyResult {
    data class Sent(val message: Message) : StoryReplyResult
    /** صاحب القصة لا يستقبل طلبات (أو من المشتركين فقط) — سطر هادئ بدل حقل الردّ. */
    data object Closed : StoryReplyResult
    data class Failed(val reason: String) : StoryReplyResult
}

/**
 * ردّ على قصة غيري، بنصّ أو ملصق:
 * - محادثة مقبولة بيننا ← رسالة فيها مع اقتباس القصة
 * - غير ذلك ← طلب «ردّ على قصتك» ثم الرسالة نفسها فيه
 *
 * النصّ يمرّ دائماً عبر `/messages/send` فتسري عليه فلاتر الرسائل العادية.
 */
class StoryReplySender(
    private val conversations: ConversationsRepository,
    private val messages: MessagesRepository,
    private val cache: ChatsCacheStorage
) {
    private val closedOwners = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun isClosed(ownerId: String): Boolean = ownerId in closedOwners

    fun clear() = closedOwners.clear()

    suspend fun reply(storyId: String, ownerId: String, text: String): StoryReplyResult {
        val conversationId = when (val r = conversationWith(ownerId, storyId)) {
            is NetworkResult.Success -> r.data
            is NetworkResult.Error -> return failure(ownerId, r)
        }
        return sendText(conversationId, ownerId, storyId, text)
    }

    suspend fun reply(storyId: String, ownerId: String, sticker: StickerItem): StoryReplyResult {
        val conversationId = when (val r = conversationWith(ownerId, storyId)) {
            is NetworkResult.Success -> r.data
            is NetworkResult.Error -> return failure(ownerId, r)
        }
        return when (val r = StickerLibrary.send(conversationId, sticker, storyId = storyId)) {
            is NetworkResult.Success -> StoryReplyResult.Sent(r.data)
            is NetworkResult.Error -> failure(ownerId, r)
        }
    }

    /**
     * ردّ على جواب في ملفه: رسالة في محادثتنا المقبولة، وإلا طلب محادثة عادي بحدوده وفلاتره.
     * @param request يُنشئ الطلب ويعيد معرّف محادثة قائمة لم يُكتب فيها النصّ بعد، أو null إن أُرسل مع الطلب.
     */
    suspend fun replyToProfile(ownerId: String, text: String, request: suspend () -> NetworkResult<String?>): StoryReplyResult? {
        val open = acceptedConversation(ownerId) ?: when (val r = request()) {
            is NetworkResult.Success -> r.data ?: return null
            is NetworkResult.Error -> return failure(ownerId, r)
        }
        return sendText(open, ownerId, storyId = null, text = text)
    }

    private suspend fun acceptedConversation(ownerId: String): String? =
        cache.readConversations(cache.sessionId())?.let { acceptedConversationWith(it, ownerId) }

    private suspend fun conversationWith(ownerId: String, storyId: String): NetworkResult<String> {
        // ⚠️ المقبولة من الكاش أولاً: الخادم يرفض الطلب إن أوقف صاحبها الطلبات ولو بيننا محادثة
        return acceptedConversation(ownerId)?.let { NetworkResult.Success(it) } ?: conversations.requestStoryReply(ownerId, storyId)
    }

    private suspend fun sendText(conversationId: String, ownerId: String, storyId: String?, text: String): StoryReplyResult =
        when (val r = messages.sendText(conversationId, text, storyId = storyId)) {
            is NetworkResult.Error -> failure(ownerId, r)
            is NetworkResult.Success -> {
                val (message, promo, locked) = r.data
                when {
                    locked != null -> StoryReplyResult.Failed(S.serverOr(locked.message, R.string.story_reply_failed))
                    promo != null -> StoryReplyResult.Failed(S.serverOr(promo.message, R.string.story_reply_failed))
                    message != null -> StoryReplyResult.Sent(message)
                    else -> StoryReplyResult.Failed(S.get(R.string.story_reply_failed))
                }
            }
        }

    private fun failure(ownerId: String, error: NetworkResult.Error): StoryReplyResult =
        if (error.code in CLOSED_CODES) {
            closedOwners.add(ownerId)
            StoryReplyResult.Closed
        } else StoryReplyResult.Failed(ErrorMessages.friendly(error))

    companion object {
        private val CLOSED_CODES = setOf("NOT_ACCEPTING_REQUESTS", "PREMIUM_ONLY_REQUESTS")

        internal fun acceptedConversationWith(list: List<Conversation>, userId: String): String? =
            list.firstOrNull { c ->
                c.status == "accepted" && c.isActive != false && c.participants.any { it.id == userId }
            }?.id
    }
}
