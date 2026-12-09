package com.chathala.hala.core.presence

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.chathala.hala.R
import com.chathala.hala.core.i18n.LocaleManager
import com.chathala.hala.core.i18n.S
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

/**
 * حالة الاتصال بثلاث درجات — المصدر الواحد لقائمة المحادثات وترويسة المحادثة
 * (مقابل `PresenceState.swift`):
 *  - متصل: التطبيق مفتوح أمامه الآن ← نقطة خضراء
 *  - بعيد: التطبيق في الخلفية، أو ظهر خلال الساعة الأخيرة ← نقطة كهرمانية
 *  - غير متصل: بلا نقطة، و«آخر ظهور …»
 * ومن يُخفي حضوره لا يرسله الخادم أصلاً ← [Hidden]: لا نقطة ولا نصّ.
 */
sealed interface PresenceState {
    data object Online : PresenceState
    data object Away : PresenceState
    data class Offline(val lastSeen: Long?) : PresenceState
    data object Hidden : PresenceState

    val dotColor: Color?
        get() = when (this) {
            Online -> Color(0xFF22C55E)
            Away -> Color(0xFFFFC208)
            is Offline, Hidden -> null
        }

    companion object {
        const val AWAY_WINDOW_MS = 3_600_000L
        private const val DAY_MS = 86_400_000L

        /** من الحالة الحيّة (الخادم/السوكت) وآخر ظهور. */
        fun resolve(live: String?, lastSeen: Long?, now: Long = System.currentTimeMillis()): PresenceState = when {
            live == "online" -> Online
            live == "away" -> Away
            lastSeen != null && now - lastSeen < AWAY_WINDOW_MS -> Away
            else -> Offline(lastSeen)
        }

        /** النصّ تحت الاسم في الترويسة — null = لا شيء يُعرض. */
        fun label(state: PresenceState, now: Long = System.currentTimeMillis()): String? = when (state) {
            Online -> S.get(R.string.status_online)
            Away -> S.get(R.string.status_away)
            Hidden -> null
            is Offline -> state.lastSeen?.let { lastSeenText(it, now) }
        }

        private fun lastSeenText(at: Long, now: Long): String? {
            val age = now - at
            if (age >= 30 * DAY_MS) return null
            if (age < DAY_MS) return S.get(R.string.last_seen_hours, (age / 3_600_000L).toInt().coerceAtLeast(1))
            val zone = ZoneId.systemDefault()
            val day = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
            if (day == LocalDate.now(zone).minusDays(1)) return S.get(R.string.last_seen_yesterday)
            return S.get(R.string.last_seen_date, SimpleDateFormat("d MMMM", LocaleManager.locale).format(Date(at)))
        }
    }
}

/** تاريخ الخادم (بأجزاء الثانية أو بدونها) ← ms، أو null لنصّ غير مقروء. */
fun parseServerTime(iso: String?): Long? =
    iso?.takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }

/** نقطة الحالة على الصورة — لا شيء لغير المتصل والمخفيّ. */
@Composable
fun PresenceDot(state: PresenceState, modifier: Modifier = Modifier, size: Dp = 14.dp) {
    val color = state.dotColor ?: return
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.background)
            .padding(2.dp)
            .clip(CircleShape)
            .background(color)
    )
}
