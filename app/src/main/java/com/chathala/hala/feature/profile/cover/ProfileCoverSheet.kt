package com.chathala.hala.feature.profile.cover

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.NotInterested
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chathala.hala.HalaApp
import com.chathala.hala.R
import com.chathala.hala.core.i18n.S
import com.chathala.hala.core.network.ErrorMessages
import com.chathala.hala.core.network.NetworkResult
import com.chathala.hala.core.util.ImageCompressor
import com.chathala.hala.core.util.showToast
import com.chathala.hala.ui.components.HalaAsyncImage
import kotlinx.coroutines.launch

private val PremiumOrange = Color(0xFFFF9500)

/** اختيار الغلاف: معاينة حيّة ← بصورتك/بلا غلاف ← الحركة ← الفئات والجاهزة. الجاهز مجاني والباقي لهلا+. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileCoverSheet(
    avatarUrl: String?,
    name: String?,
    isPremium: Boolean,
    onPaywall: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val repo = (context.applicationContext as HalaApp).profileExtras
    val mine by repo.cover.collectAsState()
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(mine?.takeIf { it.photo == null }?.preset) }
    var animated by remember { mutableStateOf(mine?.animated == true) }
    var category by remember { mutableStateOf(mine?.backdrop?.category ?: CoverCategory.CALM) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { repo.refreshCover() }

    fun run(closeOnSuccess: Boolean, action: suspend () -> NetworkResult<ProfileCover?>) {
        if (saving) return
        saving = true
        error = null
        scope.launch {
            val result = action()
            saving = false
            when (result) {
                is NetworkResult.Success -> if (closeOnSuccess) {
                    context.showToast(S.get(R.string.cover_saved))
                    onDismiss()
                }
                is NetworkResult.Error -> error = ErrorMessages.friendly(result)
            }
        }
    }

    fun upload(uri: Uri) = run(closeOnSuccess = true) {
        val jpeg = ImageCompressor.compress(context, uri)
        if (jpeg == null) NetworkResult.Error(message = S.get(R.string.cover_photo_unreadable)) else repo.uploadCover(jpeg)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(::upload) }
    val changed = selected != null &&
        (mine?.photo != null || selected != mine?.preset || (isPremium && animated) != (mine?.animated == true))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f)) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterStart)) { Text(S.get(R.string.action_close)) }
                Text(S.get(R.string.cover_title), fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.align(Alignment.Center))
                if (saving) CircularProgressIndicator(Modifier.align(Alignment.CenterEnd).padding(end = 18.dp).size(20.dp), strokeWidth = 2.dp)
                else TextButton(
                    enabled = changed,
                    onClick = { selected?.let { id -> run(closeOnSuccess = true) { repo.savePreset(id, animated && isPremium) } } },
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) { Text(S.get(R.string.action_save), fontWeight = FontWeight.Bold) }
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val preview = selected?.let { ProfileCover(preset = it, animated = animated && isPremium) } ?: mine?.takeIf { it.photo != null }
                Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(186.dp)) {
                    ProfileCoverView(preview, 150.dp, Modifier.clip(RoundedCornerShape(18.dp)))
                    HalaAsyncImage(
                        model = avatarUrl,
                        contentDescription = null,
                        fallbackName = name,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .size(72.dp)
                            .clip(CircleShape)
                            .border(3.dp, MaterialTheme.colorScheme.background, CircleShape)
                    )
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill(
                        icon = if (isPremium) Icons.Filled.Image else Icons.Filled.WorkspacePremium,
                        tint = if (isPremium) MaterialTheme.colorScheme.primary else PremiumOrange,
                        text = S.get(R.string.cover_your_photo),
                        enabled = !saving,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isPremium) picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) else onPaywall()
                    }
                    Pill(
                        icon = Icons.Filled.NotInterested,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        text = S.get(R.string.cover_none),
                        enabled = !saving && mine != null
                    ) { run(closeOnSuccess = false) { repo.removeCover().also { if (it is NetworkResult.Success) selected = null } } }
                }
                AnimatedRow(isPremium, animated, enabled = selected != null, onToggle = { animated = it }, onPaywall = onPaywall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CoverCategory.entries.forEach { cat ->
                        val on = cat == category
                        Row(
                            Modifier
                                .height(34.dp)
                                .clip(CircleShape)
                                .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                .clickable { category = cat }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val fg = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            Icon(cat.icon, null, tint = fg, modifier = Modifier.size(15.dp))
                            Text(S.get(cat.titleRes), color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                CoverBackdrops.of(category).chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { backdrop ->
                            val on = selected == backdrop.id
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(74.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selected = backdrop.id }
                                    .then(if (on) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)) else Modifier)
                            ) {
                                CoverBackdropView(backdrop, Modifier.fillMaxSize())
                                if (on) Icon(
                                    Icons.Filled.CheckCircle, null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp).background(Color.White, CircleShape)
                                )
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun Pill(icon: ImageVector, tint: Color, text: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .height(42.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.4f))
    }
}

@Composable
private fun AnimatedRow(isPremium: Boolean, animated: Boolean, enabled: Boolean, onToggle: (Boolean) -> Unit, onPaywall: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .then(if (isPremium) Modifier else Modifier.clickable(onClick = onPaywall))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Filled.AutoAwesome, null, tint = if (isPremium) MaterialTheme.colorScheme.primary else PremiumOrange)
        Column(Modifier.weight(1f)) {
            Text(S.get(R.string.cover_animated), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(S.get(R.string.cover_animated_desc), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (isPremium) Switch(checked = animated, onCheckedChange = onToggle, enabled = enabled)
        else Text(
            S.get(R.string.cover_premium_tag),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(CircleShape).background(PremiumOrange).padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
