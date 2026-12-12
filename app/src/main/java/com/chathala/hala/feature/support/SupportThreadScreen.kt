package com.chathala.hala.feature.support

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoveToInbox
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chathala.hala.HalaApp
import com.chathala.hala.R
import com.chathala.hala.core.i18n.LocaleManager
import com.chathala.hala.core.i18n.S
import com.chathala.hala.core.presence.parseServerTime
import com.chathala.hala.feature.notifications.util.NotificationFormat
import com.chathala.hala.ui.components.ErrorState
import com.chathala.hala.ui.components.OfficialBadge
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

private val Green = Color(0xFF43A047)
private val Amber = Color(0xFFFFB300)
private val Blue = Color(0xFF1E88E5)

private val SupportLogoBackground = Color(red = 0.12f, green = 0.13f, blue = 0.16f)

/**
 * شعار التطبيق الداكن في دائرة — صورة «مركز البلاغات» في الصفّ والترويسة والشريط الداخلي.
 * كاملاً (Fit) بحشوة 10% على لون خلفيته نفسه: القصّ كان يقطع كلمة «هلا».
 */
@Composable
fun SupportTeamAvatar(size: Dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.support_logo),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(SupportLogoBackground)
            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), CircleShape)
            .padding(size * 0.1f)
    )
}

/** صفّ «مركز البلاغات» في قائمة المحادثات (موضعه: supportInsertIndex). نصّه قد يذكر اسم المبلَّغ عنه ← يُخفى مع بقية القائمة. */
@Composable
fun SupportThreadRow(summary: SupportSummary, showMessageText: Boolean, onClick: () -> Unit) {
    val last = summary.lastMessage ?: return
    val hasUnread = summary.unread > 0
    val preview = when {
        showMessageText && last.isMine -> S.get(R.string.support_you_prefix, last.text)
        showMessageText -> last.text
        summary.unread > 1 -> S.get(R.string.chats_new_messages)
        hasUnread -> S.get(R.string.chats_new_message)
        last.isMine -> S.get(R.string.chats_sent)
        else -> S.get(R.string.chats_received)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (hasUnread) MaterialTheme.colorScheme.primary.copy(alpha = 0.06f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SupportTeamAvatar(size = 58.dp, modifier = Modifier.padding(1.dp))
        Spacer(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = S.get(R.string.support_team_name),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1
                )
                Spacer(Modifier.size(5.dp))
                OfficialBadge(size = 14.dp)
                Spacer(Modifier.weight(1f))
                Text(
                    text = last.createdAt?.let(NotificationFormat::timeAgo).orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Normal),
                    color = when {
                        hasUnread && !showMessageText -> MaterialTheme.colorScheme.primary
                        hasUnread -> MaterialTheme.colorScheme.onBackground
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (hasUnread) {
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = if (summary.unread > 99) "99+" else summary.unread.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SupportThreadScreen(onBack: () -> Unit, onAppeal: (String) -> Unit) {
    val store = (LocalContext.current.applicationContext as HalaApp).supportStore
    val state by store.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var draft by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    // كل عودة للشاشة: تحميل ثم تعليم بالقراءة — لا تُعلَّم مقروءة والشاشة في الخلفية
    LifecycleResumeEffect(Unit) {
        store.setVisible(true)
        scope.launch { store.load() }
        onPauseOrDispose { store.setVisible(false) }
    }
    // القائمة معكوسة: الأحدث عنصر 0 فيبقى ظاهراً حين تفتح لوحة المفاتيح
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) listState.scrollToItem(0)
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().imePadding()) {
            Header(onBack)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    reverseLayout = true,
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Top)
                ) {
                    items(state.messages.asReversed(), key = { it.id }) { SupportBubble(it, onAppeal) }
                    item(key = "intro") { Intro() }
                }
                if (state.loading) CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                val loadError = state.loadError
                if (loadError != null && state.messages.isEmpty()) {
                    ErrorState(message = loadError, onRetry = { scope.launch { store.load() } })
                }
            }
            Composer(
                draft = draft,
                onDraft = { draft = it.take(state.textMax); error = null },
                error = error,
                sending = state.sending,
                onSend = {
                    val text = draft
                    scope.launch {
                        val failure = store.send(text)
                        if (failure != null) error = failure
                        // ما كُتب أثناء الإرسال لا يُمحى
                        else if (draft == text) draft = ""
                    }
                }
            )
        }
    }
}

@Composable
private fun Header(onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = S.get(R.string.back), tint = MaterialTheme.colorScheme.onBackground)
        }
        SupportTeamAvatar(size = 42.dp)
        Spacer(Modifier.size(10.dp))
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = S.get(R.string.support_team_name),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.size(5.dp))
                OfficialBadge(size = 14.dp)
            }
            Text(
                text = S.get(R.string.support_team_subtitle),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Intro() {
    Text(
        text = S.get(R.string.support_intro),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp)
    )
}

private data class KindStyle(val title: Int, val icon: ImageVector, val color: Color)

/** عنوان الفقاعة بحسب نوعها — null للنصّ العادي ولأيّ نوع لا نعرفه بعد. */
@Composable
private fun kindStyle(message: SupportMessage): KindStyle? {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    return when (message.kind) {
        "received" -> KindStyle(R.string.support_kind_received, Icons.Filled.MoveToInbox, Blue)
        "resolved" -> KindStyle(R.string.support_kind_resolved, Icons.Filled.VerifiedUser, Green)
        "reviewed" -> KindStyle(R.string.support_kind_reviewed, Icons.Filled.CheckCircle, Green)
        "no_violation" -> KindStyle(R.string.support_kind_no_violation, Icons.Filled.RemoveCircle, muted)
        "cancelled" -> KindStyle(R.string.support_kind_cancelled, Icons.Filled.Cancel, muted)
        "penalty" -> when (message.penalty?.action) {
            "warn" -> KindStyle(R.string.support_kind_warn, Icons.Filled.Warning, Amber)
            "restrict" -> KindStyle(R.string.support_kind_restrict, Icons.Filled.Lock, Amber)
            else -> KindStyle(R.string.support_kind_suspend, Icons.Filled.Block, MaterialTheme.colorScheme.error)
        }
        "message_removed" -> KindStyle(R.string.support_kind_message_removed, Icons.Filled.Delete, Amber)
        "conversation_locked" -> KindStyle(R.string.support_kind_conversation_locked, Icons.Filled.Lock, Amber)
        "moderation" -> KindStyle(R.string.support_kind_moderation, Icons.Filled.Shield, Blue)
        else -> null
    }
}

private fun bubbleTime(at: Long): String {
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochMilli(at).atZone(zone).toLocalDate() == LocalDate.now(zone)
    return SimpleDateFormat(if (today) "h:mm a" else "d MMM · h:mm a", LocaleManager.locale).format(Date(at))
}

@Composable
private fun SupportBubble(message: SupportMessage, onAppeal: (String) -> Unit) {
    val mine = message.isMine
    val style = if (mine) null else kindStyle(message)
    val textColor = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            border = if (style != null) BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)) else null,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // من كتبها: النظام تلقائياً أم مشرف بيده
                if (!mine) {
                    val moderator = message.isModeratorReply
                    val tagColor = if (moderator) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (moderator) Icons.Filled.HowToReg else Icons.Filled.Settings,
                            contentDescription = null, tint = tagColor, modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(
                            S.get(if (moderator) R.string.support_tag_moderator else R.string.support_tag_auto),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = tagColor
                        )
                    }
                }
                if (style != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(style.icon, contentDescription = null, tint = style.color, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(S.get(style.title), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = textColor)
                    }
                    message.categoryLabel?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(message.text, style = MaterialTheme.typography.bodyMedium, color = textColor)
                message.penalty?.let { penalty ->
                    val until = parseServerTime(penalty.until)
                    if (until != null && until > System.currentTimeMillis()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.size(5.dp))
                            Text(
                                text = S.get(R.string.support_penalty_until, bubbleTime(until)),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { onAppeal(penalty.appealType) },
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(S.get(R.string.support_appeal), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
                parseServerTime(message.createdAt)?.let {
                    Text(bubbleTime(it), style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.65f))
                }
            }
        }
    }
}

@Composable
private fun Composer(draft: String, onDraft: (String) -> Unit, error: String?, sending: Boolean, onSend: () -> Unit) {
    val canSend = draft.isNotBlank() && !sending
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (error != null) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 6.dp, bottom = 4.dp)
                )
            }
            Row(verticalAlignment = Alignment.Bottom) {
                TextField(
                    value = draft,
                    onValueChange = onDraft,
                    placeholder = { Text(S.get(R.string.support_input_hint)) },
                    maxLines = 5,
                    shape = RoundedCornerShape(22.dp),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.size(8.dp))
                Box(
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = if (canSend) 1f else 0.5f))
                        .clickable(enabled = canSend, onClick = onSend),
                    contentAlignment = Alignment.Center
                ) {
                    if (sending) CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    else Icon(Icons.Filled.ArrowUpward, contentDescription = S.get(R.string.action_send), tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
    }
}
