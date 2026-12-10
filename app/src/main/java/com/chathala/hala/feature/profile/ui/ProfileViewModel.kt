package com.chathala.hala.feature.profile.ui

import com.chathala.hala.core.i18n.S
import com.chathala.hala.R

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chathala.hala.HalaApp
import com.chathala.hala.core.network.ErrorMessages
import com.chathala.hala.core.network.NetworkResult
import com.chathala.hala.feature.auth.data.AuthRepository
import com.chathala.hala.feature.profile.data.ProfileRepository
import com.chathala.hala.feature.user.data.User
import com.chathala.hala.feature.user.data.UserRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import okhttp3.MultipartBody

/**
 * ViewModel لتبويب الملف الشخصي:
 *  - `user` يتابع المستخدم المحفوظ
 *  - `uploading` حالة رفع الصورة
 *  - `refresh()` إعادة الجلب من السيرفر
 *  - `uploadPhoto(part)` رفع صورة جديدة
 *  - `logout()` يمسح الجلسة
 */
class ProfileViewModel(
    private val userRepo: UserRepository,
    private val profileRepo: ProfileRepository,
    private val authRepo: AuthRepository,
    private val friendsRepo: com.chathala.hala.feature.friends.data.FriendsRepository,
    private val visitorsRepo: com.chathala.hala.feature.visitors.data.VisitorsRepository,
    private val extras: com.chathala.hala.feature.profile.cover.ProfileExtrasRepository
) : ViewModel() {

    /** عدّادات بطاقة النشاط (أصدقاء/محادثات/إعجابات/زوّار) — تُجلب صامتة. */
    private val _stats = MutableStateFlow(com.chathala.hala.feature.profile.data.ProfileStats())
    val stats: StateFlow<com.chathala.hala.feature.profile.data.ProfileStats> = _stats.asStateFlow()

    /** غلافي كما يراه الآخرون. */
    val cover = extras.cover

    private val _people = MutableStateFlow<Map<MyProfileTab, PeopleState>>(emptyMap())

    /** محتوى تبويبات الأصدقاء/الإعجابات/الزوار — يُجلب عند فتح التبويب أول مرة. */
    val people: StateFlow<Map<MyProfileTab, PeopleState>> = _people.asStateFlow()

    val user: StateFlow<User?> = userRepo.currentUser.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null
    )

    private val _uploading = MutableStateFlow(false)
    val uploading: StateFlow<Boolean> = _uploading.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _message = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val message: SharedFlow<String> = _message.asSharedFlow()

    init {
        refresh()
        loadStats()
        viewModelScope.launch { extras.refreshCover() }
        // شرائح الاهتمامات تعرض مفاتيح خاماً حتى يُملأ الفهرس — نجلبه صامتاً عند فتح الشاشة
        viewModelScope.launch { profileRepo.fetchInterests() }
    }

    /** تحميل صامت بدون مؤشر — يُستدعى تلقائياً عند دخول الشاشة. */
    fun refresh() {
        viewModelScope.launch {
            when (val r = userRepo.refresh()) {
                is NetworkResult.Success -> { /* صامت */ }
                is NetworkResult.Error -> _message.tryEmit(ErrorMessages.friendly(r))
            }
        }
    }

    /** الإحصاءات والأصدقاء بالتوازي؛ أي فشل يُبقي القيمة السابقة بصمت. */
    fun loadStats() {
        viewModelScope.launch {
            val statsDeferred = async { profileRepo.fetchStats() }
            val friendsDeferred = async { friendsRepo.list() }
            val stats = statsDeferred.await()
            val friends = friendsDeferred.await()
            _stats.update { current ->
                var next = current
                if (stats is NetworkResult.Success<*>) {
                    val d = stats.data as com.chathala.hala.feature.profile.data.MyStatsData
                    next = next.copy(conversations = d.conversations, likes = d.likes, visitors = d.visitors)
                }
                if (friends is NetworkResult.Success<*>) {
                    val d = friends.data as com.chathala.hala.feature.friends.data.FriendsListData
                    next = next.copy(friends = d.totalCount, pendingRequests = d.pendingCount)
                    _people.update { it + (MyProfileTab.FRIENDS to d.toPeople()) }
                }
                next
            }
        }
    }

    private fun com.chathala.hala.feature.friends.data.FriendsListData.toPeople() = PeopleState.Loaded(
        friends.map { GridPerson(it.user.id, it.user.name.orEmpty(), it.user.profileImage, null, it.user.isOnline == true) }
    )

    /**
     * [premium] من المستخدم المحفوظ: المجاني لا يُستدعى له مسار الإعجابات أصلاً (403).
     * الفشل لا يمحو قائمة معروضة.
     */
    fun loadPeople(tab: MyProfileTab, premium: Boolean) {
        viewModelScope.launch {
            val state: PeopleState = when (tab) {
                MyProfileTab.FRIENDS -> when (val r = friendsRepo.list()) {
                    is NetworkResult.Success -> r.data.toPeople()
                    is NetworkResult.Error -> PeopleState.Failed(ErrorMessages.friendly(r))
                }
                MyProfileTab.LIKES -> if (!premium) PeopleState.Locked else when (val r = extras.likesMe()) {
                    is NetworkResult.Success -> PeopleState.Loaded(
                        r.data.map { GridPerson(it.id, it.name.orEmpty(), it.profileImage, it.age, it.isOnline == true) }
                    )
                    is NetworkResult.Error -> PeopleState.Failed(ErrorMessages.friendly(r))
                }
                MyProfileTab.VISITORS -> when (val r = visitorsRepo.fetchVisitors()) {
                    is NetworkResult.Success -> if (r.data.isPremiumRequired) PeopleState.Locked else PeopleState.Loaded(
                        r.data.views.mapNotNull { v ->
                            val who = v.viewer ?: return@mapNotNull null
                            GridPerson(who.id ?: return@mapNotNull null, who.name.orEmpty(), who.profileImage, null, false)
                        }.distinctBy { it.id }
                    )
                    is NetworkResult.Error -> PeopleState.Failed(ErrorMessages.friendly(r))
                }
                else -> return@launch
            }
            _people.update { current ->
                if (state is PeopleState.Failed && current[tab] is PeopleState.Loaded) current else current + (tab to state)
            }
        }
    }

    /** Pull-to-refresh — يعرض مؤشر. */
    fun pullToRefresh() {
        if (_refreshing.value) return
        _refreshing.value = true
        loadStats()
        viewModelScope.launch { extras.refreshCover() }
        viewModelScope.launch {
            when (val r = userRepo.refresh()) {
                is NetworkResult.Success -> _message.tryEmit(S.get(R.string.conv_updated))
                is NetworkResult.Error -> _message.tryEmit(ErrorMessages.friendly(r))
            }
            _refreshing.value = false
        }
    }

    fun uploadPhoto(part: MultipartBody.Part) {
        if (_uploading.value) return
        _uploading.value = true
        viewModelScope.launch {
            when (val r = profileRepo.uploadProfileImage(part)) {
                is NetworkResult.Success -> {
                    userRepo.refresh()
                    _message.tryEmit(S.get(R.string.profile_photo_updated))
                }
                is NetworkResult.Error ->
                    _message.tryEmit(ErrorMessages.friendly(r))
            }
            _uploading.value = false
        }
    }

    fun deletePhoto() {
        if (_uploading.value) return
        _uploading.value = true
        viewModelScope.launch {
            when (val r = profileRepo.deleteProfileImage()) {
                is NetworkResult.Success -> {
                    userRepo.refresh()
                    _message.tryEmit(S.get(R.string.profile_photo_deleted))
                }
                is NetworkResult.Error ->
                    _message.tryEmit(ErrorMessages.friendly(r))
            }
            _uploading.value = false
        }
    }

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            authRepo.logout()
            onDone()
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(
                modelClass: Class<T>,
                extras: androidx.lifecycle.viewmodel.CreationExtras
            ): T {
                val app = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as HalaApp
                return ProfileViewModel(
                    userRepo = app.userRepository,
                    profileRepo = app.profileRepository,
                    authRepo = app.authRepository,
                    friendsRepo = app.friendsRepository,
                    visitorsRepo = app.visitorsRepository,
                    extras = app.profileExtras
                ) as T
            }
        }
    }
}
