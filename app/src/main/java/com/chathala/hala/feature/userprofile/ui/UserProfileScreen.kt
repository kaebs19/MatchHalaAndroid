package com.chathala.hala.feature.userprofile.ui

import com.chathala.hala.core.i18n.S
import com.chathala.hala.R
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.LocalDensity
import com.chathala.hala.feature.userprofile.data.ProfilePrompt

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import com.chathala.hala.feature.friends.data.FriendStatus
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chathala.hala.feature.discover.ui.components.QuickMessagesRow
import com.chathala.hala.feature.reporting.ui.ReportUserSheet
import com.chathala.hala.feature.userprofile.data.UserProfile
import com.chathala.hala.ui.components.ErrorState
import com.chathala.hala.ui.components.HalaSnackbarHost
import com.chathala.hala.ui.components.rememberHalaSnackbarHost

@Composable
fun UserProfileScreen(
    userId: String,
    onBack: () -> Unit,
    onOpenConversation: (String) -> Unit,
    viewModel: UserProfileViewModel = viewModel(factory = UserProfileViewModel.factory(userId))
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHost = rememberHalaSnackbarHost()
    var showMessageSheet by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }
    var showBlockConfirm by remember { mutableStateOf(false) }
    var showFriendRemoveConfirm by remember { mutableStateOf(false) }
    var paywallOpen by remember { mutableStateOf(false) }
    var replyError by remember { mutableStateOf<String?>(null) }
    var replyTo by remember { mutableStateOf<ProfilePrompt?>(null) }
    var viewerIndex by remember { mutableStateOf<Int?>(null) }

    // قصص هذا المستخدم: البروفايل يعرضها حتى للمكتوم (الكتم يخفي الحلقة من القوائم فقط)
    val storyManager = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.chathala.hala.HalaApp).storyManager
    val storyStatuses by storyManager.statuses.collectAsStateWithLifecycle()
    var storiesOpen by remember { mutableStateOf(false) }
    LaunchedEffect(userId, state.blocked) { storyManager.userStories(userId) }

    LaunchedEffect(Unit) {
        viewModel.message.collect { snackbarHost.showSnackbar(it) }
    }
    LaunchedEffect(Unit) {
        viewModel.openConversation.collect { convId ->
            showMessageSheet = false
            onOpenConversation(convId)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when {
            state.loading -> ProfileSkeleton(onBack = onBack)

            // الحساب محذوف → لا زر إعادة محاولة (لن يعود أبداً)
            state.accountDeleted -> DeletedAccountState(onBack = onBack)

            state.error != null && state.user == null -> ErrorState(
                message = state.error ?: "",
                onRetry = viewModel::load
            )

            state.user != null -> ProfileContent(
                state = state,
                user = state.user!!,
                storyStatus = storyStatuses[userId].takeUnless { state.blocked },
                onBack = onBack,
                onMessage = { showMessageSheet = true },
                onPremium = { paywallOpen = true },
                onLike = viewModel::likeUser,
                onSuperLike = viewModel::superLikeUser,
                onFriend = {
                    when (state.friendStatus) {
                        FriendStatus.NONE -> viewModel.addFriend()
                        FriendStatus.PENDING_RECEIVED -> viewModel.acceptFriend()
                        // إلغاء طلب / إزالة صديق → تأكيد أولاً
                        else -> showFriendRemoveConfirm = true
                    }
                },
                onReply = { replyTo = it },
                onReport = { showReport = true },
                onBlock = { showBlockConfirm = true },
                onUnblock = { viewModel.unblockUser() },
                onOpenPhoto = { viewerIndex = it },
                onOpenStories = { storiesOpen = true }
            )
        }

        HalaSnackbarHost(
            hostState = snackbarHost,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)
        )
    }

    viewerIndex?.let { idx ->
        FullscreenPhotoViewer(
            urls = state.user?.galleryUrls ?: emptyList(),
            initialIndex = idx,
            onDismiss = { viewerIndex = null },
            headerStart = storyStatuses[userId]?.takeIf { !state.blocked && it.count > 0 }?.let { st ->
                {
                    com.chathala.hala.feature.stories.ui.StoriesPill(status = st, onClick = {
                        viewerIndex = null
                        storiesOpen = true
                    })
                }
            }
        )
    }

    if (storiesOpen && state.user != null) {
        val u = state.user!!
        com.chathala.hala.feature.stories.ui.StoryViewer(
            owner = com.chathala.hala.feature.stories.ui.StoryOwner(userId, u.name.orEmpty(), u.galleryUrls.firstOrNull()),
            isMine = false,
            onDismiss = { storiesOpen = false },
            onMessage = { showMessageSheet = true }
        )
    }

    if (showMessageSheet && state.user != null) {
        MessageBottomSheet(
            targetName = state.user?.displayName,
            country = state.user?.country,
            interest = state.user?.interests?.firstOrNull(),
            isOnline = state.user?.isOnline,
            sending = state.requesting,
            alreadySent = state.requestSent,
            onSend = { msg ->
                viewModel.sendRequest(msg, isSuperLike = false)
                showMessageSheet = false
            },
            onDismiss = { showMessageSheet = false }
        )
    }

    replyTo?.let { prompt ->
        PromptReplySheet(
            prompt = prompt,
            sending = state.replying,
            error = replyError,
            onSend = { text ->
                replyError = null
                viewModel.replyToPrompt(prompt, text) { error -> if (error == null) replyTo = null else replyError = error }
            },
            onDismiss = { replyTo = null; replyError = null }
        )
    }

    if (paywallOpen) com.chathala.hala.feature.premium.ui.PaywallSheet(onDismiss = { paywallOpen = false })

    if (state.showAfterReport) {
        com.chathala.hala.feature.reporting.ui.AfterReportSheet(
            onBlock = { showBlockConfirm = true }.takeIf { !state.blocked },
            onDeleteConversation = null,
            onDismiss = viewModel::dismissAfterReport
        )
    }

    if (showReport && state.user != null) {
        ReportUserSheet(
            userId = userId,
            targetUserName = state.user?.displayName,
            submitting = state.reporting,
            onSubmit = { reason, desc ->
                viewModel.reportUser(reason, desc)
                showReport = false
            },
            onDismiss = { showReport = false }
        )
    }

    if (showBlockConfirm && state.user != null) {
        BlockConfirmDialog(
            userName = state.user?.displayName,
            blocking = state.blocking,
            onConfirm = {
                viewModel.blockUser()
                showBlockConfirm = false
            },
            onDismiss = { showBlockConfirm = false }
        )
    }

    if (showFriendRemoveConfirm && state.user != null) {
        FriendRemoveConfirmDialog(
            userName = state.user?.displayName,
            status = state.friendStatus,
            working = state.friendWorking,
            onConfirm = {
                viewModel.removeFriend()
                showFriendRemoveConfirm = false
            },
            onDismiss = { showFriendRemoveConfirm = false }
        )
    }
}

/** تأكيد إلغاء طلب الصداقة / إزالة صديق / رفض طلب وارد. */
@Composable
private fun FriendRemoveConfirmDialog(
    userName: String?,
    status: FriendStatus,
    working: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val name = userName ?: S.get(R.string.label_this_user)
    val (title, message, confirmLabel) = when (status) {
        FriendStatus.PENDING_SENT -> Triple(
            S.get(R.string.friend_cancel_request_title),
            S.get(R.string.friend_cancel_confirm, name),
            S.get(R.string.friend_cancel_request)
        )
        FriendStatus.PENDING_RECEIVED -> Triple(
            S.get(R.string.friend_decline_request_title),
            S.get(R.string.friend_decline_confirm, name),
            S.get(R.string.action_decline)
        )
        else -> Triple(
            S.get(R.string.friends_remove_title),
            S.get(R.string.friends_remove_confirm, name),
            S.get(R.string.action_remove)
        )
    }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        icon = {
            Icon(
                imageVector = Icons.Filled.PersonRemove,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onConfirm, enabled = !working) {
                Text(confirmLabel, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text(S.get(R.string.action_undo)) }
        }
    )
}

@Composable
private fun BlockConfirmDialog(
    userName: String?,
    blocking: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        icon = {
            Icon(
                Icons.Filled.Block,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = S.get(R.string.chat_block_user),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Text(
                text = S.get(R.string.chat_block_confirm_named, userName ?: S.get(R.string.label_this_user)),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onConfirm, enabled = !blocking) {
                Text(S.get(R.string.action_block), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text(S.get(R.string.action_cancel)) }
        }
    )
}

@Composable
private fun ProfileContent(
    state: UserProfileState,
    user: UserProfile,
    storyStatus: com.chathala.hala.feature.stories.data.StoryStatus?,
    onBack: () -> Unit,
    onMessage: () -> Unit,
    onPremium: () -> Unit,
    onLike: () -> Unit,
    onSuperLike: () -> Unit,
    onFriend: () -> Unit,
    onReply: (ProfilePrompt) -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit,
    onUnblock: () -> Unit,
    onOpenPhoto: (Int) -> Unit,
    onOpenStories: () -> Unit
) {
    // حساب موقوف بالكامل → بيانات مقنّعة، نخفي كل أزرار التفاعل والأمان
    val suspended = user.isSuspendedAccount == true
    val masked = suspended || user.isHidden == true
    val interactive = !suspended && !state.isSelf
    val gate = when {
        user.acceptingRequests == false -> MessageGate.CLOSED
        user.premiumOnlyRequests == true && !state.currentUserPremium -> MessageGate.PREMIUM_ONLY
        else -> MessageGate.OPEN
    }
    val compatibility = state.compatibility.takeUnless { masked }
    val prompts = if (masked) emptyList() else user.prompts.orEmpty().filter { !it.answer.isNullOrBlank() && it.localizedQuestion.isNotBlank() }
    val reply = onReply.takeIf { interactive && gate == MessageGate.OPEN && !state.blocked }
    var compatibilityOpen by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val threshold = with(LocalDensity.current) { 400.dp.roundToPx() }
    val compact by remember(threshold) { derivedStateOf { scroll.value > threshold } }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ProfileCoverHeader(user, storyStatus, onOpenPhoto, onOpenStories)
            ProfileNameRow(user)
            if (suspended) {
                SuspendedCard(deactivated = user.isDeactivatedAccount == true)
                return@Column
            }
            if (user.isHidden != true) {
                val status = listOfNotNull(user.userStatus?.emoji, user.userStatus?.text).filter { it.isNotBlank() }.joinToString(" ")
                if (status.isNotEmpty()) Text(
                    status,
                    fontSize = 14.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                ProfilePillsRow(user, compatibility) { compatibilityOpen = !compatibilityOpen }
                compatibility?.let { CompatibilitySection(it, compatibilityOpen) { compatibilityOpen = false } }
                user.mutualFriends?.takeIf { it.count > 0 }?.let { MutualFriendsRow(it) }
            }
            if (state.isSelf) Text(
                S.get(R.string.profile_preview_badge),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            )
            if (interactive) ProfileActions(
                gate = gate,
                liked = state.liked,
                friendStatus = state.friendStatus,
                friendWorking = state.friendWorking,
                onMessage = onMessage,
                onPremium = onPremium,
                onLike = onLike,
                onFriend = onFriend,
                onSuperLike = onSuperLike
            )
            prompts.firstOrNull()?.let { first ->
                Box(Modifier.padding(horizontal = 16.dp)) { PromptCard(first, reply?.let { { it(first) } }) }
            }
            if (user.isHidden != true) {
                Box(Modifier.padding(horizontal = 16.dp)) { IntroCard(if (state.isSelf) user.copy(distance = null) else user, compatibility?.shared.orEmpty().toSet()) }
                ProfileContentTabs(user.galleryUrls.drop(1), prompts.drop(1), onOpenPhoto, reply)
            }
        }

        // الإبلاغ/الحظر في قائمة ⋯ أعلى الشاشة (مثل iOS) بدل بطاقة أسفل الملف
        UserTopBar(
            onBack = onBack,
            compact = user.takeIf { compact },
            onMessage = onMessage.takeIf { interactive && gate == MessageGate.OPEN },
            showMenu = interactive,
            reported = state.reported,
            blocked = state.blocked,
            onReport = onReport,
            onBlock = onBlock,
            onUnblock = onUnblock
        )
    }
}

@Composable
private fun SuspendedCard(deactivated: Boolean) {
    Column(
        Modifier
            .padding(horizontal = 24.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Filled.PersonOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(34.dp))
        Text(S.get(R.string.profile_suspended_title), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        Text(
            S.get(if (deactivated) R.string.profile_deactivated_body else R.string.profile_suspended_body),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

// ── حالة الاتصال الذكية: متصل خلال ساعتين = «متصل»، وإلا «غير متصل» ──
private val profileIsoParser by lazy {
    java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US).apply {
        timeZone = java.util.TimeZone.getTimeZone("UTC")
        isLenient = true
    }
}

private fun minutesSince(iso: String?): Long? {
    if (iso.isNullOrBlank()) return null
    val trimmed = iso.substringBefore('.').trimEnd('Z')
    val date = runCatching { profileIsoParser.parse(trimmed) }.getOrNull() ?: return null
    return ((System.currentTimeMillis() - date.time) / 60_000).coerceAtLeast(0)
}

/** @return (نص الحالة, نشِط؟) — نشِط = أخضر. */
internal fun connectionStatus(isOnline: Boolean?, lastLogin: String?): Pair<String, Boolean> {
    if (isOnline == true) return S.get(R.string.status_online_now) to true
    val mins = minutesSince(lastLogin)
    return if (mins != null && mins <= 120) S.get(R.string.status_online) to true else S.get(R.string.status_offline) to false
}

// ──────────────────────────────────────────────────
// Skeleton أثناء التحميل
// ──────────────────────────────────────────────────
@Composable
private fun ProfileSkeleton(onBack: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            com.chathala.hala.ui.components.SkeletonBlock(
                modifier = Modifier.fillMaxWidth().height(250.dp),
                shape = RoundedCornerShape(0.dp)
            )
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                repeat(3) {
                    com.chathala.hala.ui.components.SkeletonBlock(
                        modifier = Modifier.fillMaxWidth().height(72.dp),
                        shape = RoundedCornerShape(18.dp)
                    )
                }
            }
        }
        UserTopBar(onBack = onBack)
    }
}

// ──────────────────────────────────────────────────
// Message bottom sheet (reuses quick messages row)
// ──────────────────────────────────────────────────
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun MessageBottomSheet(
    targetName: String?,
    country: String?,
    interest: String?,
    isOnline: Boolean?,
    sending: Boolean,
    alreadySent: Boolean,
    onSend: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var text by remember { mutableStateOf("") }

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Text(
                text = S.get(R.string.message_to_named, targetName ?: S.get(R.string.label_user)),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(16.dp))

            QuickMessagesRow(
                country = country,
                isOnline = isOnline,
                interest = interest,
                selected = text,
                onPick = { text = it },
                enabled = !sending && !alreadySent
            )
            Spacer(Modifier.height(12.dp))
            androidx.compose.material3.OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(S.get(R.string.discover_write_message)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                maxLines = 4
            )
            Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                androidx.compose.material3.OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) { Text(S.get(R.string.action_cancel)) }

                androidx.compose.material3.Button(
                    // الرسالة إلزامية — مثل نافذة الاكتشاف وiOS
                    onClick = { onSend(text.trim()) },
                    enabled = !sending && !alreadySent && text.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    if (sending) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(if (alreadySent) S.get(R.string.label_sent_check) else S.get(R.string.action_send), fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private const val PROMPT_REPLY_MAX = 200

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PromptReplySheet(prompt: ProfilePrompt, sending: Boolean, error: String?, onSend: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PromptCard(prompt, onReply = null)
            androidx.compose.material3.OutlinedTextField(
                value = text,
                onValueChange = { if (!sending) text = it.take(PROMPT_REPLY_MAX) },
                placeholder = { Text(S.get(R.string.prompt_reply_hint)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                maxLines = 5
            )
            error?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.error) }
            Text(S.get(R.string.prompt_reply_note), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            androidx.compose.material3.Button(
                onClick = { onSend(text) },
                enabled = text.isNotBlank() && !sending,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (sending) CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                else Text(S.get(R.string.action_send), fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * حالة "حساب محذوف" — يظهر عند فتح ملف مستخدم حذف حسابه (ردّ الخادم 404).
 * بلا زر إعادة محاولة: الوثيقة محذوفة نهائياً من الخادم.
 */
@Composable
private fun DeletedAccountState(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.PersonOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = S.get(R.string.deleted_account_name),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = S.get(R.string.profile_account_deleted_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))
        androidx.compose.material3.OutlinedButton(onClick = onBack) {
            Text(S.get(R.string.action_back))
        }
    }
}
