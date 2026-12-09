package com.chathala.hala.core.presence

import com.chathala.hala.core.network.ApiClient
import com.chathala.hala.core.network.NetworkResult
import com.chathala.hala.core.network.safeApiCall
import com.chathala.hala.core.storage.TokenStorage
import com.chathala.hala.feature.chats.socket.SocketEvent
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

@JsonClass(generateAdapter = true)
data class StatusesRequest(val userIds: List<String>)

@JsonClass(generateAdapter = true)
data class PresenceInfo(val state: String? = null, val lastSeen: String? = null)

/** الردّ يحمل أيضاً statuses وnameStyles وavatarFrames — غير مستعملة في الأندرويد بعد. */
@JsonClass(generateAdapter = true)
data class StatusesData(val presence: Map<String, PresenceInfo>? = null)

@JsonClass(generateAdapter = true)
data class StatusesResponse(val success: Boolean = false, val data: StatusesData? = null)

interface PresenceApi {
    @POST("api/mobile/statuses")
    suspend fun statuses(@Header("Authorization") bearer: String, @Body body: StatusesRequest): StatusesResponse
}

/** [live] = null: سُئل الخادم عنه ولم يُعِده — أخفى حضوره أو بيننا حظر. */
data class PresenceEntry(val live: String?, val lastSeen: Long?)

/**
 * حضور الأطراف: دفعة `POST /statuses` ثم حدث السوكت `user:presence`. قائمة المحادثات ترسل
 * isOnline/lastLogin حتى لمن أخفى حضوره، فهي احتياط قبل وصول الدفعة فقط.
 */
class PresenceCenter(
    private val tokenStorage: TokenStorage,
    events: SharedFlow<SocketEvent>,
    scope: CoroutineScope,
    private val api: PresenceApi = ApiClient.presenceService
) {
    private val _entries = MutableStateFlow<Map<String, PresenceEntry>>(emptyMap())
    val entries: StateFlow<Map<String, PresenceEntry>> = _entries.asStateFlow()

    private val fetchedAt = java.util.concurrent.ConcurrentHashMap<String, Long>()

    init {
        events.onEach { e ->
            when (e) {
                is SocketEvent.UserPresence -> note(e.json, e.json.optString("state"))
                is SocketEvent.UserOnline -> note(e.json, "online")
                is SocketEvent.UserOffline -> note(e.json, "offline")
                else -> Unit
            }
        }.launchIn(scope)
    }

    private fun note(json: JSONObject, state: String) {
        val id = json.optString("userId")
        if (id.isBlank() || state !in STATES) return
        _entries.update { map ->
            val seen = parseServerTime(json.optString("lastSeen"))
                ?: if (state == "offline") System.currentTimeMillis() else map[id]?.lastSeen
            map + (id to PresenceEntry(state, seen))
        }
    }

    /** يجلب حضور [userIds] — من جُلب خلال آخر 30ث لا يُعاد إلا مع [force]. */
    suspend fun refresh(userIds: List<String>, force: Boolean = false) {
        val now = System.currentTimeMillis()
        val ids = userIds.distinct().take(BATCH_MAX)
            .filter { force || now - (fetchedAt[it] ?: 0L) >= MIN_INTERVAL_MS }
        if (ids.isEmpty()) return
        val token = tokenStorage.token.first() ?: return
        val result = safeApiCall { api.statuses("Bearer $token", StatusesRequest(ids)).data?.presence }
        // خادم أقدم بلا presence ← نبقى على الاحتياط
        val presence = (result as? NetworkResult.Success)?.data ?: return
        ids.forEach { fetchedAt[it] = now }
        _entries.update { map ->
            map + ids.associateWith { id ->
                presence[id]?.let { PresenceEntry(it.state, parseServerTime(it.lastSeen)) } ?: PresenceEntry(null, null)
            }
        }
    }

    fun clear() {
        _entries.value = emptyMap()
        fetchedAt.clear()
    }

    private companion object {
        val STATES = setOf("online", "away", "offline")
        const val BATCH_MAX = 200
        const val MIN_INTERVAL_MS = 30_000L
    }
}

/** الحالة كما تُعرض. [isLive] و[lastLogin] احتياط قبل وصول الدفعة. */
fun Map<String, PresenceEntry>.stateOf(userId: String?, isLive: Boolean, lastLogin: String?): PresenceState {
    if (userId.isNullOrBlank()) return PresenceState.Hidden
    val entry = this[userId]
        ?: return PresenceState.resolve(if (isLive) "online" else null, parseServerTime(lastLogin))
    if (entry.live == null) return PresenceState.Hidden
    return PresenceState.resolve(entry.live, entry.lastSeen ?: parseServerTime(lastLogin))
}
