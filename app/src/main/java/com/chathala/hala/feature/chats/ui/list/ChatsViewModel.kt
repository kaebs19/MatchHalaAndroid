package com.chathala.hala.feature.chats.ui.list

import com.chathala.hala.core.i18n.S
import com.chathala.hala.R

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chathala.hala.HalaApp
import com.chathala.hala.core.network.ErrorMessages
import com.chathala.hala.core.network.NetworkResult
import com.chathala.hala.feature.blocking.data.BlockingRepository
import com.chathala.hala.feature.chats.data.ChatsCacheStorage
import com.chathala.hala.feature.chats.data.Conversation
import com.chathala.hala.feature.chats.data.ConversationsRepository
import com.chathala.hala.feature.chats.data.otherParticipant
import com.chathala.hala.feature.chats.socket.HalaSocket
import com.chathala.hala.feature.chats.socket.SocketEvent
import com.chathala.hala.feature.reporting.data.ReportReason
import com.chathala.hala.feature.reporting.data.ReportRepository
import com.chathala.hala.feature.user.data.User
import com.chathala.hala.feature.user.data.UserRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.async
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay

enum class ChatsFilter { ALL, UNREAD, PINNED, PREMIUM }

data class ChatsUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val all: List<Conversation> = emptyList(),
    val pinnedIds: Set<String> = emptySet(),
    val pendingBadge: Int = 0,
    val currentUserId: String? = null,
    val socketConnected: Boolean = false,
    val mutedConversationIds: Set<String> = emptySet(),
    val filter: ChatsFilter = ChatsFilter.ALL,
    val searchOpen: Boolean = false,
    val searchQuery: String = "",
    val actionTarget: Conversation? = null,
    val processingIds: Set<String> = emptySet(),
    /** نصّ آخر رسالة ظاهر في الصفّ؟ — مخفيّ افتراضياً. */
    val showMessageText: Boolean = false,
    /** معرّف المحادثة ← نصّ مسودتها. */
    val drafts: Map<String, String> = emptyMap(),
    /** محادثة ← نشاط الطرف الآخر الآن («typing» / «recording»…) من `user-typing`. */
    val activity: Map<String, String> = emptyMap(),
    /** يزيد بعد كل مزامنة ناجحة مع الخادم. */
    val syncTick: Int = 0
) {
    /**
     * المحادثات الظاهرة في القائمة الرئيسية: المقبولة + المنتهية (cancelled).
     * المنتهية تبقى ظاهرة مع رسائلها، والطلبات (pending) تظهر فقط في شاشة الطلبات.
     */
    val accepted: List<Conversation>
        get() = all.filter { it.status == "accepted" || it.status == "cancelled" }

    val unreadCount: Int get() = accepted.sumOf { it.unreadCount }

    /** القائمة بعد تطبيق الفلتر + البحث، مرتّبة بالمثبّتة أولاً. */
    val visible: List<Conversation>
        get() {
            val base = when (filter) {
                ChatsFilter.ALL -> accepted
                ChatsFilter.UNREAD -> accepted.filter { it.unreadCount > 0 }
                ChatsFilter.PINNED -> accepted.filter { it.id in pinnedIds }
                ChatsFilter.PREMIUM -> accepted.filter { conv ->
                    conv.participants.any { p -> p.id != currentUserId && p.isPremium == true }
                }
            }
            val filtered = if (searchQuery.isBlank()) base else {
                val q = searchQuery.trim().lowercase()
                base.filter { conv ->
                    val other = conv.participants.firstOrNull { it.id != currentUserId }
                    val nameMatch = other?.name?.lowercase()?.contains(q) == true
                    val msgMatch =
                        conv.lastMessage?.content?.lowercase()?.contains(q) == true
                    nameMatch || msgMatch
                }
            }
            // المثبّتة أولاً
            return filtered.sortedByDescending { it.id in pinnedIds }
        }
}

class ChatsViewModel(
    private val repo: ConversationsRepository,
    private val userRepo: UserRepository,
    private val socket: HalaSocket,
    private val cache: ChatsCacheStorage,
    private val blocking: BlockingRepository,
    private val reporting: ReportRepository,
    private val sendCoordinator: com.chathala.hala.feature.chats.data.ChatSendCoordinator,
    private val prefs: com.chathala.hala.core.storage.AppPreferences,
    private val composer: com.chathala.hala.feature.chats.data.ChatComposerStorage
) : ViewModel() {

    private val cacheSession = viewModelScope.async(start = CoroutineStart.UNDISPATCHED) { cache.sessionId() }

    private val _state = MutableStateFlow(ChatsUiState())
    val state: StateFlow<ChatsUiState> = _state.asStateFlow()

    private val _message = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val message: SharedFlow<String> = _message.asSharedFlow()

    /** مزامنة صامتة مؤجّلة: دفعة رسائل متتالية = طلب واحد، بلا مؤشر سحب للتحديث. */
    private var syncJob: Job? = null
    private val activityClearJobs = HashMap<String, Job>()

    init {
        // شارة الطلبات تُحدَّث أيضاً من نداء الإقلاع الموحّد
        repo.pendingRecentCount
            .onEach { recent -> _state.update { it.copy(pendingBadge = recent) } }
            .launchIn(viewModelScope)
        userRepo.currentUser
            .onEach { u: User? ->
                _state.update {
                    it.copy(
                        currentUserId = u?.id,
                        mutedConversationIds = u?.mutedConversationIds?.toSet() ?: emptySet()
                    )
                }
            }
            .launchIn(viewModelScope)

        socket.connected
            .onEach { c -> _state.update { it.copy(socketConnected = c) } }
            .launchIn(viewModelScope)
        // انضممنا لغرف الاتصال الجديد (HalaSocket يعيدها بعد كل انقطاع) ← ما فات أثناءه يُجلب الآن
        socket.roomsReady
            .onEach { ready -> if (ready) scheduleSync(0) }
            .launchIn(viewModelScope)

        socket.incoming
            .onEach { evt ->
                when (evt) {
                    is SocketEvent.NewMessage -> {
                        // تحديث فوري محلي؛ والمصالحة مع الخادم فقط لمحادثة لا نعرفها
                        if (!applyIncomingMessage(evt.json)) scheduleSync()
                    }
                    is SocketEvent.UserTyping -> applyActivity(evt.json)
                    is SocketEvent.ConversationAccepted,
                    is SocketEvent.ConversationRejected,
                    is SocketEvent.ConversationRequest -> scheduleSync()
                    is SocketEvent.PartnerAccountState -> reloadConversationsWith(evt.json.optString("userId"))
                    is SocketEvent.MessagesRead -> applyReceipt(evt.json, read = true)
                    is SocketEvent.MessageDelivered -> applyReceipt(evt.json, read = false)
                    else -> Unit
                }
            }
            .launchIn(viewModelScope)

        // متابعة المحادثات المثبّتة من DataStore
        cache.pinnedIds
            .onEach { ids -> _state.update { it.copy(pinnedIds = ids) } }
            .launchIn(viewModelScope)

        prefs.showMessageTextInList
            .onEach { show -> _state.update { it.copy(showMessageText = show) } }
            .launchIn(viewModelScope)
        viewModelScope.launch {
            composer.drafts(cacheSession.await()).collect { d -> _state.update { it.copy(drafts = d) } }
        }

        load()
        refreshPendingBadge()
    }

    fun load() {
        viewModelScope.launch {
            val cached = runCatching { cache.readConversations(cacheSession.await()) }.getOrNull()
            if (!cached.isNullOrEmpty()) {
                _state.update { it.copy(loading = false, all = cached, error = null) }
                syncRooms(cached)
            } else {
                _state.update { it.copy(loading = true, error = null) }
            }
            fetch(silent = true)
        }
    }

    fun refresh(silent: Boolean = false) {
        if (_state.value.refreshing) return
        _state.update { it.copy(refreshing = true, error = if (silent) it.error else null) }
        viewModelScope.launch {
            fetch(silent = silent)
            refreshPendingBadge()
        }
    }

    /** مزامنة صامتة بعد [delayMs] — كل طلب جديد يؤجّل السابق فتتجمّع الأحداث المتتالية. */
    private fun scheduleSync(delayMs: Long = SYNC_DEBOUNCE_MS) {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            delay(delayMs)
            fetch(silent = true)
            refreshPendingBadge()
        }
    }

    /**
     * «يكتب…» / «يسجّل…» في صفّ المحادثة. الخادم يرسل `isTyping=false` عند التوقّف،
     * ومهلة احتياطية تمسحه إن لم يصل.
     */
    private fun applyActivity(json: org.json.JSONObject) {
        val convId = json.optString("conversationId").takeIf { it.isNotBlank() } ?: return
        val typing = json.optBoolean("isTyping", false)
        val activity = json.optString("activity").takeIf { it.isNotBlank() } ?: "typing"
        activityClearJobs.remove(convId)?.cancel()
        _state.update { s ->
            s.copy(activity = if (typing) s.activity + (convId to activity) else s.activity - convId)
        }
        if (typing) {
            activityClearJobs[convId] = viewModelScope.launch {
                delay(ACTIVITY_TIMEOUT_MS)
                _state.update { it.copy(activity = it.activity - convId) }
            }
        }
    }

    /** فُتحت المحادثة: رسائلها صارت مقروءة — العدّاد يختفي فوراً لا بعد المزامنة. */
    fun markOpened(conversationId: String) {
        _state.update { s ->
            s.copy(all = s.all.map { if (it.id == conversationId && it.unreadCount > 0) it.copy(unreadCount = 0) else it })
        }
    }

    /**
     * تحديث فوري للقائمة عند وصول رسالة عبر السوكت: آخر رسالة + عدّاد غير المقروء + قفز للأعلى.
     * @return false إن كانت المحادثة غير موجودة في القائمة (جديدة — تحتاج مزامنة).
     */
    private fun applyIncomingMessage(json: org.json.JSONObject): Boolean {
        val msg = json.optJSONObject("message") ?: json
        val convId = msg.optString("conversation").takeIf { it.isNotBlank() } ?: return true
        val senderId = msg.optJSONObject("sender")?.optString("_id")?.takeIf { it.isNotBlank() }
            ?: msg.optString("sender").takeIf { it.isNotBlank() }
        val isMine = senderId != null && senderId == _state.value.currentUserId
        val newLast = com.chathala.hala.feature.chats.data.LastMessage(
            id = msg.optString("_id").takeIf { it.isNotBlank() },
            content = msg.optString("content").takeIf { it.isNotBlank() },
            type = msg.optString("type").takeIf { it.isNotBlank() },
            sender = senderId,
            isRead = false,
            createdAt = msg.optString("createdAt").takeIf { it.isNotBlank() }
        )
        // المحادثة المفتوحة أمام المستخدم تُعلَّم مقروءة فوراً — لا عدّاد لها
        val open = convId == com.chathala.hala.feature.push.InAppAlerts.activeConversation
        var known = false
        _state.update { s ->
            val idx = s.all.indexOfFirst { it.id == convId }
            if (idx < 0) return@update s
            known = true
            val current = s.all[idx]
            // الحدث نفسه قد يصل مرتين (غرفة المستخدم + غرفة المحادثة)
            if (newLast.id != null && current.lastMessage?.id == newLast.id) return@update s
            val updated = current.copy(
                lastMessage = newLast,
                unreadCount = if (isMine || open) current.unreadCount else current.unreadCount + 1,
                updatedAt = newLast.createdAt ?: current.updatedAt
            )
            s.copy(
                all = listOf(updated) + s.all.filterIndexed { i, _ -> i != idx },
                // وصلت رسالته ← انتهى «يكتب…»
                activity = if (isMine) s.activity else s.activity - convId
            )
        }
        if (known && !isMine) activityClearJobs.remove(convId)?.cancel()
        return known
    }

    /**
     * ✓✓ لحظياً في القائمة: وصول/قراءة آخر رسالة لي. `messages-read` يصل القارئ نفسه أيضاً
     * (غرفة المحادثة) — قراءتي أنا لا تعلّم رسالتي مقروءة.
     */
    private fun applyReceipt(json: org.json.JSONObject, read: Boolean) {
        val convId = json.optString("conversationId").takeIf { it.isNotBlank() } ?: return
        val selfId = _state.value.currentUserId ?: return
        if (read && json.optString("readBy") == selfId) return
        val messageId = json.optString("messageId").takeIf { it.isNotBlank() }
        _state.update { s ->
            s.copy(all = s.all.map { c ->
                val last = c.lastMessage
                if (c.id != convId || last == null || last.sender != selfId) return@map c
                if (!read && messageId != null && last.id != null && last.id != messageId) return@map c
                if (read && last.isRead == true || !read && (last.isDelivered == true || last.isRead == true)) return@map c
                c.copy(lastMessage = last.copy(
                    isRead = if (read) true else last.isRead,
                    isDelivered = true,
                    status = if (read) "read" else "delivered"
                ))
            })
        }
    }

    /**
     * حُظر طرف أو عاد نشطاً: نعيد جلب كل محادثة هو طرفها فيصل اسمه وصورته مقنّعين
     * (أو الحقيقيين). Conversation صنف بيانات — تغيّر isSuspendedAccount يُعيد رسم الصفّ.
     */
    private fun reloadConversationsWith(userId: String) {
        if (userId.isBlank()) return
        val ids = _state.value.all.filter { c -> c.participants.any { it.id == userId } }.map { it.id }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { id ->
                val r = repo.fetchConversation(id)
                if (r is NetworkResult.Success) {
                    _state.update { s -> s.copy(all = s.all.map { if (it.id == id) r.data else it }) }
                }
            }
        }
    }

    fun refreshPendingBadge() {
        viewModelScope.launch {
            val r = repo.refreshPendingCount()
            if (r is NetworkResult.Success) {
                _state.update { it.copy(pendingBadge = r.data.recent) }
            }
        }
    }

    // ── Filters / Search ──────────────────────────────────────────

    fun setFilter(filter: ChatsFilter) {
        _state.update { it.copy(filter = filter) }
    }

    fun toggleSearch() {
        _state.update {
            it.copy(searchOpen = !it.searchOpen, searchQuery = if (it.searchOpen) "" else it.searchQuery)
        }
    }

    fun setSearchQuery(q: String) {
        _state.update { it.copy(searchQuery = q) }
    }

    // ── Long-press actions sheet ──────────────────────────────────

    fun openActions(conversation: Conversation) {
        _state.update { it.copy(actionTarget = conversation) }
    }

    fun dismissActions() {
        _state.update { it.copy(actionTarget = null) }
    }

    // ── Pin ───────────────────────────────────────────────────────

    fun togglePin(conversationId: String) {
        val isPinned = conversationId in _state.value.pinnedIds
        viewModelScope.launch {
            cache.setPinned(conversationId, !isPinned, cacheSession.await())
            _message.tryEmit(if (isPinned) S.get(R.string.chat_unpinned) else S.get(R.string.chat_pinned))
        }
        _state.update { it.copy(actionTarget = null) }
    }

    // ── Mute (REST + refresh user) ────────────────────────────────

    fun toggleMute(conversationId: String) {
        val muted = conversationId in _state.value.mutedConversationIds
        _state.update { it.copy(actionTarget = null, processingIds = it.processingIds + conversationId) }
        viewModelScope.launch {
            val r = repo.setMute(conversationId, muted = !muted, mutedUntilIso = null)
            _state.update { it.copy(processingIds = it.processingIds - conversationId) }
            when (r) {
                is NetworkResult.Success -> {
                    _message.tryEmit(if (muted) S.get(R.string.chat_unmuted) else S.get(R.string.chat_muted))
                    runCatching { userRepo.refresh() }
                }
                is NetworkResult.Error -> _message.tryEmit(ErrorMessages.friendly(r))
            }
        }
    }

    // ── Delete ────────────────────────────────────────────────────

    fun deleteConversation(conversationId: String) {
        _state.update { it.copy(actionTarget = null, processingIds = it.processingIds + conversationId) }
        viewModelScope.launch {
            when (val r = repo.deleteConversation(conversationId)) {
                is NetworkResult.Success -> {
                    _state.update { s ->
                        s.copy(
                            all = s.all.filterNot { it.id == conversationId },
                            processingIds = s.processingIds - conversationId
                        )
                    }
                    cacheSession.await()?.let { sendCoordinator.clearConversation(it, conversationId) }
                    runCatching { cache.setPinned(conversationId, false, cacheSession.await()) }
                    runCatching { cache.saveConversations(_state.value.all, cacheSession.await()) }
                    _message.tryEmit(r.data)
                }
                is NetworkResult.Error -> {
                    _state.update { it.copy(processingIds = it.processingIds - conversationId) }
                    _message.tryEmit(ErrorMessages.friendly(r))
                }
            }
        }
    }

    // ── Block ─────────────────────────────────────────────────────

    fun blockOther(conversation: Conversation) {
        val other = conversation.otherParticipant(_state.value.currentUserId)
        if (other == null) {
            _state.update { it.copy(actionTarget = null) }
            _message.tryEmit(S.get(R.string.deleted_no_block_needed))
            return
        }
        _state.update { it.copy(actionTarget = null, processingIds = it.processingIds + conversation.id) }
        viewModelScope.launch {
            val r = blocking.block(other.id)
            _state.update { it.copy(processingIds = it.processingIds - conversation.id) }
            when (r) {
                is NetworkResult.Success -> {
                    _state.update { s ->
                        s.copy(all = s.all.filterNot { it.id == conversation.id })
                    }
                    runCatching { cache.saveConversations(_state.value.all, cacheSession.await()) }
                    _message.tryEmit(r.data)
                }
                is NetworkResult.Error -> _message.tryEmit(ErrorMessages.friendly(r))
            }
        }
    }

    // ── Report ────────────────────────────────────────────────────

    fun reportOther(conversation: Conversation, reason: ReportReason, description: String?) {
        val other = conversation.otherParticipant(_state.value.currentUserId)
        if (other == null) {
            _message.tryEmit(S.get(R.string.deleted_cannot_report))
            return
        }
        viewModelScope.launch {
            val r = reporting.reportUser(other.id, reason, description)
            when (r) {
                is NetworkResult.Success -> _message.tryEmit(r.data)
                is NetworkResult.Error -> _message.tryEmit(ErrorMessages.friendly(r))
            }
        }
    }

    /**
     * يُستدعى عند العودة لشاشة القائمة. شاشة المحادثة تُغادر الغرفة عند إغلاقها،
     * لذا نعيد الانضمام لكل الغرف ثم نحدّث بصمت.
     */
    fun onScreenResumed() {
        scheduleSync(0)
    }

    /**
     * غرف كل المحادثات المقبولة — تصل عبرها الصور والصوت والملصقات و«يكتب…». يديرها
     * [HalaSocket] (الانضمام بعد الجاهزية وعند كل اتصال، ولا تغادرها شاشة المحادثة).
     */
    private fun syncRooms(convs: List<Conversation>) {
        socket.setRooms(ROOMS_OWNER, convs.filter { it.status == "accepted" }.map { it.id }.toSet())
    }

    private suspend fun fetch(silent: Boolean) {
        when (val r = repo.fetchConversations()) {
            is NetworkResult.Success -> {
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        all = r.data.conversations,
                        error = null,
                        syncTick = it.syncTick + 1
                    )
                }
                syncRooms(r.data.conversations)
                runCatching { cache.saveConversations(r.data.conversations, cacheSession.await()) }
            }
            is NetworkResult.Error -> {
                val msg = ErrorMessages.friendly(r)
                if (_state.value.all.isEmpty()) {
                    _state.update { it.copy(loading = false, refreshing = false, error = msg) }
                } else {
                    _state.update { it.copy(loading = false, refreshing = false) }
                    if (!silent) _message.tryEmit(msg)
                }
            }
        }
    }

    override fun onCleared() {
        socket.setRooms(ROOMS_OWNER, emptySet())
        super.onCleared()
    }

    companion object {
        private const val ROOMS_OWNER = "chats-list"
        private const val SYNC_DEBOUNCE_MS = 1_200L
        private const val ACTIVITY_TIMEOUT_MS = 6_000L

        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(
                modelClass: Class<T>,
                extras: androidx.lifecycle.viewmodel.CreationExtras
            ): T {
                val app = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HalaApp
                return ChatsViewModel(
                    repo = app.conversationsRepository,
                    userRepo = app.userRepository,
                    socket = app.socket,
                    cache = app.chatsCacheStorage,
                    blocking = app.blockingRepository,
                    reporting = app.reportRepository,
                    sendCoordinator = app.chatSendCoordinator,
                    prefs = app.appPreferences,
                    composer = app.chatComposerStorage
                ) as T
            }
        }
    }
}
