package com.chathala.hala.feature.profile.cover

import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import com.chathala.hala.R
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * الأغلفة الجاهزة (مقابل `TextStoryBackdrops` في iOS): تدرّج + نقش مرسومان بالكود، بلا صور.
 * ⚠️ المعرّفات عقد مع الخادم (`utils/profileCover.js` PRESETS) — المجهول يُرفض بـ COVER_INVALID.
 */
enum class CoverCategory(val titleRes: Int, val icon: ImageVector) {
    CALM(R.string.cover_cat_calm, Icons.Filled.Cloud),
    ROMANTIC(R.string.cover_cat_romantic, Icons.Filled.Favorite),
    SPORTS(R.string.cover_cat_sports, Icons.Filled.SportsSoccer),
    OCCASIONS(R.string.cover_cat_occasions, Icons.Filled.Celebration),
    NATURE(R.string.cover_cat_nature, Icons.Filled.Eco),
    CLASSIC(R.string.cover_cat_classic, Icons.Filled.Contrast)
}

sealed interface CoverPattern {
    /** رموز مبعثرة — الأحجام نسبةً لعرض الغلاف. [icons] فيها null = بالون مرسوم (لا أيقونة له في Material). */
    data class Symbols(
        val icons: List<ImageVector?>,
        val color: Color,
        val opacity: Float,
        val count: Int,
        val minSize: Float,
        val maxSize: Float
    ) : CoverPattern

    data object Pitch : CoverPattern
    data object Court : CoverPattern
    data object Confetti : CoverPattern
    data object Stars : CoverPattern
    data object Waves : CoverPattern
}

data class CoverBackdrop(
    val id: String,
    val category: CoverCategory,
    val top: Color,
    val bottom: Color,
    val pattern: CoverPattern? = null
)

object CoverBackdrops {
    private fun c(rgb: Long) = Color(0xFF000000 or rgb)

    private fun of(id: String, cat: CoverCategory, top: Long, bottom: Long, pattern: CoverPattern? = null) =
        CoverBackdrop(id, cat, c(top), c(bottom), pattern)

    private fun symbols(vararg icons: ImageVector?, color: Long, opacity: Float, count: Int, min: Float, max: Float) =
        CoverPattern.Symbols(icons.toList(), c(color), opacity, count, min, max)

    val all: List<CoverBackdrop> = listOf(
        of("night", CoverCategory.CALM, 0x2B3A55, 0x1B2335),
        of("lavender", CoverCategory.CALM, 0xA9A3D9, 0x7C76B8),
        of("sage", CoverCategory.CALM, 0xA7B99E, 0x6F8A68),
        of("dustyRose", CoverCategory.CALM, 0xD9A7B0, 0xB47E8A),
        of("sand", CoverCategory.CALM, 0xF2E6D8, 0xE3CFB8),
        of("cream", CoverCategory.CALM, 0xFFF9F0, 0xF3E7D6),
        of("mist", CoverCategory.CALM, 0xD5DEE3, 0xA9B8C1),
        of("sea", CoverCategory.CALM, 0x5D8A9C, 0x2F5464),
        of("peach", CoverCategory.CALM, 0xF4C2A8, 0xDE9C7E),
        of("charcoal", CoverCategory.CALM, 0x34363B, 0x1F2024),

        of("hearts", CoverCategory.ROMANTIC, 0xFF8FB1, 0xD9507F,
            symbols(Icons.Filled.Favorite, color = 0xFFFFFF, opacity = 0.2f, count = 26, min = 0.05f, max = 0.13f)),
        of("roses", CoverCategory.ROMANTIC, 0x8E1B3A, 0x4A0D1F,
            symbols(Icons.Filled.LocalFlorist, Icons.Filled.Favorite, color = 0xFFB3C6, opacity = 0.22f, count = 22, min = 0.05f, max = 0.11f)),
        of("loveNight", CoverCategory.ROMANTIC, 0x2A1B4A, 0x5B2A6E,
            symbols(Icons.Filled.AutoAwesome, Icons.Filled.Favorite, color = 0xFFD1E8, opacity = 0.3f, count = 34, min = 0.02f, max = 0.06f)),
        of("loveLetter", CoverCategory.ROMANTIC, 0xFFF1F3, 0xF7D6DD,
            symbols(Icons.Filled.FavoriteBorder, color = 0xD98FA0, opacity = 0.35f, count = 20, min = 0.04f, max = 0.09f)),
        of("blush", CoverCategory.ROMANTIC, 0xF6D5E0, 0xE4A9BE,
            symbols(Icons.Filled.Favorite, Icons.Filled.AutoAwesome, color = 0xFFFFFF, opacity = 0.45f, count = 24, min = 0.03f, max = 0.08f)),

        of("pitch", CoverCategory.SPORTS, 0x2E7D32, 0x1B5E20, CoverPattern.Pitch),
        of("footballs", CoverCategory.SPORTS, 0x0D1B2A, 0x1B263B,
            symbols(Icons.Filled.SportsSoccer, color = 0xFFFFFF, opacity = 0.16f, count = 18, min = 0.06f, max = 0.12f)),
        of("court", CoverCategory.SPORTS, 0xD98A3D, 0xB5652A, CoverPattern.Court),
        of("trophy", CoverCategory.SPORTS, 0x3A2F0B, 0x1A1405,
            symbols(Icons.Filled.EmojiEvents, Icons.Filled.Star, color = 0xF5C542, opacity = 0.28f, count = 20, min = 0.04f, max = 0.1f)),
        of("running", CoverCategory.SPORTS, 0x0F766E, 0x134E4A,
            symbols(Icons.AutoMirrored.Filled.DirectionsRun, Icons.Filled.Bolt, color = 0xFFFFFF, opacity = 0.16f, count = 16, min = 0.06f, max = 0.12f)),

        of("party", CoverCategory.OCCASIONS, 0x2B1055, 0x7597DE, CoverPattern.Confetti),
        of("balloons", CoverCategory.OCCASIONS, 0xFFE5EC, 0xFFC2D1,
            symbols(null, color = 0xE5739A, opacity = 0.35f, count = 14, min = 0.07f, max = 0.14f)),
        of("gifts", CoverCategory.OCCASIONS, 0x7B2CBF, 0x3C096C,
            symbols(Icons.Filled.CardGiftcard, Icons.Filled.AutoAwesome, color = 0xFFD6FF, opacity = 0.24f, count = 20, min = 0.05f, max = 0.1f)),
        of("eid", CoverCategory.OCCASIONS, 0x0B1D3A, 0x1F3A68,
            symbols(Icons.Filled.Bedtime, Icons.Filled.Star, Icons.Filled.AutoAwesome, color = 0xF7D488, opacity = 0.32f, count = 26, min = 0.03f, max = 0.09f)),
        of("birthday", CoverCategory.OCCASIONS, 0xFFB703, 0xFB8500,
            symbols(Icons.Filled.Cake, Icons.Filled.Celebration, color = 0xFFFFFF, opacity = 0.24f, count = 16, min = 0.06f, max = 0.12f)),

        of("starryNight", CoverCategory.NATURE, 0x0B132B, 0x1C2541, CoverPattern.Stars),
        of("ocean", CoverCategory.NATURE, 0x48CAE4, 0x0077B6, CoverPattern.Waves),
        of("leaves", CoverCategory.NATURE, 0x52796F, 0x354F52,
            symbols(Icons.Filled.Eco, color = 0xCAD2C5, opacity = 0.22f, count = 24, min = 0.05f, max = 0.11f)),
        of("coffee", CoverCategory.NATURE, 0x6F4E37, 0x3E2723,
            symbols(Icons.Filled.Coffee, Icons.Filled.Favorite, color = 0xE6CCB2, opacity = 0.2f, count = 18, min = 0.05f, max = 0.1f)),
        of("blossom", CoverCategory.NATURE, 0xFFF0F5, 0xFADADD,
            symbols(Icons.Filled.LocalFlorist, Icons.Filled.Eco, color = 0xC77D9A, opacity = 0.3f, count = 20, min = 0.05f, max = 0.1f)),

        of("classic0", CoverCategory.CLASSIC, 0x833AB4, 0xE1306C),
        of("classic1", CoverCategory.CLASSIC, 0xF58529, 0xDD2A7B),
        of("classic2", CoverCategory.CLASSIC, 0x0F2027, 0x2C5364),
        of("classic3", CoverCategory.CLASSIC, 0x11998E, 0x38EF7D),
        of("classic4", CoverCategory.CLASSIC, 0xFC466B, 0x3F5EFB),
        of("classic5", CoverCategory.CLASSIC, 0x000000, 0x434343),
        of("classic6", CoverCategory.CLASSIC, 0xF7971E, 0xFFD200),
        of("classic7", CoverCategory.CLASSIC, 0x8E2DE2, 0x4A00E0)
    )

    private val byId = all.associateBy { it.id }

    fun byId(id: String?): CoverBackdrop? = id?.let { byId[it] }

    fun of(category: CoverCategory): List<CoverBackdrop> = all.filter { it.category == category }
}

/** مولّد ثابت البذرة — النقش نفسه في كل رسم وعلى كل جهاز (نفس خوارزمية iOS). */
internal class SeededRandom(seed: String) {
    private var state: ULong = seed.toByteArray().fold(1469598103934665603uL) { h, b ->
        (h xor b.toUByte().toULong()) * 1099511628211uL
    }.let { if (it == 0uL) 1uL else it }

    fun next(): Float {
        state = state * 6364136223846793005uL + 1442695040888963407uL
        return ((state shr 11).toDouble() / (1L shl 53).toDouble()).toFloat()
    }

    fun range(a: Float, b: Float): Float = a + (b - a) * next()
}

@Composable
fun CoverBackdropView(backdrop: CoverBackdrop, modifier: Modifier = Modifier) {
    val pattern = backdrop.pattern
    val painters: List<VectorPainter?> = when (pattern) {
        is CoverPattern.Symbols -> pattern.icons.map { icon -> icon?.let { rememberVectorPainter(it) } }
        CoverPattern.Stars -> listOf(rememberVectorPainter(Icons.Filled.AutoAwesome), rememberVectorPainter(Icons.Filled.Bedtime))
        CoverPattern.Waves -> listOf(rememberVectorPainter(Icons.Filled.WbSunny))
        else -> emptyList()
    }
    Canvas(modifier.clipToBounds()) {
        drawRect(Brush.linearGradient(listOf(backdrop.top, backdrop.bottom), Offset.Zero, Offset(size.width, size.height)))
        val rng = SeededRandom(backdrop.id)
        when (pattern) {
            null -> Unit
            is CoverPattern.Symbols -> symbols(pattern, painters, rng)
            CoverPattern.Pitch -> pitch()
            CoverPattern.Court -> court()
            CoverPattern.Confetti -> confetti(rng)
            CoverPattern.Stars -> stars(painters, rng)
            CoverPattern.Waves -> waves(painters.first(), rng)
        }
    }
}

private const val ICON_RASTER = 128f

private fun DrawScope.icon(painter: VectorPainter?, center: Offset, side: Float, color: Color, alpha: Float, angle: Float = 0f) {
    if (painter == null) return balloon(center, side, color.copy(alpha = alpha), angle)
    rotate(angle, center) {
        translate(center.x - side / 2, center.y - side / 2) {
            // الرسّام يخبّئ صورة واحدة بآخر مقاس ويعيد الرسم فوقها: مقاسات مختلفة في الإطار نفسه
            // تتراكب، فيُرسم بمقاس ثابت ويُكبَّر بالتحويل.
            scale(side / ICON_RASTER, side / ICON_RASTER, Offset.Zero) {
                with(painter) { draw(Size(ICON_RASTER, ICON_RASTER), alpha = alpha, colorFilter = ColorFilter.tint(color)) }
            }
        }
    }
}

private fun DrawScope.balloon(center: Offset, side: Float, color: Color, angle: Float) = rotate(angle, center) {
    val w = side * 0.62f
    val h = side * 0.74f
    val top = center.y - side / 2
    drawOval(color, Offset(center.x - w / 2, top), Size(w, h))
    val knot = Path().apply {
        moveTo(center.x, top + h * 0.97f)
        lineTo(center.x - side * 0.06f, top + h + side * 0.06f)
        lineTo(center.x + side * 0.06f, top + h + side * 0.06f)
        close()
    }
    drawPath(knot, color)
    drawLine(color, Offset(center.x, top + h + side * 0.06f), Offset(center.x + side * 0.04f, center.y + side / 2), side * 0.025f)
}

/** شبكة مرتجّة: توزيع متقارب بلا تكدّس. */
private fun DrawScope.symbols(p: CoverPattern.Symbols, painters: List<VectorPainter?>, rng: SeededRandom) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val columns = max(2, sqrt(p.count * w / h).roundToInt())
    val rows = max(2, ceil(p.count / columns.toFloat()).toInt())
    var placed = 0
    for (row in 0 until rows) for (column in 0 until columns) {
        if (placed >= p.count) return
        val side = rng.range(p.minSize, p.maxSize) * w
        val cx = (column + rng.range(0.15f, 0.85f)) / columns * w
        val cy = (row + rng.range(0.15f, 0.85f)) / rows * h
        icon(painters[placed % painters.size], Offset(cx, cy), side, p.color, p.opacity, rng.range(-28f, 28f))
        placed++
    }
}

private fun DrawScope.box(color: Color, left: Float, top: Float, width: Float, height: Float, line: Float) =
    drawRect(color, Offset(left, top), Size(width, height), style = Stroke(line))

private fun DrawScope.pitch() {
    val w = size.width
    val h = size.height
    for (i in 0 until 8 step 2) drawRect(Color.Black.copy(alpha = 0.07f), Offset(0f, h * i / 8), Size(w, h / 8))
    val line = Color.White.copy(alpha = 0.32f)
    val lw = w * 0.008f
    val left = w * 0.07f
    val top = h * 0.05f
    val fw = w * 0.86f
    val fh = h * 0.9f
    box(line, left, top, fw, fh, lw)
    drawLine(line, Offset(left, h / 2), Offset(left + fw, h / 2), lw)
    drawCircle(line, w * 0.17f, Offset(w / 2, h / 2), style = Stroke(lw))
    drawCircle(line, lw * 1.5f, Offset(w / 2, h / 2))
    val boxW = fw * 0.56f
    val boxH = h * 0.12f
    box(line, w / 2 - boxW / 2, top, boxW, boxH, lw)
    box(line, w / 2 - boxW / 2, top + fh - boxH, boxW, boxH, lw)
    val goalW = fw * 0.26f
    val goalH = h * 0.045f
    box(line, w / 2 - goalW / 2, top, goalW, goalH, lw)
    box(line, w / 2 - goalW / 2, top + fh - goalH, goalW, goalH, lw)
}

private fun DrawScope.court() {
    val w = size.width
    val h = size.height
    val planks = 14
    for (i in 0 until planks) {
        val x = w * i / planks
        drawRect(Color.Black.copy(alpha = 0.08f), Offset(x, 0f), Size(w * 0.004f, h))
        if (i % 2 == 1) drawRect(Color.White.copy(alpha = 0.03f), Offset(x, 0f), Size(w / planks, h))
    }
    val line = Color.White.copy(alpha = 0.4f)
    val lw = w * 0.009f
    drawLine(line, Offset(0f, h / 2), Offset(w, h / 2), lw)
    drawCircle(line, w * 0.16f, Offset(w / 2, h / 2), style = Stroke(lw))
    val keyW = w * 0.36f
    val keyH = h * 0.2f
    val shade = Color.Black.copy(alpha = 0.1f)
    drawRect(shade, Offset(w / 2 - keyW / 2, 0f), Size(keyW, keyH))
    drawRect(shade, Offset(w / 2 - keyW / 2, h - keyH), Size(keyW, keyH))
    box(line, w / 2 - keyW / 2, -lw, keyW, keyH + lw, lw)
    box(line, w / 2 - keyW / 2, h - keyH, keyW, keyH + lw, lw)
    drawCircle(line, w * 0.42f, Offset(w / 2, 0f), style = Stroke(lw))
    drawCircle(line, w * 0.42f, Offset(w / 2, h), style = Stroke(lw))
}

private val ConfettiColors = listOf(0xFFFFD166, 0xFFEF476F, 0xFF06D6A0, 0xFF4CC9F0, 0xFFF8F9FA, 0xFFC77DFF).map { Color(it) }

private fun DrawScope.confetti(rng: SeededRandom) {
    val w = size.width
    val h = size.height
    repeat(90) { i ->
        val side = w * rng.range(0.012f, 0.028f)
        val center = Offset(w * rng.next(), h * rng.next())
        val angle = rng.range(0f, 180f)
        val color = ConfettiColors[i % ConfettiColors.size].copy(alpha = rng.range(0.55f, 0.9f))
        val piece = Size(side, side * if (i % 3 == 0) 1f else 0.5f)
        val at = Offset(center.x - side / 2, center.y - side * 0.35f)
        rotate(angle, center) {
            if (i % 4 == 0) drawOval(color, at, piece) else drawRoundRect(color, at, piece, CornerRadius(side * 0.15f))
        }
    }
}

private fun DrawScope.stars(painters: List<VectorPainter?>, rng: SeededRandom) {
    val w = size.width
    val h = size.height
    repeat(140) {
        val d = w * rng.range(0.003f, 0.009f)
        val at = Offset(w * rng.next(), h * rng.next())
        drawCircle(Color.White, d / 2, at, alpha = rng.range(0.25f, 0.85f))
    }
    repeat(7) {
        val side = w * rng.range(0.025f, 0.05f)
        val alpha = rng.range(0.5f, 0.85f)
        icon(painters[0], Offset(w * rng.next(), h * rng.range(0f, 0.7f)), side, Color.White, alpha)
    }
    val moon = w * 0.16f
    icon(painters[1], Offset(w * 0.72f + moon / 2, h * 0.07f + moon / 2), moon, Color(0xFFF7E7B4), 0.85f)
}

private fun DrawScope.waves(sun: VectorPainter?, rng: SeededRandom) {
    val w = size.width
    val h = size.height
    repeat(6) { i ->
        val baseY = h * (0.52f + i * 0.085f)
        val length = w * rng.range(0.55f, 0.8f)
        val phase = rng.range(0f, (2 * PI).toFloat())
        val path = Path().apply {
            moveTo(0f, h)
            for (step in 0..60) {
                val x = w * step / 60
                lineTo(x, baseY + sin(x / length * 2 * PI.toFloat() + phase) * h * 0.018f)
            }
            lineTo(w, h)
            close()
        }
        drawPath(path, Color.White.copy(alpha = 0.07f + i * 0.015f))
    }
    val side = w * 0.2f
    icon(sun, Offset(w * 0.14f + side / 2, h * 0.1f + side / 2), side, Color.White, 0.35f)
}
