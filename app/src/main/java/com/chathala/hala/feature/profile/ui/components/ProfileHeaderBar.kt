package com.chathala.hala.feature.profile.ui.components

import com.chathala.hala.core.i18n.S
import com.chathala.hala.R
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Panorama
import androidx.compose.material.icons.filled.ContactPage
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * شريط أعلى صفحة الملف الشخصي فوق الغلاف. **ثلاثة أزرار فقط** (كانت خمسة فقُطع العنوان):
 * الإعدادات · التعديل · ••• (البقية).
 */
@Composable
fun ProfileHeaderBar(
    title: String,
    onSettings: () -> Unit,
    onShowQr: () -> Unit,
    onTheme: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    onPreview: () -> Unit,
    onMyInfo: () -> Unit,
    onCover: () -> Unit,
    onNewStory: () -> Unit,
    onManageStories: (() -> Unit)?
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box {
            ActionPill(
                actions = listOf(
                    Triple(Icons.Filled.Edit, R.string.profile_action_edit, onEdit),
                    Triple(Icons.Filled.MoreHoriz, R.string.profile_action_more) { menuOpen = true }
                )
            )
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                @Composable
                fun item(icon: ImageVector, textRes: Int, action: () -> Unit) = DropdownMenuItem(
                    text = { Text(S.get(textRes)) },
                    leadingIcon = { Icon(icon, null) },
                    onClick = { menuOpen = false; action() }
                )
                item(Icons.Filled.QrCode, R.string.profile_menu_qr, onShowQr)
                item(Icons.Filled.ContactPage, R.string.profile_my_info_title, onMyInfo)
                item(Icons.Filled.Visibility, R.string.profile_menu_preview, onPreview)
                item(Icons.Filled.Palette, R.string.profile_menu_theme, onTheme)
                item(Icons.Filled.Panorama, R.string.cover_title, onCover)
                item(Icons.Filled.AddCircleOutline, R.string.story_new, onNewStory)
                onManageStories?.let { item(Icons.Filled.AutoStories, R.string.profile_menu_manage_stories, it) }
            }
        }

        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1
        )

        ActionPill(actions = listOf(Triple(Icons.Filled.Settings, R.string.profile_action_settings, onSettings)))
    }
}

@Composable
private fun ActionPill(
    actions: List<Triple<ImageVector, Int, () -> Unit>>
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        actions.forEach { (icon, label, onClick) ->
            IconButton(
                onClick = onClick,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = S.get(label),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
