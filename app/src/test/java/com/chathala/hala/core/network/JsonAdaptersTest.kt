package com.chathala.hala.core.network

import com.chathala.hala.core.presence.PresenceApi
import com.chathala.hala.core.session.data.BootstrapApi
import com.chathala.hala.feature.chats.data.ChatDraft
import com.chathala.hala.feature.chats.data.OutgoingMessage
import com.chathala.hala.feature.profile.cover.ProfileExtrasApi
import com.chathala.hala.feature.stickers.StickerApi
import com.chathala.hala.feature.stories.data.StoryApiService
import com.chathala.hala.feature.support.SupportApi
import okhttp3.RequestBody
import okhttp3.ResponseBody
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import retrofit2.http.Body
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.lang.reflect.WildcardType
import kotlin.coroutines.Continuation

/**
 * Moshi بلا انعكاس: نموذج بلا `@JsonClass(generateAdapter = true)` لا يفشل بناؤه بل يفشل ردّه
 * وقت التشغيل. هذا يبني محوّل كل جسم وكل ردّ في واجهات الشبكة (بما تحويه من نماذج).
 */
class JsonAdaptersTest {

    private val apis = listOf(
        ApiService::class.java, RefreshApiService::class.java, StoryApiService::class.java,
        StickerApi::class.java, ProfileExtrasApi::class.java, SupportApi::class.java,
        PresenceApi::class.java, BootstrapApi::class.java
    )

    @Test
    fun everyApiTypeHasAnAdapter() {
        val types = apis.flatMap { api ->
            api.declaredMethods.filterNot { it.isSynthetic }.flatMap { m ->
                val bodies = m.genericParameterTypes.filterIndexed { i, _ ->
                    m.parameterAnnotations[i].any { it is Body }
                }
                val result = m.genericParameterTypes.lastOrNull()?.let(::continuationResult) ?: m.genericReturnType
                (bodies + result).map { "${api.simpleName}.${m.name}" to unwrap(it) }
            }
        }
        assertTrue("لم تُقرأ الواجهات", types.size > 150)
        assertNoFailures(types)
    }

    @Test
    fun storedTypesHaveAdapters() = assertNoFailures(
        listOf("draft" to ChatDraft::class.java, "outgoing" to OutgoingMessage::class.java)
    )

    private fun assertNoFailures(types: List<Pair<String, Type>>) {
        val failures = types.filterNot { (_, t) -> isRaw(t) }.mapNotNull { (where, t) ->
            runCatching { ApiClient.moshi.adapter<Any>(t) }.exceptionOrNull()?.let { "$where: ${it.message}" }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun isRaw(t: Type) = t is Class<*> &&
        (ResponseBody::class.java.isAssignableFrom(t) || RequestBody::class.java.isAssignableFrom(t) || t == Unit::class.java)

    private fun continuationResult(t: Type): Type? {
        if (t !is ParameterizedType || t.rawType != Continuation::class.java) return null
        return (t.actualTypeArguments[0] as? WildcardType)?.lowerBounds?.firstOrNull() ?: t.actualTypeArguments[0]
    }

    private fun unwrap(t: Type): Type {
        if (t !is ParameterizedType || t.rawType != Response::class.java) return t
        val arg = t.actualTypeArguments[0]
        return if (arg is WildcardType) arg.upperBounds[0] else arg
    }
}
