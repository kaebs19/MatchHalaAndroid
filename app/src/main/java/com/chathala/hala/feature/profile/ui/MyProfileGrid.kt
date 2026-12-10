package com.chathala.hala.feature.profile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContactPage
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.chathala.hala.R
import com.chathala.hala.core.i18n.S
import com.chathala.hala.feature.stories.data.Story
import com.chathala.hala.feature.stories.data.StoryManager
import com.chathala.hala.feature.stories.ui.StoryRingBrush
import com.chathala.hala.feature.stories.ui.TextStoryCanvas
import com.chathala.hala.ui.components.HalaAsyncImage

/** شبكة «ملفي» بتبويباتها الخمسة (مقابل `MyPeopleGrid` في iOS). */
enum class MyProfileTab(val titleRes: Int, val icon: ImageVector) {
    STORIES(R.string.story_my_stories, Icons.Filled.GridOn),
    INFO(R.string.profile_tab_info, Icons.Filled.ContactPage),
    FRIENDS(R.string.friends_title, Icons.Filled.People),
    LIKES(R.string.profile_tab_likes, Icons.Filled.Favorite),
    VISITORS(R.string.visitors_title_short, Icons.Filled.Visibility)
}

data class GridPerson(val id: String, val name: String, val image: String?, val age: Int?, val isOnline: Boolean)

sealed interface PeopleState {
    data class Loaded(val people: List<GridPerson>) : PeopleState
    data class Failed(val message: String) : PeopleState

    /** لهلا+ وحدها. */
    data object Locked : PeopleState
}

private const val MAX_PEOPLE = 30
private val Gold = Brush.linearGradient(listOf(Color(0xFFFFD700), Color(0xFFFFA000)))

@Composable
fun MyProfileTabs(selected: MyProfileTab, pendingRequests: Int, onSelect: (MyProfileTab) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            MyProfileTab.entries.forEach { tab ->
                val on = tab == selected
                Column(
                    Modifier
                        .weight(1f)
                        .selectable(selected = on, role = Role.Tab, onClick = { onSelect(tab) }),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.height(46.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            tab.icon, S.get(tab.titleRes),
                            tint = if (on) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(23.dp)
                        )
                        if (tab == MyProfileTab.FRIENDS && pendingRequests > 0) Text(
                            if (pendingRequests > 99) "99+" else pendingRequests.toString(),
                            color = Color.White,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .offset(x = 15.dp, y = (-9).dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF9500))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                    Box(
                        Modifier.fillMaxWidth().height(2.dp)
                            .background(if (on) MaterialTheme.colorScheme.onBackground else Color.Transparent)
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}

/** ثلاثة أعمدة 3:4 بفاصل 2 — الخلايا محدودة العدد فلا حاجة لشبكة كسولة داخل صفحة تُمرَّر. */
@Composable
internal fun <T> PhotoGrid(items: List<T>, cell: @Composable BoxScope.(T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                row.forEach { item ->
                    Box(Modifier.weight(1f).aspectRatio(3f / 4f).background(MaterialTheme.colorScheme.surfaceVariant)) { cell(item) }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private sealed interface StoryCell {
    data object Add : StoryCell
    data class Upload(val progress: Float) : StoryCell
    data class Mine(val story: Story) : StoryCell
}

@Composable
fun MyStoriesGrid(
    stories: List<Story>,
    uploads: List<StoryManager.Upload>,
    /** بلغ حدّ المجاني ← الخلية تدعو لهلا+. */
    upsell: Boolean,
    onAdd: () -> Unit,
    onOpen: (Story) -> Unit
) {
    val cells = buildList {
        add(StoryCell.Add)
        uploads.forEach { add(StoryCell.Upload(it.progress)) }
        stories.asReversed().forEach { add(StoryCell.Mine(it)) }
    }
    PhotoGrid(cells) { cell ->
        when (cell) {
            StoryCell.Add -> AddStoryCell(upsell, onAdd)
            is StoryCell.Upload -> CircularProgressIndicator(
                progress = { cell.progress },
                modifier = Modifier.align(Alignment.Center).size(34.dp),
                strokeWidth = 3.dp
            )
            is StoryCell.Mine -> StoryCellContent(cell.story) { onOpen(cell.story) }
        }
    }
}

@Composable
private fun AddStoryCell(upsell: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .then(if (upsell) Modifier.background(Gold) else Modifier)
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
    ) {
        Box(
            Modifier.size(42.dp).clip(CircleShape).then(if (upsell) Modifier.background(Color.White.copy(alpha = 0.3f)) else Modifier.background(StoryRingBrush)),
            contentAlignment = Alignment.Center
        ) { Icon(if (upsell) Icons.Filled.WorkspacePremium else Icons.Filled.Add, null, tint = Color.White) }
        Text(
            S.get(if (upsell) R.string.profile_story_premium else R.string.story_new),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            color = if (upsell) Color.White else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun BoxScope.StoryCellContent(story: Story, onClick: () -> Unit) {
    Box(Modifier.fillMaxSize().clickable(onClickLabel = S.get(R.string.story_my_stories), onClick = onClick)) {
        if (story.isText) TextStoryCanvas(story.text.orEmpty(), story.background, Modifier.fillMaxSize(), fontSize = 13.sp, maxLines = 5)
        else AsyncImage(model = story.imageUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
    if (story.isHeld) Text(
        S.get(R.string.story_held_badge),
        color = Color.White,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(6.dp)
            .clip(CircleShape)
            .background(Color(0xE6B26A00))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    )
    Row(
        Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))))
            .padding(horizontal = 7.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(Icons.Filled.Visibility, null, tint = Color.White, modifier = Modifier.size(13.dp))
        Text((story.viewCount ?: 0).toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun PeopleGrid(
    tab: MyProfileTab,
    state: PeopleState?,
    pendingRequests: Int,
    onOpenPerson: (String) -> Unit,
    /** null = لا شاشة كاملة لهذا التبويب. */
    onViewAll: (() -> Unit)?,
    onPaywall: () -> Unit,
    onRetry: () -> Unit
) {
    Column {
        if (tab == MyProfileTab.FRIENDS && pendingRequests > 0 && onViewAll != null) RequestsRow(pendingRequests, onViewAll)
        when (state) {
            null -> Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            PeopleState.Locked -> LockedGrid(tab, onPaywall)
            is PeopleState.Failed -> Message(tab.icon, state.message, null) {
                TextButton(onClick = onRetry) { Text(S.get(R.string.profile_retry)) }
            }
            is PeopleState.Loaded -> if (state.people.isEmpty()) {
                when (tab) {
                    MyProfileTab.FRIENDS -> Message(tab.icon, S.get(R.string.friends_empty_title), S.get(R.string.friends_empty_desc))
                    MyProfileTab.VISITORS -> Message(tab.icon, S.get(R.string.visitors_empty_title), S.get(R.string.visitors_empty_desc))
                    else -> Message(tab.icon, S.get(R.string.profile_likes_empty_title), S.get(R.string.profile_likes_empty_desc))
                }
            } else {
                PhotoGrid(state.people.take(MAX_PEOPLE)) { person -> PersonCell(person) { onOpenPerson(person.id) } }
                if (onViewAll != null) TextButton(onClick = onViewAll, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp)) {
                    Text(S.get(R.string.profile_view_all), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun BoxScope.PersonCell(person: GridPerson, onClick: () -> Unit) {
    HalaAsyncImage(
        model = person.image,
        contentDescription = null,
        fallbackName = person.name,
        modifier = Modifier.fillMaxSize().clickable(onClick = onClick)
    )
    Row(
        Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
            .padding(horizontal = 7.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (person.isOnline) Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF34C759)))
        Text(
            person.name + (person.age?.let { S.get(R.string.profile_name_age_suffix, it) } ?: ""),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RequestsRow(count: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Filled.PersonAdd, null, tint = Color(0xFFFF9500), modifier = Modifier.size(21.dp))
        Text(S.get(R.string.profile_friend_requests_row), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(
            count.toString(),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(CircleShape).background(Color(0xFFFF9500)).padding(horizontal = 9.dp, vertical = 2.dp)
        )
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LockedGrid(tab: MyProfileTab, onPaywall: () -> Unit) {
    val title = S.get(if (tab == MyProfileTab.LIKES) R.string.profile_likes_locked else R.string.profile_visitors_locked)
    Box(contentAlignment = Alignment.Center) {
        // الخادم لا يرسل الصور للمجاني أصلاً: خلفية ضبابية رمزية لا صور مخفية
        PhotoGrid(List(6) { it }) { i ->
            val tint = listOf(Color(0xFFFF8FB1), Color(0xFF7C76B8), Color(0xFF5D8A9C), Color(0xFFF4C2A8), Color(0xFF6F8A68), Color(0xFFB47E8A))[i]
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(tint.copy(alpha = 0.55f), tint.copy(alpha = 0.15f)))))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.primary)
            }
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            Button(onClick = onPaywall) {
                Icon(Icons.Filled.WorkspacePremium, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(S.get(R.string.story_subscribe), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun Message(icon: ImageVector, title: String, desc: String?, action: (@Composable () -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(42.dp))
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onBackground)
        if (desc != null) Text(desc, fontSize = 13.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        action?.invoke()
    }
}
