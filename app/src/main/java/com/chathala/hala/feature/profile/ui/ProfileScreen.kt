package com.chathala.hala.feature.profile.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chathala.hala.R
import com.chathala.hala.core.data.Countries
import com.chathala.hala.core.i18n.S
import com.chathala.hala.core.util.ProfileFormatter
import com.chathala.hala.feature.profile.ui.components.MyProfileHeader
import com.chathala.hala.feature.profile.ui.components.PhotosGalleryCard
import com.chathala.hala.feature.profile.ui.components.PremiumStrip
import com.chathala.hala.feature.profile.cover.ProfileCoverSheet
import com.chathala.hala.feature.stories.ui.AllStoriesSheet
import androidx.compose.runtime.saveable.rememberSaveable
import com.chathala.hala.feature.profile.ui.components.ProfileCompletionBanner
import com.chathala.hala.feature.profile.ui.components.ProfileHeaderBar
import com.chathala.hala.feature.profile.ui.components.ProfileSkeleton
import com.chathala.hala.feature.profile.ui.components.QrCodeSheet
import com.chathala.hala.feature.profile.ui.components.computeProfileCompletion
import com.chathala.hala.feature.settings.ui.ThemePickerSheet
import com.chathala.hala.feature.stories.ui.StoryComposerHost
import com.chathala.hala.feature.stories.ui.StoryOwner
import com.chathala.hala.feature.stories.ui.StoryViewer
import com.chathala.hala.feature.stories.ui.rememberStoryComposerState
import com.chathala.hala.ui.components.HalaSnackbarHost
import com.chathala.hala.ui.components.rememberHalaSnackbarHost
import kotlinx.coroutines.launch

/**
 * تبويب الملف الشخصي (مثل iOS): الغلاف والصورة والاسم، ثم شبكة بتبويبات — قصصي وبياناتي
 * والأصدقاء والإعجابات والزوار. لا زر خروج هنا — موضعه الإعدادات.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onEditProfile: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenFriends: () -> Unit = {},
    onOpenVisitors: () -> Unit = {},
    onOpenMyInfo: () -> Unit = {},
    onOpenGuidelines: () -> Unit = {},
    onPreviewProfile: (String) -> Unit = {},
    viewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory)
) {
    val user by viewModel.user.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val cover by viewModel.cover.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(MyProfileTab.STORIES) }
    var showCoverSheet by remember { mutableStateOf(false) }
    var showAllStories by remember { mutableStateOf(false) }
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHost = rememberHalaSnackbarHost()
    var showQrSheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }

    // القصص: تُحدَّث عند دخول التبويب
    val app = context.applicationContext as com.chathala.hala.HalaApp
    val storyManager = app.storyManager
    val myStories by storyManager.myStories.collectAsStateWithLifecycle()
    val storyUploads by storyManager.uploads.collectAsStateWithLifecycle()
    val storyLimits by storyManager.limits.collectAsStateWithLifecycle()
    val storyComposer = rememberStoryComposerState()
    var viewerStart by remember { mutableStateOf<String?>(null) }
    var viewerOpen by remember { mutableStateOf(false) }
    var paywallOpen by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { storyManager.refreshMine() }
    // الاشتراك من هذه الشاشة يفتح القفل: يُعاد الجلب مع تغيّره
    val premium = user?.isPremium
    LaunchedEffect(tab, premium) { if (premium != null) viewModel.loadPeople(tab, premium) }

    LaunchedEffect(Unit) {
        viewModel.message.collect { msg -> snackbarHost.showSnackbar(msg) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                viewModel.pullToRefresh()
                scope.launch { storyManager.refreshMine() }
                viewModel.loadPeople(tab, user?.isPremium == true)
            },
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                val currentUser = user
                if (currentUser == null) {
                    ProfileSkeleton()
                    return@Column
                }

                val age = ProfileFormatter.computeAge(currentUser.birthDate)
                val countryLabel = currentUser.country?.let { code ->
                    Countries.list.firstOrNull { it.code == code }?.let { "${it.flag} ${it.name}" }
                }

                ProfileHeaderBar(
                    title = S.get(R.string.profile_screen_title),
                    onSettings = onOpenSettings,
                    onShowQr = { showQrSheet = true },
                    onTheme = { showThemeSheet = true },
                    onEdit = onEditProfile,
                    onPreview = { onPreviewProfile(currentUser.id) },
                    onMyInfo = onOpenMyInfo,
                    onCover = { showCoverSheet = true },
                    onNewStory = { storyComposer.open() },
                    onManageStories = if (myStories.isEmpty()) null else ({ showAllStories = true })
                )
                MyProfileHeader(
                    name = currentUser.name,
                    age = age,
                    imageUrl = currentUser.profileImage,
                    gender = currentUser.gender,
                    countryLabel = countryLabel,
                    isVerified = currentUser.isVerified,
                    isPremium = currentUser.isPremium,
                    cover = cover,
                    hasStories = myStories.isNotEmpty(),
                    onCover = { showCoverSheet = true },
                    onAvatar = {
                        if (myStories.isEmpty()) storyComposer.open()
                        else { viewerStart = myStories.lastOrNull()?.id; viewerOpen = true }
                    },
                    onAddStory = { storyComposer.open() }
                )
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 14.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!currentUser.isPremium) PremiumStrip(onClick = { paywallOpen = true })
                    val completion = computeProfileCompletion(currentUser)
                    if (completion.fraction < 0.8f) ProfileCompletionBanner(completion = completion, onClick = onEditProfile)
                }
                MyProfileTabs(tab, stats.pendingRequests) { tab = it }
                when (tab) {
                    MyProfileTab.STORIES -> MyStoriesGrid(
                        stories = myStories,
                        uploads = storyUploads,
                        upsell = !currentUser.isPremium && myStories.size >= storyLimits.max,
                        onAdd = { storyComposer.open() },
                        onOpen = { viewerStart = it.id; viewerOpen = true }
                    )
                    MyProfileTab.INFO -> Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        IdentityCard(user = currentUser)
                        BasicInfoCard(user = currentUser)
                        BioCard(bio = currentUser.bio)
                        InterestsCard(interests = currentUser.interests)
                        PhotosGalleryCard(photos = currentUser.photos)
                    }
                    else -> PeopleGrid(
                        tab = tab,
                        state = people[tab],
                        pendingRequests = stats.pendingRequests,
                        onOpenPerson = onPreviewProfile,
                        onViewAll = when (tab) {
                            MyProfileTab.FRIENDS -> onOpenFriends
                            MyProfileTab.VISITORS -> onOpenVisitors
                            else -> null
                        },
                        onPaywall = { paywallOpen = true },
                        onRetry = { viewModel.loadPeople(tab, currentUser.isPremium) }
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        HalaSnackbarHost(
            hostState = snackbarHost,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    val currentUserSnapshot = user
    if (showQrSheet && currentUserSnapshot != null) {
        QrCodeSheet(
            userId = currentUserSnapshot.id,
            displayName = currentUserSnapshot.name,
            onDismiss = { showQrSheet = false }
        )
    }
    if (showThemeSheet) {
        ThemePickerSheet(onDismiss = { showThemeSheet = false })
    }

    if (showCoverSheet && currentUserSnapshot != null) {
        ProfileCoverSheet(
            avatarUrl = currentUserSnapshot.profileImage,
            name = currentUserSnapshot.name,
            isPremium = currentUserSnapshot.isPremium,
            onPaywall = { paywallOpen = true },
            onDismiss = { showCoverSheet = false }
        )
    }
    if (showAllStories) {
        AllStoriesSheet(
            stories = myStories,
            max = storyLimits.max,
            onOpen = { showAllStories = false; viewerStart = it.id; viewerOpen = true },
            onDismiss = { showAllStories = false }
        )
    }

    if (paywallOpen) {
        com.chathala.hala.feature.premium.ui.PaywallSheet(
            onDismiss = { paywallOpen = false },
            onOpenTerms = onOpenGuidelines
        )
    }

    StoryComposerHost(
        state = storyComposer,
        // القصص/المشاهدون يفتحون الاشتراك ورقةً أيضاً
        onOpenPremium = { paywallOpen = true },
        onOpenGuidelines = onOpenGuidelines
    )
    if (viewerOpen && currentUserSnapshot != null) {
        StoryViewer(
            owner = StoryOwner(currentUserSnapshot.id, currentUserSnapshot.name, currentUserSnapshot.profileImage),
            isMine = true,
            startStoryId = viewerStart,
            onDismiss = { viewerOpen = false },
            onAddStory = { storyComposer.open() },
            onOpenPremium = { paywallOpen = true }
        )
    }
}
