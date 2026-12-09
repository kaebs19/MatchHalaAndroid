package com.chathala.hala.feature.chats.ui.pending

import com.chathala.hala.core.i18n.S
import com.chathala.hala.R

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.chathala.hala.feature.chats.data.PendingRequest
import com.chathala.hala.feature.chats.ui.pending.components.GreetingDialog
import com.chathala.hala.feature.notifications.util.NotificationFormat
import com.chathala.hala.ui.components.ErrorState
import com.chathala.hala.ui.components.enterAnimation
import com.chathala.hala.ui.components.HalaSnackbarHost
import com.chathala.hala.ui.components.rememberHalaSnackbarHost
import com.chathala.hala.ui.components.HalaAsyncImage

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PendingRequestsScreen(
    onBack: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onOpenRequestPreview: (String) -> Unit = {},
    viewModel: PendingRequestsViewModel = viewModel(factory = PendingRequestsViewModel.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHost = rememberHalaSnackbarHost()
    var greetingTarget by remember { mutableStateOf<PendingRequest?>(null) }
    var withdrawTarget by remember { mutableStateOf<PendingRequest?>(null) }

    LaunchedEffect(Unit) {
        viewModel.message.collect { snackbarHost.showSnackbar(it) }
    }
    LaunchedEffect(Unit) {
        viewModel.acceptedEvent.collect { evt -> onOpenConversation(evt.conversationId) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopBar(onBack = onBack)
            TabRow(
                selected = state.tab,
                receivedCount = state.receivedCount,
                sentCount = state.sentCount,
                onSelect = viewModel::selectTab
            )
            if (state.tab == PendingTab.RECEIVED && state.received.size >= 2) {
                SortBar(bestMatch = state.sortBestMatch, onSelect = viewModel::setSortBestMatch)
            }

            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = { viewModel.refresh() },
                modifier = Modifier.fillMaxSize().weight(1f)
            ) {
                when {
                    state.loading && state.items.isEmpty() -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) }

                    state.error != null && state.items.isEmpty() -> ErrorState(
                        message = state.error ?: "",
                        onRetry = viewModel::load
                    )

                    state.items.isEmpty() -> EmptyPending(state.tab)

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 12.dp,
                            vertical = 8.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // توقّعات واضحة للمُرسِل: الصمت بلا تفسير يُقرأ رفضاً فيغادر
                        if (state.tab == PendingTab.SENT) {
                            item(key = "sent_tip") { SentTipCard() }
                        }
                        items(state.items, key = { it.id }) { req ->
                            RequestListItem(
                                // قبول/رفض/سحب: الصفّ يتلاشى والبقية تنزلق لمكانه بدل القفز
                                modifier = Modifier.animateItem(),
                                request = req,
                                isSent = state.tab == PendingTab.SENT,
                                isPriority = req.id in state.receivedBucket.second,
                                isProcessing = req.id in state.processingIds,
                                onOpen = { onOpenRequestPreview(req.id) },
                                onCancelSent = { withdrawTarget = req }
                            )
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                    }
                }
            }
        }

        HalaSnackbarHost(
            hostState = snackbarHost,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    withdrawTarget?.let { target ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { withdrawTarget = null },
            title = { Text(S.get(R.string.pending_withdraw_title)) },
            text = {
                Text(S.get(R.string.pending_withdraw_body, target.creator?.name ?: S.get(R.string.label_user)))
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    viewModel.cancelSent(target.id)
                    withdrawTarget = null
                }) { Text(S.get(R.string.pending_withdraw_confirm), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { withdrawTarget = null }) {
                    Text(S.get(R.string.action_cancel))
                }
            }
        )
    }

    greetingTarget?.let { target ->
        GreetingDialog(
            senderName = target.creator?.name,
            onDismiss = { greetingTarget = null },
            onConfirm = { greeting ->
                viewModel.accept(target.id, greeting = greeting)
                greetingTarget = null
            }
        )
    }
}

@Composable
private fun TopBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Text(
            text = S.get(R.string.pending_requests_title),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@Composable
private fun TabRow(
    selected: PendingTab,
    receivedCount: Int,
    sentCount: Int,
    onSelect: (PendingTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        TabPill(
            label = S.get(R.string.pending_received),
            count = receivedCount,
            selected = selected == PendingTab.RECEIVED,
            onClick = { onSelect(PendingTab.RECEIVED) }
        )
        TabPill(
            label = S.get(R.string.pending_sent),
            count = sentCount,
            selected = selected == PendingTab.SENT,
            onClick = { onSelect(PendingTab.SENT) }
        )
    }
}

@Composable
private fun TabPill(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary
             else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary
             else MaterialTheme.colorScheme.onSurface
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = fg
        )
        if (count > 0) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f)
                        else MaterialTheme.colorScheme.primary
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) Color.White else MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
private fun RequestListItem(
    request: PendingRequest,
    isSent: Boolean,
    isProcessing: Boolean,
    onOpen: () -> Unit,
    isPriority: Boolean = false,
    modifier: Modifier = Modifier,
    onCancelSent: () -> Unit
) {
    val creator = request.creator
    val isPremium = creator?.isPremium == true
    val ringColor = if (isPremium) Color(0xFFFFB300) else MaterialTheme.colorScheme.primary

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                RingAvatar(url = creator?.profileImage, ringColor = ringColor, name = creator?.name)
                if (isSent && creator?.isOnline == true) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.background)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF34C759))
                    )
                }
            }

            Spacer(Modifier.size(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // السطر الأول: الاسم (+ توثيق) واليمين الوقت
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = creator?.name ?: S.get(R.string.label_user),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (creator?.isVerified == true) {
                        Spacer(Modifier.size(4.dp))
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = NotificationFormat.timeAgo(request.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!isSent && request.isStoryReply) {
                    Text(
                        text = S.get(R.string.story_ref_to_me),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

                // السطر الثاني: معاينة الرسالة إن وُجدت، وإلا نص الحالة — مع شارة "جديد" على الطرف
                val initial = request.initialMessage?.content?.takeIf { it.isNotBlank() }
                    ?: request.stickerUrl?.let { S.get(R.string.sticker_label) }
                if (isSent) {
                    SentStatusLine(request)
                } else Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = initial ?: if (isSent) S.get(R.string.pending_awaiting_reply) else S.get(R.string.pending_wants_to_talk),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (initial != null)
                            MaterialTheme.colorScheme.onSurfaceVariant
                        else
                            MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!isSent) ReceivedBadge(request, isPriority)
                }
            }

            if (!isSent) request.storyRef?.let { ref ->
                Spacer(Modifier.size(10.dp))
                com.chathala.hala.feature.stories.ui.StoryRefThumb(ref, Modifier.size(width = 36.dp, height = 52.dp))
            }

            // المرسَلة فقط: زر إلغاء صغير. المستلَمة: نقرة على الصف تفتح المعاينة.
            if (isSent) {
                Spacer(Modifier.size(8.dp))
                CircleActionButton(
                    icon = Icons.Filled.Close,
                    bg = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    fg = MaterialTheme.colorScheme.error,
                    enabled = !isProcessing,
                    onClick = onCancelSent
                )
            }
        }
    }
}

/** «بانتظار الرد • ينتهي خلال 3 أيام» + «ذكّرناه بطلبك» إن أُرسل التذكير. */
@Composable
private fun SentStatusLine(request: PendingRequest) {
    val left = NotificationFormat.timeLeft(request.expiresAt)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = S.get(R.string.pending_awaiting_reply),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
            if (left != null) {
                Text(
                    text = "  •  ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
                Text(
                    text = left.first,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (left.second) Color(0xFFFF9500) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
        if (request.reminderSent == true) {
            Text(
                text = S.get(R.string.pending_reminded),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun SentTipCard() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Filled.Schedule,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.size(10.dp))
        Text(
            text = S.get(R.string.pending_sent_tip),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** شريط الترتيب: الأحدث (افتراضي) أو الأنسب — مثل iOS `sortBar`. */
@Composable
private fun SortBar(bestMatch: Boolean, onSelect: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(false to S.get(R.string.pending_sort_newest), true to S.get(R.string.pending_sort_best)).forEach { (mode, label) ->
            val selected = bestMatch == mode
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        else Color.Transparent
                    )
                    .clickable { onSelect(mode) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

/**
 * شارة الطلب الوارد — واحدة فقط بالأولوية:
 * ينتهي قريباً (آخر يومين) ← مقترح (أعلى ثلاثة في «الأنسب») ← جديد (آخر 24س).
 * ⚠️ «جديد» كانت على كل طلب مهما قدُم فلا تعني شيئاً.
 */
@Composable
private fun ReceivedBadge(request: PendingRequest, isPriority: Boolean) {
    val age = NotificationFormat.ageMillis(request.createdAt)
    val dayMs = 24 * 3_600_000L
    val leftMs = age?.let { 7 * dayMs - it }
    when {
        leftMs != null && leftMs in 1..(2 * dayMs) -> {
            val hours = (leftMs / 3_600_000).toInt()
            val label = if (hours < 24) S.plural(R.plurals.pending_expires_hours, hours)
                        else S.plural(R.plurals.pending_expires_days, hours / 24)
            Spacer(Modifier.size(6.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFF9500),
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFFF9500).copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
        isPriority -> {
            Spacer(Modifier.size(6.dp))
            Text(
                text = S.get(R.string.pending_suggested),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
        age != null && age < dayMs -> {
            Spacer(Modifier.size(6.dp))
            NewBadge()
        }
    }
}

@Composable
private fun NewBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.error)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = S.get(R.string.label_new),
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun CircleActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    bg: Color,
    fg: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun RingAvatar(url: String?, ringColor: Color, name: String?) {
    Box(
        modifier = Modifier
            .size(62.dp)
            .clip(CircleShape)
            .border(width = 2.dp, color = ringColor, shape = CircleShape)
            .padding(3.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        HalaAsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            fallbackName = name,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun EmptyPending(tab: PendingTab) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).enterAnimation(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Inbox,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            modifier = Modifier.size(64.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (tab == PendingTab.RECEIVED) S.get(R.string.pending_empty_received) else S.get(R.string.pending_empty_sent),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (tab == PendingTab.RECEIVED)
                S.get(R.string.pending_empty_received_desc)
            else
                S.get(R.string.pending_empty_sent_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
