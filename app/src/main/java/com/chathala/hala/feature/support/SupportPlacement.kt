package com.chathala.hala.feature.support

import com.chathala.hala.core.presence.parseServerTime
import com.chathala.hala.feature.chats.data.Conversation

/**
 * موضع صفّ «مركز البلاغات» في «الكل» كأي محادثة بحسب آخر رسالة: بعد المثبّتة، وقبل أول
 * محادثة غير مثبّتة أقدم من آخر رسالة دعم؛ وإن كان أقدم من الجميع ففي الآخر.
 * [items] بترتيب العرض (المثبّتة أولاً ثم الأحدث). مطابق لـ `supportInsertIndex` في iOS.
 */
fun supportInsertIndex(items: List<Conversation>, pinnedIds: Set<String>, supportLastAt: String?): Int {
    val supportAt = parseServerTime(supportLastAt) ?: return 0
    val i = items.indexOfFirst { conv ->
        if (conv.id in pinnedIds) return@indexOfFirst false
        val at = parseServerTime(conv.lastMessage?.createdAt ?: conv.updatedAt ?: conv.createdAt)
        at == null || at < supportAt
    }
    return if (i < 0) items.size else i
}
