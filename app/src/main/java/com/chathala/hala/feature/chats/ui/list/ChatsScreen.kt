package com.chathala.hala.feature.chats.ui.list

import com.chathala.hala.core.i18n.S
import com.chathala.hala.R

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import com.chathala.hala.core.ads.AdConfig
import com.chathala.hala.core.ads.BannerAd
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.chathala.hala.core.presence.stateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chathala.hala.feature.chats.data.Conversation
import com.chathala.hala.feature.chats.data.DELETED_ACCOUNT_NAME
import com.chathala.hala.feature.chats.data.isOtherAccountDeleted
import com.chathala.hala.feature.chats.data.otherParticipant
import com.chathala.hala.feature.chats.ui.list.components.ChatsFilterChips
import com.chathala.hala.feature.chats.ui.list.components.ConversationActionsSheet
import com.chathala.hala.feature.chats.ui.list.components.ConversationRow
import com.chathala.hala.feature.chats.ui.list.components.SwipeableConversation
import com.chathala.hala.feature.reporting.ui.ReportUserSheet
import com.chathala.hala.ui.components.ErrorState
import com.chathala.hala.ui.components.HalaSnackbarHost
import com.chathala.hala.ui.components.rememberHalaSnackbarHost

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ChatsScreen(
    onOpenConversation: (String) -> Unit,
    onOpenRequestPreview: (String) -> Unit = {},
    onOpenRequests: () -> Unit = {},
    onOpenFriends: () -> Unit = {},
    onOpenSupport: () -> Unit = {},
    viewModel: ChatsViewModel = viewModel(factory = ChatsViewModel.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val adsEnabled = com.chathala.hala.core.ads.AdGate.rememberEnabled()
    val snackbarHost = rememberHalaSnackbarHost()
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    val storyManager = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.chathala.hala.HalaApp).storyManager
    val presenceCenter = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.chathala.hala.HalaApp).presenceCenter
    val presence by presenceCenter.entries.collectAsStateWithLifecycle()
    val supportStore = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.chathala.hala.HalaApp).supportStore
    val support by supportStore.state.collectAsStateWithLifecycle()
    // (صاحب القصص، المحادثة) — «مراسلة» في العارض تعود للمحادثة نفسها
    var storyViewer by remember { mutableStateOf<Pair<com.chathala.hala.feature.stories.ui.StoryOwner, String>?>(null) }
    var reportTarget by remember { mutableStateOf<com.chathala.hala.feature.chats.data.Conversation?>(null) }

    LaunchedEffect(Unit) {
        viewModel.message.collect { snackbarHost.showSnackbar(it) }
    }

    // عند العودة للشاشة: إعادة الانضمام لغرف السوكت + تحديث صامت
    // (شاشة المحادثة تُغادر الغرفة عند إغلاقها)
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        viewModel.onScreenResumed()
        onPauseOrDispose { }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {

            ChatsTopBar(
                searchOpen = state.searchOpen,
                searchQuery = state.searchQuery,
                onToggleSearch = viewModel::toggleSearch,
                onSearchChange = viewModel::setSearchQuery,
                socketConnected = state.socketConnected,
                onOpenFriends = onOpenFriends
            )

            if (!state.searchOpen) {
                ChatsFilterChips(
                    selected = state.filter,
                    unreadCount = state.unreadCount,
                    pendingCount = state.pendingBadge,
                    pinnedCount = state.accepted.count { it.id in state.pinnedIds },
                    premiumCount = state.accepted.count { conv ->
                        conv.participants.any { it.id != state.currentUserId && it.isPremium == true }
                    },
                    onSelect = viewModel::setFilter,
                    onOpenRequests = onOpenRequests,
                    onOpenFriends = onOpenFriends
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))

            // حلقات القصص لأعلى 200 محادثة — المدير يمنع التكرار خلال 60ث
            val storyIds = remember(state.visible, state.currentUserId) {
                state.visible.asSequence()
                    .mapNotNull { c -> c.participants.firstOrNull { it.id != state.currentUserId }?.id }
                    .take(com.chathala.hala.feature.stories.data.StoryManager.STATUS_MAX)
                    .toList()
            }
            LaunchedEffect(storyIds) {
                kotlinx.coroutines.delay(400) // بعد انتهاء حركة الانتقال
                storyManager.loadStatuses(storyIds)
            }
            // الحضور للمعروضين: عند تغيّر القائمة، وبعد كل اتصال (أحداث فاتت أثناء الانقطاع)
            LaunchedEffect(storyIds, state.socketConnected) {
                kotlinx.coroutines.delay(400)
                presenceCenter.refresh(storyIds)
            }

            // يُعاد مع كل مزامنة للقائمة وكل اتصال — المخزن يكتفي بطلب كل 30ث
            LaunchedEffect(state.syncTick, state.socketConnected) { supportStore.refreshSummary() }
            // «مركز البلاغات» في «الكل» وحده (لا مع البحث ولا الفلاتر)، في موضع آخر رسالة فيه
            val supportSummary = support.summary?.takeIf {
                state.filter == ChatsFilter.ALL && state.searchQuery.isBlank()
            }
            val supportSlot = supportSummary?.let {
                com.chathala.hala.feature.support.supportInsertIndex(state.visible, state.pinnedIds, it.lastMessage?.createdAt)
            }
            val rows: List<Any> =
                if (supportSlot == null) state.visible
                else state.visible.toMutableList<Any>().apply { add(supportSlot, SUPPORT_ROW) }

            // LazyColumn تثبّت أول عنصر ظاهر بمفتاحه، فما يُدرج فوقه (مركز البلاغات، أو محادثة صعدت برسالة
            // جديدة) يبقى خارج الشاشة. من كان عند الأعلى يبقى عنده؛ ومن مرّر لا يتحرّك.
            val listState = rememberLazyListState()
            val topKey = rows.firstOrNull()?.let { if (it is Conversation) it.id else SUPPORT_ROW }
            LaunchedEffect(topKey) {
                if (listState.firstVisibleItemIndex <= 1 && listState.firstVisibleItemScrollOffset == 0) {
                    listState.scrollToItem(0)
                }
            }

            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = { viewModel.refresh() },
                modifier = Modifier.fillMaxSize().weight(1f)
            ) {
                when {
                    state.loading && state.visible.isEmpty() -> LoadingPlaceholder()
                    state.error != null && state.visible.isEmpty() -> ErrorState(
                        message = state.error ?: "",
                        onRetry = viewModel::load
                    )
                    state.visible.isEmpty() && supportSummary != null -> Column(Modifier.fillMaxSize()) {
                        com.chathala.hala.feature.support.SupportThreadRow(supportSummary, state.showMessageText, onOpenSupport)
                        Box(Modifier.weight(1f)) { EmptyChats(state.filter, false) }
                    }
                    state.visible.isEmpty() -> EmptyChats(state.filter, state.searchQuery.isNotBlank())
                    else -> LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        itemsIndexed(rows, key = { _, row -> if (row is Conversation) row.id else SUPPORT_ROW }) { rowIndex, row ->
                            // صعود محادثة برسالة جديدة يتحرّك بسلاسة بدل القفز
                            if (row !is Conversation) {
                                if (supportSummary != null) Column(Modifier.animateItem()) {
                                    com.chathala.hala.feature.support.SupportThreadRow(supportSummary, state.showMessageText, onOpenSupport)
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.06f),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                                return@itemsIndexed
                            }
                            val conv: Conversation = row
                            Column(Modifier.animateItem()) {
                                // ترتيب المحادثة بلا صفّ الدعم — للبانر كل N محادثة
                                val index = if (supportSlot != null && rowIndex > supportSlot) rowIndex - 1 else rowIndex
                                val isPinned = conv.id in state.pinnedIds
                                SwipeableConversation(
                                    key = conv.id,
                                    isPinned = isPinned,
                                    onPin = { viewModel.togglePin(conv.id) },
                                    onDelete = { pendingDelete = conv.id }
                                ) {
                                    val other = conv.participants.firstOrNull { it.id != state.currentUserId }
                                    val ring = com.chathala.hala.feature.stories.ui.rememberStoryRing(other?.id)
                                    ConversationRow(
                                        storyRing = ring,
                                        onAvatarClick = other?.let { o ->
                                            {
                                                storyViewer = com.chathala.hala.feature.stories.ui.StoryOwner(o.id, o.name.orEmpty(), o.profileImage) to conv.id
                                            }
                                        },
                                        conversation = conv,
                                        presence = presence.stateOf(other?.id, other?.isOnline == true, other?.lastLogin),
                                        currentUserId = state.currentUserId,
                                        showMessageText = state.showMessageText,
                                        draft = state.drafts[conv.id],
                                    activity = state.activity[conv.id],
                                        isMuted = conv.id in state.mutedConversationIds,
                                        isPinned = isPinned,
                                        onClick = {
                                            val isReceiverPending = conv.status == "pending" &&
                                                conv.creator != state.currentUserId
                                            if (isReceiverPending) onOpenRequestPreview(conv.id)
                                            else {
                                            viewModel.markOpened(conv.id)
                                            onOpenConversation(conv.id)
                                        }
                                        },
                                        onLongPress = { viewModel.openActions(conv) }
                                    )
                                }
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.06f),
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                                // بانر بعد كل N محادثة (لا يظهر للمشتركين)
                                if (adsEnabled && (index + 1) % AdConfig.CHAT_LIST_BANNER_EVERY == 0) {
                                    // مفتاح ثابت بترتيب البانر في القائمة (1، 2، 3…) لا بالفهرس،
                                    // فيبقى الإعلان نفسه عند إعادة ترتيب المحادثات أو العودة للشاشة.
                                    BannerAd(
                                        slot = "chats_${(index + 1) / AdConfig.CHAT_LIST_BANNER_EVERY}",
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.06f),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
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

    // ── Long-press actions ──
    state.actionTarget?.let { target ->
        val other = target.otherParticipant(state.currentUserId)
        ConversationActionsSheet(
            targetName = other?.name
                ?: DELETED_ACCOUNT_NAME.takeIf { target.isOtherAccountDeleted(state.currentUserId) },
            isPinned = target.id in state.pinnedIds,
            isMuted = target.id in state.mutedConversationIds,
            onPin = { viewModel.togglePin(target.id) },
            onMute = { viewModel.toggleMute(target.id) },
            onDelete = {
                viewModel.dismissActions()
                pendingDelete = target.id
            },
            onReport = {
                viewModel.dismissActions()
                reportTarget = target
            },
            onBlock = { viewModel.blockOther(target) },
            onDismiss = viewModel::dismissActions
        )
    }

    // ── Delete confirmation ──
    storyViewer?.let { (owner, convId) ->
        com.chathala.hala.feature.stories.ui.StoryViewer(
            owner = owner,
            isMine = false,
            onDismiss = { storyViewer = null },
            onMessage = { onOpenConversation(convId) }
        )
    }

    pendingDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(S.get(R.string.chat_delete_title)) },
            text = { Text(S.get(R.string.chat_delete_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteConversation(id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) { Text(S.get(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(S.get(R.string.action_cancel)) }
            }
        )
    }

    // ── Report sheet ──
    // الهدف يُحفظ قبل إغلاق قائمة الأفعال — كان يُقرأ بعد مسحه فيقع البلاغ على أول محادثة في القائمة
    reportTarget?.let { target ->
        val other = target.otherParticipant(state.currentUserId)
        ReportUserSheet(
            userId = other?.id,
            targetUserName = other?.name,
            submitting = false,
            onSubmit = { reason, desc ->
                reportTarget = null
                viewModel.reportOther(target, reason, desc)
            },
            onDismiss = { reportTarget = null }
        )
    }
}

@Composable
private fun ChatsTopBar(
    searchOpen: Boolean,
    searchQuery: String,
    onToggleSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    socketConnected: Boolean,
    onOpenFriends: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (searchOpen) {
            IconButton(onClick = onToggleSearch) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = S.get(R.string.search_close),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(S.get(R.string.chats_search_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                )
            )
        } else {
            Text(
                text = S.get(R.string.chats_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            if (!socketConnected) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFC107))
                )
                Spacer(Modifier.size(8.dp))
            }
            // مدخل قائمة الأصدقاء
            IconButton(
                onClick = onOpenFriends,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Icon(
                    imageVector = Icons.Filled.People,
                    contentDescription = S.get(R.string.friends_title),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.size(8.dp))
            IconButton(
                onClick = onToggleSearch,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = S.get(R.string.action_search),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun LoadingPlaceholder() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.CircularProgressIndicator(
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun EmptyChats(filter: ChatsFilter, isSearching: Boolean) {
    val (title, body) = when {
        isSearching -> S.get(R.string.empty_no_results) to S.get(R.string.empty_no_results_desc)
        filter == ChatsFilter.UNREAD -> S.get(R.string.chats_empty_unread) to S.get(R.string.chats_empty_unread_desc)
        filter == ChatsFilter.PINNED -> S.get(R.string.chats_empty_pinned) to S.get(R.string.chats_empty_pinned_desc)
        filter == ChatsFilter.PREMIUM -> S.get(R.string.chats_empty_premium) to S.get(R.string.chats_empty_premium_desc)
        else -> S.get(R.string.chats_empty_all) to S.get(R.string.chats_empty_all_desc)
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (isSearching) Icons.Filled.Search
                          else Icons.AutoMirrored.Rounded.Chat,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
            modifier = Modifier.size(72.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

private const val SUPPORT_ROW = "support-thread"
