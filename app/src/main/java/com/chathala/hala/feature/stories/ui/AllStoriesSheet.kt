package com.chathala.hala.feature.stories.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.chathala.hala.HalaApp
import com.chathala.hala.R
import com.chathala.hala.core.i18n.S
import com.chathala.hala.core.network.NetworkResult
import com.chathala.hala.core.util.showToast
import com.chathala.hala.feature.stories.data.Story
import kotlinx.coroutines.launch

/** كل قصصي النشطة مع حذفها — من «إدارة قصصي» في قائمة ملفي. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllStoriesSheet(stories: List<Story>, max: Int, onOpen: (Story) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val manager = (context.applicationContext as HalaApp).storyManager
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf<Story?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Text(
                S.get(R.string.story_all_title, stories.size, max),
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(520.dp)
            ) {
                items(stories, key = { it.id }) { story ->
                    Box(Modifier.fillMaxWidth().aspectRatio(9f / 16f).clip(RoundedCornerShape(12.dp)).clickable { onOpen(story) }) {
                        if (story.isText) TextStoryCanvas(story.text.orEmpty(), story.background, Modifier.fillMaxSize(), fontSize = 12.sp, maxLines = 6)
                        else AsyncImage(model = story.imageUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.5f))
                                .clickable { confirm = story },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Filled.Delete, S.get(R.string.story_delete), tint = Color.White, modifier = Modifier.size(17.dp)) }
                    }
                }
            }
        }
    }
    confirm?.let { story ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(S.get(R.string.story_delete_confirm_title)) },
            text = { Text(S.get(R.string.story_delete_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    scope.launch {
                        when (val r = manager.delete(story.id)) {
                            is NetworkResult.Success -> context.showToast(S.get(R.string.story_deleted))
                            is NetworkResult.Error -> context.showToast(r.message)
                        }
                    }
                }) { Text(S.get(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(S.get(R.string.action_cancel)) } }
        )
    }
}
