package com.chathala.hala.feature.profile.cover

import android.provider.Settings
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlin.math.cos
import kotlin.math.sin

/** الغلاف بالأولوية: صورة الغلاف ← الجاهز ← [fallbackPhoto] (صورة المشترك) ← تدرّج هادئ. */
@Composable
fun ProfileCoverView(
    cover: ProfileCover?,
    height: Dp,
    modifier: Modifier = Modifier,
    fallbackPhoto: String? = null
) {
    Box(modifier.fillMaxWidth().height(height).clipToBounds()) {
        val backdrop = cover?.backdrop
        when {
            !cover?.photo.isNullOrBlank() -> CoverPhoto(cover?.photo)
            backdrop != null && cover.animated == true -> AnimatedCoverBackdrop(backdrop)
            backdrop != null -> CoverBackdropView(backdrop, Modifier.fillMaxSize())
            !fallbackPhoto.isNullOrBlank() -> CoverPhoto(fallbackPhoto)
            else -> CoverPlaceholder()
        }
        CoverFade()
    }
}

@Composable
private fun CoverPhoto(url: String?) {
    CoverPlaceholder()
    AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
}

@Composable
private fun CoverPlaceholder() {
    val p = MaterialTheme.colorScheme.primary
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val colors = if (dark) listOf(p.copy(alpha = 0.75f), p.copy(alpha = 0.3f)) else listOf(p.copy(alpha = 0.28f), p.copy(alpha = 0.1f))
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(colors)))
}

/** تلاشٍ خفيف نحو الخلفية كي لا يلتصق حدّ الغلاف بالمحتوى. */
@Composable
private fun BoxScope.CoverFade() {
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .fillMaxHeight(0.35f)
            .background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background.copy(alpha = 0.55f))))
    )
}

/** هلا+: الخلفية تنجرف ببطء ونقاط ضوء تومض. تتوقف مع إيقاف الحركة في النظام. */
@Composable
private fun AnimatedCoverBackdrop(backdrop: CoverBackdrop) {
    val context = LocalContext.current
    val still = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    var t by remember { mutableFloatStateOf(0f) }
    if (!still) LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { t = (it - start) / 1000f }
    }
    Box(Modifier.fillMaxSize().clipToBounds()) {
        CoverBackdropView(
            backdrop,
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = 1.12f
                scaleY = 1.12f
                translationX = sin(t / 7) * size.width * 0.04f
                translationY = cos(t / 9) * size.height * 0.04f
            }
        )
        val sparkles = remember { SeededRandom("sparkles").let { r -> List(22) { r.next() to r.next() } } }
        Canvas(Modifier.fillMaxSize()) {
            sparkles.forEachIndexed { i, (x, y0) ->
                val y = (y0 - t * (0.012f + 0.02f * x)).mod(1f)
                val twinkle = 0.35f + 0.65f * (0.5f + 0.5f * sin(t * (1.2f + y0 * 2) + i * 12.9898f))
                val r = (1.2f + 2.2f * y0).dp.toPx()
                val at = Offset(x * size.width, y * size.height)
                drawCircle(Color.White, r, at, alpha = twinkle * 0.8f)
                if (y0 > 0.63f) drawCircle(Color.White, r * 2.4f, at, alpha = twinkle * 0.2f)
            }
        }
    }
}

/** ملف الآخرين بلا غلاف وله صورتان فأكثر: السحب يمرّ على صوره، والضغط يكبّرها. */
@Composable
fun ProfileCoverGallery(urls: List<String>, height: Dp, modifier: Modifier = Modifier, onTap: (Int) -> Unit) {
    val pager = rememberPagerState { urls.size }
    Box(modifier.fillMaxWidth().height(height).clipToBounds()) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { i ->
            Box(Modifier.fillMaxSize().clickable { onTap(i) }) { CoverPhoto(urls[i]) }
        }
        CoverFade()
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 27.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.25f))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            urls.indices.forEach { i ->
                val current = i == pager.currentPage
                val width by animateDpAsState(if (current) 18.dp else 6.dp, label = "dot")
                Box(Modifier.size(width, 6.dp).clip(CircleShape).background(Color.White.copy(alpha = if (current) 1f else 0.45f)))
            }
        }
    }
}
