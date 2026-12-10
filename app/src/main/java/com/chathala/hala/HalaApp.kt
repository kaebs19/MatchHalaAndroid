package com.chathala.hala

import android.app.Application
import com.chathala.hala.core.network.ApiClient
import com.chathala.hala.core.storage.AppPreferences
import com.chathala.hala.core.storage.TokenStorage
import com.chathala.hala.core.storage.UserStorage
import com.chathala.hala.core.util.NetworkMonitor
import com.chathala.hala.feature.auth.data.AuthRepository
import com.chathala.hala.feature.chats.data.ChatsCacheStorage
import com.chathala.hala.feature.chats.data.ConversationsRepository
import com.chathala.hala.feature.chats.data.MessagesRepository
import com.chathala.hala.feature.blocking.data.BlockingRepository
import com.chathala.hala.feature.discover.data.DiscoverCacheStorage
import com.chathala.hala.feature.discover.data.DiscoverRepository
import com.chathala.hala.feature.verification.data.VerificationRepository
import com.chathala.hala.feature.chats.socket.HalaSocket
import com.chathala.hala.feature.chats.socket.SocketEvent
import com.chathala.hala.feature.legal.data.LegalRepository
import com.chathala.hala.feature.notifications.data.NotificationsRepository
import com.chathala.hala.feature.profile.data.ProfileRepository
import com.chathala.hala.feature.push.HalaNotificationChannels
import com.chathala.hala.feature.reporting.data.ReportRepository
import com.chathala.hala.feature.userprofile.data.UserProfileRepository
import com.chathala.hala.feature.push.data.DeviceTokenRepository
import com.chathala.hala.feature.settings.data.SettingsRepository
import com.chathala.hala.feature.user.data.UserRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Application — يُهيّئ الـ singletons (Storage + Repositories).
 * ViewModels تصل لها عبر AndroidViewModelFactory.APPLICATION_KEY.
 */
class HalaApp : Application(), coil.ImageLoaderFactory {

    override fun newImageLoader(): coil.ImageLoader {
        return coil.ImageLoader.Builder(this)
            .memoryCache {
                coil.memory.MemoryCache.Builder(this)
                    .maxSizePercent(0.25) // 25% من RAM للأفاتارات والصور
                    .build()
            }
            .diskCache {
                coil.disk.DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(100L * 1024 * 1024) // 100MB
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            // معترض يحوّل المسارات النسبية مثل "/uploads/foo.jpg" إلى رابط كامل
            .components {
                add(com.chathala.hala.core.network.RelativeUrlMapper())
            }
            .build()
    }


    lateinit var tokenStorage: TokenStorage
        private set

    lateinit var userStorage: UserStorage
        private set

    lateinit var userRepository: UserRepository
        private set

    lateinit var authRepository: AuthRepository
        private set

    lateinit var profileRepository: ProfileRepository
        private set

    lateinit var legalRepository: LegalRepository
        private set

    lateinit var suspensionRepository: com.chathala.hala.feature.suspension.data.SuspensionRepository
        private set

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var notificationsRepository: NotificationsRepository
        private set

    lateinit var deviceTokenRepository: DeviceTokenRepository
        private set

    lateinit var socket: HalaSocket
        private set

    lateinit var presenceCenter: com.chathala.hala.core.presence.PresenceCenter
        private set

    lateinit var supportStore: com.chathala.hala.feature.support.SupportThreadStore
        private set

    lateinit var conversationsRepository: ConversationsRepository
        private set

    lateinit var messagesRepository: MessagesRepository
        private set

    lateinit var discoverRepository: DiscoverRepository
        private set

    lateinit var discoverCacheStorage: DiscoverCacheStorage
        private set

    lateinit var chatComposerStorage: com.chathala.hala.feature.chats.data.ChatComposerStorage
        private set

    lateinit var chatSendCoordinator: com.chathala.hala.feature.chats.data.ChatSendCoordinator
        private set

    private lateinit var chatAttachments: com.chathala.hala.feature.chats.data.ChatAttachmentStorage

    lateinit var chatsCacheStorage: ChatsCacheStorage
        private set

    lateinit var storyReplies: com.chathala.hala.feature.stories.data.StoryReplySender
        private set

    /** غلافي و«من أعجب بي». */
    lateinit var profileExtras: com.chathala.hala.feature.profile.cover.ProfileExtrasRepository
        private set

    lateinit var blockingRepository: BlockingRepository
        private set

    lateinit var verificationRepository: VerificationRepository
        private set

    lateinit var reportRepository: ReportRepository
        private set

    lateinit var userProfileRepository: UserProfileRepository
        private set

    lateinit var friendsRepository: com.chathala.hala.feature.friends.data.FriendsRepository
        private set

    lateinit var visitorsRepository: com.chathala.hala.feature.visitors.data.VisitorsRepository
        private set

    lateinit var billingManager: com.chathala.hala.feature.premium.data.BillingManager
        private set

    lateinit var subscriptionRepository: com.chathala.hala.feature.premium.data.SubscriptionRepository
        private set

    lateinit var networkMonitor: NetworkMonitor
        private set

    lateinit var storyManager: com.chathala.hala.feature.stories.data.StoryManager
        private set

    lateinit var appBootstrap: com.chathala.hala.core.session.data.AppBootstrap
        private set

    private lateinit var winBack: com.chathala.hala.feature.push.WinBackReminders

    private val appScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    lateinit var appPreferences: AppPreferences
        private set

    /**
     * يتتبّع وجود نشاطٍ مرئي، ليعرف [com.chathala.hala.feature.push.HalaMessagingService]
     * متى يكتم إشعار النظام لصالح الشريط الداخلي.
     *
     * عبر `ActivityLifecycleCallbacks` لا `ProcessLifecycleOwner`: الأخير يلزمه
     * `lifecycle-process` وليست من تبعيات المشروع، والعدّاد هنا يكفي — التطبيق ذو
     * نشاطٍ واحد.
     */
    private fun trackForeground() {
        registerActivityLifecycleCallbacks(object : android.app.Application.ActivityLifecycleCallbacks {
            private var started = 0

            override fun onActivityStarted(activity: android.app.Activity) {
                started++
                if (started == 1) {
                    com.chathala.hala.core.ads.InterstitialAdManager.onForegroundStarted()
                    // العودة من الخلفية ← نداء الإقلاع الموحّد بدل الطلبات المنفردة
                    if (::appBootstrap.isInitialized) appBootstrap.refresh()
                    if (::winBack.isInitialized) winBack.cancel()
                }
                com.chathala.hala.feature.push.InAppAlerts.appInForeground = true
                if (started == 1 && ::socket.isInitialized) socket.setAppActive(true)
            }

            override fun onActivityStopped(activity: android.app.Activity) {
                started = (started - 1).coerceAtLeast(0)
                if (started == 0) {
                    com.chathala.hala.feature.push.InAppAlerts.appInForeground = false
                    // تدوير الشاشة يوقف النشاط ثم يعيده فوراً — ليس خروجاً
                    if (!activity.isChangingConfigurations && ::socket.isInitialized) socket.setAppActive(false)
                    // شريطٌ معلّق لا معنى له عند العودة بعد دقائق.
                    com.chathala.hala.feature.push.InAppAlerts.dismiss()
                    if (::winBack.isInitialized) winBack.scheduleOnBackground()
                }
            }

            override fun onActivityCreated(activity: android.app.Activity, bundle: android.os.Bundle?) = Unit
            override fun onActivityResumed(activity: android.app.Activity) = Unit
            override fun onActivityPaused(activity: android.app.Activity) = Unit
            override fun onActivitySaveInstanceState(activity: android.app.Activity, bundle: android.os.Bundle) = Unit
            override fun onActivityDestroyed(activity: android.app.Activity) = Unit
        })
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun onCreate() {
        super.onCreate()
        trackForeground()
        // يجب أن تُهيّأ معرّفات الجهاز قبل أي طلب شبكة (interceptor + repositories يقرؤونها)
        com.chathala.hala.core.device.DeviceIdentity.init(applicationContext)
        com.chathala.hala.core.review.AppRating.init(applicationContext)
        // تهيئة AdMob تُؤجَّل عمداً إلى ما بعد جمع الموافقة (UMP) وتجري على خيط
        // خلفي — انظر core/ads/MobileAdsInitializer.
        tokenStorage = TokenStorage(applicationContext)
        userStorage = UserStorage(applicationContext, ApiClient.moshi)
        ApiClient.init(tokenStorage = tokenStorage)
        com.chathala.hala.feature.stickers.StickerLibrary.init(applicationContext, tokenStorage)
        networkMonitor = NetworkMonitor(applicationContext)
        appPreferences = AppPreferences(applicationContext)
        // اللغة يجب أن تُضبط قبل أي نص يُقرأ (رسائل الإشعارات، الـ repositories)
        com.chathala.hala.core.i18n.LocaleManager.init(
            context = applicationContext,
            language = appPreferences.languageBlocking()
        )
        userRepository = UserRepository(
            userStorage = userStorage,
            tokenStorage = tokenStorage
        )
        deviceTokenRepository = DeviceTokenRepository(tokenStorage = tokenStorage)
        socket = HalaSocket(tokenStorage = tokenStorage)
        presenceCenter = com.chathala.hala.core.presence.PresenceCenter(tokenStorage, socket.incoming, appScope)
        supportStore = com.chathala.hala.feature.support.SupportThreadStore(tokenStorage, socket.incoming, appScope)
        discoverCacheStorage = DiscoverCacheStorage(applicationContext, ApiClient.moshi, tokenStorage)
        chatsCacheStorage = ChatsCacheStorage(applicationContext, ApiClient.moshi, tokenStorage)
        chatComposerStorage = com.chathala.hala.feature.chats.data.ChatComposerStorage(applicationContext, ApiClient.moshi, tokenStorage, appScope)
        chatAttachments = com.chathala.hala.feature.chats.data.ChatAttachmentStorage(applicationContext)
        storyManager = com.chathala.hala.feature.stories.data.StoryManager(
            repo = com.chathala.hala.feature.stories.data.StoryRepository(tokenStorage = tokenStorage),
            socketEvents = socket.incoming
        )
        profileExtras = com.chathala.hala.feature.profile.cover.ProfileExtrasRepository(tokens = tokenStorage)
        winBack = com.chathala.hala.feature.push.WinBackReminders(applicationContext, tokenStorage, appScope)
        tokenStorage.onSessionCleared = {
            winBack.cancel()
            if (::chatSendCoordinator.isInitialized) chatSendCoordinator.cancelAll()
            storyManager.reset()
            presenceCenter.clear()
            supportStore.clear()
            profileExtras.clear()
            if (::storyReplies.isInitialized) storyReplies.clear()
            if (::reportRepository.isInitialized) reportRepository.clear()
            chatComposerStorage.clear()
            chatAttachments.clear()
            socket.disconnect()
            userStorage.clear()
            chatsCacheStorage.clear()
            discoverCacheStorage.clear()
            appPreferences.clearAccountData()
            com.chathala.hala.feature.push.InAppAlerts.dismiss()
            com.chathala.hala.feature.push.InAppAlerts.setActiveConversation(null)
        }
        authRepository = AuthRepository(
            tokenStorage = tokenStorage,
            userRepository = userRepository,
            deviceTokenRepository = deviceTokenRepository
        )
        profileRepository = ProfileRepository(storage = tokenStorage)
        legalRepository = LegalRepository()
        suspensionRepository = com.chathala.hala.feature.suspension.data.SuspensionRepository(tokenStorage = tokenStorage)
        settingsRepository = SettingsRepository(tokenStorage = tokenStorage)
        notificationsRepository = NotificationsRepository(tokenStorage = tokenStorage)
        conversationsRepository = ConversationsRepository(tokenStorage = tokenStorage)
        messagesRepository = MessagesRepository(tokenStorage = tokenStorage)
        storyReplies = com.chathala.hala.feature.stories.data.StoryReplySender(conversationsRepository, messagesRepository, chatsCacheStorage)
        val outgoingSender = com.chathala.hala.feature.chats.data.OutgoingMessageSender(applicationContext, messagesRepository)
        chatSendCoordinator = com.chathala.hala.feature.chats.data.ChatSendCoordinator(
            storage = chatComposerStorage, tokens = tokenStorage, scope = appScope,
            attachments = chatAttachments,
            interruptedMessage = { com.chathala.hala.core.i18n.S.get(R.string.chat_send_interrupted) },
            attachmentError = { com.chathala.hala.core.i18n.S.get(R.string.chat_attachment_unavailable) },
            send = outgoingSender::send
        )
        appBootstrap = com.chathala.hala.core.session.data.AppBootstrap(
            tokenStorage = tokenStorage,
            notifications = notificationsRepository,
            conversations = conversationsRepository,
            users = userRepository,
            scope = appScope
        )
        discoverRepository = DiscoverRepository(tokenStorage = tokenStorage)
        blockingRepository = BlockingRepository(tokenStorage = tokenStorage)
        verificationRepository = VerificationRepository(tokenStorage = tokenStorage)
        reportRepository = ReportRepository(tokenStorage = tokenStorage)
        userProfileRepository = UserProfileRepository(tokenStorage = tokenStorage)
        friendsRepository = com.chathala.hala.feature.friends.data.FriendsRepository(tokenStorage = tokenStorage)
        visitorsRepository = com.chathala.hala.feature.visitors.data.VisitorsRepository(tokenStorage = tokenStorage)

        // ── Premium / الاشتراكات ──
        subscriptionRepository = com.chathala.hala.feature.premium.data.SubscriptionRepository(
            packageName = packageName,
            userRepository = userRepository,
            tokenStorage = tokenStorage
        )
        billingManager = com.chathala.hala.feature.premium.data.BillingManager(applicationContext)
        // تحقّق الشراء يمرّ عبر الخادم — لا نثق بالعميل
        billingManager.purchaseVerifier = { purchase ->
            val plan = purchase.products
                .firstNotNullOfOrNull { com.chathala.hala.feature.premium.data.PremiumPlan.fromProductId(it) }
            if (plan != null) {
                subscriptionRepository.verifyGooglePurchase(purchase.purchaseToken, plan)
            } else false
        }

        // بوابة الإعلانات تتبع حالة الاشتراك — لا إعلانات للمشتركين
        var lastPremium: Boolean? = null
        userRepository.currentUser
            .onEach { user ->
                // حدّ القصص يتبع الاشتراك (3 ↔ 10) — نعيد قراءته عند تغيّره
                val premium = user?.isPremium
                if (premium != null && lastPremium != null && premium != lastPremium) storyManager.onPremiumChanged()
                lastPremium = premium
                com.chathala.hala.core.ads.AdGate.update(user)
                com.chathala.hala.feature.push.InAppAlerts.setCurrentUser(user?.id)
                // استرجاع صامت للمشتريات عند أول معرفة بالمستخدم (جهاز جديد /
                // إعادة تثبيت): connect() يستدعي restorePurchases() بعد الاتصال،
                // والتحقق يمرّ بالخادم فيحتاج جلسة — لذا ننتظر user != null.
                // آمن للتكرار: connect() يعود فوراً إن كان العميل جاهزاً.
                if (user != null) billingManager.connect()
            }
            .launchIn(appScope)

        // الشريط الداخلي يتبع مفتاح «إظهار نصّ الرسالة» للحساب الحالي
        userRepository.currentUser
            .map { it?.id }
            .distinctUntilChanged()
            .flatMapLatest { id -> if (id == null) flowOf(false) else appPreferences.showMessageTextInAlerts(id) }
            .onEach(com.chathala.hala.feature.push.InAppAlerts::setShowMessageText)
            .launchIn(appScope)

        HalaNotificationChannels.registerAll(this)

        // الاستجابة لطلب السيرفر بتحديث FCM token (عند connect لـ Socket)
        socket.incoming
            .onEach { event ->
                if (event is SocketEvent.NewMessage) {
                    com.chathala.hala.feature.push.InAppAlerts.onNewMessage(event.json)
                }
                if (event is SocketEvent.RequestFcmToken) {
                    runCatching { deviceTokenRepository.ensureSynced() }
                }
            }
            .launchIn(appScope)
    }
}
