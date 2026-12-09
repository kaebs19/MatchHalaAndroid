package com.chathala.hala.feature.chats.socket

import android.util.Log
import com.chathala.hala.core.network.ApiClient
import com.chathala.hala.core.storage.TokenStorage
import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

/**
 * غلاف موحّد حول Socket.IO client.
 *
 *  - connect(): يجلب access token ويفتح اتصال مع auth.token
 *  - disconnect(): يغلق الاتصال (عند Logout)
 *  - connectionState: StateFlow<Boolean> يراقبه الـ UI
 *  - incoming: SharedFlow<SocketEvent> لجميع الـ events الواردة
 *  - emit(): إرسال events للسيرفر
 *
 * Singleton عبر HalaApp — يُعاد استخدام socket واحد طوال حياة التطبيق.
 */
class HalaSocket(
    private val tokenStorage: TokenStorage,
    private val baseUrl: String = ApiClient.BASE_URL
) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var socket: Socket? = null
    private var connectJob: Job? = null
    private var activeToken: String? = null
    @Volatile private var connectionRequested = false

    init {
        scope.launch {
            tokenStorage.token.collect { if (connectionRequested) connect() }
        }
    }

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _appActive = MutableStateFlow(false)
    /** هل التطبيق في الواجهة؟ — يضبطه `HalaApp.trackForeground`. */
    val appActive: StateFlow<Boolean> = _appActive.asStateFlow()

    private val _incoming = MutableSharedFlow<SocketEvent>(extraBufferCapacity = 64)
    val incoming: SharedFlow<SocketEvent> = _incoming.asSharedFlow()

    /** Rebuild credentials after rotation; serialize socket lifecycle changes. */
    @Synchronized
    fun connect() {
        connectionRequested = true
        connectJob?.cancel()
        connectJob = scope.launch {
            val token = tokenStorage.token.first()
            ensureActive()
            synchronized(this@HalaSocket) {
                ensureActive()
                if (!connectionRequested) return@synchronized
                if (token.isNullOrBlank()) {
                    closeSocket()
                    return@synchronized
                }
                val existing = socket
                if (existing != null && activeToken == token) {
                    if (!existing.connected()) existing.connect()
                    return@synchronized
                }
                closeSocket()
                try {
                    val opts = IO.Options().apply {
                        auth = mapOf("token" to token)
                        reconnection = true
                        reconnectionAttempts = Int.MAX_VALUE
                        reconnectionDelay = 1000
                        reconnectionDelayMax = 5000
                        transports = arrayOf("websocket")
                    }
                    val s = IO.socket(baseUrl, opts)
                    activeToken = token
                    socket = s
                    attachListeners(s)
                    s.connect()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "connect failed", e)
                }
            }
        }
    }

    @Synchronized
    fun disconnect() {
        connectionRequested = false
        connectJob?.cancel()
        closeSocket()
    }

    private fun closeSocket() {
        socket?.off()
        socket?.disconnect()
        socket = null
        activeToken = null
        _connected.value = false
    }

    fun emit(event: String, payload: JSONObject? = null) {
        val s = socket ?: return
        if (payload != null) s.emit(event, payload) else s.emit(event)
    }

    /** إرسال حمولة نصّية خام — بعض أحداث الخادم تتوقّع نصاً لا كائناً. */
    private fun emitRaw(event: String, payload: String) {
        socket?.emit(event, payload)
    }

    // ── Convenience emitters ──────────────────────────────────────

    /**
     * حالة الواجهة: الخادم يحجب الـ push عمّن سوكته في غرفة `fg:`. السوكت يبقى متصلاً في
     * الخلفية، فبدون هذا الحدث لا يصل إشعار لمن خرج من التطبيق.
     */
    fun setAppActive(active: Boolean) {
        _appActive.value = active
        sendAppState()
    }

    private fun sendAppState() {
        val s = socket ?: return
        // غير متصل: لا نضعه في طابور المكتبة — يُرسل الأحدث مع `authenticated`
        if (!s.connected()) return
        Log.d(TAG, "app:state active=${_appActive.value}")
        s.emit("app:state", JSONObject().put("active", _appActive.value))
    }

    fun joinConversation(conversationId: String) {
        emit("join-conversation", JSONObject().put("conversationId", conversationId))
    }

    /**
     * الخادم يتوقّع **نصّاً** هنا: `socket.on('leave-conversation', (conversationId) => …)`.
     * إرسال كائن JSON كان يجعل `socket.leave()` يفشل فتبقى العضوية في غرفة المحادثة.
     */
    fun leaveConversation(conversationId: String) {
        emitRaw("leave-conversation", conversationId)
    }

    fun sendTyping(conversationId: String, userName: String?) {
        val payload = JSONObject()
            .put("conversationId", conversationId)
            .put("userName", userName ?: "")
        emit("typing", payload)
    }

    fun sendStopTyping(conversationId: String) {
        emit("stop-typing", JSONObject().put("conversationId", conversationId))
    }

    fun markRead(conversationId: String) {
        emit("mark-read", JSONObject().put("conversationId", conversationId))
    }

    fun markDelivered(messageId: String, conversationId: String) {
        val payload = JSONObject()
            .put("messageId", messageId)
            .put("conversationId", conversationId)
        emit("message-delivered", payload)
    }

    // ── Internals ─────────────────────────────────────────────────

    private fun attachListeners(s: Socket) {
        s.on(Socket.EVENT_CONNECT) {
            if (socket !== s) return@on
            Log.d(TAG, "connected")
            _connected.value = true
        }
        s.on(Socket.EVENT_DISCONNECT) {
            if (socket !== s) return@on
            Log.d(TAG, "disconnected")
            _connected.value = false
        }
        s.on(Socket.EVENT_CONNECT_ERROR) { args ->
            Log.w(TAG, "connect_error: ${args.firstOrNull()}")
        }

        // ── أحداث السيرفر → Client ──
        s.on("authenticated") {
            // هنا لا في connect: الخادم ينتظر قاعدة البيانات قبل أن يسجّل مستمع app:state،
            // وكل اتصال جديد يدخل غرفة الواجهة تلقائياً — فالمتصل من الخلفية يجب أن يغادرها
            if (socket === s) sendAppState()
            emit(SocketEvent.Authenticated)
        }
        s.on("request-fcm-token") { args ->
            val json = args.firstOrNull() as? JSONObject
            emit(
                SocketEvent.RequestFcmToken(
                    reason = json?.optString("reason")?.takeIf { it.isNotBlank() }
                )
            )
        }
        s.on("new-message") { args -> args.firstJson()?.let { emit(SocketEvent.NewMessage(it)) } }
        s.on("user-typing") { args -> args.firstJson()?.let { emit(SocketEvent.UserTyping(it)) } }
        s.on("messages-read") { args -> args.firstJson()?.let { emit(SocketEvent.MessagesRead(it)) } }
        s.on("message-delivered") { args -> args.firstJson()?.let { emit(SocketEvent.MessageDelivered(it)) } }
        s.on("conversation:request") { args -> args.firstJson()?.let { emit(SocketEvent.ConversationRequest(it)) } }
        s.on("conversation-accepted") { args -> args.firstJson()?.let { emit(SocketEvent.ConversationAccepted(it)) } }
        s.on("conversation-rejected") { args -> args.firstJson()?.let { emit(SocketEvent.ConversationRejected(it)) } }
        s.on("conversation:cancelled") { args -> args.firstJson()?.let { emit(SocketEvent.ConversationCancelled(it)) } }
        s.on("users-online") { args -> args.firstJson()?.let { emit(SocketEvent.UsersOnline(it)) } }
        s.on("user:online") { args -> args.firstJson()?.let { emit(SocketEvent.UserOnline(it)) } }
        s.on("user:offline") { args -> args.firstJson()?.let { emit(SocketEvent.UserOffline(it)) } }
        s.on("user:presence") { args -> args.firstJson()?.let { emit(SocketEvent.UserPresence(it)) } }
        s.on("support:message") { args -> args.firstJson()?.let { emit(SocketEvent.SupportThreadMessage(it)) } }
        s.on("message-reaction") { args -> args.firstJson()?.let { emit(SocketEvent.MessageReaction(it)) } }
        s.on("message-deleted") { args -> args.firstJson()?.let { emit(SocketEvent.MessageDeleted(it)) } }
        s.on("message-edited") { args -> args.firstJson()?.let { emit(SocketEvent.MessageEdited(it)) } }
        s.on("chat-mode-changed") { args -> args.firstJson()?.let { emit(SocketEvent.ChatModeChanged(it)) } }
        s.on("photo-viewed") { args -> args.firstJson()?.let { emit(SocketEvent.PhotoViewed(it)) } }
        s.on("photo-expired") { args -> args.firstJson()?.let { emit(SocketEvent.PhotoExpired(it)) } }
        s.on("messaging-restriction-lifted") { args ->
            emit(SocketEvent.RestrictionLifted(args.firstJson() ?: JSONObject()))
        }
        s.on("appeal-message") { args ->
            args.firstJson()?.let { emit(SocketEvent.AppealReply(it)) }
        }
        s.on("story:viewed") { args -> args.firstJson()?.let { emit(SocketEvent.StoryViewed(it)) } }
        s.on("story:screenshot") { args -> args.firstJson()?.let { emit(SocketEvent.StoryScreenshot(it)) } }
        s.on("story:reaction") { args -> args.firstJson()?.let { emit(SocketEvent.StoryReaction(it)) } }
        s.on("conversation:block-state") { args ->
            args.firstJson()?.let { emit(SocketEvent.ConversationBlockState(it)) }
        }
        s.on("media-replayed") { args -> args.firstJson()?.let { emit(SocketEvent.MediaReplayed(it)) } }
        s.on("partner:account-state") { args ->
            args.firstJson()?.let { emit(SocketEvent.PartnerAccountState(it)) }
        }
        s.on("notification") { args ->
            emit(SocketEvent.OfficialNotification(args.firstJson() ?: JSONObject()))
        }
    }

    private fun emit(event: SocketEvent) {
        _incoming.tryEmit(event)
    }

    private fun Array<out Any?>?.firstJson(): JSONObject? =
        this?.firstOrNull() as? JSONObject

    private companion object {
        const val TAG = "HalaSocket"
    }
}
