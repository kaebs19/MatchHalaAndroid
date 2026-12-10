package com.chathala.hala.feature.userprofile.ui

import com.chathala.hala.core.i18n.S
import com.chathala.hala.R

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chathala.hala.HalaApp
import com.chathala.hala.core.network.ErrorMessages
import com.chathala.hala.core.network.NetworkResult
import com.chathala.hala.feature.blocking.data.BlockingRepository
import com.chathala.hala.feature.discover.data.DiscoverRepository
import com.chathala.hala.feature.friends.data.FriendStatus
import com.chathala.hala.feature.friends.data.FriendsRepository
import com.chathala.hala.feature.reporting.data.ReportReason
import com.chathala.hala.feature.reporting.data.ReportRepository
import com.chathala.hala.feature.user.data.UserRepository
import com.chathala.hala.feature.userprofile.data.UserProfile
import com.chathala.hala.feature.userprofile.data.UserProfileRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UserProfileState(
    val loading: Boolean = true,
    val error: String? = null,
    /** الحساب محذوف (الخادم ردّ 404) → نعرض حالة "حساب محذوف" بلا زر إعادة محاولة. */
    val accountDeleted: Boolean = false,
    val user: UserProfile? = null,
    val requesting: Boolean = false,
    val requestSent: Boolean = false,
    val liked: Boolean = false,
    val blocking: Boolean = false,
    val blocked: Boolean = false,
    val reporting: Boolean = false,
    val showAfterReport: Boolean = false,
    val reported: Boolean = false,
    val me: com.chathala.hala.feature.user.data.User? = null,
    val replying: Boolean = false,
    // ── الصداقة ──
    val friendStatus: FriendStatus = FriendStatus.NONE,
    val friendshipId: String? = null,
    val friendWorking: Boolean = false
) {
    val currentUserPremium: Boolean get() = me?.isPremium == true

    /** «معاينة ملفي» — كما يراني الآخرون، بلا أزرار. */
    val isSelf: Boolean get() = user != null && user.id == me?.id

    val compatibility by lazy(LazyThreadSafetyMode.NONE) {
        val mine = me
        if (mine == null || user == null || isSelf) null
        else com.chathala.hala.feature.userprofile.data.ProfileCompatibility.compute(mine, user)
    }
}

class UserProfileViewModel(
    private val userId: String,
    private val repo: UserProfileRepository,
    private val discover: DiscoverRepository,
    private val blocking: BlockingRepository,
    private val reporting: ReportRepository,
    private val userRepo: UserRepository,
    private val friends: FriendsRepository,
    private val visitors: com.chathala.hala.feature.visitors.data.VisitorsRepository,
    private val profileRepo: com.chathala.hala.feature.profile.data.ProfileRepository,
    private val replies: com.chathala.hala.feature.stories.data.StoryReplySender
) : ViewModel() {

    private val _state = MutableStateFlow(UserProfileState())
    val state: StateFlow<UserProfileState> = _state.asStateFlow()

    private val _message = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val message: SharedFlow<String> = _message.asSharedFlow()

    private val _openConversation = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val openConversation: SharedFlow<String> = _openConversation.asSharedFlow()

    init {
        load()
        loadFriendStatus()
        recordVisit()
        // فهرس الاهتمامات قد يكون فارغاً إن لم يُفتح تبويب الملف الشخصي بعد،
        // فتُعرض المفاتيح خاماً بدل الأسماء — نجلبه صامتاً.
        viewModelScope.launch { runCatching { profileRepo.fetchInterests() } }
        viewModelScope.launch {
            userRepo.currentUser.collect { u ->
                _state.update { it.copy(me = u) }
            }
        }
    }

    /**
     * يسجّل زيارة هذا الملف — best-effort (لا يُظهر خطأً ولا يعطّل الشاشة).
     * الخادم يتجاهل التكرار خلال 24 ساعة، ولا يسجّل زيارة الشخص لنفسه،
     * ويخفي الزيارة تلقائياً لمن يفعّل الوضع المخفي (stealthMode).
     */
    private fun recordVisit() {
        viewModelScope.launch {
            runCatching { visitors.recordView(userId) }
        }
    }

    private fun loadFriendStatus() {
        viewModelScope.launch {
            when (val r = friends.status(userId)) {
                is NetworkResult.Success -> _state.update {
                    it.copy(
                        friendStatus = FriendStatus.fromApi(r.data.status),
                        friendshipId = r.data.friendshipId
                    )
                }
                is NetworkResult.Error -> { /* تجاهل — الزر يبقى "إضافة" */ }
            }
        }
    }

    /** إرسال طلب صداقة (أو قبول تلقائي إن كان الطرف الآخر أرسل لي). */
    fun addFriend() {
        if (_state.value.friendWorking) return
        _state.update { it.copy(friendWorking = true) }
        viewModelScope.launch {
            when (val r = friends.sendRequest(userId)) {
                is NetworkResult.Success -> {
                    val status = FriendStatus.fromApi(r.data.status)
                    _state.update {
                        it.copy(
                            friendWorking = false,
                            friendStatus = if (status == FriendStatus.NONE) FriendStatus.PENDING_SENT else status,
                            friendshipId = r.data.friendshipId ?: it.friendshipId
                        )
                    }
                    _message.tryEmit(
                        if (status == FriendStatus.FRIENDS) S.get(R.string.friends_now_friends) else S.get(R.string.friend_request_sent)
                    )
                }
                is NetworkResult.Error -> {
                    _state.update { it.copy(friendWorking = false) }
                    _message.tryEmit(ErrorMessages.friendly(r))
                }
            }
        }
    }

    /** قبول طلب صداقة وارد من هذا المستخدم. */
    fun acceptFriend() {
        val fid = _state.value.friendshipId ?: return
        if (_state.value.friendWorking) return
        _state.update { it.copy(friendWorking = true) }
        viewModelScope.launch {
            when (val r = friends.accept(fid)) {
                is NetworkResult.Success -> {
                    _state.update { it.copy(friendWorking = false, friendStatus = FriendStatus.FRIENDS) }
                    _message.tryEmit(S.get(R.string.friends_now_friends))
                }
                is NetworkResult.Error -> {
                    _state.update { it.copy(friendWorking = false) }
                    _message.tryEmit(ErrorMessages.friendly(r))
                }
            }
        }
    }

    /** إزالة صديق أو إلغاء طلب مرسل/رفض طلب وارد. */
    fun removeFriend() {
        if (_state.value.friendWorking) return
        _state.update { it.copy(friendWorking = true) }
        val fid = _state.value.friendshipId
        val wasReceived = _state.value.friendStatus == FriendStatus.PENDING_RECEIVED
        viewModelScope.launch {
            val r = if (wasReceived && fid != null) friends.decline(fid) else friends.remove(userId)
            _state.update { it.copy(friendWorking = false) }
            when (r) {
                is NetworkResult.Success -> {
                    _state.update { it.copy(friendStatus = FriendStatus.NONE, friendshipId = null) }
                    _message.tryEmit(r.data)
                }
                is NetworkResult.Error -> _message.tryEmit(ErrorMessages.friendly(r))
            }
        }
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null, accountDeleted = false) }
        viewModelScope.launch {
            when (val r = repo.fetch(userId)) {
                is NetworkResult.Success -> _state.update {
                    it.copy(loading = false, user = r.data, error = null, liked = it.liked || r.data.isLiked == true)
                }
                // 404 = الوثيقة غير موجودة → الحساب محذوف نهائياً (لا فائدة من إعادة المحاولة)
                is NetworkResult.Error -> _state.update {
                    it.copy(
                        loading = false,
                        error = if (r.isNotFound) S.get(R.string.deleted_account_name) else ErrorMessages.friendly(r),
                        accountDeleted = r.isNotFound
                    )
                }
            }
        }
    }

    /** إعجاب → يسجّل swipe فقط (لا يفتح/يُنشئ محادثة). عند تطابق متبادل: رسالة فقط. */
    fun likeUser() {
        if (_state.value.liked) return
        _state.update { it.copy(liked = true) }   // تغيّر اللون فوراً
        val name = _state.value.user?.name?.takeIf { it.isNotBlank() }
        _message.tryEmit(if (name != null) S.get(R.string.discover_liked_named, name) else S.get(R.string.discover_liked))
        viewModelScope.launch {
            when (val r = discover.recordSwipe(userId, "like")) {
                is NetworkResult.Success ->
                    if (r.data.matched) _message.tryEmit(S.serverOr(r.data.message, R.string.discover_new_match))
                is NetworkResult.Error -> { /* «سبق السوايب» → تجاهل، نُبقي اللون */ }
            }
        }
    }

    /** سوبر لايك → يسجّل superlike (premium، حد يومي). */
    fun superLikeUser() {
        if (_state.value.liked) return
        _state.update { it.copy(liked = true) }
        viewModelScope.launch {
            when (val r = discover.recordSwipe(userId, "superlike")) {
                is NetworkResult.Success ->
                    if (r.data.matched) _message.tryEmit(S.serverOr(r.data.message, R.string.discover_new_match))
                is NetworkResult.Error -> {
                    _state.update { it.copy(liked = false) }  // تجاوز الحد → أعِد اللون
                    _message.tryEmit(ErrorMessages.friendly(r))
                }
            }
        }
    }

    fun sendRequest(initialMessage: String? = null, isSuperLike: Boolean = false) {
        if (_state.value.requesting || _state.value.requestSent) return
        _state.update { it.copy(requesting = true) }
        viewModelScope.launch {
            when (val r = discover.requestConversation(userId, initialMessage, isSuperLike)) {
                is NetworkResult.Success -> {
                    _state.update { it.copy(requesting = false, requestSent = true) }
                    val msg = r.data.message
                        ?: if (r.data.isExisting) S.get(R.string.discover_chat_exists)
                        else S.get(R.string.conv_request_sent)
                    _message.tryEmit(msg)
                    val convId = r.data.conversationId
                    if (r.data.isExisting && convId != null) {
                        _openConversation.tryEmit(convId)
                    }
                }
                is NetworkResult.Error -> {
                    _state.update { it.copy(requesting = false) }
                    if (!com.chathala.hala.core.network.RestrictionCenter.consumeNewChatPause(r)) {
                        _message.tryEmit(ErrorMessages.friendly(r))
                    }
                }
            }
        }
    }

    /**
     * ردّ على جواب «سؤال تعارف»: يقتبس السؤال والجواب (نفس صيغة iOS) ليعرف صاحبه على ماذا يُردّ.
     * @param onResult null عند النجاح، وإلا سبب الفشل ليظهر داخل الورقة (الشريط السفلي تحجبه).
     */
    fun replyToPrompt(prompt: com.chathala.hala.feature.userprofile.data.ProfilePrompt, text: String, onResult: (String?) -> Unit) {
        if (_state.value.replying || text.isBlank()) return
        _state.update { it.copy(replying = true) }
        val quote = "💬 «${prompt.localizedQuestion}» ${prompt.answer.orEmpty()}\n↩️ ${text.trim()}"
        viewModelScope.launch {
            val result = replies.replyToProfile(userId, quote) {
                when (val r = discover.requestConversation(userId, quote)) {
                    // محادثة قائمة: الخادم لا يكتب فيها نصّ الطلب، فيُرسل رسالةً
                    is NetworkResult.Success -> NetworkResult.Success(r.data.conversationId.takeIf { _ -> r.data.isExisting })
                    is NetworkResult.Error -> r
                }
            }
            _state.update { it.copy(replying = false) }
            when (result) {
                null, is com.chathala.hala.feature.stories.data.StoryReplyResult.Sent -> {
                    _message.tryEmit(S.get(R.string.prompt_reply_sent))
                    onResult(null)
                }
                com.chathala.hala.feature.stories.data.StoryReplyResult.Closed -> onResult(S.get(R.string.profile_no_new_requests))
                is com.chathala.hala.feature.stories.data.StoryReplyResult.Failed -> onResult(result.reason)
            }
        }
    }

    fun blockUser() {
        if (_state.value.blocking || _state.value.blocked) return
        _state.update { it.copy(blocking = true) }
        viewModelScope.launch {
            val r = blocking.block(userId)
            _state.update { it.copy(blocking = false) }
            when (r) {
                is NetworkResult.Success -> {
                    _state.update { it.copy(blocked = true) }
                    _message.tryEmit(r.data)
                }
                is NetworkResult.Error -> _message.tryEmit(ErrorMessages.friendly(r))
            }
        }
    }

    fun unblockUser() {
        if (_state.value.blocking || !_state.value.blocked) return
        _state.update { it.copy(blocking = true) }
        viewModelScope.launch {
            val r = blocking.unblock(userId)
            _state.update { it.copy(blocking = false) }
            when (r) {
                is NetworkResult.Success -> {
                    _state.update { it.copy(blocked = false) }
                    _message.tryEmit(r.data)
                }
                is NetworkResult.Error -> _message.tryEmit(ErrorMessages.friendly(r))
            }
        }
    }

    fun dismissAfterReport() = _state.update { it.copy(showAfterReport = false) }

    fun reportUser(reason: ReportReason, description: String?) {
        if (_state.value.reporting) return
        _state.update { it.copy(reporting = true) }
        viewModelScope.launch {
            val r = reporting.reportUser(userId, reason, description)
            _state.update { it.copy(reporting = false) }
            when (r) {
                is NetworkResult.Success -> {
                    _state.update { it.copy(reported = true, showAfterReport = true) }
                }
                is NetworkResult.Error -> _message.tryEmit(ErrorMessages.friendly(r))
            }
        }
    }

    companion object {
        fun factory(userId: String): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(
                modelClass: Class<T>,
                extras: androidx.lifecycle.viewmodel.CreationExtras
            ): T {
                val app = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HalaApp
                return UserProfileViewModel(
                    userId = userId,
                    repo = app.userProfileRepository,
                    discover = app.discoverRepository,
                    blocking = app.blockingRepository,
                    reporting = app.reportRepository,
                    userRepo = app.userRepository,
                    friends = app.friendsRepository,
                    visitors = app.visitorsRepository,
                    profileRepo = app.profileRepository,
                    replies = app.storyReplies
                ) as T
            }
        }
    }
}
