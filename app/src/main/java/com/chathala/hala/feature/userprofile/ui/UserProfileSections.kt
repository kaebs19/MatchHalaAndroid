package com.chathala.hala.feature.userprofile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.chathala.hala.R
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.blur
import androidx.compose.ui.semantics.Role
import com.chathala.hala.feature.profile.ui.PhotoGrid
import com.chathala.hala.feature.userprofile.data.ProfilePrompt
import com.chathala.hala.ui.components.HalaAsyncImage
import com.chathala.hala.core.data.Countries
import com.chathala.hala.core.i18n.S
import com.chathala.hala.core.util.ProfileFormatter
import com.chathala.hala.feature.profile.ui.components.ReadOnlyInterestsChips
import com.chathala.hala.feature.userprofile.data.UserProfile

// ألوان دلالية ثابتة (مطابقة لألوان iOS النظامية) — لا تتبع الثيم عمداً.
private val Green = Color(0xFF34C759)
private val Orange = Color(0xFFFF9500)

// ══════════════════════════════════════════════════
// الشريط العلوي: رجوع + قائمة ⋯ (إبلاغ/حظر) — دوائر زجاجية فوق الصورة
// ══════════════════════════════════════════════════

@Composable
internal fun UserTopBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** بعد تجاوز الرأس عند التمرير: خلفية وصورة صغيرة والاسم. */
    compact: UserProfile? = null,
    /** زرّ الرسالة في الرأس المضغوط. */
    onMessage: (() -> Unit)? = null,
    showMenu: Boolean = false,
    reported: Boolean = false,
    blocked: Boolean = false,
    onReport: () -> Unit = {},
    onBlock: () -> Unit = {},
    onUnblock: () -> Unit = {}
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (compact != null) Modifier.background(MaterialTheme.colorScheme.background) else Modifier)
            .padding(horizontal = 12.dp, vertical = if (compact != null) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassIconButton(Icons.Filled.Close, S.get(R.string.action_back), onBack)
        if (compact == null) Spacer(Modifier.weight(1f)) else {
            HalaAsyncImage(
                model = compact.galleryUrls.firstOrNull(),
                contentDescription = null,
                fallbackName = compact.displayName,
                modifier = Modifier.size(32.dp).clip(CircleShape).then(if (compact.isHidden == true) Modifier.blur(8.dp) else Modifier)
            )
            Text(
                compact.displayName,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            if (onMessage != null) Box(
                Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable(onClick = onMessage),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.AutoMirrored.Filled.Chat, S.get(R.string.action_message), tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(19.dp)) }
        }
        if (showMenu) {
            Box {
                GlassIconButton(Icons.Filled.MoreVert, S.get(R.string.profile_action_more)) { menuOpen = true }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (reported) S.get(R.string.discover_reported) else S.get(R.string.chat_report_user),
                                color = MaterialTheme.colorScheme.error.copy(alpha = if (reported) 0.5f else 1f)
                            )
                        },
                        leadingIcon = { Icon(Icons.Filled.Flag, null, tint = MaterialTheme.colorScheme.error) },
                        enabled = !reported,
                        onClick = { menuOpen = false; onReport() }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (blocked) S.get(R.string.profile_unblock_user) else S.get(R.string.chat_block_user),
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        leadingIcon = { Icon(Icons.Filled.Block, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menuOpen = false; if (blocked) onUnblock() else onBlock() }
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassIconButton(icon: ImageVector, contentDescription: String?, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

// ══════════════════════════════════════════════════
// بطاقة التعريف: النبذة + الاهتمامات + شرائح معلومات (عضو منذ/المسافة)
// ══════════════════════════════════════════════════

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IntroCard(user: UserProfile, shared: Set<String> = emptySet()) {
    val bio = user.bio?.takeIf { it.isNotBlank() }
    val hasInterests = user.interests.isNotEmpty()

    ProfileCard {
        if (bio == null && !hasInterests) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = S.get(R.string.profile_no_details_title),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = S.get(R.string.profile_no_details_subtitle),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                InfoChipsRow(user)
            }
            return@ProfileCard
        }

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (bio != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(Icons.Filled.FormatQuote, S.get(R.string.profile_bio))
                    Text(text = bio, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface, lineHeight = 22.sp)
                }
                SoftDivider()
            }
            InfoChipsRow(user)
            if (hasInterests) {
                SoftDivider()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(Icons.Filled.AutoAwesome, S.get(R.string.profile_interests), trailing = user.interests.size.toString())
                    ReadOnlyInterestsChips(interestKeys = user.interests, shared = shared)
                }
            }
        }
    }
}

@Composable
private fun SoftDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .size(1.dp)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InfoChipsRow(user: UserProfile) {
    val country = Countries.byCode(user.country)
    val memberSince = ProfileFormatter.formatJoinDate(user.joinDate)
    val distance = user.distance
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (country != null) InfoChip(Icons.Filled.Place, country.name, tint = null)
        if (memberSince != null) {
            InfoChip(Icons.Filled.Schedule, "${S.get(R.string.label_member_since)} $memberSince", tint = null)
        }
        if (distance != null) {
            InfoChip(Icons.Filled.LocationOn, S.get(R.string.distance_km, distance.toInt().coerceAtLeast(1)), tint = Green)
        }
        when (user.replySpeed) {
            "minutes" -> R.string.reply_speed_minutes
            "hour" -> R.string.reply_speed_hour
            "hours" -> R.string.reply_speed_hours
            "day" -> R.string.reply_speed_day
            else -> null
        }?.let { InfoChip(Icons.Filled.Bolt, S.get(it), tint = Orange) }
        // «متصل الآن» في الرقاقة العليا
        if (user.isOnline != true) ProfileFormatter.lastActiveLabel(user.lastLogin)?.let {
            InfoChip(Icons.Filled.AccessTime, S.get(R.string.profile_last_seen, it), tint = null)
        }
    }
}

/** شريحة معلومة: لون دلالي إن كان له معنى (حضور/مسافة)، وإلا محايدة. */
@Composable
private fun InfoChip(icon: ImageVector, text: String, tint: Color?) {
    val fg = tint ?: MaterialTheme.colorScheme.onSurface
    val bg = tint?.copy(alpha = 0.12f) ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.clip(CircleShape).background(bg).padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(13.dp))
        Text(text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ══════════════════════════════════════════════════
// الصور
// ══════════════════════════════════════════════════

private enum class ContentTab(val titleRes: Int, val icon: ImageVector) {
    PHOTOS(R.string.profile_photos, Icons.Filled.PhotoLibrary),
    PROMPTS(R.string.prompts_tab, Icons.AutoMirrored.Filled.Chat)
}

/** تبويبا «الصور» و«التعارف» أسفل الملف — بلا شريط إن بقي أحدهما وحده. */
@Composable
internal fun ProfileContentTabs(
    /** بلا الصورة الرئيسية. */
    photos: List<String>,
    prompts: List<ProfilePrompt>,
    onOpenPhoto: (Int) -> Unit,
    onReply: ((ProfilePrompt) -> Unit)?
) {
    val tabs = buildList {
        if (photos.isNotEmpty()) add(ContentTab.PHOTOS)
        if (prompts.isNotEmpty()) add(ContentTab.PROMPTS)
    }
    if (tabs.isEmpty()) return
    var selected by rememberSaveable { mutableStateOf(tabs.first()) }
    val current = selected.takeIf { it in tabs } ?: tabs.first()
    Column {
        if (tabs.size > 1) Row(Modifier.fillMaxWidth()) {
            tabs.forEach { tab ->
                val on = tab == current
                Column(
                    Modifier.weight(1f).selectable(selected = on, role = Role.Tab, onClick = { selected = tab }),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        tab.icon, S.get(tab.titleRes),
                        tint = if (on) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.padding(vertical = 11.dp).size(22.dp)
                    )
                    Box(Modifier.fillMaxWidth().height(2.dp).background(if (on) MaterialTheme.colorScheme.onBackground else Color.Transparent))
                }
            }
        }
        when (current) {
            ContentTab.PHOTOS -> PhotoGrid(photos.withIndex().toList()) { (i, url) ->
                AsyncImage(
                    model = url,
                    contentDescription = S.get(R.string.profile_photos),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clickable { onOpenPhoto(i + 1) }
                )
            }
            ContentTab.PROMPTS -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                prompts.forEach { p -> PromptCard(p, onReply?.let { reply -> { reply(p) } }) }
            }
        }
    }
}

// ══════════════════════════════════════════════════
// عناصر مشتركة
// ══════════════════════════════════════════════════

/** بطاقة موحّدة: سطح، زوايا 16، حشو 20 — كل الأقسام بالنمط نفسه. */
@Composable
private fun ProfileCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(22.dp)
    ) { content() }
}

/** رأس قسم: أيقونة بلون التطبيق + عنوان — لا دوائر ممتلئة ولا رموز تعبيرية. */
@Composable
private fun SectionHeader(icon: ImageVector, title: String, trailing: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        if (trailing != null) {
            Text(trailing, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
