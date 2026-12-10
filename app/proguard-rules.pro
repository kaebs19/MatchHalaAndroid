# قواعد R8 لنسخة الإصدار.
# أغلب المكتبات (OkHttp/Retrofit/Coil/Firebase/Billing/Facebook) تشحن قواعدها
# الخاصة تلقائياً، فما هنا هو ما لا تستطيع المكتبات معرفته عن كودنا نحن.

# ── أثر التتبّع ─────────────────────────────────────────────
# نُبقي أرقام الأسطر ونُخفي أسماء الملفات: تقارير الأعطال في Play Console
# تبقى قابلة للقراءة دون كشف بنية المصدر.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ── Moshi وRetrofit ─────────────────────────────────────────
# لا قواعد هنا عمداً: المحوّلات تُولَّد بـ KSP وتشحن قاعدة لكل نموذج، وRetrofit
# يشحن قواعده. لا تُعِد `-keep ...data.** { *; }` ولا kotlin.reflect — كانت تُبقي
# آلاف الأصناف وتوصي Play بإزالتها. النموذج الناقص يكشفه JsonAdaptersTest.

# ── Socket.IO / Engine.IO ───────────────────────────────────
# لا انعكاس في المكتبة على أندرويد — لا حاجة لحفظها (جُرّب الاتصال في نسخة release).
-dontwarn io.socket.**
-dontwarn okio.**

# ── تحذيرات مكتبات لا نستخدمها فعلياً ──────────────────────
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
