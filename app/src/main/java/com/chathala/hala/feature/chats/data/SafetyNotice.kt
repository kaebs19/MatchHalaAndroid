package com.chathala.hala.feature.chats.data

import org.json.JSONObject

/**
 * بطاقة أمان يضعها الخادم للمستلم وحده (`external_promo_warning`): حساب خارجي، أو طلب أموال
 * بـ `kind: "money"` ومعه [refMessageId] الرسالة المعنية.
 */
data class SafetyNotice(
    val forUser: String?,
    val isMoney: Boolean,
    val refMessageId: String?,
    private val titleAr: String?,
    private val titleEn: String?,
    private val textAr: String?,
    private val textEn: String?
) {
    fun title(arabic: Boolean): String? = if (arabic) titleAr ?: titleEn else titleEn ?: titleAr
    fun text(arabic: Boolean): String = (if (arabic) textAr ?: textEn else textEn ?: textAr).orEmpty()

    companion object {
        fun from(message: Message): SafetyNotice? {
            val raw = message.content?.trim().orEmpty()
            if (message.type != "system" || !raw.startsWith("{") || "external_promo_warning" !in raw) return null
            val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
            if (json.optString("action") != "external_promo_warning") return null
            fun text(key: String) = if (json.isNull(key)) null else json.optString(key).takeIf { it.isNotBlank() }
            return SafetyNotice(
                forUser = text("forUser"), isMoney = text("kind") == "money", refMessageId = text("refMessageId"),
                titleAr = text("titleAr"), titleEn = text("titleEn"), textAr = text("textAr"), textEn = text("textEn")
            )
        }
    }
}
