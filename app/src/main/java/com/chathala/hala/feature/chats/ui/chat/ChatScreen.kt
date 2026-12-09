package com.chathala.hala.feature.chats.ui.chat

import com.chathala.hala.core.presence.PresenceDot
import com.chathala.hala.core.presence.PresenceState
import com.chathala.hala.core.presence.stateOf
import com.chathala.hala.core.i18n.S
import com.chathala.hala.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ButtonDefaults
import coil.compose.AsyncImage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chathala.hala.core.storage.AppPreferences
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chathala.hala.feature.chats.ui.chat.components.ChatInputBar
import com.chathala.hala.feature.chats.ui.chat.components.ChatMode
import com.chathala.hala.feature.chats.ui.chat.components.ChatModeDialog
import com.chathala.hala.feature.chats.ui.chat.components.ImagePreviewScreen
import com.chathala.hala.feature.chats.ui.chat.components.ForwardSheet
import com.chathala.hala.feature.chats.ui.chat.components.MessageBubble
import com.chathala.hala.ui.components.chatWallpaper
import com.chathala.hala.feature.chats.ui.chat.components.MuteDialog
import com.chathala.hala.feature.chats.ui.chat.components.EditMessageDialog
import com.chathala.hala.feature.chats.ui.chat.components.MessageContextMenu
import com.chathala.hala.feature.chats.ui.chat.components.ReplyPreviewBar
import com.chathala.hala.feature.chats.ui.chat.components.ChatListItem
import com.chathala.hala.feature.chats.ui.chat.components.buildChatList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import com.chathala.hala.ui.components.ErrorState
import com.chathala.hala.ui.components.HalaSnackbarHost
import com.chathala.hala.ui.components.rememberHalaSnackbarHost
import com.chathala.hala.ui.theme.contrastBorderColor
import com.chathala.hala.ui.components.HalaAsyncImage

@Composable
fun ChatScreen(
    conversationId: String,
    onBack: () -> Unit,
    onOpenRequestPreview: (String) -> Unit = {},
    onOpenUserProfile: (String) -> Unit = {},
    onOpenContentSettings: () -> Unit = {},
    onOpenRequests: () -> Unit = {},
    onOpenSubscription: () -> Unit = {},
    viewModel: ChatViewModel = viewModel(factory = ChatViewModel.factory(conversationId))
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playback by viewModel.audioPlayer.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val snackbarHost = rememberHalaSnackbarHost()
    val context = LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val sensitiveContentEnabled by AppPreferences(context).sensitiveContentEnabled
        .collectAsStateWithLifecycle(initialValue = false)
    val chatWallpaper by AppPreferences(context).chatWallpaper
        .collectAsStateWithLifecycle(initialValue = com.chathala.hala.core.storage.ChatWallpaper.HEARTS)
    var menuExpanded by remember { mutableStateOf(false) }
    var showMuteDialog by remember { mutableStateOf(false) }
    var showChatModeDialog by remember { mutableStateOf(false) }
    var storyViewerOpen by remember { mutableStateOf(false) }
    var storyStartId by remember { mutableStateOf<String?>(null) }
    val storyManager = (LocalContext.current.applicationContext as com.chathala.hala.HalaApp).storyManager
    LaunchedEffect(state.otherUserId) {
        state.otherUserId?.let { storyManager.loadStatuses(listOf(it)) }
    }
    var showReportSheet by remember { mutableStateOf(false) }
    // من بطاقة «طلب أموال»: الرسالة المعنية، والسبب مُحدَّد سلفاً
    var moneyReport by remember { mutableStateOf<com.chathala.hala.feature.chats.data.SafetyNotice?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }
    // حدود كل فقاعة في جذر الشاشة — تُثبَّت عندها قائمة الضغط المطوّل بنمط iOS
    val bubbleBounds = remember { androidx.compose.runtime.mutableStateMapOf<String, androidx.compose.ui.geometry.Rect>() }

    state.retryConfirmationId?.let { localId ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = viewModel::dismissRetryConfirmation,
            title = { Text(S.get(R.string.chat_retry_title)) },
            text = { Text(S.get(R.string.chat_retry_uncertain)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { viewModel.retryMessage(localId, confirmed = true) }) {
                    Text(S.get(R.string.chat_retry_send))
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = viewModel::dismissRetryConfirmation) {
                    Text(S.get(R.string.action_cancel))
                }
            }
        )
    }

    LaunchedEffect(state.conversationDeleted) {
        if (state.conversationDeleted) onBack()
    }

    // إعادة توجيه: لو المحادثة pending وأنا المستلِم → افتح شاشة معاينة الطلب بدل الشات
    LaunchedEffect(state.conversationStatus, state.isCreator) {
        if (state.conversationStatus == "pending" && !state.isCreator) {
            onOpenRequestPreview(conversationId)
        }
    }

    LaunchedEffect(Unit) {
        launch { viewModel.openSubscription.collect { onOpenSubscription() } }
        viewModel.message.collect { snackbarHost.showSnackbar(it) }
    }

    val coroutineScope = rememberCoroutineScope()
    val chatItems = remember(state.messages, state.firstUnreadId) {
        buildChatList(state.messages, state.firstUnreadId)
    }
    val isAtBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf true
            last >= info.totalItemsCount - 2
        }
    }
    val isAtTop by remember {
        derivedStateOf {
            (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 30)
        }
    }
    // Pagination: عند الوصول للأعلى نطلب الأقدم
    LaunchedEffect(isAtTop, state.hasMore, state.loadingOlder) {
        if (isAtTop && state.hasMore && !state.loadingOlder && state.messages.isNotEmpty()) {
            viewModel.loadOlder()
        }
    }
    // هل أُجري التمرير الأولي (لآخر رسالة/أول غير مقروءة) عند فتح المحادثة؟
    var initialScrolled by rememberSaveable(conversationId) { mutableStateOf(false) }

    // «كان المستخدم بالأسفل» قبل وصول رسالة جديدة.
    // لا يتأثر بإضافة الرسالة (التي تقلب isAtBottom مؤقتاً): نضبطه false فقط عند تمرير المستخدم فعلاً.
    var wasAtBottom by remember(conversationId) { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        snapshotFlow { isAtBottom to listState.isScrollInProgress }.collect { (atBottom, scrolling) ->
            if (atBottom) wasAtBottom = true
            else if (scrolling) wasAtBottom = false
        }
    }

    // Auto-scroll: تمرير أولي للقاع عند الفتح (إن لم يوجد هدف محدد)،
    // ثم تمرير عند رسالة جديدة: دائماً لو الرسالة منّي، أو لو كان المستخدم بالأسفل.
    LaunchedEffect(state.messages.size) {
        val msgs = state.messages
        if (msgs.isEmpty()) return@LaunchedEffect
        if (!initialScrolled) {
            // التمرير الأولي المستهدف (أول غير مقروءة/آخر رسالة) يتكفّل به الـ effect التالي.
            // إن لم يوجد هدف، نزل للقاع مباشرةً.
            if (state.scrollToMessageId == null) {
                androidx.compose.runtime.withFrameNanos { }
                listState.scrollToItem((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
                initialScrolled = true
            }
            return@LaunchedEffect
        }
        val isMine = msgs.lastOrNull()?.sender?.id == state.currentUserId
        if (isMine || wasAtBottom) {
            androidx.compose.runtime.withFrameNanos { } // انتظر قياس العنصر الجديد
            listState.animateScrollToItem((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
        }
    }
    // التمرير المستهدف عند الفتح (أول غير مقروءة أو آخر رسالة) أو قفزة الردّ.
    // نضيف إزاحة العناصر القيادية (إشعار الخصوصية + مُحمّل الأقدم) لأن فهرس
    // chatItems يختلف عن فهرس الـ LazyColumn الفعلي.
    LaunchedEffect(state.scrollToMessageId, chatItems) {
        val targetId = state.scrollToMessageId ?: return@LaunchedEffect
        val idx = chatItems.indexOfFirst {
            it is ChatListItem.MessageItem && it.message.id == targetId
        }
        if (idx >= 0) {
            androidx.compose.runtime.withFrameNanos { } // انتظر استقرار التخطيط
            val total = listState.layoutInfo.totalItemsCount
            val isLast = idx == chatItems.lastIndex
            if (isLast) {
                // آخر رسالة → انزل للقاع الحقيقي (يشمل الـ Spacer الأخير)
                listState.scrollToItem((total - 1).coerceAtLeast(0))
            } else {
                // قفزة لرسالة وسطية → صحّح بإزاحة العناصر القيادية
                val leadingOffset = (total - chatItems.size - 1).coerceAtLeast(0)
                listState.scrollToItem((idx + leadingOffset).coerceAtLeast(0))
            }
            initialScrolled = true
            viewModel.consumeScrollTarget()
        }
    }
    // إعادة تصفير العدّاد عند الوصول للأسفل
    LaunchedEffect(isAtBottom) {
        if (isAtBottom && state.newIncomingCount > 0) viewModel.resetNewIncoming()
    }

    // الحضور من المصدر نفسه الذي تقرؤه القائمة. كان السطر يقول «متصل» متى كان سوكت
    // جهازي أنا متصلاً، أيّاً كانت حال الطرف الآخر.
    val presenceCenter = (LocalContext.current.applicationContext as com.chathala.hala.HalaApp).presenceCenter
    val presenceEntries by presenceCenter.entries.collectAsStateWithLifecycle()
    LaunchedEffect(state.otherUserId, state.socketConnected) {
        state.otherUserId?.let { presenceCenter.refresh(listOf(it)) }
    }
    // الموقوف والمحذوف بلا حضور بغضّ النظر عن الكاش
    val presence = if (state.otherUserSuspended || state.otherUserDeleted) PresenceState.Hidden
    else presenceEntries.stateOf(state.otherUserId, state.otherUserOnline, state.otherUserLastLogin)

    val focusManager = LocalFocusManager.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            // الضغط خارج الحقل يُخفي لوحة المفاتيح
            .pointerInput(Unit) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            ChatHeader(
                title = state.otherUserName ?: S.get(R.string.chat_title_default),
                avatarUrl = state.otherUserAvatar,
                presence = presence,
                isVerified = state.otherUserVerified,
                subtitle = when {
                    state.otherUserDeleted -> S.get(R.string.chat_account_gone)
                    state.otherUserSuspended -> S.get(R.string.status_offline)
                    state.typingUser != null -> S.get(R.string.status_typing)
                    else -> PresenceState.label(presence).orEmpty()
                },
                subtitleTint = when {
                    state.otherUserDeleted -> MaterialTheme.colorScheme.onSurfaceVariant
                    state.otherUserSuspended -> MaterialTheme.colorScheme.onSurfaceVariant
                    state.typingUser != null -> MaterialTheme.colorScheme.primary
                    presence == PresenceState.Online -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                isTyping = state.typingUser != null,
                chatModeIcon = ChatMode.fromApi(state.chatMode).icon,
                onBack = onBack,
                isTrusted = state.isTrustedConversation,
                onAvatarClick = {
                    if (state.otherUserDeleted) {
                        viewModel.notifyOtherAccountDeleted()
                    } else {
                        state.otherUserId?.let { onOpenUserProfile(it) }
                    }
                },
                storyRing = if (state.blocked || state.blockedByThem || state.otherUserDeleted) com.chathala.hala.feature.stories.ui.StoryRingState.None
                    else com.chathala.hala.feature.stories.ui.rememberStoryRing(state.otherUserId),
                onStoryClick = { storyViewerOpen = true },
                onChatModeClick = { showChatModeDialog = true },
                menuExpanded = menuExpanded,
                onMenuToggle = { menuExpanded = !menuExpanded },
                onMenuDismiss = { menuExpanded = false },
                onOpenMute = {
                    menuExpanded = false
                    showMuteDialog = true
                },
                onReport = {
                    menuExpanded = false
                    showReportSheet = true
                },
                onBlock = {
                    menuExpanded = false
                    showBlockDialog = true
                },
                onDelete = {
                    menuExpanded = false
                    showDeleteDialog = true
                },
                onCancelConversation = {
                    menuExpanded = false
                    showCancelDialog = true
                },
                onToggleTrust = {
                    menuExpanded = false
                    viewModel.toggleTrustConversation()
                }
            )

            // بانر تقييد المراسلة بسبب نشر حسابات خارجية
            state.messagingRestriction?.let { restriction ->
                MessagingRestrictionBanner(restriction)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .chatWallpaper(chatWallpaper)
            ) {
                when {
                    state.loading -> CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    state.error != null -> ErrorState(
                        message = state.error ?: "",
                        onRetry = viewModel::loadMessages
                    )
                    state.messages.isEmpty() -> EmptyChat()
                    else -> LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 12.dp,
                            vertical = 8.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (state.loadingOlder) {
                            item("older-loader") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        item("privacy-notice") {
                            ChatPrivacyNotice()
                        }
                        items(chatItems, key = { it.key }) { item ->
                            when (item) {
                                is ChatListItem.DateHeader -> DateHeaderRow(
                                    item.label,
                                    Modifier.animateItem()
                                )
                                is ChatListItem.UnreadDivider -> UnreadDividerRow(Modifier.animateItem())
                                is ChatListItem.MessageItem -> {
                                    val msg = item.message
                                    val isMine = msg.sender?.id == state.currentUserId
                                    val outgoing = state.outgoing.firstOrNull { it.localId == msg.id }
                                    val isPending = outgoing?.busy == true
                                    // تجميع: مسافة أكبر فوق أول رسالة في المجموعة، أضيق داخلها
                                    val topPad = if (item.isFirstInGroup) 6.dp else 0.dp
                                    Box(
                                        Modifier
                                            .animateItem()
                                            .padding(top = topPad)
                                            .onGloballyPositioned {
                                                bubbleBounds[msg.id] = it.boundsInRoot()
                                            }
                                    ) {
                                    com.chathala.hala.feature.chats.ui.chat.components.SwipeToReply(
                                        onReply = { viewModel.startReply(msg) },
                                        enabled = !msg.id.startsWith("tmp-"),
                                        content = {
                                            MessageBubble(
                                                message = msg,
                                                isMine = isMine,
                                                currentUserId = state.currentUserId,
                                                isPending = isPending,
                                                deliveryFailure = outgoing?.failure?.let { S.serverOr(it, R.string.chat_send_failed) },
                                                retryAllowed = outgoing?.retryAllowed == true && outgoing.status == com.chathala.hala.feature.chats.data.OutgoingStatus.FAILED,
                                                retryEnabled = !state.recording && state.canSend && !state.otherUserSuspended && state.messagingRestriction == null,
                                                videoState = videoRowState(msg, isMine, outgoing, state),
                                                onOpenVideo = { m -> viewModel.openVideo(m) },
                                                onReportMedia = { m, reason -> viewModel.reportMedia(m.id, reason) },
                                                onOpenStory = { ref ->
                                                    storyStartId = ref.story
                                                    storyViewerOpen = true
                                                },
                                                onReportMoney = { notice ->
                                                    moneyReport = notice
                                                    showReportSheet = true
                                                },
                                                onRetry = { viewModel.retryMessage(msg.id) },
                                                onDiscardFailed = { viewModel.discardFailedMessage(msg.id) },
                                                audioPlayingId = playback.playingId,
                                                audioPositionMs = playback.positionMs,
                                                audioDurationMs = playback.durationMs,
                                                disappearingExpiresAtMs = state.viewedDisappearing[msg.id],
                                                disappearingLoading = msg.id in state.loadingDisappearing,
                                                disappearingExpired = msg.id in state.expiredDisappearing,
                                                awaitingReplay = msg.id in state.awaitingReplay,
                                                isPremium = state.isPremium,
                                                onToggleAudio = { m ->
                                                    m.mediaUrl?.let { url ->
                                                        viewModel.audioPlayer.toggle(m.id, url)
                                                    }
                                                },
                                                onSeekAudio = { m, fraction ->
                                                    viewModel.audioPlayer.seekTo(m.id, fraction)
                                                },
                                                onLongPress = { m ->
                                                    haptic.performHapticFeedback(
                                                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress
                                                    )
                                                    viewModel.openReactionSheet(m)
                                                },
                                                onViewDisappearing = { m -> viewModel.viewDisappearingPhoto(m) },
                                                onReplyTap = { replyId -> viewModel.jumpToMessage(replyId) },
                                                revealedContent = state.revealedSensitive[msg.id]?.let {
                                                    if (it.expiresAt > System.currentTimeMillis()) it.content else null
                                                },
                                                onRevealSensitive = { m ->
                                                    if (sensitiveContentEnabled) viewModel.revealSensitiveMessage(m)
                                                    else onOpenContentSettings()
                                                },
                                                onShowExternalPromoInfo = { m -> viewModel.showExternalPromoInfo(m) }
                                            )
                                        }
                                    )
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(4.dp)) }
                    }
                }

                // زر "↓ رسائل جديدة" العائم
                if (!isAtBottom && state.newIncomingCount > 0) {
                    NewMessagesPill(
                        count = state.newIncomingCount,
                        onClick = {
                            coroutineScope.launch {
                                val lastIndex = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                listState.animateScrollToItem(lastIndex)
                            }
                            viewModel.resetNewIncoming()
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                    )
                }

                // زر «النزول للأسفل» الدائم — يظهر كلما تصفّح المستخدم للأعلى (بلا رسائل جديدة)
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isAtBottom && state.newIncomingCount == 0,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 12.dp)
                ) {
                    Surface(
                        onClick = {
                            coroutineScope.launch {
                                val lastIndex = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                listState.animateScrollToItem(lastIndex)
                            }
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp,
                        shadowElevation = 4.dp
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = S.get(R.string.chat_scroll_to_bottom),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(8.dp).size(24.dp)
                        )
                    }
                }
            }

            state.replyingTo?.let { target ->
                ReplyPreviewBar(
                    replyingTo = target,
                    onCancel = viewModel::cancelReply
                )
            }

            // تحذير استباقي عند الكتابة (يُخفى عند التقييد الكامل)
            AnimatedVisibility(
                visible = state.promoWarningCategory != null && state.messagingRestriction == null
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(androidx.compose.ui.graphics.Color(0xFFFF8C00).copy(alpha = 0.12f))
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("⚠️", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.size(4.dp))
                    Text(
                        text = S.get(R.string.chat_promo_warning, state.promoWarningCategory ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = androidx.compose.ui.graphics.Color(0xFFFF8C00)
                    )
                }
            }

            when {
                // حظرت الطرف الآخر → لا مراسلة حتى إلغاء الحظر
                state.blocked -> {
                    BlockedUserInputBar()
                }
                // الطرف الآخر حظرني → لا مراسلة (الخادم يرفض بـ USER_BLOCKED)
                state.blockedByThem -> {
                    BlockedByThemInputBar()
                }
                // الطرف الآخر حذف حسابه → المحادثة للقراءة فقط
                state.otherUserDeleted -> {
                    DeletedUserInputBar()
                }
                // الطرف الآخر موقوف → لا يمكن إرسال رسائل جديدة
                state.otherUserSuspended -> {
                    SuspendedUserInputBar()
                }
                // مقيّد بسبب نشر حسابات خارجية → شريط مقفل (لا كتابة/صور/تسجيل)
                state.messagingRestriction != null -> {
                    LockedInputBar(
                        restriction = state.messagingRestriction!!,
                        submitting = state.reviewSubmitting,
                        reviewRequested = state.reviewRequested,
                        onRequestReview = onOpenRequests
                    )
                }
                state.canSend -> {
                    ChatInputBar(
                        value = state.input,
                        onValueChange = viewModel::onInputChange,
                        onSend = viewModel::send,
                        onPickImages = { uris, source -> viewModel.previewImages(uris, source) },
                        onPickVideo = { uri -> viewModel.previewVideo(uri) },
                        onStartRecord = { viewModel.startRecording(context) },
                        onStopRecord = viewModel::stopAndSendRecording,
                        onCancelRecord = viewModel::cancelRecording,
                        isRecording = state.recording,
                        recordingSeconds = state.recordingSeconds,
                        // الرفع الجاري لا يحجز الإرسال — إلا داخل طلب معلّق (رسالة واحدة)
                        enabled = state.composerReady && !state.deleting &&
                            !(state.conversationStatus == "pending" && (state.sending || state.uploadingMedia)),
                        isPremium = state.isPremium,
                        onSticker = viewModel::sendSticker,
                        onPremiumRequired = onOpenSubscription
                    )
                }
                else -> {
                    PendingBanner(
                        status = state.conversationStatus,
                        isCreator = state.isCreator,
                        onReopen = viewModel::reopenConversation,
                        reopening = state.reopening
                    )
                }
            }
        }

        HalaSnackbarHost(
            hostState = snackbarHost,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        // قائمة الضغط المطوّل بنمط iOS — داخل نافذة الشاشة لتغطّي كل شيء
        state.reactionTarget?.let { target ->
            val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
            val copyText = target.content?.takeIf { it.isNotBlank() }
            val isMine = target.sender?.id == state.currentUserId
            MessageContextMenu(
                anchor = bubbleBounds[target.id],
                canCopy = copyText != null,
                canEdit = viewModel.canEdit(target),
                canDelete = isMine,
                isPremium = state.isPremium,
                canForward = target.type != "video" && target.disappearing?.enabled != true,
                onPick = { emoji -> viewModel.react(target, emoji) },
                onReply = {
                    viewModel.dismissReactionSheet()
                    viewModel.startReply(target)
                },
                onCopy = {
                    copyText?.let {
                        clipboard.setText(androidx.compose.ui.text.AnnotatedString(it))
                    }
                    viewModel.dismissReactionSheet()
                },
                onForward = { viewModel.openForward(target) },
                onEdit = { viewModel.startEdit(target) },
                onDelete = { viewModel.deleteMessage(target) },
                onReport = {
                    viewModel.dismissReactionSheet()
                    showReportSheet = true
                },
                onPremiumRequired = {
                    viewModel.dismissReactionSheet()
                    onOpenSubscription()
                },
                onDismiss = viewModel::dismissReactionSheet,
                stickerFavorite = com.chathala.hala.feature.stickers.StickerLibrary
                    .takeIf { target.imageSource == "sticker" }
                    ?.stickerForUrl(target.mediaUrl)
                    ?.let { com.chathala.hala.feature.stickers.StickerLibrary.isFavorite(it.id) },
                onToggleStickerFavorite = {
                    com.chathala.hala.feature.stickers.StickerLibrary.setOwner(state.currentUserId)
                    com.chathala.hala.feature.stickers.StickerLibrary.stickerForUrl(target.mediaUrl)
                        ?.let(com.chathala.hala.feature.stickers.StickerLibrary::toggleFavorite)
                    viewModel.dismissReactionSheet()
                }
            )
        }
    }

    state.editingMessage?.let { target ->
        EditMessageDialog(
            initialContent = target.content.orEmpty(),
            submitting = state.editSubmitting,
            onConfirm = { viewModel.confirmEdit(it) },
            onDismiss = viewModel::cancelEdit
        )
    }

    if (showMuteDialog) {
        MuteDialog(
            onDismiss = { showMuteDialog = false },
            onConfirm = { iso ->
                showMuteDialog = false
                viewModel.toggleMute(muted = true, mutedUntilIso = iso)
            }
        )
    }

    if (storyViewerOpen && state.otherUserId != null) {
        com.chathala.hala.feature.stories.ui.StoryViewer(
            owner = com.chathala.hala.feature.stories.ui.StoryOwner(state.otherUserId!!, state.otherUserName.orEmpty(), state.otherUserAvatar),
            isMine = false,
            onDismiss = { storyViewerOpen = false; storyStartId = null },
            startStoryId = storyStartId,
            // الردّ يصل هنا — لا حاجة لزرّ «مراسلة» داخل المحادثة نفسها
            onReplied = viewModel::onStoryReplied
        )
    }

    if (showChatModeDialog) {
        ChatModeDialog(
            current = state.chatMode,
            onPick = { mode ->
                showChatModeDialog = false
                viewModel.setChatMode(mode)
            },
            onDismiss = { showChatModeDialog = false }
        )
    }

    state.pendingImageUri?.let { uri ->
        ImagePreviewScreen(
            previewUri = uri,
            source = state.pendingImageSource,
            onSend = { duration ->
                viewModel.sendPendingImage(context, duration)
            },
            onDismiss = viewModel::dismissImagePreview
        )
    }

    if (state.pendingImages.isNotEmpty()) {
        com.chathala.hala.feature.editor.PhotoEditorDialog(
            uris = state.pendingImages,
            mode = com.chathala.hala.feature.editor.EditorMode.CHAT,
            onDismiss = viewModel::dismissMediaEditor,
            onDone = viewModel::sendEditedPhotos
        )
    }
    state.pendingVideo?.let { uri ->
        com.chathala.hala.feature.editor.VideoEditorDialog(
            uri = uri,
            onDismiss = viewModel::dismissMediaEditor,
            onDone = viewModel::sendEditedVideo
        )
    }
    state.playingVideo?.let { playing ->
        com.chathala.hala.feature.chats.ui.chat.components.DisappearingVideoViewer(
            file = playing.file,
            deadlineMs = playing.deadlineMs,
            canReport = !playing.isMine,
            onReport = { reason ->
                viewModel.reportMedia(playing.messageId, reason)
                viewModel.closeVideo()
            },
            onClose = viewModel::closeVideo
        )
    }
    state.videoLimitMessage?.let { msg ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = viewModel::dismissVideoLimit,
            title = { Text(S.get(R.string.video_limit_title)) },
            text = { Text(msg) },
            confirmButton = {
                if (!state.isPremium) androidx.compose.material3.Button(onClick = {
                    viewModel.dismissVideoLimit(); onOpenSubscription()
                }) { Text(S.get(R.string.story_subscribe)) }
                else TextButton(onClick = viewModel::dismissVideoLimit) { Text(S.get(R.string.action_close)) }
            },
            dismissButton = {
                if (!state.isPremium) TextButton(onClick = viewModel::dismissVideoLimit) { Text(S.get(R.string.story_later)) }
            }
        )
    }

    state.forwardTarget?.let { _ ->
        val app = context.applicationContext as com.chathala.hala.HalaApp
        ForwardSheet(
            repo = app.conversationsRepository,
            currentUserId = state.currentUserId,
            excludeConversationId = conversationId,
            onPick = { convId -> viewModel.confirmForward(convId) },
            onDismiss = viewModel::dismissForward
        )
    }

    if (showReportSheet) {
        com.chathala.hala.feature.reporting.ui.ReportUserSheet(
            userId = state.otherUserId,
            targetUserName = state.otherUserName,
            submitting = state.reporting,
            initialReason = moneyReport?.let { com.chathala.hala.feature.reporting.data.ReportReason.FRAUD },
            onSubmit = { reason, desc ->
                val evidence = moneyReport?.refMessageId
                showReportSheet = false
                moneyReport = null
                viewModel.reportOtherUser(reason, desc, evidence)
            },
            onDismiss = { showReportSheet = false; moneyReport = null }
        )
    }

    if (state.showAfterReport) {
        com.chathala.hala.feature.reporting.ui.AfterReportSheet(
            onBlock = { showBlockDialog = true }.takeIf { !state.blocked },
            onDeleteConversation = { showDeleteDialog = true },
            onDismiss = viewModel::dismissAfterReport
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!state.deleting) showDeleteDialog = false },
            title = { Text(S.get(R.string.chat_delete_from_my_list)) },
            text = { Text(S.get(R.string.chat_delete_from_my_list_msg)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteConversation()
                    },
                    enabled = !state.deleting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) { Text(S.get(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text(S.get(R.string.action_cancel)) }
            }
        )
    }

    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { if (!state.deleting) showCancelDialog = false },
            title = { Text(S.get(R.string.chat_end_for_both)) },
            text = { Text(S.get(R.string.chat_end_for_both_msg)) },
            confirmButton = {
                Button(
                    onClick = {
                        showCancelDialog = false
                        viewModel.cancelConversation()
                    },
                    enabled = !state.deleting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) { Text(S.get(R.string.action_end)) }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) { Text(S.get(R.string.action_undo)) }
            }
        )
    }

    if (showBlockDialog) {
        AlertDialog(
            onDismissRequest = { if (!state.blocking) showBlockDialog = false },
            title = { Text(S.get(R.string.chat_block_user)) },
            text = {
                Text(S.get(R.string.chat_block_confirm_named, state.otherUserName ?: S.get(R.string.label_this_user)))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBlockDialog = false
                        viewModel.blockOtherUser()
                    },
                    enabled = !state.blocking,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) { Text(S.get(R.string.action_block)) }
            },
            dismissButton = {
                TextButton(onClick = { showBlockDialog = false }) { Text(S.get(R.string.action_cancel)) }
            }
        )
    }

    state.externalPromoDialog?.let { info ->
        com.chathala.hala.feature.chats.ui.chat.components.ExternalPromoBlockedDialog(
            info = info,
            onDismiss = viewModel::dismissExternalPromoDialog,
            onAppeal = { reason -> viewModel.appealMessageBlock(
                state.messages.lastOrNull { it.isExternalPromoBlocked == true } ?: return@ExternalPromoBlockedDialog,
                reason
            )}
        )
    }
}

@Composable
private fun ChatHeader(
    title: String,
    avatarUrl: String?,
    presence: PresenceState,
    isVerified: Boolean,
    subtitle: String,
    subtitleTint: androidx.compose.ui.graphics.Color,
    isTyping: Boolean = false,
    chatModeIcon: String,
    onBack: () -> Unit,
    isTrusted: Boolean = false,
    onAvatarClick: () -> Unit,
    storyRing: com.chathala.hala.feature.stories.ui.StoryRingState = com.chathala.hala.feature.stories.ui.StoryRingState.None,
    onStoryClick: () -> Unit = {},
    onChatModeClick: () -> Unit,
    menuExpanded: Boolean,
    onMenuToggle: () -> Unit,
    onMenuDismiss: () -> Unit,
    onOpenMute: () -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit,
    onDelete: () -> Unit,
    onCancelConversation: () -> Unit = {},
    onToggleTrust: () -> Unit = {}
) {
    val borderColor = contrastBorderColor()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            // حدّ سفلي فقط بدل الإطار الكامل
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawLine(
                    color = borderColor,
                    start = androidx.compose.ui.geometry.Offset(0f, size.height - stroke / 2),
                    end = androidx.compose.ui.geometry.Offset(size.width, size.height - stroke / 2),
                    strokeWidth = stroke
                )
            }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground
            )
        }

        // Avatar + dot الاتصال — بقصة: الصورة تفتح العارض والاسم يبقى للبروفايل
        val hasStory = storyRing != com.chathala.hala.feature.stories.ui.StoryRingState.None
        Box(modifier = Modifier.size(40.dp).clickable(onClick = if (hasStory) onStoryClick else onAvatarClick)) {
            if (hasStory) com.chathala.hala.feature.stories.ui.StoryRingBox(
                state = storyRing,
                modifier = Modifier.size(40.dp),
                ringWidth = 2.dp,
                gap = 1.5.dp,
                gapColor = MaterialTheme.colorScheme.surface
            ) {
                HalaAsyncImage(
                    model = avatarUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    fallbackName = title,
                    modifier = Modifier.fillMaxSize()
                )
            } else Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                HalaAsyncImage(
                    model = avatarUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    fallbackName = title,
                    modifier = Modifier.fillMaxSize()
                )
            }
            PresenceDot(presence, modifier = Modifier.align(Alignment.BottomEnd), size = 12.dp)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
                .clickable(onClick = onAvatarClick)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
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
            if (subtitle.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = subtitleTint
                )
                if (isTyping) {
                    Spacer(Modifier.size(4.dp))
                    com.chathala.hala.ui.components.TypingDots(color = subtitleTint, dotSize = 5)
                }
            }
        }
        IconButton(onClick = onChatModeClick) {
            Text(
                text = chatModeIcon,
                style = MaterialTheme.typography.titleLarge
            )
        }
        Box {
            IconButton(onClick = onMenuToggle) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = onMenuDismiss
            ) {
                DropdownMenuItem(
                    text = { Text(S.get(R.string.chat_mute_notifications)) },
                    onClick = onOpenMute,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.NotificationsOff,
                            contentDescription = null
                        )
                    }
                )
                DropdownMenuItem(
                    text = { Text(S.get(R.string.chat_report_user)) },
                    onClick = onReport,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Flag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(S.get(R.string.chat_block_user), color = MaterialTheme.colorScheme.error)
                    },
                    onClick = onBlock,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Block,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            S.get(R.string.chat_delete_from_my_list),
                            color = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = onDelete,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            S.get(R.string.chat_end_for_both),
                            color = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = onCancelConversation,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            if (isTrusted) S.get(R.string.chat_untrust) else S.get(R.string.chat_trust)
                        )
                    },
                    onClick = onToggleTrust,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = if (isTrusted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun DateHeaderRow(label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun UnreadDividerRow(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
        )
        Text(
            text = S.get(R.string.chat_unread_messages),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
        )
    }
}

@Composable
private fun NewMessagesPill(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primary,
        tonalElevation = 4.dp,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.size(6.dp))
            Text(
                text = S.plural(R.plurals.chat_new_messages, count),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
    }
}

@Composable
private fun PendingBanner(
    status: String?,
    isCreator: Boolean,
    onReopen: (() -> Unit)? = null,
    reopening: Boolean = false
) {
    val text = when {
        status == "cancelled" -> S.get(R.string.err_chat_ended)
        status == "rejected" -> S.get(R.string.chat_request_rejected)
        status == "expired" -> S.get(R.string.chat_request_expired)
        status == "pending" && isCreator -> S.get(R.string.chat_waiting_acceptance)
        status == "pending" -> S.get(R.string.chat_accept_first)
        else -> S.get(R.string.chat_cannot_reply_now)
    }
    val canReopen = (status == "cancelled" || status == "rejected") && onReopen != null
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (canReopen) {
            Spacer(Modifier.size(10.dp))
            Button(
                onClick = { onReopen?.invoke() },
                enabled = !reopening
            ) {
                Text(if (reopening) S.get(R.string.chat_sending) else S.get(R.string.chat_send_new_request))
            }
        }
    }
}

@Composable
private fun MessagingRestrictionBanner(
    restriction: com.chathala.hala.feature.chats.data.MessagingRestrictionInfo
) {
    val orange = androidx.compose.ui.graphics.Color(0xFFFF8C00)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(orange.copy(alpha = 0.14f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🚫", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = restriction.title ?: S.get(R.string.chat_account_restricted),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = orange
            )
            Text(
                text = restriction.message
                    ?: S.get(R.string.chat_restricted_promo_msg),
                style = MaterialTheme.typography.labelSmall,
                color = orange.copy(alpha = 0.85f)
            )
        }
        restriction.hoursLeft?.let { hrs ->
            Spacer(Modifier.size(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(orange.copy(alpha = 0.2f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = S.plural(R.plurals.duration_hours, hrs),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = orange
                )
            }
        }
    }
}

/** شريط بديل عن الإدخال حين تكون أنت حاظراً للطرف الآخر — لا مراسلة حتى إلغاء الحظر. */
@Composable
private fun BlockedUserInputBar() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Block,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = S.get(R.string.chat_you_blocked_them),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * شريط بديل عن الإدخال حين يكون الطرف الآخر قد حظرك — الخادم يرفض الإرسال بـ USER_BLOCKED،
 * فنُخفي حقل الإدخال بدل ترك المستخدم يكتب ثم يُرفض.
 */
@Composable
private fun BlockedByThemInputBar() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Block,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = S.get(R.string.chat_cannot_message_user),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** شريط بديل عن الإدخال حين يكون الطرف الآخر حساباً موقوفاً — لا كتابة/صور/تسجيل. */
@Composable
private fun SuspendedUserInputBar() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Block,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = S.get(R.string.chat_cannot_message_suspended),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** شريط بديل عن الإدخال حين يحذف الطرف الآخر حسابه — المحادثة تبقى للقراءة فقط. */
@Composable
private fun DeletedUserInputBar() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Block,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = S.get(R.string.chat_cannot_message_deleted),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LockedInputBar(
    restriction: com.chathala.hala.feature.chats.data.MessagingRestrictionInfo,
    submitting: Boolean,
    reviewRequested: Boolean,
    onRequestReview: () -> Unit
) {
    val orange = androidx.compose.ui.graphics.Color(0xFFFF8C00)
    val reviewPending = reviewRequested
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = orange,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.size(8.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = S.get(R.string.chat_messaging_locked),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = orange
                )
                Text(
                    text = restriction.hoursLeft?.let { S.get(R.string.chat_can_send_after, it) }
                        ?: S.get(R.string.chat_restricted_promo_short),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.size(10.dp))

        if (reviewPending) {
            // طلب مراجعة سبق إرساله
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(orange.copy(alpha = 0.12f))
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.HourglassEmpty,
                    contentDescription = null,
                    tint = orange,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    text = S.get(R.string.chat_review_pending),
                    style = MaterialTheme.typography.labelMedium,
                    color = orange
                )
            }
        } else {
            OutlinedButton(
                onClick = onRequestReview,
                enabled = !submitting,
                shape = RoundedCornerShape(12.dp)
            ) {
                if (submitting) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = orange,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.RateReview,
                        contentDescription = null,
                        tint = orange,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = S.get(R.string.chat_request_review),
                        style = MaterialTheme.typography.labelLarge,
                        color = orange
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatPrivacyNotice() {
    androidx.compose.foundation.layout.Box(
        modifier = androidx.compose.ui.Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = androidx.compose.ui.Modifier
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "🔒",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(androidx.compose.ui.Modifier.size(4.dp))
            Text(
                text = S.get(R.string.chat_secret_title),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = S.get(R.string.chat_secret_desc),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
private fun EmptyChat() {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = S.get(R.string.chat_say_hello),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** حالة صفّ الفيديو من الرسالة وطابور الإرسال وحالة الشاشة. */
private fun videoRowState(
    msg: com.chathala.hala.feature.chats.data.Message,
    isMine: Boolean,
    outgoing: com.chathala.hala.feature.chats.data.OutgoingMessage?,
    state: ChatUiState
): com.chathala.hala.feature.chats.ui.chat.components.VideoRowState {
    return when {
        msg.type != "video" -> com.chathala.hala.feature.chats.ui.chat.components.VideoRowState.NOT_OPENED
        outgoing?.busy == true -> com.chathala.hala.feature.chats.ui.chat.components.VideoRowState.SENDING
        outgoing != null && outgoing.status != com.chathala.hala.feature.chats.data.OutgoingStatus.SENT ->
            com.chathala.hala.feature.chats.ui.chat.components.VideoRowState.FAILED
        msg.id in state.loadingDisappearing -> com.chathala.hala.feature.chats.ui.chat.components.VideoRowState.LOADING
        !isMine && msg.id in state.awaitingReplay -> com.chathala.hala.feature.chats.ui.chat.components.VideoRowState.REPLAY
        msg.id in state.expiredDisappearing || msg.mediaUrl.isNullOrBlank() -> com.chathala.hala.feature.chats.ui.chat.components.VideoRowState.EXPIRED
        isMine && (msg.id in state.viewedVideos || !msg.disappearing?.viewedBy.isNullOrEmpty()) ->
            com.chathala.hala.feature.chats.ui.chat.components.VideoRowState.VIEWED
        !isMine && (msg.id in state.viewedDisappearing || msg.disappearing?.viewedBy?.any { it.user == state.currentUserId } == true) ->
            com.chathala.hala.feature.chats.ui.chat.components.VideoRowState.VIEWED
        else -> com.chathala.hala.feature.chats.ui.chat.components.VideoRowState.NOT_OPENED
    }
}
