package com.chathala.hala.feature.stories.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.EmojiEmotions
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chathala.hala.R
import com.chathala.hala.core.i18n.S

internal const val STORY_REPLY_MAX = 500

/**
 * «ردّ على سارة…» وزرّ الإرسال داخله: دائرة بيضاء خفيفة والحقل فارغ، وحين يُكتب نصّ
 * بيضاء في الوضع الداكن وسوداء في الفاتح (طلب المالك).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StoryReplyField(
    text: String,
    onTextChange: (String) -> Unit,
    hint: String,
    sending: Boolean,
    onFocusChange: (Boolean) -> Unit,
    onSend: () -> Unit,
    onSticker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    // زرّ الرجوع يُخفي لوحة المفاتيح ويترك التركيز — فتبقى القصة متوقفة
    val imeVisible = WindowInsets.isImeVisible
    var imeWasVisible by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        if (imeWasVisible && !imeVisible) focusManager.clearFocus()
        imeWasVisible = imeVisible
    }

    val hasText = text.isNotBlank()
    val active = hasText || sending
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val style = MaterialTheme.typography.bodyMedium.copy(color = Color.White)
    val shape = RoundedCornerShape(24.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(Color.Black.copy(alpha = if (focused) 0.55f else 0.35f))
            .border(1.dp, Color.White.copy(alpha = 0.55f), shape)
            .padding(start = 16.dp, end = 5.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        BasicTextField(
            value = text,
            // لا readOnly أثناء الإرسال: يُغلق لوحة المفاتيح، فيضيع مكان الكتابة عند الفشل
            onValueChange = { if (!sending) onTextChange(it) },
            textStyle = style,
            cursorBrush = SolidColor(Color.White),
            maxLines = 4,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            modifier = Modifier
                .weight(1f)
                .align(Alignment.CenterVertically)
                .padding(vertical = 6.dp)
                .onFocusChanged { focused = it.isFocused; onFocusChange(it.isFocused) },
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) {
                        Text(hint, style = style, color = Color.White.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    field()
                }
            }
        )
        // يظهر والحقل فارغ، ويخلي مكانه للنصّ
        if (!active) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { focusManager.clearFocus(); onSticker() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.EmojiEmotions,
                    S.get(R.string.story_reply_sticker),
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .padding(start = 6.dp)
                .size(36.dp)
                .clip(CircleShape)
                .background(if (!active) Color.White.copy(alpha = 0.2f) else if (dark) Color.White else Color.Black)
                .clickable(enabled = hasText && !sending, onClick = onSend),
            contentAlignment = Alignment.Center
        ) {
            val tint = if (!active) Color.White.copy(alpha = 0.85f) else if (dark) Color.Black else Color.White
            if (sending) CircularProgressIndicator(Modifier.size(16.dp), color = tint, strokeWidth = 2.dp)
            else Icon(Icons.AutoMirrored.Filled.Send, S.get(R.string.story_reply_send), tint = tint, modifier = Modifier.size(17.dp))
        }
    }
}
