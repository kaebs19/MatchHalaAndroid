package com.chathala.hala.feature.support

import com.chathala.hala.BuildConfig
import com.chathala.hala.R
import com.chathala.hala.core.i18n.S
import com.chathala.hala.core.network.ApiClient
import com.chathala.hala.core.network.NetworkResult
import com.chathala.hala.core.network.safeApiCall
import com.chathala.hala.core.storage.TokenStorage
import com.chathala.hala.feature.chats.socket.SocketEvent
import com.chathala.hala.feature.push.InAppAlerts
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
import kotlinx.coroutines.launch
import org.json.JSONObject
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

/**
 * [from]: team | user. [kind]: text | received | resolved | reviewed | no_violation | cancelled |
 * penalty | message_removed | conversation_locked | moderation.
 */
@JsonClass(generateAdapter = true)
data class SupportMessage(
    val id: String,
    val from: String = "team",
    val kind: String = "text",
    val text: String = "",
    val categoryLabel: String? = null,
    val penalty: SupportPenalty? = null,
    val createdAt: String? = null
) {
    val isMine: Boolean get() = from == "user"

    /** كتبها مشرف بيده — لا رسالة تلقائية من النظام. */
    val isModeratorReply: Boolean get() = from == "team" && kind == "text"
}

/** [action]: warn | restrict | suspend | ban. */
@JsonClass(generateAdapter = true)
data class SupportPenalty(val level: Int? = null, val action: String = "", val until: String? = null) {
    /**
     * نوع الاعتراض كما يقبله `/api/appeals`. الخادم لا يعرف `warning` (خارج enum نموذج Appeal
     * فيردّ 500)، فاعتراض التنبيه يُرسل `restriction`.
     */
    val appealType: String
        get() = when (action) {
            "warn", "restrict" -> "restriction"
            else -> "suspension"
        }
}

@JsonClass(generateAdapter = true)
data class SupportSummary(val unread: Int = 0, val lastMessage: SupportMessage? = null)

@JsonClass(generateAdapter = true)
data class SupportSummaryData(val thread: SupportSummary? = null)

@JsonClass(generateAdapter = true)
data class SupportSummaryResponse(val data: SupportSummaryData? = null)

@JsonClass(generateAdapter = true)
data class SupportThreadData(val messages: List<SupportMessage> = emptyList(), val textMax: Int? = null)

@JsonClass(generateAdapter = true)
data class SupportThreadResponse(val data: SupportThreadData? = null)

@JsonClass(generateAdapter = true)
data class SupportSendRequest(val text: String)

@JsonClass(generateAdapter = true)
data class SupportSendData(val message: SupportMessage? = null)

@JsonClass(generateAdapter = true)
data class SupportSendResponse(val data: SupportSendData? = null)

interface SupportApi {
    @GET("api/mobile/support/summary")
    suspend fun summary(@Header("Authorization") bearer: String): SupportSummaryResponse

    @GET("api/mobile/support")
    suspend fun thread(@Header("Authorization") bearer: String): SupportThreadResponse

    @POST("api/mobile/support/read")
    suspend fun read(@Header("Authorization") bearer: String): okhttp3.ResponseBody

    @POST("api/mobile/support/messages")
    suspend fun send(@Header("Authorization") bearer: String, @Body body: SupportSendRequest): SupportSendResponse
}

data class SupportState(
    /** null = لا محادثة بعد (تبدأ من الخادم بأول بلاغ أو تنبيه) — الصفّ لا يظهر. */
    val summary: SupportSummary? = null,
    val messages: List<SupportMessage> = emptyList(),
    val loading: Boolean = false,
    val loadError: String? = null,
    val sending: Boolean = false,
    val textMax: Int = 1000
)

/** رسالة جديدة أو محدَّثة: تحلّ محلّ نظيرتها بالمعرّف نفسه، وإلا تُضاف آخراً. */
fun List<SupportMessage>.upsert(msg: SupportMessage): List<SupportMessage> =
    if (any { it.id == msg.id }) map { if (it.id == msg.id) msg else it } else this + msg

/**
 * محادثة «مركز البلاغات» — واحدة لكل مستخدم: نتائج بلاغاته، وتنبيهات حسابه، وردود الإشراف.
 * ليست Conversation: لا حظر ولا حدود طلبات. التحديث الحيّ من سوكت `support:message`.
 */
class SupportThreadStore(
    private val tokenStorage: TokenStorage,
    events: SharedFlow<SocketEvent>,
    private val scope: CoroutineScope,
    private val api: SupportApi = ApiClient.supportService
) {
    private val _state = MutableStateFlow(SupportState())
    val state: StateFlow<SupportState> = _state.asStateFlow()

    /** الشاشة أمام المستخدم الآن ← الواردة تُعلَّم مقروءة ولا شريط لها. */
    @Volatile
    private var visible = false

    @Volatile
    private var lastSummaryAt = 0L

    private val messageAdapter by lazy { ApiClient.moshi.adapter(SupportMessage::class.java) }

    init {
        events.onEach { if (it is SocketEvent.SupportThreadMessage) receive(it.json) }.launchIn(scope)
    }

    private suspend fun token(): String? = tokenStorage.token.first()?.takeIf { it.isNotBlank() }

    /**
     * للصفّ — مرة كل 30ث على الأكثر. في [scope] لا في نطاق الشاشة: القائمة تعيد تشغيل تأثيرها عند
     * انتهاء التحديث واتصال السوكت، فكان الطلب يُلغى وتمنع المهلةُ إعادته فلا يظهر الصفّ.
     */
    fun refreshSummary() {
        if (preview()) return
        val now = System.currentTimeMillis()
        if (now - lastSummaryAt < 30_000L) return
        lastSummaryAt = now
        scope.launch {
            val token = token()
            if (token == null) { lastSummaryAt = 0L; return@launch }
            val res = safeApiCall { api.summary("Bearer $token").data }
            if (token() != token) return@launch   // تبدّل الحساب أثناء الطلب
            val data = (res as? NetworkResult.Success)?.data
            if (data == null) { lastSummaryAt = 0L; return@launch }
            _state.update { it.copy(summary = data.thread?.takeIf { t -> t.lastMessage != null }) }
        }
    }

    suspend fun load() {
        if (preview()) { clearUnread(); return }
        val token = token() ?: return
        _state.update { it.copy(loading = it.messages.isEmpty(), loadError = null) }
        val res = safeApiCall { api.thread("Bearer $token").data ?: SupportThreadData() }
        if (token() != token) return
        when (res) {
            is NetworkResult.Success -> {
                _state.update {
                    it.copy(loading = false, messages = res.data.messages, textMax = res.data.textMax ?: it.textMax)
                }
                if (visible) markRead()
            }
            is NetworkResult.Error -> _state.update { it.copy(loading = false, loadError = res.message) }
        }
    }

    fun setVisible(value: Boolean) {
        visible = value
        if (value) InAppAlerts.dismissSupport()
    }

    private fun clearUnread() = _state.update { it.copy(summary = it.summary?.copy(unread = 0)) }

    private suspend fun markRead() {
        clearUnread()
        val token = token() ?: return
        safeApiCall { api.read("Bearer $token").close() }
    }

    /** null = أُرسلت، وإلا نصّ الخطأ (حدود 429 بنصّ الخادم). */
    suspend fun send(text: String): String? {
        val clean = text.trim()
        if (clean.isEmpty() || _state.value.sending) return null
        if (preview()) {   // محلي — لا يُكتب في الخادم
            append(SupportMessage(id = "local-${System.nanoTime()}", from = "user", text = clean, createdAt = java.time.Instant.now().toString()))
            return null
        }
        val token = token() ?: return S.get(R.string.support_send_failed)
        _state.update { it.copy(sending = true) }
        val res = try {
            safeApiCall { api.send("Bearer $token", SupportSendRequest(clean)).data?.message }
        } finally {
            _state.update { it.copy(sending = false) }
        }
        return when (res) {
            is NetworkResult.Success -> {
                val msg = res.data ?: return S.get(R.string.support_send_failed)
                append(msg)
                null
            }
            is NetworkResult.Error -> res.message
        }
    }

    private fun append(msg: SupportMessage) = _state.update {
        it.copy(messages = it.messages.upsert(msg), summary = SupportSummary(it.summary?.unread ?: 0, msg))
    }

    private fun receive(json: JSONObject) {
        val raw = json.optJSONObject("message")?.toString() ?: return
        val msg = runCatching { messageAdapter.fromJson(raw) }.getOrNull() ?: return
        append(msg)
        if (visible) {
            scope.launch { markRead() }
        } else {
            val unread = json.optInt("unread", 0)
            _state.update { it.copy(summary = SupportSummary(unread, msg)) }
            if (!msg.isMine) InAppAlerts.onSupportMessage(msg.id, msg.text)
        }
    }

    fun clear() {
        _state.value = SupportState()
        lastSummaryAt = 0L
    }

    /** معاينة بلا خادم في نسخة debug: `adb shell setprop debug.hala.support 1`. */
    private fun preview(): Boolean {
        if (!BuildConfig.DEBUG || !previewEnabled) return false
        if (_state.value.messages.isEmpty()) {
            val seed = SupportPreviewSeed.messages()
            _state.update { it.copy(messages = seed, summary = SupportSummary(1, seed.last())) }
        }
        return true
    }

    private val previewEnabled by lazy {
        runCatching {
            Runtime.getRuntime().exec(arrayOf("getprop", "debug.hala.support")).inputStream.bufferedReader().readText().trim() == "1"
        }.getOrDefault(false)
    }
}

/** عيّنة المعاينة المحلية — مطابقة لـ `seedDebug` في iOS. */
private object SupportPreviewSeed {
    fun messages(): List<SupportMessage> {
        fun at(hours: Double) = java.time.Instant.now().minusSeconds((hours * 3600).toLong()).toString()
        return listOf(
            SupportMessage("d1", kind = "received", text = "استلمنا بلاغك عن «سارة». سيراجعه فريق الإشراف ونخبرك بالنتيجة هنا. شكراً لحرصك على سلامة مجتمع هلا.", categoryLabel = "تحرّش أو إزعاج", createdAt = at(26.0)),
            SupportMessage("d2", kind = "resolved", text = "راجعنا بلاغك عن «سارة» واتخذنا الإجراء المناسب وفق إرشادات المجتمع. شكراً لك.", categoryLabel = "تحرّش أو إزعاج", createdAt = at(20.0)),
            SupportMessage("d3", text = "شكراً على البلاغ، كان مفيداً. إن تكرّر الأمر من حساب آخر بلّغنا مباشرة.", createdAt = at(20.0)),
            SupportMessage("d4", from = "user", text = "شكراً لكم", createdAt = at(19.0)),
            SupportMessage("d5", kind = "no_violation", text = "راجعنا بلاغك عن «Ahmed» ولم نجد مخالفة لإرشادات المجتمع. إن تكرّر ما يزعجك يمكنك حظر المستخدم في أي وقت.", categoryLabel = "رسائل مزعجة", createdAt = at(1.0)),
            SupportMessage("d6", kind = "penalty", text = "تمّ تقييد الحساب تلقائياً بعد رصد مخالفات. لا يمكن بدء محادثات جديدة لمدة 24 ساعة.\nالسبب: رسائل مسيئة", penalty = SupportPenalty(3, "restrict", at(-20.0)), createdAt = at(0.2)),
            SupportMessage("d7", kind = "message_removed", text = "حذفنا رسالة لك بعد مراجعة بلاغ لأنها تخالف إرشادات المجتمع. تكرار المخالفة قد يؤدي إلى تقييد الحساب.", createdAt = at(0.1))
        )
    }
}
