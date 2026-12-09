package com.chathala.hala.core.storage

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.appPrefs by preferencesDataStore(name = "hala_app_prefs")

/** وضع المظهر المُفضّل للمستخدم. */
enum class AppTheme {
    SYSTEM, LIGHT, DARK;

    companion object {
        fun fromString(s: String?): AppTheme =
            entries.firstOrNull { it.name == s } ?: SYSTEM
    }
}

/** لغة الواجهة المُفضّلة للمستخدم. */
enum class AppLanguage(val tag: String) {
    ARABIC("ar"), ENGLISH("en");

    companion object {
        /**
         * اللغة المحفوظة، أو لغة الجهاز عند أول تشغيل.
         *
         * `null` يعني «لم يختر المستخدم بعد» لا «العربية»: نتبع الجهاز في هذه الحالة
         * فيجد المستخدم الإنجليزي واجهته بلغته فوراً. أي اختيار صريح يُحفظ ويَسبق
         * الجهاز بعدها، فلا يُنقض قراره لو غيّر لغة نظامه لاحقاً.
         */
        fun fromString(s: String?): AppLanguage =
            entries.firstOrNull { it.name == s } ?: fromDevice()

        /** العربية هي الافتراضي لكل لغة عدا الإنجليزية — جمهور التطبيق عربي. */
        private fun fromDevice(): AppLanguage =
            if (Locale.getDefault().language == "en") ENGLISH else ARABIC
    }
}

/** خلفية شاشة المحادثة — نقش مرسوم برمجياً يتلوّن بلون الثيم. */
enum class ChatWallpaper {
    HEARTS, NONE, STARS, BUBBLES, DOTS, WAVES;

    companion object {
        /** القلوب هي الافتراضي — هويّة التطبيق. */
        fun fromString(s: String?): ChatWallpaper =
            entries.firstOrNull { it.name == s } ?: HEARTS
    }
}

/** تخزين تفضيلات التطبيق (ليست خاصة بالمستخدم — تبقى بعد Logout). */
class AppPreferences(private val context: Context) {

    private val themeKey = stringPreferencesKey("theme")
    private val languageKey = stringPreferencesKey("language")
    private val recentSearchesKey = stringPreferencesKey("recent_searches")
    private val sensitiveContentKey = booleanPreferencesKey("sensitive_content_enabled")

    val theme: Flow<AppTheme> = context.appPrefs.data.map {
        AppTheme.fromString(it[themeKey])
    }

    suspend fun setTheme(theme: AppTheme) {
        context.appPrefs.edit { it[themeKey] = theme.name }
    }

    // ── خلفية المحادثة ──

    private val chatWallpaperKey = stringPreferencesKey("chat_wallpaper")

    val chatWallpaper: Flow<ChatWallpaper> = context.appPrefs.data.map {
        ChatWallpaper.fromString(it[chatWallpaperKey])
    }

    suspend fun setChatWallpaper(wallpaper: ChatWallpaper) {
        context.appPrefs.edit { it[chatWallpaperKey] = wallpaper.name }
    }

    // ── لغة الواجهة ──

    val language: Flow<AppLanguage> = context.appPrefs.data.map {
        AppLanguage.fromString(it[languageKey])
    }

    /** قراءة متزامنة عند الإقلاع — لتفادي وميض اللغة الخاطئة قبل وصول أول قيمة من الـ Flow. */
    fun languageBlocking(): AppLanguage = kotlinx.coroutines.runBlocking {
        AppLanguage.fromString(context.appPrefs.data.first()[languageKey])
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.appPrefs.edit { it[languageKey] = language.name }
    }

    // ── عمليات بحث سابقة (آخر 8، الأحدث أولاً) ──

    val recentSearches: Flow<List<String>> = context.appPrefs.data.map {
        it[recentSearchesKey]?.split('\n')?.filter { s -> s.isNotBlank() } ?: emptyList()
    }

    suspend fun addRecentSearch(term: String) {
        val t = term.trim()
        if (t.length < 2) return
        context.appPrefs.edit { prefs ->
            val current = prefs[recentSearchesKey]?.split('\n')?.filter { it.isNotBlank() } ?: emptyList()
            val updated = (listOf(t) + current.filterNot { it.equals(t, ignoreCase = true) }).take(8)
            prefs[recentSearchesKey] = updated.joinToString("\n")
        }
    }

    suspend fun removeRecentSearch(term: String) {
        context.appPrefs.edit { prefs ->
            val current = prefs[recentSearchesKey]?.split('\n')?.filter { it.isNotBlank() } ?: emptyList()
            prefs[recentSearchesKey] = current.filterNot { it.equals(term, ignoreCase = true) }.joinToString("\n")
        }
    }

    suspend fun clearRecentSearches() {
        context.appPrefs.edit { it.remove(recentSearchesKey) }
    }

    // ── تفضيلات المحتوى الحساس ──

    val sensitiveContentEnabled: Flow<Boolean> = context.appPrefs.data.map {
        it[sensitiveContentKey] ?: false
    }

    suspend fun setSensitiveContentEnabled(enabled: Boolean) {
        context.appPrefs.edit { it[sensitiveContentKey] = enabled }
    }

    // ── طريقة عرض نتائج البحث ──

    private val searchGridKey = booleanPreferencesKey("search_grid_layout")

    /** true = شبكة (الافتراضي)، false = قائمة. يُحفظ فلا يُعاد ضبطه كل تشغيل. */
    val searchGridLayout: Flow<Boolean> = context.appPrefs.data.map {
        it[searchGridKey] ?: true
    }

    suspend fun setSearchGridLayout(grid: Boolean) {
        context.appPrefs.edit { it[searchGridKey] = grid }
    }

    // ── ترتيب الطلبات الواردة ──

    private val requestsBestMatchKey = booleanPreferencesKey("requests_sort_best_match")

    /** false = الأحدث (الافتراضي)، true = الأنسب. يُحفظ — مثل iOS `requests_sort_mode`. */
    val requestsSortBestMatch: Flow<Boolean> = context.appPrefs.data.map {
        it[requestsBestMatchKey] ?: false
    }

    suspend fun setRequestsSortBestMatch(bestMatch: Boolean) {
        context.appPrefs.edit { it[requestsBestMatchKey] = bestMatch }
    }

    // ── طلب إذن الإشعارات ──

    private val notifPromptDismissedAtKey = longPreferencesKey("notif_prompt_dismissed_at")

    /** وقت آخر «ليس الآن» — نُعيد السؤال بعد مهلة بدل إزعاج المستخدم كل تشغيل. */
    val notificationPromptDismissedAt: Flow<Long> = context.appPrefs.data.map {
        it[notifPromptDismissedAtKey] ?: 0L
    }

    suspend fun setNotificationPromptDismissedNow() {
        context.appPrefs.edit { it[notifPromptDismissedAtKey] = System.currentTimeMillis() }
    }

    // ── محادثات موثوقة (auto-reveal) ──

    private val trustedConversationsKey = stringPreferencesKey("trusted_conversations")

    val trustedConversations: kotlinx.coroutines.flow.Flow<Set<String>> = context.appPrefs.data.map {
        it[trustedConversationsKey]?.split(',')?.filter { s -> s.isNotBlank() }?.toSet() ?: emptySet()
    }

    suspend fun trustConversation(id: String) {
        context.appPrefs.edit { prefs ->
            val current = prefs[trustedConversationsKey]?.split(',')?.filter { it.isNotBlank() }?.toMutableSet() ?: mutableSetOf()
            current.add(id)
            prefs[trustedConversationsKey] = current.joinToString(",")
        }
    }

    suspend fun untrustConversation(id: String) {
        context.appPrefs.edit { prefs ->
            val current = prefs[trustedConversationsKey]?.split(',')?.filter { it.isNotBlank() }?.toMutableSet() ?: mutableSetOf()
            current.remove(id)
            prefs[trustedConversationsKey] = current.joinToString(",")
        }
    }

    // ── نصّ الرسائل في القائمة والتنبيهات ──

    private val listMessageTextKey = booleanPreferencesKey("chats_show_message_text")

    /** نصّ آخر رسالة في قائمة المحادثات — مخفيّ افتراضياً (كسناب)، على الجهاز فقط. */
    val showMessageTextInList: Flow<Boolean> = context.appPrefs.data.map {
        it[listMessageTextKey] ?: false
    }

    suspend fun setShowMessageTextInList(show: Boolean) {
        context.appPrefs.edit { it[listMessageTextKey] = show }
    }

    private fun alertTextKey(userId: String) = booleanPreferencesKey("alerts_show_message_text_$userId")

    /**
     * نسخة محلية لكل حساب من `notificationPreferences.messageText` — للشريط الداخلي الذي
     * يأتي من السوكت بالنصّ كاملاً (الـ push يُخفيه الخادم). غير معروف = مخفيّ.
     */
    fun showMessageTextInAlerts(userId: String): Flow<Boolean> = context.appPrefs.data.map {
        it[alertTextKey(userId)] ?: false
    }

    suspend fun setShowMessageTextInAlerts(userId: String, show: Boolean) {
        context.appPrefs.edit { it[alertTextKey(userId)] = show }
    }

    // ── كاش الكلمات الترويجية الديناميكية ──

    private val promoKeywordsCacheKey = stringPreferencesKey("promo_keywords_cache")

    val promoKeywordsCache: kotlinx.coroutines.flow.Flow<String?> = context.appPrefs.data.map {
        it[promoKeywordsCacheKey]
    }

    suspend fun setPromoKeywordsCache(json: String) {
        context.appPrefs.edit { it[promoKeywordsCacheKey] = json }
    }
    // ── تنبيه محتوى القصص ──
    // مفصّلاً حتى أول قصة ينشرها المستخدم، ثم سطراً واحداً. المفتاح لكل مستخدم مع رقم
    // نسخة الإرشادات: رفع [STORY_POLICY_VERSION] يعيد التنبيه المفصّل للجميع مرة.

    private fun storyPolicyKey(userId: String) = intPreferencesKey("story_policy_ack_$userId")

    fun storyPolicyAcknowledged(userId: String): Flow<Boolean> = context.appPrefs.data.map {
        (it[storyPolicyKey(userId)] ?: 0) >= STORY_POLICY_VERSION
    }

    suspend fun acknowledgeStoryPolicy(userId: String) {
        context.appPrefs.edit { it[storyPolicyKey(userId)] = STORY_POLICY_VERSION }
    }

    /** Device appearance remains; account searches and content trust do not. */
    suspend fun clearAccountData() {
        context.appPrefs.edit {
            it.remove(recentSearchesKey)
            it.remove(trustedConversationsKey)
            it.remove(sensitiveContentKey)
        }
    }

}

/** نسخة إرشادات محتوى القصص — ارفعها عند تحديث الإرشادات. */
const val STORY_POLICY_VERSION = 1
