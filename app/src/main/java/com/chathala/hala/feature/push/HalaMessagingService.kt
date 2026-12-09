package com.chathala.hala.feature.push

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.transform.CircleCropTransformation
import com.chathala.hala.HalaApp
import com.chathala.hala.MainActivity
import com.chathala.hala.R
import com.chathala.hala.core.network.NetworkResult
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * يتعامل مع FCM:
 *  - onNewToken → يُسجّله مع الباك إند إذا كان المستخدم مسجل دخول
 *  - onMessageReceived → يعرض إشعار في الـ tray (مع deep link data)
 *
 * ملاحظة: عند وصول رسالة `notification` من السيرفر والتطبيق في الـ foreground،
 * Firebase يمرّرها لـ onMessageReceived. عند الـ background، Firebase يُنشئ
 * الإشعار تلقائياً (إذا كان payload يحتوي `notification`). لذا نعرض إشعاراً
 * يدوياً هنا فقط للـ data-only messages + للتأكد من التحكم الكامل بالـ channels.
 */
class HalaMessagingService : FirebaseMessagingService() {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // لا نطبع قيمة التوكن: من يملكها يستطيع إرسال إشعارات لهذا الجهاز.
        Log.d(TAG, "FCM onNewToken (len=${token.length})")
        val app = applicationContext as? HalaApp ?: return
        scope.launch {
            // نُسجّل فقط لو المستخدم مسجّل دخول (لدينا access token)
            val accessToken = app.tokenStorage.token.first()
            if (accessToken.isNullOrBlank()) {
                Log.d(TAG, "onNewToken: no active session — skip register")
                return@launch
            }
            when (val r = app.deviceTokenRepository.register(token)) {
                is NetworkResult.Success -> Log.d(TAG, "FCM token registered")
                is NetworkResult.Error -> Log.w(TAG, "Register failed: ${r.message}")
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        val data = message.data
        val notif = message.notification

        val title = notif?.title ?: data["title"] ?: getString(R.string.app_name)
        val body = notif?.body ?: data["body"] ?: ""
        val type = data["type"]

        // badge: تحديث عدّاد غير المقروء بشكل خفيف — بدون ربط بـ VM
        (applicationContext as? HalaApp)?.let { app ->
            scope.launch {
                runCatching { app.notificationsRepository.refreshUnreadCount() }
            }
        }

        // التطبيق مفتوح أمام المستخدم: الشريط الداخلي (المدفوع بالسوكِت) هو الذي
        // سيُظهر الرسالة — وإشعار شريط الحالة معها يعني إشعارين للرسالة الواحدة،
        // أحدهما في مكان لا ينظر إليه أحد وهو يستعمل التطبيق. نكتمه للرسائل فقط،
        // فبقية الأنواع (إعجاب، تنبيه، إعلان رسمي) لا شريط داخلياً لها.
        val isMessage = type == "message" || type == "new_message" ||
            type == PushIntentCoordinator.SUPPORT_TYPE
        if (isMessage && InAppAlerts.appInForeground) {
            Log.d(TAG, "رسالة والتطبيق في المقدّمة — يكفي الشريط الداخلي")
            return
        }

        showSystemNotification(
            context = applicationContext,
            title = title,
            body = body,
            type = type,
            extras = data
        )
    }

    companion object {
        private const val TAG = "HalaMessagingService"

        /** يُعرض إشعار نظام (tray) مع deep link عبر MainActivity. */
        fun showSystemNotification(
            context: Context,
            title: String,
            body: String,
            type: String?,
            extras: Map<String, String>
        ) {
            val channelId = HalaNotificationChannels.channelForType(type)
            val notifId = Random.nextInt()

            val tapIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_FROM_PUSH, true)
                if (type != null) putExtra(EXTRA_TYPE, type)
                // تمرير data كـ extras (mn السيرفر) للـ deep link
                extras.forEach { (k, v) -> putExtra("data_$k", v) }
            }

            val pending = PendingIntent.getActivity(
                context,
                Random.nextInt(),
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Large Icon:
            //  - إشعار من مستخدم (فيه senderImage) → صورة المُرسِل دائرية (احترافي مثل تطبيقات المراسلة)
            //  - غير ذلك → **أيقونة التطبيق الرسمية** (`mipmap/ic_launcher`)
            //
            // مصدرها أيقونة المشغّل نفسها لا نسخة منفصلة: هي ما يراه المستخدم على
            // شاشته، فيربط الإشعار بالتطبيق فوراً — وتبقى متطابقة تلقائياً مع أي
            // تغيير للهوية مستقبلاً بدل أن تتخلّف نسخة ثانية عنها.
            // `AdaptiveIconDrawable` تُرسَم كاملة (خلفية + مقدّمة) عبر toBitmap.
            //
            // الأيقونة الصغيرة تبقى أحادية اللون بإلزام النظام (يطمس أي لون فيها).
            // بطاقة الملف (إعجاب/زيارة/تطابق): الإعجاب لغير المشترك مقفل → لا صورة واضحة ولا اسم
            val card = ProfileCard.from(type, extras)
            val senderImage = extras["senderImage"]?.takeIf { it.isNotBlank() && card?.locked != true }
            val largeIcon = (senderImage?.let { loadCircularBitmap(context, it, 128) })
                ?: runCatching {
                    ContextCompat.getDrawable(context, R.mipmap.ic_launcher)?.toBitmap(128, 128)
                }.getOrNull()

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_hala)
                .setColor(context.getColor(R.color.notification_accent))
                .apply { largeIcon?.let { setLargeIcon(it) } }
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(
                    // بطاقة الملف → صورة كبيرة (مموّهة إن كانت مقفلة) والاسم والعمر والدولة
                    card?.let { buildCardStyle(context, it, body) }
                        // صورة مرفقة (إشعار من اللوحة) → صورة كبيرة؛ وإلا النص كاملاً
                        ?: extras["image"]?.takeIf { it.isNotBlank() }
                        ?.let { loadBitmap(context, it) }
                        ?.let { picture ->
                            NotificationCompat.BigPictureStyle()
                                .bigPicture(picture)
                                .setSummaryText(body)
                        }
                        ?: NotificationCompat.BigTextStyle().bigText(body)
                )
                .setAutoCancel(true)
                .setContentIntent(pending)
                .setPriority(
                    if (channelId == HalaNotificationChannels.MESSAGES ||
                        channelId == HalaNotificationChannels.SYSTEM
                    )
                        NotificationCompat.PRIORITY_HIGH
                    else
                        NotificationCompat.PRIORITY_DEFAULT
                )

            NotificationActions.attach(context, builder, type, extras, notifId)

            val manager = context.getSystemService<NotificationManager>() ?: return
            manager.notify(notifId, builder.build())
        }

        /** BigPictureStyle لبطاقة الملف: الصورة (مموّهة إن كانت مقفلة) + سطر التفاصيل. */
        private fun buildCardStyle(context: Context, card: ProfileCard, body: String): NotificationCompat.Style? {
            val lockedText = com.chathala.hala.core.i18n.S.get(R.string.notif_card_locked)
            val bitmap = card.image?.let { loadBitmap(context, it) }?.let { if (card.locked) blur(it) else it }
            if (bitmap == null) {
                return if (card.locked) NotificationCompat.BigTextStyle().bigText("$body\n$lockedText") else null
            }
            val summary = if (card.locked) lockedText else card.details().ifBlank { body }
            return NotificationCompat.BigPictureStyle()
                .bigPicture(bitmap)
                .bigLargeIcon(null as android.graphics.Bitmap?)
                .setBigContentTitle(if (card.locked) com.chathala.hala.core.i18n.S.get(R.string.notif_new_admirer) else card.titleLine())
                .setSummaryText(summary)
        }

        /** تمويه رخيص بلا مكتبة: تصغير شديد ثم تكبير بالتنعيم — يُخفي الملامح تماماً. */
        private fun blur(src: android.graphics.Bitmap): android.graphics.Bitmap {
            val w = (src.width / 28).coerceAtLeast(4)
            val h = (src.height / 28).coerceAtLeast(4)
            var small = android.graphics.Bitmap.createScaledBitmap(src, w, h, true)
            small = android.graphics.Bitmap.createScaledBitmap(small, (w * 3).coerceAtLeast(8), (h * 3).coerceAtLeast(8), true)
            return android.graphics.Bitmap.createScaledBitmap(small, src.width.coerceAtMost(720), (src.height * (src.width.coerceAtMost(720).toFloat() / src.width)).toInt().coerceAtLeast(1), true)
        }

        /**
         * يحمّل صورة المُرسِل ويقصّها دائرية لأيقونة الإشعار الكبيرة.
         *
         * عبر Coil لا عبر HttpURLConnection + BitmapFactory يدوياً: التنزيل اليدوي
         * كان يفكّ ترميز الصورة بحجمها الأصلي كاملاً في الذاكرة قبل تصغيرها (صورة
         * ملف شخصي 2000×2000 ≈ 16MB لأيقونة 128px)، بلا تخزين مؤقت ولا إعادة
         * استخدام للاتصال. Coil يقلّص أثناء فكّ الترميز ويتشارك ذاكرة التخزين
         * المؤقت مع بقية التطبيق. متزامن عمداً — يُستدعى من خيط FCM الخلفي.
         */
        private fun loadCircularBitmap(context: Context, url: String, sizePx: Int): android.graphics.Bitmap? =
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .size(sizePx)
                    .transformations(CircleCropTransformation())
                    .allowHardware(false)   // الإشعار يحتاج bitmap في ذاكرة البرنامج
                    .build()
                val result = kotlinx.coroutines.runBlocking { context.imageLoader.execute(request) }
                result.drawable?.toBitmap(sizePx, sizePx)
            }.getOrNull()

        /** صورة الإشعار الكبيرة — بعرض مناسب لشريط الإشعارات، متزامن من خيط FCM. */
        private fun loadBitmap(context: Context, url: String): android.graphics.Bitmap? =
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .size(1024)
                    .allowHardware(false)
                    .build()
                val result = kotlinx.coroutines.runBlocking { context.imageLoader.execute(request) }
                result.drawable?.toBitmap()
            }.getOrNull()

        const val EXTRA_FROM_PUSH = "hala_from_push"
        const val EXTRA_TYPE = "hala_notif_type"
    }
}
