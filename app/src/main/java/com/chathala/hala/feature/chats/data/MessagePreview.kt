package com.chathala.hala.feature.chats.data

import androidx.annotation.StringRes
import com.chathala.hala.R

/** رسالة موقع من iOS: `📍 الاسم|lat,lng` — نصّها إحداثيات لا كلام. */
fun isLocationMessage(content: String?): Boolean =
    content != null && content.startsWith("📍 ") && content.contains(",") && content.contains("|")

/**
 * هل يُخفى نصّ هذه الرسالة؟ النصّ وحده — نوع الوسائط والموقع واللعبة ورسائل النظام ليست
 * كلاماً خاصاً. مطابق لـ `ConversationCell.hidesText` في iOS.
 */
fun hidesMessageText(type: String?, content: String?, showText: Boolean): Boolean {
    if (showText) return false
    return when (type ?: "text") {
        "image", "voice", "audio", "video", "file", "game", "system" -> false
        else -> !isLocationMessage(content)
    }
}

/** حالة تحلّ محلّ النصّ المخفيّ في القائمة (بأسلوب سناب). */
@StringRes
fun hiddenMessageLabel(last: LastMessage, mine: Boolean, unread: Int): Int = when {
    mine && (last.isRead == true || last.status == "read") -> R.string.chats_opened
    mine && (last.isDelivered == true || last.status == "delivered") -> R.string.chats_delivered
    mine -> R.string.chats_sent
    unread > 1 -> R.string.chats_new_messages
    unread == 1 -> R.string.chats_new_message
    else -> R.string.chats_received
}
