package com.chathala.hala.feature.userprofile.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chathala.hala.R
import com.chathala.hala.core.i18n.S
import com.chathala.hala.core.util.HapticHelper
import com.chathala.hala.core.util.ProfileFormatter
import com.chathala.hala.core.util.Zodiac
import com.chathala.hala.feature.friends.data.FriendStatus
import com.chathala.hala.feature.profile.cover.ProfileCoverGallery
import com.chathala.hala.feature.profile.cover.ProfileCoverView
import com.chathala.hala.feature.profile.data.InterestsCatalog
import com.chathala.hala.feature.stories.data.StoryStatus
import com.chathala.hala.feature.stories.ui.StoriesPill
import com.chathala.hala.feature.stories.ui.StoryRingBox
import com.chathala.hala.feature.stories.ui.StoryRingState
import com.chathala.hala.feature.stories.ui.ringState
import com.chathala.hala.feature.userprofile.data.MutualFriends
import com.chathala.hala.feature.userprofile.data.ProfileCompatibility
import com.chathala.hala.feature.userprofile.data.ProfilePrompt
import com.chathala.hala.feature.userprofile.data.UserProfile
import com.chathala.hala.ui.components.HalaAsyncImage
import com.chathala.hala.ui.components.OfficialBadge
import com.chathala.hala.ui.components.isOfficialRole

private val CoverHeight = 190.dp
private val AvatarSize = 120.dp

private val Green = Color(0xFF34C759)
private val Pink = Color(0xFFFF2D55)
private val Cyan = Color(0xFF32ADE6)
private val Orange = Color(0xFFFF9500)
private val Purple = Color(0xFFAF52DE)

/** رأس ملف الآخرين (مثل iOS): الغلاف أو معرض صوره، ثم الصورة في المنتصف فوق حدّه. */
@Composable
internal fun ProfileCoverHeader(
    user: UserProfile,
    storyStatus: StoryStatus?,
    onOpenPhoto: (Int) -> Unit,
    onOpenStories: () -> Unit
) {
    val masked = user.isHidden == true
    val blur = if (masked) Modifier.blur(22.dp) else Modifier
    val urls = user.galleryUrls
    val hasStory = (storyStatus?.count ?: 0) > 0 && !masked
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(CoverHeight + AvatarSize / 2)) {
            val cover = user.visibleCover
            if (cover == null && urls.size >= 2 && !masked && user.isSuspendedAccount != true) {
                ProfileCoverGallery(urls, CoverHeight, onTap = onOpenPhoto)
            } else {
                // المشترك بلا غلاف: صورته خلفيةً
                ProfileCoverView(cover, CoverHeight, blur, fallbackPhoto = urls.firstOrNull().takeIf { user.isPremium == true && !masked })
            }
            val ring = if (hasStory) storyStatus.ringState() else StoryRingState.None
            val pulse = if (ring == StoryRingState.Unseen) rememberInfiniteTransition(label = "storyPulse").animateFloat(
                1f, 1.04f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "storyPulse"
            ) else null
            StoryRingBox(
                state = ring,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .size(AvatarSize)
                    .graphicsLayer { val s = pulse?.value ?: 1f; scaleX = s; scaleY = s }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background)
                    .clickable(enabled = hasStory || (urls.isNotEmpty() && !masked)) { if (hasStory) onOpenStories() else onOpenPhoto(0) }
                    .then(if (hasStory) Modifier else Modifier.padding(4.dp))
            ) {
                HalaAsyncImage(
                    model = urls.firstOrNull(),
                    contentDescription = S.get(R.string.photo_of_named, user.displayName),
                    fallbackName = user.displayName,
                    modifier = Modifier.fillMaxSize().clip(CircleShape).then(blur)
                )
            }
        }
        if (hasStory) {
            Spacer(Modifier.height(8.dp))
            StoriesPill(status = storyStatus, onClick = onOpenStories)
        }
    }
}

@Composable
internal fun ProfileNameRow(user: UserProfile) {
    val age = ProfileFormatter.computeAge(user.birthDate)
    Row(
        Modifier.padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            user.displayName,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (isOfficialRole(user.role)) OfficialBadge(size = 22.dp)
        // المخفيّ: الاسم وحده
        if (user.isHidden == true) return@Row
        if (age != null) Text("$age", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 22.sp)
        if (user.isPremium == true) Text("👑", fontSize = 19.sp)
        if (user.isBirthdayToday == true) Text("🎈", fontSize = 19.sp)
    }
}

/** رقائق تحت الاسم تُمرَّر أفقياً وتتوسّط حين تتسع لها الشاشة. */
@Composable
internal fun ProfilePillsRow(user: UserProfile, compatibility: ProfileCompatibility?, onCompatibility: () -> Unit) {
    val neutral = MaterialTheme.colorScheme.onSurface
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .defaultMinSize(minWidth = maxWidth)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val (status, active) = connectionStatus(user.isOnline, user.lastLogin)
            val presence = if (active) Green else MaterialTheme.colorScheme.onSurfaceVariant
            Pill(status, presence, dot = true)
            compatibility?.let { Pill("${it.percent}%", it.tint(), icon = Icons.Filled.Favorite, onClick = onCompatibility) }
            if (user.likedYou == true) Pill(S.get(R.string.profile_liked_you), Pink, icon = Icons.Filled.Favorite)
            if (user.verification?.isVerified == true) Pill(S.get(R.string.verify_verified), Color(0xFF2E9BFF), icon = Icons.Filled.Verified)
            user.userRank?.let { rank ->
                val label = S.pick(rank.labelAr.orEmpty(), rank.labelEn.orEmpty())
                if (label.isNotBlank()) Pill(label, neutral, emoji = rank.emoji)
            }
            when (user.gender) {
                "female" -> Pill(S.get(R.string.gender_female_short), neutral, icon = Icons.Filled.Female)
                "male" -> Pill(S.get(R.string.gender_male_short), neutral, icon = Icons.Filled.Male)
            }
            val bd = user.birthDayMonth
            (if (bd != null) Zodiac.dayMonthLabel(bd.day, bd.month) else Zodiac.birthdayLabel(user.birthDate))?.let { Pill(it, neutral, emoji = "🎂") }
            (if (bd != null) Zodiac.fromDayMonth(bd.day, bd.month) else Zodiac.fromBirthDate(user.birthDate))?.let { Pill(it.name, neutral, emoji = it.emoji) }
        }
    }
}

@Composable
private fun Pill(text: String, tint: Color, icon: ImageVector? = null, emoji: String? = null, dot: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = if (tint == MaterialTheme.colorScheme.onSurface) 0.07f else 0.14f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (dot) Box(Modifier.size(7.dp).clip(CircleShape).background(tint))
        if (icon != null) Icon(icon, null, tint = tint, modifier = Modifier.size(13.dp))
        if (emoji != null) Text(emoji, fontSize = 12.sp)
        Text(text, color = tint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
    }
}

// ── التوافق والمشترك بيننا ──

@Composable
private fun ProfileCompatibility.tint(): Color = when {
    percent >= 75 -> Color(0xFFFF4FA3)
    percent >= 55 -> Orange
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun sharedNames(shared: List<String>): String {
    val names = shared.take(2).joinToString(" · ") { InterestsCatalog.label(it) }
    return if (shared.size > 2) S.get(R.string.compat_more, names, shared.size - 2) else names
}

/** سطر «بينكما مشترك» ما دامت البطاقة مغلقة، والبطاقة المفصّلة حين تُفتح من رقاقة النسبة. */
@Composable
internal fun CompatibilitySection(compatibility: ProfileCompatibility, open: Boolean, onClose: () -> Unit) {
    if (!open && compatibility.shared.isNotEmpty()) Text(
        S.get(R.string.compat_shared_line, sharedNames(compatibility.shared)),
        fontSize = 13.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
    )
    AnimatedVisibility(open) { CompatibilityCard(compatibility, onClose) }
}

@Composable
private fun CompatibilityCard(c: ProfileCompatibility, onClose: () -> Unit) {
    val tint = c.tint()
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(shape)
            .background(tint.copy(alpha = 0.1f))
            .border(1.dp, tint.copy(alpha = 0.25f), shape)
            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().padding(2.dp)) {
                    val stroke = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(tint.copy(alpha = 0.2f), style = stroke)
                    drawArc(tint, -90f, 360f * c.percent / 100, false, style = stroke)
                }
                Icon(Icons.Filled.Favorite, null, tint = tint, modifier = Modifier.size(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(S.get(R.string.compat_title, c.percent), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                if (c.shared.isNotEmpty()) Text(
                    S.get(R.string.compat_between, sharedNames(c.shared)),
                    fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, S.get(R.string.action_close), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) }
        }
        if (c.interestsCompared) Reason(
            Icons.Filled.AutoAwesome,
            if (c.shared.isEmpty()) S.get(R.string.compat_no_shared) else S.plural(R.plurals.compat_shared_count, c.shared.size),
            tint.takeIf { c.shared.isNotEmpty() }
        )
        c.ageDifference?.let {
            Reason(Icons.Filled.CalendarMonth, if (it == 0) S.get(R.string.compat_same_age) else S.plural(R.plurals.compat_age_diff, it), tint.takeIf { _ -> it <= 5 })
        }
        c.distanceKm?.let {
            Reason(
                Icons.Filled.LocationOn,
                if (it < 50) S.get(R.string.compat_near, it.toInt().coerceAtLeast(1)) else S.get(R.string.compat_far, it.toInt()),
                tint.takeIf { _ -> it < 200 }
            )
        }
        if (c.sameCountry) Reason(Icons.Filled.Flag, S.get(R.string.compat_same_country), tint)
        Text(S.get(R.string.compat_note), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** [good] لون السبب الجيد، وnull للمحايد. */
@Composable
private fun Reason(icon: ImageVector, text: String, good: Color?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, tint = good ?: MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
        Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
internal fun MutualFriendsRow(mutual: MutualFriends) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(Color(0xFF007AFF).copy(alpha = 0.12f))
            .padding(start = 8.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
            mutual.users.take(3).forEach { friend ->
                HalaAsyncImage(
                    model = friend.profileImage,
                    contentDescription = null,
                    fallbackName = friend.name,
                    modifier = Modifier.size(28.dp).clip(CircleShape).border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                )
            }
        }
        val head = S.plural(R.plurals.mutual_friends_count, mutual.count)
        val names = mutual.users.mapNotNull { it.name?.takeIf(String::isNotBlank) }.take(2)
        val joined = if (names.size == 2) S.get(R.string.mutual_two_names, names[0], names[1]) else names.firstOrNull()
        Text(
            if (joined == null) head else S.get(R.string.mutual_with_names, head, joined),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

// ── الأزرار داخل الصفحة ──

internal enum class MessageGate { OPEN, PREMIUM_ONLY, CLOSED }

@Composable
internal fun ProfileActions(
    gate: MessageGate,
    liked: Boolean,
    friendStatus: FriendStatus,
    friendWorking: Boolean,
    onMessage: () -> Unit,
    onPremium: () -> Unit,
    onLike: () -> Unit,
    onFriend: () -> Unit,
    onSuperLike: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val open = gate == MessageGate.OPEN
        val bg = if (open) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
        val fg = if (open) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        Row(
            Modifier
                .weight(1f)
                .height(46.dp)
                .clip(CircleShape)
                .background(bg)
                .clickable(enabled = gate != MessageGate.CLOSED) {
                    HapticHelper.light(haptic)
                    if (open) onMessage() else onPremium()
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            Icon(Icons.AutoMirrored.Filled.Chat, null, tint = fg, modifier = Modifier.size(18.dp))
            Text(
                S.get(
                    when (gate) {
                        MessageGate.OPEN -> R.string.action_message
                        MessageGate.PREMIUM_ONLY -> R.string.profile_message_premium
                        MessageGate.CLOSED -> R.string.profile_message_closed
                    }
                ),
                color = fg,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
        RoundAction(if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, S.get(R.string.action_like), Pink, haptic, filled = liked, onClick = onLike)
        when (friendStatus) {
            FriendStatus.FRIENDS -> RoundAction(Icons.Filled.HowToReg, S.get(R.string.label_friend), Green, haptic, true, friendWorking, onFriend)
            FriendStatus.PENDING_SENT -> RoundAction(Icons.Filled.HourglassTop, S.get(R.string.label_request_sent), Orange, haptic, false, friendWorking, onFriend)
            FriendStatus.PENDING_RECEIVED -> RoundAction(Icons.Filled.PersonAdd, S.get(R.string.action_accept), Green, haptic, false, friendWorking, onFriend)
            FriendStatus.NONE -> RoundAction(Icons.Filled.PersonAdd, S.get(R.string.action_add), Purple, haptic, false, friendWorking, onFriend)
        }
        RoundAction(Icons.Filled.Star, S.get(R.string.label_premium), Cyan, haptic, onClick = onSuperLike)
    }
}

@Composable
private fun RoundAction(
    icon: ImageVector, label: String, tint: Color, haptic: HapticFeedback,
    filled: Boolean = false, loading: Boolean = false, onClick: () -> Unit
) {
    Box(
        Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(if (filled) tint else tint.copy(alpha = 0.14f))
            .clickable(enabled = !loading) { HapticHelper.medium(haptic); onClick() },
        contentAlignment = Alignment.Center
    ) {
        val fg = if (filled) Color.White else tint
        if (loading) CircularProgressIndicator(strokeWidth = 2.dp, color = fg, modifier = Modifier.size(18.dp))
        else Icon(icon, label, tint = fg, modifier = Modifier.size(22.dp))
    }
}

/** جواب «سؤال تعارف»: السؤال صغير والجواب كبير. [onReply] null = بلا زرّ ردّ. */
@Composable
internal fun PromptCard(prompt: ProfilePrompt, onReply: (() -> Unit)?) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(prompt.localizedQuestion, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(prompt.answer.orEmpty(), fontSize = 19.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        if (onReply != null) Row(
            Modifier
                .align(Alignment.End)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .clickable(onClick = onReply)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.Chat, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(15.dp))
            Text(S.get(R.string.prompt_reply), color = MaterialTheme.colorScheme.onPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}
