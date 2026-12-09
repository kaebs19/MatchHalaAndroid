package com.chathala.hala.feature.chats.ui.request

import com.chathala.hala.core.i18n.S
import com.chathala.hala.R

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.chathala.hala.feature.chats.ui.pending.components.GreetingDialog
import com.chathala.hala.feature.reporting.ui.ReportUserSheet
import com.chathala.hala.ui.components.ErrorState
import com.chathala.hala.ui.components.HalaSnackbarHost
import com.chathala.hala.ui.components.rememberHalaSnackbarHost
import com.chathala.hala.ui.components.HalaAsyncImage

@Composable
fun RequestPreviewScreen(
    conversationId: String,
    onBack: () -> Unit,
    onOpenConversation: (String) -> Unit,
    viewModel: RequestPreviewViewModel = viewModel(
        factory = RequestPreviewViewModel.factory(conversationId)
    )
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHost = rememberHalaSnackbarHost()
    var menuExpanded by remember { mutableStateOf(false) }
    var showGreeting by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.message.collect { snackbarHost.showSnackbar(it) }
    }

    LaunchedEffect(state.acceptedEvent) {
        state.acceptedEvent?.let { onOpenConversation(it.conversationId) }
    }
    LaunchedEffect(state.rejected) {
        if (state.rejected) onBack()
    }
    // الطلب حُسم وصار محادثة — ننقل المستخدم إليها بدل شاشة اعتذار. الانتقال
    // يُسقط هذه الشاشة من المكدّس (popUpTo في HalaNavGraph) فلا يعود إليها الرجوع.
    LaunchedEffect(state.redirectToChat) {
        state.redirectToChat?.let(onOpenConversation)
    }
    // ملاحظة: notFound لم يعد يُغلق الشاشة تلقائياً — نعرض حالة واضحة بدلاً من الارتداد الصامت

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            // ── Header: 3-dot menu (left) + X (right) ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreHoriz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(S.get(R.string.chat_report_user)) },
                            onClick = {
                                menuExpanded = false
                                showReport = true
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Flag,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        )
                    }
                }
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = S.get(R.string.action_close),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            when {
                state.loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
                state.request != null -> RequestContent(
                    state = state,
                    onAccept = { viewModel.accept() },
                    onAcceptWithGreeting = { showGreeting = true },
                    onReject = { viewModel.reject() }
                )
                state.error != null -> ErrorState(
                    message = state.error ?: "",
                    onRetry = viewModel::load
                )
                state.notFound -> RequestUnavailable(onBack = onBack, status = state.settledStatus)
            }
        }

        HalaSnackbarHost(
            hostState = snackbarHost,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    if (showGreeting) {
        GreetingDialog(
            senderName = state.request?.creator?.name,
            onDismiss = { showGreeting = false },
            onConfirm = { greeting ->
                showGreeting = false
                viewModel.accept(greeting = greeting)
            }
        )
    }

    if (showReport) {
        ReportUserSheet(
            userId = state.request?.creator?.id,
            targetUserName = state.request?.creator?.name,
            submitting = state.reporting,
            onSubmit = { reason, desc ->
                showReport = false
                viewModel.report(reason, desc)
            },
            onDismiss = { showReport = false }
        )
    }
}

/** حالة: الطلب لم يعد متاحاً (تم قبوله/رفضه/إلغاؤه) — بدل الارتداد الصامت. */
@Composable
private fun RequestUnavailable(onBack: () -> Unit, status: String? = null) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Inbox,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(60.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = S.get(R.string.request_gone_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = S.get(
                when (status) {
                    "expired" -> R.string.request_gone_expired
                    "cancelled" -> R.string.request_gone_withdrawn
                    else -> R.string.request_gone_desc
                }
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onBack) {
            Text(S.get(R.string.action_back))
        }
    }
}

@Composable
private fun RequestContent(
    state: RequestPreviewUiState,
    onAccept: () -> Unit,
    onAcceptWithGreeting: () -> Unit,
    onReject: () -> Unit
) {
    val req = state.request ?: return
    val creator = req.creator
    val processing = state.processing

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AvatarWithRings(
            avatarUrl = creator?.profileImage,
            fallbackInitial = creator?.name?.take(1) ?: "?"
        )

        Spacer(Modifier.height(24.dp))

        Text(
            text = creator?.name ?: S.get(R.string.label_user),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "💬",
                fontSize = 16.sp
            )
            Spacer(Modifier.size(6.dp))
            Text(
                text = S.get(R.string.pending_wants_to_talk),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(28.dp))

        req.storyRef?.let { ref ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                com.chathala.hala.feature.stories.ui.StoryRefThumb(ref, Modifier.size(width = 60.dp, height = 90.dp))
                Spacer(Modifier.size(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = S.get(R.string.story_ref_to_me),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = S.get(if (ref.isExpired()) R.string.story_ref_expired else R.string.story_ref_accept_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        val greeting = req.initialMessage?.content?.takeIf { it.isNotBlank() }
        if (greeting != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = S.get(R.string.request_their_message),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.size(4.dp))
                Text(text = "💬", fontSize = 14.sp)
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        req.stickerUrl?.let { url ->
            com.chathala.hala.ui.components.HalaAsyncImage(
                model = url,
                contentDescription = S.get(R.string.sticker_label),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                modifier = Modifier.size(120.dp)
            )
        }

        Spacer(Modifier.weight(1f))

        // ── Action buttons (Accept / Reject) ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onAccept,
                enabled = !processing,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF22C55E),
                    contentColor = Color.White
                )
            ) {
                if (processing) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = S.get(R.string.action_accept),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(Modifier.size(6.dp))
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Button(
                onClick = onReject,
                enabled = !processing,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    contentColor = MaterialTheme.colorScheme.error,
                    disabledContainerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.08f)
                )
            ) {
                Text(
                    text = S.get(R.string.action_decline),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(Modifier.size(6.dp))
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        TextButton(
            onClick = onAcceptWithGreeting,
            enabled = !processing,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = S.get(R.string.request_accept_with_greeting),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun AvatarWithRings(
    avatarUrl: String?,
    fallbackInitial: String
) {
    val infinite = rememberInfiniteTransition(label = "rings")
    val pulse by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val primary = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier.size(260.dp),
        contentAlignment = Alignment.Center
    ) {
        // outer rings
        Box(
            modifier = Modifier
                .size(240.dp)
                .scale(pulse)
                .clip(CircleShape)
                .border(width = 1.dp, color = primary.copy(alpha = 0.18f), shape = CircleShape)
        )
        Box(
            modifier = Modifier
                .size(210.dp)
                .scale(pulse * 0.98f)
                .clip(CircleShape)
                .border(width = 1.dp, color = primary.copy(alpha = 0.28f), shape = CircleShape)
        )
        Box(
            modifier = Modifier
                .size(180.dp)
                .clip(CircleShape)
                .border(width = 2.dp, color = primary, shape = CircleShape)
        )
        // avatar
        Box(
            modifier = Modifier
                .size(170.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            HalaAsyncImage(
                model = avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                fallbackName = fallbackInitial,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
