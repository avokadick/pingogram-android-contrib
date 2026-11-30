package dev.kyralabs.pingogram

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import dagger.hilt.android.HiltAndroidApp
import dev.kyralabs.pingogram.background.BackgroundConnection
import dev.kyralabs.pingogram.background.TransfersController
import dev.kyralabs.pingogram.core.common.ApplicationScope
import dev.kyralabs.pingogram.core.data.backup.SignInRestoreOffer
import dev.kyralabs.pingogram.core.data.di.Accounts
import dev.kyralabs.pingogram.core.data.diagnostics.CrashRecorder
import dev.kyralabs.pingogram.core.data.repository.ChatWallpaperThemeSeeds
import dev.kyralabs.pingogram.core.data.repository.ProxyAutoSwitch
import dev.kyralabs.pingogram.core.data.repository.ProxyMirror
import dev.kyralabs.pingogram.core.domain.repository.MessageRepository
import dev.kyralabs.pingogram.core.notifications.AutomaticBackups
import dev.kyralabs.pingogram.core.notifications.BirthdayReminderAlarms
import dev.kyralabs.pingogram.core.notifications.DailyDigestSchedule
import dev.kyralabs.pingogram.core.notifications.KeywordAlertNotifier
import dev.kyralabs.pingogram.core.notifications.NotificationRenderer
import dev.kyralabs.pingogram.core.notifications.ReminderAlarms
import dev.kyralabs.pingogram.core.notifications.ShareTargetShortcuts
import dev.kyralabs.pingogram.core.notifications.StorageOptimization
import dev.kyralabs.pingogram.core.tdlib.TdlibClient
import dev.kyralabs.pingogram.core.ui.theme.warmUpGoogleSansFlex
import dev.kyralabs.pingogram.feature.calls.Calls
import dev.kyralabs.pingogram.feature.miniapp.web.MiniAppProfiles
import dev.kyralabs.pingogram.startup.FirstFrameSettings
import dev.kyralabs.pingogram.startup.StartupTrace
import dev.kyralabs.pingogram.startup.asyncTraceSection
import dev.kyralabs.pingogram.ui.NavigationLabelWidths
import dev.kyralabs.pingogram.widget.ConversationWidgetUpdater
import dev.kyralabs.pingogram.widget.RecentChatsWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class PingogramApplication :
    Application(),
    SingletonImageLoader.Factory,
    Configuration.Provider {
    @Inject
    lateinit var tdlibClient: TdlibClient

    /**
     * The accounts' graphs (`docs/adr/0031-multiple-accounts.md`). Making an account's caches subscribes each to
     * TDLib's updates; TDLib introduces each user and chat only once, and its updates are not replayed, so this happens
     * before [tdlibClient] starts. Hilt injects both fields in `super.onCreate()`.
     */
    @Inject
    lateinit var accounts: Accounts

    /** Shows TDLib's notifications in every process, the ones a notification action starts too. */
    @Inject
    lateinit var notificationRenderer: dagger.Lazy<NotificationRenderer>

    /** Offers the most recent chats in the system's share sheet (Direct Share targets, FR-N2). */
    @Inject
    lateinit var shareTargetShortcuts: dagger.Lazy<ShareTargetShortcuts>

    /** Keeps the home screen widget of recent chats current while one is placed. */
    @Inject
    lateinit var recentChatsWidgetUpdater: dagger.Lazy<RecentChatsWidgetUpdater>

    /** Keeps the Conversation widgets (board 33) current while one is placed. */
    @Inject
    lateinit var conversationWidgetUpdater: dagger.Lazy<ConversationWidgetUpdater>

    /** Schedules each account's weekly clean-up of TDLib's files (docs/PERFORMANCE.md §3). */
    @Inject
    lateinit var storageOptimization: dagger.Lazy<StorageOptimization>

    /** Schedules the backups that write themselves (docs/adr/0039-local-backup-and-restore.md). */
    @Inject
    lateinit var automaticBackups: dagger.Lazy<AutomaticBackups>

    /** Keeps the rings of the message reminders scheduled, for every account (the owner's board 29). */
    @Inject
    lateinit var reminderAlarms: dagger.Lazy<ReminderAlarms>

    /** Keeps the rings of the birthday reminders scheduled, for every account (`REQUIREMENTS.md` FR-X18). */
    @Inject
    lateinit var birthdayReminderAlarms: dagger.Lazy<BirthdayReminderAlarms>

    /** Keeps the Daily digest scheduled while the user has it on (`REQUIREMENTS.md` FR-X23). */
    @Inject
    lateinit var dailyDigestSchedule: dagger.Lazy<DailyDigestSchedule>

    /** Posts the keyword alerts of muted chats, for every account (the owner's board 30). */
    @Inject
    lateinit var keywordAlertNotifier: dagger.Lazy<KeywordAlertNotifier>

    /** Gives every account the proxies of the active one, and each change to them (docs/adr/0027-proxies.md). */
    @Inject
    lateinit var proxyMirror: dagger.Lazy<ProxyMirror>

    /** Switches to a working proxy when the one in use fails, while the user asks it to (REQUIREMENTS.md FR-X27). */
    @Inject
    lateinit var proxyAutoSwitch: dagger.Lazy<ProxyAutoSwitch>

    /** Keeps the active account's chat wallpaper seeds for the app's colors (docs/adr/0045). */
    @Inject
    lateinit var chatWallpaperThemeSeeds: dagger.Lazy<ChatWallpaperThemeSeeds>

    /** Deletes the Mini Apps' WebView profile of each account that leaves the device (docs/adr/0044 point 7). */
    @Inject
    lateinit var miniAppProfiles: dagger.Lazy<MiniAppProfiles>

    /** Has the chat list offer to restore a backup after each sign-in (docs/adr/0039-local-backup-and-restore.md). */
    @Inject
    lateinit var signInRestoreOffer: dagger.Lazy<SignInRestoreOffer>

    /** Keeps new messages arriving in the background as far as the flavor can: "Keep connected" (foss), FCM (gms). */
    @Inject
    lateinit var backgroundConnection: dagger.Lazy<BackgroundConnection>

    /** Keeps the app running while the files the user sends and downloads are on their way (FR-N4). */
    @Inject
    lateinit var transfersController: dagger.Lazy<TransfersController>

    /** Rings for incoming calls and runs the user's call, in every process (FR-V1). */
    @Inject
    lateinit var calls: dagger.Lazy<Calls>

    /** Creates the workers with Hilt (notification actions, transfers); WorkManager asks for it when first used. */
    @Inject
    lateinit var workerFactory: dagger.Lazy<HiltWorkerFactory>

    /** Coil's image loader (`ImageLoaderModule`), created when Coil first asks for it in [newImageLoader]. */
    @Inject
    lateinit var imageLoader: dagger.Lazy<ImageLoader>

    /** Its history of chats nobody looks at goes when Android asks for memory back ([onTrimMemory]). */
    @Inject
    lateinit var messageRepository: dagger.Lazy<MessageRepository>

    /**
     * The settings the splash screen waits for with the passcode lock's, read as the app starts and kept, so every
     * activity finds them in memory (docs/PERFORMANCE.md §2). Lazy: made off the main thread.
     */
    @Inject
    lateinit var firstFrameSettings: dagger.Lazy<FirstFrameSettings>

    /** Where work that must not hold up the first frame runs: the `Default` dispatcher. */
    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    /**
     * Never called on a device. Robolectric calls it as each test ends: the work this application started on
     * [applicationScope] is cancelled with it. Cancelling cannot stop a call already under way that does not suspend,
     * such as a repository registering with Android as it is made, so the only tests that run on this application
     * (`PingogramApplicationTest`) also wait for that work to end; every other test runs on a plain `Application`.
     */
    override fun onTerminate() {
        if (::applicationScope.isInitialized) applicationScope.cancel()
        super.onTerminate()
    }

    override fun onCreate() {
        // Keeps the last crash on the device for "Send feedback", which the user shares themselves; first, so a crash
        // while the app starts is kept too.
        CrashRecorder(this).install()
        // Injects the fields: TDLib's client and the caching repositories, which subscribe to its updates now; the rest
        // is lazy, made by startInBackground.
        StartupTrace.section(StartupTrace.INJECT) {
            super.onCreate()
            accounts.start()
        }
        // Creates the TDLib client and sends its parameters on a background dispatcher; returns immediately. First, as
        // soon as the caches above subscribe to its updates, which have no replay: TDLib opening its database is the
        // longest step of a cold start (docs/PERFORMANCE.md §2), and the work below must not take the dispatcher first.
        StartupTrace.section(StartupTrace.TDLIB_START) { tdlibClient.start() }
        // Reads the settings file while the activity is created, once per process: the splash screen waits for it
        // (main.awaitSettings).
        applicationScope.launch {
            asyncTraceSection(StartupTrace.READ_SETTINGS) {
                val settings = firstFrameSettings.get()
                settings.appearance.first { it != null }
                settings.screenPrivacy.first { it != null }
            }
        }
        // Parses the font and makes its typefaces while the activity is created, instead of in the first frame, then
        // measures the navigation bar's labels with them, which the first frame would otherwise do.
        applicationScope.launch {
            warmUpGoogleSansFlex(this@PingogramApplication)
            NavigationLabelWidths.warmUp(this@PingogramApplication)
        }
        startInBackground()
    }

    /**
     * Makes and starts what follows TDLib's state in every process, on the `Default` dispatcher, off the main thread
     * and out of the way of the activity (docs/PERFORMANCE.md §2). Each follows a repository that keeps TDLib's state
     * (a `TdlibUpdateCache`), so starting a little after TDLib loses nothing: an incoming call still rings, a
     * restored notification still shows.
     */
    private fun startInBackground() {
        applicationScope.launch {
            StartupTrace.section(StartupTrace.STARTERS) {
                // Creates the notification channels and follows TDLib's notifications.
                notificationRenderer.get().start()
                // Follows TDLib's calls: an incoming call rings from the first update on.
                calls.get().start()
                // Sends TDLib the network type once it has its parameters, and again at every new network.
                accounts.firstAccount.component
                    .networkTypeReporter()
                    .start()
                // foss: starts or stops the "Keep connected" service as its setting and the login change; gms:
                // registers the push token with Telegram at every login and deletes it at logout.
                backgroundConnection.get().start()
                // Starts the transfers' foreground service while the user's uploads and downloads run.
                transfersController.get().start()
                // Publishes the most recent chats as conversation shortcuts the share sheet lists, while logged in.
                shareTargetShortcuts.get().start()
                // Redraws the home screen widget when the chats change, only while a widget is placed.
                recentChatsWidgetUpdater.get().start()
                conversationWidgetUpdater.get().start()
                // Schedules each logged-in account's weekly clean-up of TDLib's files, a few seconds after the start.
                storageOptimization.get().start()
                // Schedules the automatic backups as the user chose, a few seconds after the start as well.
                automaticBackups.get().start()
                // Schedules the message and birthday reminders' rings, a few seconds after the start too.
                reminderAlarms.get().start()
                birthdayReminderAlarms.get().start()
                // Schedules the Daily digest while it is on, a few seconds after the start as well.
                dailyDigestSchedule.get().start()
                // Posts a notification for each new keyword match of a muted chat, while the setting asks for it.
                keywordAlertNotifier.get().start()
                // Offers to restore a backup once an account that asked for a login is ready.
                signInRestoreOffer.get().start()
                // Brings each account's proxies in step with the active account's, a new account's too.
                proxyMirror.get().start()
                // Tries the user's other proxies once the one in use has been connecting for a while, if asked to.
                proxyAutoSwitch.get().start()
                // Keeps the active account's chat wallpaper seeds, for the app's colors when they come from it.
                chatWallpaperThemeSeeds.get().start()
                // Deletes the Mini Apps' WebView profile of an account that left the device, and of each that leaves.
                miniAppProfiles.get().start()
            }
        }
    }

    /**
     * Once the app's screens are out of sight, and whenever Android runs short of memory after that, the history of the
     * chats no screen shows is dropped (docs/PERFORMANCE.md §3); TDLib's database gives it back at once when a chat
     * opens again. Coil trims its own memory cache.
     */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) messageRepository.get().trimMemory()
    }

    /**
     * WorkManager's configuration, read when it is first used rather than at startup: the manifest removes its
     * initializer, so the process starts without it (docs/PERFORMANCE.md §2).
     */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory.get()).build()

    /** Called by Coil, once, when the first image is shown. */
    override fun newImageLoader(context: PlatformContext): ImageLoader = imageLoader.get()
}
