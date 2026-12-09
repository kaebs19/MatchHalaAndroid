package com.chathala.hala.feature.stories.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.TimerOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.chathala.hala.R
import com.chathala.hala.core.i18n.S
import com.chathala.hala.feature.chats.data.StoryRef

/** مصغّرة القصة المردود عليها — أيقونة «انتهت» بعد 24 ساعة. */
@Composable
fun StoryRefThumb(ref: StoryRef, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(muted.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        when {
            ref.isExpired() -> Icon(Icons.Filled.TimerOff, contentDescription = null, tint = muted, modifier = Modifier.size(16.dp))
            ref.isText -> TextStoryCanvas(ref.text.orEmpty(), ref.background, Modifier.matchParentSize(), fontSize = 6.sp, maxLines = 5)
            else -> AsyncImage(ref.imageUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
    }
}

/** اقتباس القصة فوق الفقاعة. الضغط يفتح قصة الطرف الآخر ما دامت قائمة. */
@Composable
fun StoryRefQuote(ref: StoryRef, isMyStory: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val expired = ref.isExpired()
    val onSurface = MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .padding(horizontal = 6.dp)
            .padding(bottom = 4.dp)
            .widthIn(max = 260.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .background(onSurface.copy(alpha = 0.05f))
            .border(0.5.dp, onSurface.copy(alpha = 0.16f), shape)
            .clickable(enabled = !expired && !isMyStory, onClick = onOpen)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StoryRefThumb(ref, Modifier.size(width = 36.dp, height = 52.dp))
        Spacer(Modifier.width(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(end = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.Reply, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    S.get(if (isMyStory) R.string.story_ref_to_me else R.string.story_ref_by_me),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
            Text(
                when {
                    expired -> S.get(R.string.story_ref_expired)
                    ref.isText -> ref.text.orEmpty()
                    else -> S.get(R.string.story_ref_photo)
                },
                style = MaterialTheme.typography.bodySmall,
                color = onSurface.copy(alpha = 0.7f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
