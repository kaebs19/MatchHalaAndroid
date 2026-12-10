package com.chathala.hala.feature.profile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Female
import androidx.compose.material.icons.filled.Male
import androidx.compose.material.icons.filled.Panorama
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chathala.hala.R
import com.chathala.hala.core.i18n.S
import com.chathala.hala.feature.profile.cover.ProfileCover
import com.chathala.hala.feature.profile.cover.ProfileCoverView
import com.chathala.hala.feature.stories.ui.StoryRingBox
import com.chathala.hala.feature.stories.ui.StoryRingBrush
import com.chathala.hala.feature.stories.ui.StoryRingState
import com.chathala.hala.ui.components.HalaAsyncImage

private val AvatarSize = 104.dp
private val CoverHeight = 150.dp
private val GoldRing = Brush.linearGradient(listOf(Color(0xFFFFD700), Color(0xFFFFA000), Color(0xFFFFD700)))

/** رأس ملفي (مثل iOS): الغلاف بزرّه، والصورة نصفها تحت حدّه، ثم الاسم والرقائق. */
@Composable
fun MyProfileHeader(
    name: String,
    age: Int?,
    imageUrl: String?,
    gender: String?,
    countryLabel: String?,
    isVerified: Boolean,
    isPremium: Boolean,
    cover: ProfileCover?,
    hasStories: Boolean,
    onCover: () -> Unit,
    onAvatar: () -> Unit,
    onAddStory: () -> Unit
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().height(CoverHeight + AvatarSize / 2)) {
            ProfileCoverView(cover, CoverHeight)
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .clickable(onClick = onCover)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Filled.Panorama, null, tint = Color.White, modifier = Modifier.size(15.dp))
                Text(S.get(R.string.cover_button), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(Modifier.align(Alignment.BottomCenter).size(AvatarSize)) {
                val photo: @Composable () -> Unit = {
                    HalaAsyncImage(model = imageUrl, contentDescription = name, fallbackName = name, modifier = Modifier.fillMaxSize().clip(CircleShape))
                }
                val tap = Modifier.fillMaxSize().clip(CircleShape).clickable(onClick = onAvatar)
                if (hasStories) {
                    StoryRingBox(StoryRingState.Unseen, tap.background(MaterialTheme.colorScheme.background)) { photo() }
                } else {
                    Box(
                        tap.background(MaterialTheme.colorScheme.background)
                            .then(if (isPremium) Modifier.border(3.dp, GoldRing, CircleShape) else Modifier)
                            .padding(4.dp)
                    ) { photo() }
                }
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(StoryRingBrush)
                        .clickable(onClick = onAddStory),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Add, S.get(R.string.story_new), tint = Color.White, modifier = Modifier.size(18.dp)) }
            }
        }
        Row(
            Modifier.padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                name,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (age != null) Text(age.toString(), fontSize = 21.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (isPremium) Icon(Icons.Filled.WorkspacePremium, null, tint = Color(0xFFFFB300), modifier = Modifier.size(21.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when (gender) {
                "female" -> ProfileChip(Icons.Filled.Female, S.get(R.string.gender_female_short), Color(0xFFFF2D8F))
                "male" -> ProfileChip(Icons.Filled.Male, S.get(R.string.gender_male_short), Color(0xFF2196F3))
            }
            if (isVerified) ProfileChip(Icons.Filled.Verified, S.get(R.string.profile_verified_chip), Color(0xFF00BCD4))
            if (!countryLabel.isNullOrBlank()) ProfileChip(Icons.Filled.Place, countryLabel, MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun ProfileChip(icon: ImageVector, text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1)
    }
}
