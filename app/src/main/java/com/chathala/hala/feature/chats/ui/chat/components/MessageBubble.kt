package com.chathala.hala.feature.chats.ui.chat.components

import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Flag
import com.chathala.hala.core.i18n.S
import com.chathala.hala.R

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.chathala.hala.feature.chats.data.Message
import com.chathala.hala.feature.notifications.util.NotificationFormat
import com.chathala.hala.ui.components.HalaAsyncImage

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun MessageBubble(
    message: Message,
    isMine: Boolean,
    currentUserId: String? = null,
    isPending: Boolean = false,
    deliveryFailure: String? = null,
    retryAllowed: Boolean = false,
    retryEnabled: Boolean = true,
    onRetry: () -> Unit = {},
    onDiscardFailed: () -> Unit = {},
    audioPlayingId: String? = null,
    audioPositionMs: Int = 0,
    audioDurationMs: Int = 0,
    disappearingExpiresAtMs: Long? = null,
    /** الصورة المؤقتة قيد التنزيل — المؤقّت لم يبدأ بعد */
    disappearingLoading: Boolean = false,
    /** الصورة المؤقتة انتهت/دُمِّرت */
    disappearingExpired: Boolean = false,
    /** ↩️ انتهت المشاهدة الأولى وبقيت إعادة فتح واحدة لهلا+ */
    awaitingReplay: Boolean = false,
    isPremium: Boolean = false,
    onToggleAudio: (Message) -> Unit = {},
    onSeekAudio: (Message, Float) -> Unit = { _, _ -> },
    onLongPress: (Message) -> Unit = {},
    onViewDisappearing: (Message) -> Unit = {},
    onReplyTap: (String) -> Unit = {},
    revealedContent: String? = null,
    onRevealSensitive: (Message) -> Unit = {},
    onShowExternalPromoInfo: (Message) -> Unit = {},
    videoState: VideoRowState = VideoRowState.NOT_OPENED,
    onOpenVideo: (Message) -> Unit = {},
    /** ⚑ من داخل عارض الصورة المؤقتة — يُرفق المحتوى دليلاً. */
    onReportMedia: (Message, com.chathala.hala.feature.reporting.data.ReportReason) -> Unit = { _, _ -> },
    /** زرّ «إبلاغ» في بطاقة «طلب أموال». */
    onReportMoney: (com.chathala.hala.feature.chats.data.SafetyNotice) -> Unit = {},
    /** الضغط على اقتباس القصة المردود عليها. */
    onOpenStory: (com.chathala.hala.feature.chats.data.StoryRef) -> Unit = {},
    modifier: Modifier = Modifier
) {
    // محتوى حساس — يُعرض للمُستقبِل فقط قبل الكشف
    if (message.hasFlaggedContent == true && !isMine && revealedContent == null) {
        SensitiveBubble(
            onReveal = { onRevealSensitive(message) },
            modifier = modifier
        )
        return
    }

    // deleted state
    if (message.isDeleted == true) {
        DeletedBubble(isMine = isMine, modifier = modifier)
        return
    }

    // system message — centered pill
    if (message.type == "system") {
        val notice = remember(message.content) { com.chathala.hala.feature.chats.data.SafetyNotice.from(message) }
        if (notice != null) {
            // للمستلم وحده — المرسل لا يرى أن تنبيهاً ظهر عنه
            if (notice.forUser == null || notice.forUser == currentUserId) {
                SafetyNoticeCard(notice, onReport = { onReportMoney(notice) }, modifier = modifier)
            }
            return
        }
        SystemMessageBubble(message = message, modifier = modifier)
        return
    }

    // ملصق من لوحة التحكم — بلا فقاعة، يقفز عند الضغط ولا يُفتح، والضغط المطوّل للقائمة
    if (message.isSticker()) {
        Column(modifier.fillMaxWidth(), horizontalAlignment = if (isMine) Alignment.End else Alignment.Start) {
            message.storyRef?.let { ref ->
                com.chathala.hala.feature.stories.ui.StoryRefQuote(
                    ref = ref,
                    isMyStory = ref.owner == currentUserId,
                    onOpen = { onOpenStory(ref) }
                )
            }
            message.replyTo?.let { replyTo ->
                ReplyQuoteAbove(
                    reply = replyTo,
                    isMine = isMine,
                    quotedMine = replyTo.sender?.id != null && replyTo.sender.id == currentUserId,
                    onTap = { replyTo.id?.let(onReplyTap) }
                )
            }
            StickerMessage(message, isMine, isPending, onLongPress = { onLongPress(message) }, modifier = Modifier)
        }
        return
    }
    // فقاعة الطرف الآخر بلون السطح مع حدّ شعري — كانت تذوب في خلفية المحادثة المنقوشة
    val bgColor = if (isMine)
        MaterialTheme.colorScheme.primary
    else
        MaterialTheme.colorScheme.surface
    val incomingBorder = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
    val textColor = if (isMine)
        MaterialTheme.colorScheme.onPrimary
    else
        MaterialTheme.colorScheme.onSurface

    val shape = if (isMine)
        RoundedCornerShape(20.dp, 4.dp, 20.dp, 20.dp)
    else
        RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp)

    val pinkColor = Color(0xFFE91E8C)
    val isRevealed = revealedContent != null

    // عداد تنازلي للمحتوى المكشوف
    val remainingSeconds by produceState(initialValue = 30, key1 = revealedContent) {
        if (!isRevealed) return@produceState
        var secs = 30
        while (secs > 0) {
            delay(1_000L)
            secs--
            value = secs
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        message.storyRef?.let { ref ->
            com.chathala.hala.feature.stories.ui.StoryRefQuote(
                ref = ref,
                isMyStory = ref.owner == currentUserId,
                onOpen = { onOpenStory(ref) }
            )
        }
        // اقتباس الرد فوق الفقاعة (نمط iOS 11.6): خطّ موصل على الحافة الخارجية + «↩ رددتَ على…»
        // + بطاقة صلبة بإطار رفيع، ومسافة 4dp قبل الفقاعة بلا تداخل — قابل للنقر للقفز
        message.replyTo?.let { replyTo ->
            ReplyQuoteAbove(
                reply = replyTo,
                isMine = isMine,
                quotedMine = replyTo.sender?.id != null && replyTo.sender.id == currentUserId,
                onTap = { replyTo.id?.let(onReplyTap) }
            )
        }
        Box {
            Column(
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .clip(shape)
                    .background(bgColor)
                    .then(
                        when {
                            isRevealed -> Modifier.border(
                                width = 1.5.dp,
                                color = pinkColor.copy(alpha = 0.5f),
                                shape = shape
                            )
                            !isMine -> Modifier.border(1.dp, incomingBorder, shape)
                            else -> Modifier
                        }
                    )
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { onLongPress(message) }
                    )
                    .padding(
                        horizontal = if (message.type == "image") 0.dp else 14.dp,
                        vertical = if (message.type == "image") 0.dp else 10.dp
                    ),
                horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
            ) {
            var showFullscreen by remember { mutableStateOf(false) }
            when (message.type) {
                "video" -> VideoMessageContent(
                    message = message,
                    isMine = isMine,
                    state = videoState,
                    textColor = textColor,
                    onOpen = { onOpenVideo(message) },
                    isPremium = isPremium
                )
                "image" -> {
                    if (message.disappearing?.enabled == true && !isMine) {
                        DisappearingImageContent(
                            message = message,
                            expiresAtMs = disappearingExpiresAtMs,
                            isLoading = disappearingLoading,
                            isDestroyed = disappearingExpired,
                            awaitingReplay = awaitingReplay,
                            isPremium = isPremium,
                            onView = { onViewDisappearing(message) },
                            onReport = { reason -> onReportMedia(message, reason) }
                        )
                    } else if (message.disappearing?.enabled == true) {
                        // عند المرسِل: لا تُعرض الصورة نفسها — حالة فقط
                        SenderDisappearingContent(
                            durationSec = message.disappearing.duration ?: 10,
                            expiresAtMs = disappearingExpiresAtMs,
                            isDestroyed = disappearingExpired,
                            wasReplayed = message.disappearing.wasReplayed
                        )
                    } else {
                        ImageContent(
                            message = message,
                            isMine = isMine,
                            isPending = isPending,
                            onClick = { showFullscreen = true }
                        )
                    }
                    if (showFullscreen && !message.mediaUrl.isNullOrBlank()) {
                        FullscreenImageViewer(
                            url = message.mediaUrl,
                            onDismiss = { showFullscreen = false }
                        )
                    }
                }
                "audio" -> AudioContent(
                    message = message,
                    isMine = isMine,
                    isPlaying = audioPlayingId == message.id,
                    positionMs = audioPositionMs,
                    durationMs = audioDurationMs,
                    onToggle = { onToggleAudio(message) },
                    onSeek = onSeekAudio
                )
                else -> {
                    val content = (revealedContent ?: message.content)?.takeIf { it.isNotBlank() }
                    if (content != null) {
                        LinkifiedText(
                            text = content,
                            color = textColor,
                            linkColor = if (isMine) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    // عداد تنازلي للمحتوى المكشوف
                    if (isRevealed && message.type != "image") {
                        Spacer(Modifier.size(4.dp))
                        Text(
                            text = S.get(R.string.photo_hides_in, remainingSeconds),
                            style = MaterialTheme.typography.labelSmall,
                            color = pinkColor.copy(alpha = 0.7f)
                        )
                    }
                }
            }
            // الصور تعرض الوقت/الحالة كطبقة فوق الصورة نفسها
            if (message.type != "image") {
                Spacer(Modifier.size(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (message.isEdited == true) {
                        Text(
                            text = S.get(R.string.msg_edited),
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.6f)
                        )
                        Spacer(Modifier.size(4.dp))
                    }
                    Text(
                        text = NotificationFormat.timeAgo(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.7f)
                    )
                    if (isMine) {
                        Spacer(Modifier.size(4.dp))
                        if (deliveryFailure != null) Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = S.get(R.string.chat_send_failed),
                            tint = textColor, modifier = Modifier.size(16.dp)
                        ) else MineStatusIcon(
                            isPending = isPending,
                            isRead = message.isRead == true,
                            isDelivered = message.isDelivered == true,
                            tint = textColor.copy(alpha = 0.85f)
                        )
                    }
                }
            }
            } // end inner Column

            // شارة 🔞 للمحتوى المكشوف
            if (isRevealed && !isMine) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .align(Alignment.TopStart),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "🔞", style = MaterialTheme.typography.labelSmall)
                }
            }
        } // end Box

        if (isMine && deliveryFailure != null) {
            Text(
                text = deliveryFailure,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.widthIn(max = 280.dp).padding(horizontal = 8.dp, vertical = 4.dp)
            )
            Row {
                if (retryAllowed) TextButton(onClick = onRetry, enabled = retryEnabled) {
                    Text(S.get(R.string.chat_retry_send))
                }
                TextButton(onClick = onDiscardFailed) {
                    Text(S.get(R.string.chat_remove_failed))
                }
            }
        }

        // زر كشف الكلمات المحجوبة — للمرسل فقط عند الترويج الخارجي
        if (isMine && message.isExternalPromoBlocked == true) {
            Spacer(Modifier.size(4.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFFFF8C00).copy(alpha = 0.12f))
                    .clickable { onShowExternalPromoInfo(message) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "👁", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.size(6.dp))
                Text(
                    text = S.get(R.string.msg_reveal_blocked_words),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFF8C00)
                )
            }
        }

        // Reactions pills تحت الفقاعة
        message.reactions?.takeIf { it.isNotEmpty() }?.let { list ->
            Spacer(Modifier.size(4.dp))
            ReactionPills(
                reactions = list,
                currentUserId = currentUserId,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}

@Composable
private fun ReplyQuoteAbove(
    reply: com.chathala.hala.feature.chats.data.MessageReply,
    isMine: Boolean,
    quotedMine: Boolean,
    onTap: () -> Unit
) {
    val name = reply.sender?.name?.takeIf { it.isNotBlank() } ?: S.get(R.string.reply_user_fallback)
    val caption = when {
        isMine && quotedMine -> S.get(R.string.reply_you_to_yourself)
        isMine -> S.get(R.string.reply_you_to, name)
        quotedMine -> S.get(R.string.reply_to_you)
        else -> S.get(R.string.reply_to_their_message)
    }
    val (icon, text) = when (reply.type) {
        "image" -> if (reply.isSticker) null to S.get(R.string.sticker_label)
            else Icons.Filled.Image to S.get(R.string.msg_type_photo)
        "audio" -> Icons.Filled.Mic to S.get(R.string.msg_type_audio)
        "video" -> Icons.Filled.Videocam to S.get(R.string.reply_type_video)
        else -> {
            val c = reply.content.orEmpty()
            if (c.startsWith("📍")) Icons.Filled.Place to (c.split("|", limit = 2).getOrNull(1)?.takeIf { it.isNotBlank() } ?: S.get(R.string.reply_type_location))
            else null to c.ifBlank { "…" }
        }
    }
    val onSurface = MaterialTheme.colorScheme.onSurface
    val connector: @Composable () -> Unit = {
        Box(
            Modifier
                .width(2.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(1.dp))
                .background(onSurface.copy(alpha = 0.18f))
        )
    }
    Row(
        modifier = Modifier
            .padding(horizontal = 6.dp)
            .padding(bottom = 4.dp)
            .widthIn(max = 280.dp)
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onTap),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!isMine) connector()
        Column(horizontalAlignment = if (isMine) Alignment.End else Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.AutoMirrored.Filled.Reply, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(11.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(3.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .background(onSurface.copy(alpha = 0.05f))
                    .border(0.5.dp, onSurface.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (reply.isSticker) {
                    HalaAsyncImage(
                        model = reply.mediaUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                }
                if (icon != null) {
                    Icon(icon, null, tint = onSurface.copy(alpha = 0.7f), modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    text,
                    style = MaterialTheme.typography.bodySmall,
                    color = onSurface.copy(alpha = 0.7f),
                    maxLines = 2
                )
            }
        }
        if (isMine) connector()
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ImageContent(
    message: Message,
    isMine: Boolean,
    isPending: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .width(240.dp)
            .height(300.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
    ) {
        HalaAsyncImage(
            model = message.mediaUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // شارة مصدر الصورة (كاميرا / معرض) أعلى البداية
        message.imageSource?.let { src ->
            val (icon, label) = when (src.lowercase()) {
                "camera" -> Icons.Filled.PhotoCamera to S.get(R.string.source_camera)
                else -> Icons.Filled.PhotoLibrary to S.get(R.string.source_gallery)
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.size(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }

        // ملاحظة: الصور المؤقتة لا تمرّ من هنا عند المُرسِل — تُعرض عبر SenderDisappearingContent.

        // طبقة الوقت + الحالة أسفل الصورة مع تدرّج داكن
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                    )
                )
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.align(if (isMine) Alignment.BottomStart else Alignment.BottomEnd),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = NotificationFormat.timeAgo(message.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f)
                )
                if (isMine) {
                    Spacer(Modifier.size(4.dp))
                    MineStatusIcon(
                        isPending = isPending,
                        isRead = message.isRead == true,
                        isDelivered = message.isDelivered == true,
                        tint = Color.White
                    )
                }
            }
        }
    }

    val caption = message.content?.takeIf { it.isNotBlank() }
    if (caption != null) {
        Spacer(Modifier.size(6.dp))
        Text(
            text = caption,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

/** عارض صورة بملء الشاشة مع تكبير/تصغير بإصبعين. */
@Composable
private fun FullscreenImageViewer(url: String, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        com.chathala.hala.ui.components.FullScreenDialogWindow()

        var scale by remember { mutableStateOf(1f) }
        var offsetX by remember { mutableStateOf(0f) }
        var offsetY by remember { mutableStateOf(0f) }
        val transformState = rememberTransformableState { zoomChange, panChange, _ ->
            scale = (scale * zoomChange).coerceIn(1f, 4f)
            offsetX += panChange.x
            offsetY += panChange.y
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(onClick = onDismiss)
        ) {
            HalaAsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY
                    )
                    .transformable(transformState)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = S.get(R.string.action_close),
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * حالة الصورة المؤقتة عند **المُرسِل** — لا تُعرض الصورة نفسها ولا يمكنه فتحها،
 * فقط حالة: «لم تُفتح بعد» ← «فُتحت — تختفي بعد N ثانية» ← «انتهت».
 */
@Composable
private fun SenderDisappearingContent(
    durationSec: Int,
    expiresAtMs: Long?,
    isDestroyed: Boolean,
    wasReplayed: Boolean = false
) {
    val nowMs by produceNow()
    val isViewing = !isDestroyed && expiresAtMs != null && nowMs < expiresAtMs
    val expired = isDestroyed || (expiresAtMs != null && nowMs >= expiresAtMs)
    val remainingSec = if (isViewing)
        ((expiresAtMs!! - nowMs) / 1000).toInt().coerceAtLeast(0)
    else 0

    Row(
        modifier = Modifier
            .width(240.dp)
            .clip(RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = when {
                expired -> "🔒"
                isViewing -> "⏱"
                else -> "🕓"
            },
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.size(8.dp))
        Column {
            Text(
                text = S.get(R.string.temp_photo),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onPrimary
            )
            Text(
                text = when {
                    wasReplayed && !isViewing -> S.get(R.string.media_reopened_once)
                    expired -> S.get(R.string.label_expired)
                    isViewing -> S.get(R.string.photo_opened_disappears, remainingSec)
                    else -> S.get(R.string.photo_not_opened, durationSec)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun DisappearingImageContent(
    message: Message,
    expiresAtMs: Long?,
    isLoading: Boolean,
    isDestroyed: Boolean,
    onView: () -> Unit,
    onReport: (com.chathala.hala.feature.reporting.data.ReportReason) -> Unit = {},
    awaitingReplay: Boolean = false,
    isPremium: Boolean = false
) {
    val durationSec = message.disappearing?.duration ?: 10
    var reportOpen by remember { mutableStateOf(false) }
    if (reportOpen) {
        com.chathala.hala.feature.stories.ui.StoryReportDialog(
            title = S.get(R.string.media_report),
            onDismiss = { reportOpen = false },
            onReason = { reason -> reportOpen = false; onReport(reason) }
        )
    }
    val nowMs by produceNow()
    val isViewing = !isDestroyed && expiresAtMs != null && nowMs < expiresAtMs
    val isExpired = isDestroyed || (expiresAtMs != null && nowMs >= expiresAtMs)
    val remainingSec = if (isViewing)
        ((expiresAtMs!! - nowMs) / 1000).toInt().coerceAtLeast(0)
    else durationSec

    val phase = when {
        awaitingReplay && !isViewing && !isLoading -> "replay"
        isExpired -> "expired"
        isViewing -> "viewing"
        isLoading -> "loading"
        else -> "locked"
    }
    Box(
        modifier = Modifier
            .width(240.dp)
            .height(280.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        // تلاشٍ سلس عند انتهاء الصلاحية — تأثير «التدمير الذاتي»
        androidx.compose.animation.Crossfade(
            targetState = phase,
            animationSpec = androidx.compose.animation.core.tween(durationMillis = 500),
            label = "disappearing-phase"
        ) { p ->
        when (p) {
            "expired" -> {
                // انتهت
                Column(
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "🔒",
                        style = MaterialTheme.typography.displayMedium
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = S.get(R.string.photo_expired),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            "replay" -> {
                // ↩️ إعادة تشغيل مرة واحدة (هلا+) — الضغط يفتحها أو يقود للاشتراك
                Column(
                    modifier = Modifier.fillMaxWidth().fillMaxHeight().clickable(onClick = onView),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = if (isPremium) "↩️" else "👑", style = MaterialTheme.typography.displayMedium)
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = S.get(if (isPremium) R.string.media_replay_once else R.string.media_replay_premium),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            "viewing" -> {
                Box(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                    HalaAsyncImage(
                        model = coil.request.ImageRequest.Builder(androidx.compose.ui.platform.LocalContext.current)
                            .data(message.mediaUrl)
                            .diskCachePolicy(coil.request.CachePolicy.DISABLED)
                            .memoryCacheKey(message.mediaUrl)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.width(240.dp).height(280.dp)
                    )
                    // عداد تنازلي في الزاوية
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.7f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "⏱  $remainingSec",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    // ⚑ بلاغ
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .size(30.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.7f))
                            .clickable { reportOpen = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            androidx.compose.material.icons.Icons.Filled.Flag,
                            contentDescription = S.get(R.string.media_report),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            "loading" -> {
                // تُنزَّل الآن — المؤقّت لا يبدأ قبل اكتمال التحميل
                Column(
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = S.get(R.string.photo_loading),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            else -> {
                // غير مشاهدة بعد — blurred placeholder
                Column(
                    modifier = Modifier
                        .fillMaxWidth().fillMaxHeight()
                        .clickable { onView() },
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "👁️",
                        style = MaterialTheme.typography.displayMedium
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = S.get(R.string.photo_tap_to_view),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.size(4.dp))
                    Text(
                        text = S.get(R.string.photo_disappears_in, durationSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        }
    }
}

/** كل ثانية، يُرجع الوقت الحالي لتحديث الـ countdown. */
@Composable
private fun produceNow(): androidx.compose.runtime.State<Long> {
    return androidx.compose.runtime.produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            kotlinx.coroutines.delay(250)
            value = System.currentTimeMillis()
        }
    }
}

/** بطاقة عنبرية هادئة: الهدف حماية المستلم لا تقييده. */
@Composable
private fun SafetyNoticeCard(
    notice: com.chathala.hala.feature.chats.data.SafetyNotice,
    onReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val amber = Color(0xFFF59E0B)
    val arabic = com.chathala.hala.core.i18n.LocaleManager.locale.language == "ar"
    Row(modifier = modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.Center) {
        Row(
            modifier = Modifier
                .widthIn(max = 330.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(amber.copy(alpha = 0.12f))
                .border(1.dp, amber.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            androidx.compose.material3.Icon(
                imageVector = if (notice.isMoney) Icons.Filled.Payments else Icons.Filled.GppMaybe,
                contentDescription = null,
                tint = amber,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.size(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = notice.title(arabic) ?: S.get(R.string.safety_notice_title),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = notice.text(arabic),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (notice.isMoney) {
                    Text(
                        text = S.get(R.string.safety_notice_report),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFFDC2626))
                            .clickable(onClick = onReport)
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SystemMessageBubble(message: Message, modifier: Modifier = Modifier) {
    val label = remember(message.content) {
        val c = message.content?.trim().orEmpty()
        if (c.startsWith("{")) {
            runCatching {
                val obj = org.json.JSONObject(c)
                obj.optString("textAr").takeIf { it.isNotBlank() }
                    ?: obj.optString("textEn").takeIf { it.isNotBlank() }
                    ?: c
            }.getOrDefault(c)
        } else c
    }
    if (label.isBlank()) return
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun DeletedBubble(isMine: Boolean, modifier: Modifier = Modifier) {
    val shape = if (isMine)
        RoundedCornerShape(20.dp, 4.dp, 20.dp, 20.dp)
    else
        RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                    shape = shape
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = S.get(R.string.msg_was_deleted),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AudioContent(
    message: Message,
    isMine: Boolean,
    isPlaying: Boolean,
    positionMs: Int,
    durationMs: Int,
    onToggle: () -> Unit,
    onSeek: (Message, Float) -> Unit
) {
    val accentColor = if (isMine)
        MaterialTheme.colorScheme.onPrimary
    else
        MaterialTheme.colorScheme.primary

    val totalSeconds = (message.audioDuration?.toInt() ?: (durationMs / 1000)).coerceAtLeast(1)
    val currentSeconds = (positionMs / 1000).coerceAtMost(totalSeconds)
    val progress = if (isPlaying && durationMs > 0)
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    else 0f

    val fallback = rememberFallbackWaveform(message.id)
    val levels = remember(message.audioWaveform, fallback) {
        message.audioWaveform
            ?.takeIf { it.isNotEmpty() }
            ?.map { it.toFloat() }
            ?: fallback
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.widthIn(min = 180.dp, max = 260.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.2f))
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) S.get(R.string.action_pause) else S.get(R.string.action_play),
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            VoiceWaveform(
                levels = levels,
                progress = progress,
                playedColor = accentColor,
                remainingColor = accentColor.copy(alpha = 0.28f),
                // التنقّل متاح للمقطع الجاري فقط — الآخرون لم يُحمَّلوا بعد
                onSeek = if (isPlaying) { f -> onSeek(message, f) } else null
            )
            Spacer(Modifier.size(4.dp))
            val displaySeconds = if (isPlaying) currentSeconds else totalSeconds
            Text(
                text = ChatInputBarFormatter.formatDuration(displaySeconds),
                style = MaterialTheme.typography.labelSmall,
                color = accentColor.copy(alpha = 0.9f)
            )
        }
    }
}

@Composable
private fun SensitiveBubble(
    onReveal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 240.dp)
                .clip(shape)
                .background(Color(0xFF2D0A1F))
                .border(1.dp, Color(0xFFE91E8C).copy(alpha = 0.4f), shape)
                .clickable { onReveal() }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.End
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = S.get(R.string.sensitive_content),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                    ),
                    color = Color(0xFFE91E8C)
                )
                Spacer(Modifier.size(6.dp))
                Text(text = "🔞", style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.size(4.dp))
            Text(
                text = S.get(R.string.tap_to_reveal),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFE91E8C).copy(alpha = 0.7f)
            )
        }
    }
}

// wrapper لتفادي import circular — ChatInputBar.formatDuration private
internal object ChatInputBarFormatter {
    fun formatDuration(seconds: Int): String {
        val m = seconds / 60
        val s = seconds % 60
        return "%d:%02d".format(m, s)
    }
}

/**
 * حالة رسالتي كواتساب:
 * ⏱ قيد الإرسال · ✓ أُرسلت · ✓✓ باهتان = سُلِّمت · ✓✓ ملوّنان = قُرئت.
 */
@Composable
private fun MineStatusIcon(
    isPending: Boolean,
    isRead: Boolean,
    isDelivered: Boolean = false,
    tint: androidx.compose.ui.graphics.Color
) {
    // أزرق فاتح داخل الفقاعة الملوّنة (مطابق لـ iOS) — القائمة تستعمل 0EA5E9 الأغمق
    val readTint = Color(0xFF7DE3FF)
    Icon(
        imageVector = when {
            isPending -> Icons.Filled.Schedule
            isRead || isDelivered -> Icons.Filled.DoneAll
            else -> Icons.Filled.Done
        },
        contentDescription = when {
            isPending -> S.get(R.string.status_sending)
            isRead -> S.get(R.string.status_read)
            isDelivered -> S.get(R.string.status_delivered)
            else -> S.get(R.string.status_sent)
        },
        tint = if (isRead) readTint else tint,
        modifier = Modifier.size(14.dp)
    )
}

fun Message.isSticker(): Boolean = type == "image" && imageSource == "sticker" && isDeleted != true

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun StickerMessage(
    message: Message,
    isMine: Boolean,
    isPending: Boolean,
    onLongPress: () -> Unit,
    modifier: Modifier
) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val bounce = remember { androidx.compose.animation.core.Animatable(1f) }
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        HalaAsyncImage(
            model = message.mediaUrl,
            contentDescription = com.chathala.hala.feature.stickers.StickerLibrary.stickerForUrl(message.mediaUrl)?.name
                ?: S.get(R.string.sticker_label),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .padding(horizontal = 6.dp)
                .size(140.dp)
                .graphicsLayer { scaleX = bounce.value; scaleY = bounce.value; alpha = if (isPending) 0.6f else 1f }
                .combinedClickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        scope.launch {
                            bounce.animateTo(1.15f, androidx.compose.animation.core.tween(120))
                            bounce.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.4f))
                        }
                    },
                    onLongClick = onLongPress
                )
        )
        Text(
            text = NotificationFormat.timeAgo(message.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
    }
}
