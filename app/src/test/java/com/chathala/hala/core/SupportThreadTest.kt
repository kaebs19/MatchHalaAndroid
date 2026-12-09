package com.chathala.hala.core

import com.chathala.hala.core.network.ApiClient
import com.chathala.hala.feature.support.SupportMessage
import com.chathala.hala.feature.support.SupportPenalty
import com.chathala.hala.feature.support.SupportSummaryResponse
import com.chathala.hala.feature.support.upsert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SupportThreadTest {
    @Test fun `same id replaces in place`() {
        val list = listOf(SupportMessage("a", text = "1"), SupportMessage("b", text = "2"))
        assertEquals(listOf("3", "2"), list.upsert(SupportMessage("a", text = "3")).map { it.text })
        assertEquals(listOf("a", "b", "c"), list.upsert(SupportMessage("c")).map { it.id })
    }

    @Test fun `appeal types are ones the server accepts`() {
        assertEquals("restriction", SupportPenalty(action = "warn").appealType)
        assertEquals("restriction", SupportPenalty(action = "restrict").appealType)
        assertEquals("suspension", SupportPenalty(action = "ban").appealType)
    }

    @Test fun `summary json`() {
        val adapter = ApiClient.moshi.adapter(SupportSummaryResponse::class.java)
        assertNull(adapter.fromJson("""{"success":true,"data":{"thread":null}}""")!!.data!!.thread)
        val t = adapter.fromJson(
            """{"data":{"thread":{"unread":2,"lastMessageAt":"x","lastMessage":{"id":"1","from":"team","kind":"penalty","text":"t","reportId":null,"category":null,"categoryLabel":null,"reportedName":null,"penalty":{"level":3,"action":"restrict","until":null},"createdAt":"2026-12-10T01:00:00.000Z"}}}}"""
        )!!.data!!.thread!!
        assertEquals(2, t.unread)
        assertEquals("restrict", t.lastMessage!!.penalty!!.action)
    }
}
