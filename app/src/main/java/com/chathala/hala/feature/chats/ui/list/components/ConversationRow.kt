package com.chathala.hala.feature.chats.ui.list.components

import com.chathala.hala.core.i18n.S
import com.chathala.hala.R

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.chathala.hala.feature.chats.data.Conversation
import com.chathala.hala.feature.chats.data.DELETED_ACCOUNT_NAME
import com.chathala.hala.feature.chats.data.hiddenMessageLabel
import com.chathala.hala.feature.chats.data.hidesMessageText
import com.chathala.hala.feature.chats.data.isLocationMessage
import com.chathala.hala.feature.chats.data.isOtherAccountDeleted
import com.chathala.hala.feature.chats.data.otherParticipant
import com.chathala.hala.feature.notifications.util.NotificationFormat
import com.chathala.hala.ui.components.HalaAsyncImage

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ConversationRow(
    conversation: Conversation,
    currentUserId: String?,
    showMessageText: Boolean = false,
    draft: String? = null,
    isMuted: Boolean = false,
    isPinned: Boolean = false,
    onClick: () -> Unit,
    onLongPress: () -> Unit = {},
    modifier: Modifier = Modifier,
    storyRing: com.chathala.hala.feature.stories.ui.StoryRingState = com.chathala.hala.feature.stories.ui.StoryRingState.None,
    onAvatarClick: (() -> Unit)? = null
) {
    val other = conversation.otherParticipant(currentUserId)
    // الطرف الآخر حذف حسابه → لا نعرض بياناتي أنا بدلاً منه
    val isDeletedAccount = conversation.isOtherAccountDeleted(currentUserId)
    val lastMessage = conversation.lastMessage
    val unread = conversation.unreadCount
    // نقطة خضراء لمن تواجد خلال آخر ساعة (مطابق لـ iOS 11.5) — بلا نصّ «متصل» في القائمة
    val isOnline = !isDeletedAccount && (other?.isOnline == true || isRecentLogin(other?.lastLogin))
    val isRecentlyActive = false
    val isPremium = !isDeletedAccount && other?.isPremium == true
    val isVerified = !isDeletedAccount && other?.verification?.isVerified == true

    Row(
        modifier = modifier
            .fillMaxWidth()
            // خلفية صلبة — تمنع ظهور خلفية السحب (delete/pin) عند الراحة
            .background(
                if (isPinned)
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)
                else
                    MaterialTheme.colorScheme.background
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isPinned) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(Modifier.size(8.dp))
        }

        RingAvatar(
            imageUrl = if (isDeletedAccount) null else other?.profileImage,
            name = if (isDeletedAccount) null else other?.name,
            isOnline = isOnline,
            isRecentlyActive = isRecentlyActive,
            isPremium = isPremium,
            // لا حلقة قصة لحساب محذوف
            storyRing = if (isDeletedAccount) com.chathala.hala.feature.stories.ui.StoryRingState.None else storyRing,
            // الصورة وحدها تفتح القصص؛ باقي الصفّ يفتح المحادثة كالعادة
            onClick = onAvatarClick
        )

        Spacer(Modifier.size(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            // الصف الأعلى: الاسم + الوقت
            Row(verticalAlignment = Alignment.CenterVertically) {
                // مجموعة الاسم + التوثيق تأخذ كل المساحة المرنة وتدفع الوقت لأقصى الحافة
                // (الثبات: الوقت يلتصق دائماً بنهاية الصف بدل أن يتدرّج حسب طول الاسم)
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isDeletedAccount) DELETED_ACCOUNT_NAME else (other?.name ?: S.get(R.string.label_user)),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isDeletedAccount)
                            MaterialTheme.colorScheme.onSurfaceVariant
                        else
                            MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isVerified) {
                        Spacer(Modifier.size(4.dp))
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                if (isPinned) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.size(4.dp))
                }
                if (isMuted) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.size(4.dp))
                }
                val time = lastMessage?.createdAt?.let(NotificationFormat::timeAgo)
                if (!time.isNullOrBlank()) {
                    Text(
                        text = time,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unread > 0)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // الصف السفلي: ✓✓ + preview + badge
            Row(verticalAlignment = Alignment.CenterVertically) {
                val senderId = lastMessage?.sender
                val mine = senderId != null && currentUserId != null && senderId == currentUserId
                val hidden = lastMessage != null &&
                    hidesMessageText(lastMessage.type, lastMessage.content, showMessageText)
                if (draft != null) {
                    Text(
                        text = if (showMessageText) S.get(R.string.chats_draft_with_text, draft.trim())
                        else S.get(R.string.chats_draft),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (unread > 0) {
                        Spacer(Modifier.size(8.dp))
                        UnreadBadge(count = unread)
                    }
                    return@Row
                }
                if (mine) {
                    ReadStatusIcon(
                        isRead = lastMessage.isRead == true || lastMessage.status == "read",
                        isDelivered = lastMessage.isDelivered == true || lastMessage.status == "delivered"
                    )
                    Spacer(Modifier.size(4.dp))
                }
                val isNew = hidden && !mine && unread > 0
                if (hidden && !mine) {
                    // ممتلئة = جديدة، مفرّغة = استُلمت وقُرئت
                    Icon(
                        imageVector = if (isNew) Icons.Filled.ChatBubble else Icons.Filled.ChatBubbleOutline,
                        contentDescription = null,
                        tint = if (isNew) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                }
                Text(
                    text = if (hidden) S.get(hiddenMessageLabel(lastMessage!!, mine, unread))
                    else previewText(lastMessage?.type, lastMessage?.content, conversation, showMessageText),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isNew) FontWeight.Bold
                        else if (unread > 0) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = when {
                        isNew -> MaterialTheme.colorScheme.primary
                        unread > 0 && !hidden -> MaterialTheme.colorScheme.onBackground
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                if (unread > 0) {
                    Spacer(Modifier.size(8.dp))
                    UnreadBadge(count = unread)
                }
            }
        }
    }
}

@Composable
private fun RingAvatar(
    imageUrl: String?,
    name: String?,
    isOnline: Boolean,
    isRecentlyActive: Boolean,
    isPremium: Boolean,
    storyRing: com.chathala.hala.feature.stories.ui.StoryRingState,
    onClick: (() -> Unit)?
) {
    val hasStory = storyRing != com.chathala.hala.feature.stories.ui.StoryRingState.None
    val ringColor = when {
        isOnline -> Color(0xFF22C55E)       // أخضر: متصل الآن (أولوية أعلى)
        isPremium -> Color(0xFFFFB300)      // ذهبي: بريميوم (غير متصل)
        isRecentlyActive -> Color(0xFFFF9500)
        else -> MaterialTheme.colorScheme.primary
    }
    Box(
        modifier = Modifier
            .size(58.dp)
            .then(if (hasStory && onClick != null) Modifier.clip(CircleShape).clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.BottomEnd
    ) {
        if (hasStory) com.chathala.hala.feature.stories.ui.StoryRingBox(
            state = storyRing,
            modifier = Modifier.size(58.dp),
            ringWidth = 2.5.dp,
            gap = 2.dp
        ) {
            HalaAsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                fallbackName = name,
                modifier = Modifier.fillMaxSize()
            )
        } else Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .border(width = 2.dp, color = ringColor, shape = CircleShape)
                .padding(3.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            HalaAsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                fallbackName = name,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (isOnline) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF22C55E))
                )
            }
        } else if (isRecentlyActive) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF9500))
                )
            }
        }
    }
}

@Composable
private fun UnreadBadge(count: Int) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = if (count > 99) "99+" else count.toString(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimary,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun ReadStatusIcon(isRead: Boolean, isDelivered: Boolean = false) {
    // ✓ أُرسلت · ✓✓ رمادية وصلت · ✓✓ زرقاء قُرئت (أغمق من زرقة الفقاعة لتُقرأ على الفاتح)
    Icon(
        imageVector = if (isRead || isDelivered) Icons.Filled.DoneAll else Icons.Filled.Done,
        contentDescription = null,
        tint = if (isRead)
            Color(0xFF0EA5E9)
        else
            MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(14.dp)
    )
}

private fun previewText(
    type: String?,
    content: String?,
    conv: Conversation,
    showText: Boolean
): String = when (type) {
    "image" -> S.get(R.string.msg_type_photo)
    "audio", "voice" -> S.get(R.string.msg_type_voice)
    "video" -> S.get(R.string.msg_type_video)
    "file" -> S.get(R.string.msg_type_file)
    "system" -> S.get(R.string.chat_update_placeholder)
    else -> if (isLocationMessage(content)) S.get(R.string.msg_type_location)
    else content?.takeIf { it.isNotBlank() }
        // لا رسالة بعد: رسالة الطلب — كلام خاص أيضاً
        ?: conv.initialMessage?.content?.takeIf { it.isNotBlank() }
            ?.let { if (showText) it else S.get(R.string.chats_message) }
        ?: S.get(R.string.chat_start)
}

/** تواجد خلال آخر ساعة. */
private fun isRecentLogin(lastLoginIso: String?): Boolean {
    if (lastLoginIso.isNullOrBlank()) return false
    return try {
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        val cleaned = lastLoginIso.substringBefore(".").substringBefore("Z")
        val d = fmt.parse(cleaned) ?: return false
        (System.currentTimeMillis() - d.time) < 60L * 60 * 1000
    } catch (_: Throwable) {
        false
    }
}
