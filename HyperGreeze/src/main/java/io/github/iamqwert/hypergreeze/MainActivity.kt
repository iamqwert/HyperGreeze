package io.github.iamqwert.hypergreeze

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.activity.ComponentActivity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.widget.Toast
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.View
import android.view.WindowManager
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import io.github.iamqwert.hypergreeze.nav.Navigator
import io.github.iamqwert.hypergreeze.nav.Route
import io.github.iamqwert.hypergreeze.nav.rememberMaterialExpressiveNavTransition
import io.github.iamqwert.hypergreeze.theme.AppPalette
import io.github.iamqwert.hypergreeze.theme.HyperGreezeTheme
import io.github.iamqwert.hypergreeze.theme.ThemeEngine
import io.github.iamqwert.hypergreeze.theme.ThemePrefs
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.theme.UiStyle
import io.github.iamqwert.hypergreeze.theme.ThemeSupport
import io.github.iamqwert.hypergreeze.ui.AboutActions
import io.github.iamqwert.hypergreeze.ui.AboutScreen
import io.github.iamqwert.hypergreeze.ui.AboutTabScreen
import io.github.iamqwert.hypergreeze.ui.AppListSelection
import io.github.iamqwert.hypergreeze.ui.AppListStore
import io.github.iamqwert.hypergreeze.ui.DefaultTopAppBarTitleAlpha
import io.github.iamqwert.hypergreeze.ui.ThemeSettingsScreen
import io.github.iamqwert.hypergreeze.ui.HomeShell
import io.github.iamqwert.hypergreeze.records.RecordsScreen
import io.github.iamqwert.hypergreeze.ui.HomeTab
import io.github.iamqwert.hypergreeze.ui.InstantNavTransition
import io.github.iamqwert.hypergreeze.ui.LicensesScreen
import io.github.iamqwert.hypergreeze.ui.LocalTopAppBarCenterObstructionStart
import io.github.iamqwert.hypergreeze.ui.LocalTopAppBarTitleAlpha
import io.github.iamqwert.hypergreeze.ui.LocalTopBarStartInset
import io.github.iamqwert.hypergreeze.ui.LocalTopLayer
import io.github.iamqwert.hypergreeze.ui.LocalUseGlassNavigationRail
import io.github.iamqwert.hypergreeze.ui.MiuixHomeShell
import io.github.iamqwert.hypergreeze.ui.MainActions
import io.github.iamqwert.hypergreeze.ui.MainScreen
import io.github.iamqwert.hypergreeze.ui.MainTopBarState
import io.github.iamqwert.hypergreeze.ui.ModuleStatusScreen
import io.github.iamqwert.hypergreeze.ui.OverflowState
import io.github.iamqwert.hypergreeze.ui.PageBackdropBox
import io.github.iamqwert.hypergreeze.ui.TopLayerHost
import io.github.iamqwert.hypergreeze.ui.TopLayerState
import io.github.iamqwert.hypergreeze.ui.isMiuixBlurActive
import io.github.iamqwert.hypergreeze.ui.miuixGlassIcon
import io.github.iamqwert.hypergreeze.ui.rememberMiuixSurfaceBackdrop
import io.github.iamqwert.hypergreeze.ui.shouldExpandGlassNavigationRail
import io.github.iamqwert.hypergreeze.ui.shouldUseGlassNavigationRail
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import java.util.concurrent.atomic.AtomicInteger
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import io.github.iamqwert.hypergreeze.theme.AppearanceState
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Settings screen: pick which apps FCM may wake / auto-launch.
 * MD3-inspired card list; search + overflow (FCM-supported / MiPush / system
 * apps) in the top bar; FAB opens GMS FCM diagnostics.
 */
class MainActivity : ComponentActivity() {

    private val allApps = ArrayList<AppListStore.AppEntry>()
    /** Snapshot list the rows compose from; mutate here to recompose. */
    private val filteredApps = mutableStateListOf<AppListStore.AppEntry>()

    /** Per-package row icons loaded off-thread; each landing recomposes only its row. */
    private val iconsByPkg = androidx.compose.runtime.mutableStateMapOf<String, android.graphics.drawable.Drawable?>()
    private var allowlist: Set<String> = HashSet()

    // Auto-check mirror of the hook's widen rule; reconciled with the remote pair
    // on reload and recomputed on load/reload.
    private var autoCheckEnabled = false
    private var autoCheckBaseline: Set<String>? = null

    /** Virtually checked FCM apps; separate from [allowlist] so unchecking pins them into the baseline. */
    private var autoCheckedVirtual: Set<String> = emptySet()

    /** Row icons: the only piece of the old adapter that survived. */
    private var store: AppListStore? = null

    /** Multi-select staging set. Applied to the allowlist only by a batch action. */
    private val selectedPkgs = LinkedHashSet<String>()

    /** Compose reads these; every UI change goes through [pushUiState]. */
    private var topBarState by mutableStateOf(MainTopBarState(title = ""))
    private var multiSelectUi by mutableStateOf(false)
    private var selectedUi by mutableStateOf<Set<String>>(emptySet())

    /** M3 feedback line; owned here since every message originates here. */
    private val snackbarHostState = SnackbarHostState()

    /** Mirrors the current look for non-composable [showMessage]; Miuix hosts no snackbar. */
    private var miuixFeedbackNow = false

    /** Coroutine scope for queued messages, cancelled with the Activity. */
    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Pull-to-refresh is showing its indicator; the scan owns when it stops. */
    private var refreshing by mutableStateOf(false)

    /** Live search text; Compose state so it survives the field leaving composition. */
    private var currentQuery by mutableStateOf("")
    /** The Compose host; TalkBack announcements need a real View. */
    private var appListHost: View? = null
    private var backInvokedCallback: OnBackInvokedCallback? = null
    private var searching = false
    private var multiSelectMode = false

    /** Once multi-select is shown or used, the tip never nags again. */
    private var multiSelectKnown = false

    /** Start of the current burst of adds, and how many it holds (see RAPID_CHECK_*). */
    private var rapidCheckStartMs: Long = 0
    private var rapidCheckCount = 0

    /** True only after the first full package scan — blocks empty-list toasts while loading. */
    private var packagesReady = false
    private var showSystemApps = false

    /** Empty-list message is delayed and cancelled if a rescan fills the list. */
    private val emptyListMessageRunnable = Runnable {
        emptyListMessagePosted = false
        if (!packagesReady || currentQuery.isNotEmpty()) return@Runnable
        if (filteredApps.isNotEmpty() || allApps.isEmpty()) return@Runnable
        if (!excludeMiPushApps) return@Runnable
        showMessage(getString(R.string.no_apps_found))
    }
    private var emptyListMessagePosted = false

    /** Overflow: when true, apps that carry MiPush are left out of the list. */
    private var excludeMiPushApps = false

    private val xposedService: XposedService?
        get() = boundService

    /**
     * The M3 bottom-nav verdict on the module: true once the libxposed service
     * has bound. The framework hands the service to an enabled module in scope and
     * to nothing else, so the binding *is* the activation signal — the same
     * answer the module-status tab shows.
     *
     * Reads the process-level cache: the libxposed helper hands its binder to a
     * listener exactly once and never re-delivers it, so an Activity recreated
     * by a configuration change (dark-mode toggle) that only re-registered its
     * own listener would wait forever and show 未激活. The cache restores the
     * verdict the instant the new instance composes.
     */
    private var moduleActive by mutableStateOf(boundService != null)

    /** Bound service API level; 0 hides the status badge. */
    private var moduleApiVersion by mutableIntStateOf(boundService?.apiVersion ?: 0)

    /** Framework version string shown in the home device rows; empty when unbound. */
    private var moduleManagerVersion by mutableStateOf(boundService.let { service ->
        if (service == null) "" else runCatching {
            "${service.frameworkVersion} (${service.frameworkVersionCode})"
        }.getOrDefault("")
    })

    /** Bottom-nav selection; survives config rebuilds and background process death. */
    private var homeTab by mutableStateOf(HomeTab.Modules)

    /** Compose state because [AppPages] re-stamps entries when this flips. */
    private var predictiveBack by mutableStateOf(true)

    /** The single write path for [homeTab] plus the process-level [retainedTab]. */
    private fun selectTab(tab: HomeTab) {
        homeTab = tab
        retainedTab = tab
    }

    /** Settings tab feedback host and its Activity-bound capabilities. */
    private val settingsSnackbarHostState = SnackbarHostState()
    private lateinit var aboutDelegate: AboutDelegate

    /** Live page stack, used by non-composition paths (shortcut relaunch drops sub-pages). */
    private var navigator: Navigator? = null

    /** The module's own version, for the status tab's hero card. */
    private var moduleVersionName = ""
    private var moduleVersionCode = 0L

    /** The settings tab's update-row subtitle, computed once at creation. */
    private var settingsVersionLine = ""

    /** The about page hero's release tag ("v4.8.0 (61)"), computed once. */
    private var settingsVersionTag = ""

    /** Palette this activity was painted with; a mismatch on resume = repaint. */
    private var appliedPalette: AppPalette? = null

    /** Main-thread handler used to coalesce filtering while the user types. */
    private val uiHandler = Handler(Looper.getMainLooper())
    private var pendingFilter: Runnable? = null

    /** Scan generation; stale scans finishing late are dropped. */
    private val appScanGeneration = AtomicInteger()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(ThemeSupport.attach(newBase))
    }

    private var lastConfigLocales: android.os.LocaleList? = null

    // Handled in place (configChanges): only bump AppLocale when locales changed.
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val newLocales = newConfig.locales
        if (lastConfigLocales != newLocales) {
            lastConfigLocales = newLocales
            AppLocale.onLocaleConfigChanged()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lastConfigLocales = resources.configuration.locales
        LauncherIcon.syncSplashScreenTheme(this)
        splashScreen.setOnExitAnimationListener { splashView ->
            val interpolator = AccelerateDecelerateInterpolator()
            splashView.iconView?.animate()
                ?.scaleX(1.08f)
                ?.scaleY(1.08f)
                ?.alpha(0f)
                ?.setDuration(220L)
                ?.setInterpolator(interpolator)
                ?.start()
            splashView.animate()
                .alpha(0f)
                .setDuration(220L)
                .setInterpolator(interpolator)
                .withEndAction { splashView.remove() }
                .start()
        }
        ThemeSupport.onCreate(this)
        appliedPalette = ThemeEngine.palette(this)
        // Saved state first, then process-level retainedTab, then configured start tab.
        val savedTab = savedInstanceState?.getString(KEY_STATE_TAB)
            ?.let { name -> HomeTab.entries.firstOrNull { it.name == name } }
        val configuredStartTab = HomeTab.entries.getOrElse(ThemePrefs.startTab(this)) {
            HomeTab.Modules
        }
        homeTab = savedTab ?: retainedTab ?: configuredStartTab

        // The settings tab's Activity-bound half (update check, links). Must
        // exist before the window is STARTED.
        aboutDelegate = AboutDelegate(this, ::showSettingsMessage)
        try {
            val info = packageManager.getPackageInfo(packageName, 0)
            moduleVersionName = info.versionName ?: ""
            moduleVersionCode = info.longVersionCode
        } catch (t: Throwable) {
            Log.w(TAG_UI, "Cannot read own package info", t)
        }
        settingsVersionLine = aboutDelegate.versionLine()
        settingsVersionTag = aboutDelegate.versionTag()
        // Icons arrive off-thread in coalesced batches, each recomposing only its rows.
        store = AppListStore(this) { batch ->
            batch.forEach { (pkg, drawable) -> iconsByPkg[pkg] = drawable }
        }

        // Seed UI order from the local cache so allowlisted apps sit on top
        // immediately, before libxposed remote prefs bind.
        allowlist = Prefs.readLocalAllowlist(this)

        // First launch: the list only ever holds push-capable apps (the scan
        // queries the manifest-declared push actions), so the former
        // "show supported apps" filter lost its object and is gone.
        // On by default: an app that carries MiPush is already reachable through
        // the vendor channel, so offering it for the FCM wake list by default
        // would push the user toward work the module does not need to do. The
        // MiPush badge is still shown on a row the user deliberately surfaces by
        // unchecking the filter, so the tag stays discoverable.
        excludeMiPushApps = getSharedPreferences(Prefs.LOCAL_PREFS, MODE_PRIVATE)
            .getBoolean(Prefs.KEY_EXCLUDE_MIPUSH, true)
        // Off by default. Must come from SharedPreferences, not only from
        // onSaveInstanceState: that bundle survives a config change or a
        // system-initiated process death, but **not** a swipe-away from
        // Recents, so the checkbox used to reset on every relaunch — and took
        // the GMS row with it, which is the one row the screen exists for.
        showSystemApps = getSharedPreferences(Prefs.LOCAL_PREFS, MODE_PRIVATE)
            .getBoolean(Prefs.KEY_SHOW_SYSTEM, false)
        // The page stack's own gesture, read before the first composition: the
        // entries are stamped with it as they are built (see [AppPages]).
        predictiveBack = Prefs.readPredictiveBack(this)

        initXposedService()

        // Refresh launcher shortcut icons (MIUI caches static shortcuts).
        ShortcutPublisher.publish(this)

        // Launcher long-press shortcuts (see res/xml/shortcuts.xml).
        handleShortcutIntent(intent)

        installContent()
        // The bar used to get its title from the layout; nothing paints it until
        // the first state push, so do that before anything can be drawn empty.
        pushUiState()

        // Idle at startup, so this is a no-op; kept for symmetry with the state
        // changes below (enterSearch / enterMultiSelect ...).
        updateBackCallback()

        // Read back what a configuration change would otherwise drop — search
        // text and an in-progress batch selection — before the list is built.
        restoreUiState(savedInstanceState)

        if (!restoreAppListFromCache()) {
            loadApps()
        }
        startUpdateCheck()
    }

    /** Host the page in one Compose tree; all state in, all events out. */
    private fun installContent() {
        val host = ComposeView(this)
        appListHost = host
        setContentView(host)
        host.setContent {
            HyperGreezeTheme {
                // The feedback style follows the shell: Miuix acknowledges with
                // the system toast (its Scaffold hosts no snackbar), Material
                // with the page's own bar. Read here, in composition —
                // [showMessage] is a plain function and cannot read this itself.
                miuixFeedbackNow = LocalUiStyle.current.isMiuixBased
                AppPages()
            }
        }
    }

    /**
     * Every page in one [NavDisplay] stack, so the page underneath stays drawn
     * during back gestures and the settle. One location so an appearance switch
     * does not rebuild the display and drop the current page.
     */
    @Composable
    private fun AppPages() {
        val backStack = rememberNavBackStack<Route>(Route.Main)
        val pages = remember { Navigator(backStack) }
        SideEffect { navigator = pages }

        val miuix = LocalUiStyle.current.isMiuixBased
        val useGlassRail = miuix && shouldUseGlassNavigationRail()
        val expandSidebar = shouldExpandGlassNavigationRail()
        val sidebarState = rememberGlassNavigationRailState(initialExpanded = expandSidebar)
        LaunchedEffect(expandSidebar) { sidebarState.expanded = expandSidebar }

        var suppressNavTransition by remember { mutableStateOf(false) }
        LaunchedEffect(backStack.size, backStack.lastOrNull()) {
            if (suppressNavTransition) {
                delay(50L)
                suppressNavTransition = false
            }
        }

        // What fills the strip the covered page's parallax vacates — the colour
        // the system's own window transition would have shown through, read off
        // the surrounding theme, which is this display's parent.
        val backdrop =
            if (miuix) MiuixTheme.colorScheme.surface else MaterialTheme.colorScheme.background
        // Read off the window insets, like the library's own effect does.
        // Wide-screen and multi-window layouts keep 0dp corner clip radius.
        val systemCorner = if (useGlassRail || isInMultiWindowMode) 0.dp else rememberNavSystemCornerRadius()
        // Miuix keeps its own default transition untouched (unless jumping via sidebar);
        // Material uses Material 3 Expressive spring-driven Shared Axis + Predictive Back.
        val m3Transition = rememberMaterialExpressiveNavTransition()
        val navTransition = when {
            miuix && suppressNavTransition -> InstantNavTransition
            miuix -> NavTransitions.MiuixDefault
            else -> m3Transition
        }
        val enableSwipeBack by AppearanceState.enableSwipeBack
        val swipeBackDirection = when {
            !enableSwipeBack -> NavSwipeDirection.None
            LocalLayoutDirection.current == LayoutDirection.Rtl -> NavSwipeDirection.RightToLeft
            else -> NavSwipeDirection.LeftToRight
        }
        val primaryTitleAlpha: () -> Float = remember(useGlassRail, sidebarState) {
            if (useGlassRail) {
                { sidebarState.progress }
            } else {
                DefaultTopAppBarTitleAlpha
            }
        }
        val topBarStartInset: () -> Dp = remember(useGlassRail, sidebarState) {
            if (useGlassRail) {
                { (GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth) * sidebarState.progress }
            } else {
                { 0.dp }
            }
        }
        val centerObstructionStart = if (
            useGlassRail && !sidebarState.expanded && sidebarState.collapsedWidth > 0.dp
        ) {
            sidebarState.collapsedStart
        } else {
            Dp.Unspecified
        }

        val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
        val displayEffects = NavDisplayEffects(
            cornerClipRadius = if (!miuix && systemCorner <= 0.dp) 28.dp else systemCorner,
            cornerClipMode = if (miuix) NavCornerClipMode.Leading else NavCornerClipMode.All,
            blockInputDuringTransition = miuix,
            backdropColor = backdrop,
            dimAmount = when {
                miuix -> 0.32f
                isDarkTheme -> 0.5f
                else -> 0.2f
            },
        )

        val topLayer = remember { TopLayerState() }
        val blurActive = miuix && isMiuixBlurActive()
        val sidebarBackdrop = if (useGlassRail) rememberMiuixSurfaceBackdrop(blurActive) else null
        // Keep NavDisplay at one unconditional slot inside the root scaffold: moving it
        // across the Miuix/Material SubcomposeLayout boundary crashes Compose Runtime.
        MiuixScaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0.dp),
            popupHost = { if (miuix) MiuixPopupHost() },
        ) {
            CompositionLocalProvider(
                LocalTopLayer provides if (miuix) topLayer else null,
                LocalUseGlassNavigationRail provides useGlassRail,
                LocalTopBarStartInset provides topBarStartInset,
                LocalTopAppBarTitleAlpha provides DefaultTopAppBarTitleAlpha,
                LocalTopAppBarCenterObstructionStart provides centerObstructionStart,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    PageBackdropBox(enabled = miuix) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (sidebarBackdrop != null) {
                                        Modifier.layerBackdrop(sidebarBackdrop)
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            NavDisplay(
                                backStack = backStack,
                                onBack = { pages.pop() },
                                transition = navTransition,
                                effects = displayEffects,
                            ) {
                                entry<Route.Main> {
                                    CompositionLocalProvider(
                                        LocalTopAppBarTitleAlpha provides primaryTitleAlpha,
                                        LocalTopAppBarCenterObstructionStart provides Dp.Unspecified,
                                    ) {
                                        HomeRoot(pages)
                                    }
                                }
                                entry<Route.About>(swipeDismiss = swipeBackDirection) { AboutPage(pages) }
                                entry<Route.Licenses>(swipeDismiss = swipeBackDirection) { LicensesScreen(onBack = { pages.pop() }) }
                                entry<Route.ThemeSettings>(swipeDismiss = swipeBackDirection) {
                                    ThemeSettingsScreen(
                                        onBack = { pages.pop() },
                                        onAppearanceChange = aboutDelegate::applyAppearanceChange,
                                        onPredictiveBackChange = { enabled -> predictiveBack = enabled }
                                    )
                                }
                            }
                        }
                        if (useGlassRail) {
                            val railItems = HomeTab.entries.map { tab ->
                                GlassNavigationItem(
                                    icon = tab.miuixGlassIcon,
                                    label = stringResource(tab.titleRes),
                                )
                            }
                            val onMainRoute = backStack.lastOrNull() is Route.Main
                            GlassNavigationRail(
                                items = railItems,
                                selectedIndex = if (onMainRoute) homeTab.ordinal else -1,
                                onSelect = { index ->
                                    val target = HomeTab.entries[index]
                                    if (!onMainRoute) {
                                        suppressNavTransition = true
                                        pages.popToMain()
                                    }
                                    selectTab(target)
                                },
                                backdrop = sidebarBackdrop,
                                state = sidebarState,
                            )
                        }
                    }
                    if (miuix) {
                        TopLayerHost(topLayer)
                    }
                }
            }
        }
        // 预测性返回 only toggles the follow-finger preview: the library's back handler
        // has no off switch, so when disabled a plain handler composed after the NavDisplay
        // takes the gesture first. Must be called unconditionally (composition order matters).
        val plainBackState = rememberNavigationEventState(NavigationEventInfo.None)
        NavigationBackHandler(
            state = plainBackState,
            isBackEnabled = !predictiveBack,
            onBackCompleted = {
                when {
                    multiSelectMode -> exitMultiSelect()
                    searching -> exitSearch()
                    backStack.size > 1 -> pages.pop()
                    else -> finish()
                }
            }
        )
    }

    /** The home in whichever look: bottom navigation with three shared tab pages. */
    @Composable
    private fun HomeRoot(pages: Navigator) {
        val tabContent: @Composable (HomeTab) -> Unit = { tab ->
            when (tab) {
                HomeTab.Modules -> ModuleStatusScreen(
                    active = moduleActive,
                    apiVersion = moduleApiVersion,
                    managerVersion = moduleManagerVersion,
                    versionName = moduleVersionName,
                    versionCode = moduleVersionCode,
                    onDiagnostics = { openFcmDiagnostics() },
                    onAbout = {
                        // A real page, like licences: it slides in over the home
                        // and the home stays underneath it, so its predictive back
                        // reveals the page itself rather than a picture of one.
                        pages.push(Route.About)
                    },
                    onCheckUpdate = aboutDelegate::checkForUpdates,
                    onUpdateOpen = aboutDelegate::openPendingUpdate,
                    onRecheck = { recheckModuleActive() },
                )
                HomeTab.Apps -> AppListTab()
                HomeTab.Records -> RecordsScreen(
                    // Polling is the page's own business, but only while it is
                    // the tab on screen: the pager keeps its neighbours composed.
                    active = homeTab == HomeTab.Records,
                    moduleActive = moduleActive,
                    // Same string the status tab lists; the records export states
                    // it so a report can be matched to a framework API generation.
                    managerVersion = moduleManagerVersion,
                    onOpenStatus = { selectTab(HomeTab.Modules) }
                )
                HomeTab.Settings -> SettingsTab(pages)
            }
        }
        if (LocalUiStyle.current.isMiuixBased) {
            MiuixHomeShell(
                selected = homeTab,
                onSelect = { selectTab(it) },
                content = tabContent
            )
            return
        }
        HomeShell(
            selected = homeTab,
            onSelect = { selectTab(it) },
            content = tabContent
        )
    }

    /** The allowlist page — the home's「应用」tab under either look. */
    @Composable
    private fun AppListTab() {
        MainScreen(
            topBarState = topBarState,
            actions = MainActions(
                onBack = { if (multiSelectMode) exitMultiSelect() else exitSearch() },
                onSearch = { enterSearch() },
                onStartMultiSelect = { enterMultiSelect(null) },
                onExitMultiSelect = { exitMultiSelect() },
                // Staging actions: apply only the selected rows, leave the rest alone.
                onBatchAdd = { applyBatchAllowlist(add = true) },
                onBatchRemove = { applyBatchAllowlist(add = false) },
                onSelectAll = { toggleSelectAllVisible() },
                onToggleShowSystemApps = { toggleOverflowShowSystemApps() },
                onToggleExcludeMiPush = { toggleOverflowExcludeMiPush() }
            ),
            // The field reads the query from this state, so no view
            // hand-off is needed: whatever currentQuery holds when the
            // bar composes (including a restore across a rotation) is
            // what it shows.
            query = currentQuery,
            onQueryChange = { onQueryTextChange(it) },
            apps = filteredApps,
            multiSelect = multiSelectUi,
            selected = selectedUi,
            onRowClick = { handleRowTap(it) },
            onRowLongClick = { handleRowLongPress(it) },
            onRowDragSelect = { selectPackage(it) },
            loadIcon = { store?.loadIcon(it) },
            icons = iconsByPkg,
            refreshing = refreshing,
            onRefresh = { refreshing = true; loadApps() },
            snackbarHostState = snackbarHostState
        )
    }

    /** Settings tab: [AboutScreen] without back or the「关于」section (its own tab). */
    @Composable
    private fun SettingsTab(pages: Navigator) {
        AboutScreen(
            onBack = {},
            showBack = false,
            showProjectSection = false,
            actions = aboutActions(pages),
            snackbarHostState = settingsSnackbarHostState
        )
    }

    /** Shared [AboutActions] for both settings pages. */
    private fun aboutActions(pages: Navigator): AboutActions = AboutActions(
        onViewSource = { aboutDelegate.openLink(AboutDelegate.REPO_URL) },
        onHelp = { UiUtils.openUrl(this, AboutDelegate.helpUrl(this)) },
        onLicense = { aboutDelegate.openLink(AboutDelegate.GPL3_URL) },
        onLicenses = { pages.push(Route.Licenses) },
        onThemeSettings = { pages.push(Route.ThemeSettings) },
        onCheckUpdate = aboutDelegate::checkForUpdates,
        onUpdateOpen = aboutDelegate::openPendingUpdate,
        versionLine = settingsVersionLine,
        versionTag = settingsVersionTag,
        onAppearanceChange = aboutDelegate::applyAppearanceChange,
        // One write path: the switch has already persisted the pref; this only
        // moves the live value the page stack reads (see [predictiveBack]).
        onPredictiveBackChange = { enabled -> predictiveBack = enabled }
    )

    /** [Route.About]: [AboutScreen] cut down to hero + project rows; shares the settings feedback line. */
    @Composable
    private fun AboutPage(pages: Navigator) {
        AboutTabScreen(
            onBack = { pages.pop() },
            actions = AboutActions(
                onViewSource = { aboutDelegate.openLink(AboutDelegate.REPO_URL) },
                onHelp = { UiUtils.openUrl(this, AboutDelegate.helpUrl(this)) },
                onLicense = { aboutDelegate.openLink(AboutDelegate.GPL3_URL) },
                onLicenses = { pages.push(Route.Licenses) },
                onCheckUpdate = {},
                onUpdateOpen = {},
                versionLine = settingsVersionLine,
                versionTag = settingsVersionTag,
                onAppearanceChange = aboutDelegate::applyAppearanceChange,
                // The 预测性返回 row lives on the settings tab only, so this page
                // (the 关于 route) has nothing to hand up.
                onPredictiveBackChange = {}
            ),
            snackbarHostState = settingsSnackbarHostState
        )
    }

    /** Feedback line: Material snackbar or Miuix system toast (Miuix hosts no snackbar). */
    private fun showMessage(text: String) {
        if (miuixFeedbackNow) {
            Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
            return
        }
        uiScope.launch {
            // A burst of taps replaces the line rather than queueing behind it.
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(text)
        }
    }

    /** Settings tab feedback line for [AboutDelegate] messages. */
    private fun showSettingsMessage(text: String) {
        if (miuixFeedbackNow) {
            Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
            return
        }
        uiScope.launch {
            settingsSnackbarHostState.currentSnackbarData?.dismiss()
            settingsSnackbarHostState.showSnackbar(text)
        }
    }

    /** Push UI flags into the one bar state object the Compose half reads. */
    private fun pushUiState() {
        multiSelectUi = multiSelectMode
        selectedUi = HashSet(selectedPkgs)
        topBarState = MainTopBarState(
            title = if (multiSelectMode) {
                if (selectedPkgs.isEmpty()) {
                    getString(R.string.batch_ops)
                } else {
                    resources.getQuantityString(
                        R.plurals.selected_count, selectedPkgs.size, selectedPkgs.size
                    )
                }
            } else {
                getString(R.string.settings_title)
            },
            searching = searching,
            multiSelect = multiSelectMode,
            allVisibleSelected = isAllVisibleSelected(),
            overflow = OverflowState(
                showSystemApps, excludeMiPushApps
            )
        )
    }

    /** Re-emit visible rows so they recompose with a changed allowlist state. */
    private fun refreshVisibleRows() {
        if (filteredApps.isEmpty()) {
            return
        }
        val snapshot = filteredApps.toList()
        filteredApps.clear()
        filteredApps.addAll(snapshot)
    }

    /** Normal-mode tap toggles the allowlist; a multi-select tap only stages. */
    private fun handleRowTap(app: AppListStore.AppEntry) {
        // Exempt rows are always acted for, so taps are swallowed here too.
        if (app.exempt) {
            return
        }
        if (multiSelectMode) {
            toggleSelected(app.packageName)
            return
        }
        val next = !app.checked
        app.checked = next
        refreshVisibleRows()
        A11yUtils.announce(
            appListHost,
            getText(if (next) R.string.status_yes else R.string.status_no)
        )
        if (next) {
            allowlist = HashSet(allowlist).also { it.add(app.packageName) }
            // A manually checked row leaves the widening for the real list;
            // keeping it in the virtual set too would blur which list carries
            // it (and an uncheck right after would pin it to the baseline for
            // nothing).
            if (autoCheckedVirtual.contains(app.packageName)) {
                autoCheckedVirtual =
                    HashSet(autoCheckedVirtual).also { it.remove(app.packageName) }
            }
            perhapsAdvertiseMultiSelect()
        } else {
            allowlist = HashSet(allowlist).also { it.remove(app.packageName) }
            // Unchecking a row that only the widening had checked pins the
            // package into the baseline: without the write, the next scan
            // would put the checkbox straight back and the row would argue
            // with the choice the user just made. Baseline membership is
            // permanent, which is exactly what makes this indistinguishable
            // from unchecking a manually checked app.
            if (autoCheckedVirtual.contains(app.packageName)) {
                autoCheckedVirtual =
                    HashSet(autoCheckedVirtual).also { it.remove(app.packageName) }
                val nextBaseline = (autoCheckBaseline ?: emptySet()) + app.packageName
                autoCheckBaseline = nextBaseline
                Prefs.writeAutoCheckBaseline(this, remotePrefs(), nextBaseline)
            }
        }
        updateAllowlist()
        // Stay in place on tap. Order refreshes on pull-to-refresh / reopen.
        for (item in allApps) {
            if (item.packageName == app.packageName) {
                item.checked = next
                break
            }
        }
    }

    private fun handleRowLongPress(app: AppListStore.AppEntry) {
        // Same reason as [handleRowTap]: an exempt row cannot be staged for a
        // batch action, so it must not start a selection either.
        if (app.exempt) {
            return
        }
        if (multiSelectMode) {
            selectPackage(app.packageName)
        } else {
            enterMultiSelect(app.packageName)
        }
    }

    private fun toggleSelected(packageName: String) {
        if (!selectedPkgs.add(packageName)) {
            selectedPkgs.remove(packageName)
        }
        pushUiState()
    }

    /** Long-press drag selection only adds rows passed over; toggling is tap's job. */
    private fun selectPackage(packageName: String) {
        if (selectedPkgs.add(packageName)) {
            pushUiState()
        }
    }

    private fun toggleOverflowShowSystemApps() {
        showSystemApps = !showSystemApps
        getSharedPreferences(Prefs.LOCAL_PREFS, MODE_PRIVATE)
            .edit()
            .putBoolean(Prefs.KEY_SHOW_SYSTEM, showSystemApps)
            .apply()
        pushUiState()
        loadApps()
    }

    private fun toggleOverflowExcludeMiPush() {
        excludeMiPushApps = !excludeMiPushApps
        getSharedPreferences(Prefs.LOCAL_PREFS, MODE_PRIVATE)
            .edit()
            .putBoolean(Prefs.KEY_EXCLUDE_MIPUSH, excludeMiPushApps)
            .apply()
        // Filter only — the package scan stands, and so does every allowlist
        // entry: this toggle decides what is offered, not what the module
        // already does for an app.
        filterApps(currentQuery)
    }

    /** Launch-time update check: a line of feedback only (About keeps its badge). */
    private fun startUpdateCheck() {
        UpdateChecker.checkAutoAsync(this, object : UpdateChecker.Callback {
            override fun onResult(
                updateAvailable: Boolean,
                latestVersion: String,
                downloadUrl: String,
                releaseNotes: String
            ) {
                if (updateAvailable) {
                    runOnUiThreadSafe {
                        showMessage(getString(R.string.update_found, latestVersion))
                    }
                }
            }
        })
    }

    /** Register the predictive-back callback only while an internal state is open. */
    private fun updateBackCallback() {
        // Idle: no callback registered, so the system shows its own back-to-home preview.
        val intercept = multiSelectMode || searching
        try {
            if (intercept && backInvokedCallback == null) {
                val cb = OnBackInvokedCallback { handleBack() }
                backInvokedCallback = cb
                onBackInvokedDispatcher.registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb
                )
            } else if (!intercept && backInvokedCallback != null) {
                backInvokedCallback?.let { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) }
                backInvokedCallback = null
            }
        } catch (ignored: Throwable) {
            // Dispatcher unavailable on this ROM build: nothing to unwind.
        }
    }

    /** Back in search: first close IME (system), then exit search. */
    private fun handleBack() {
        when {
            multiSelectMode -> exitMultiSelect()
            searching -> exitSearch()
            else -> finish()
        }
    }

    override fun onResume() {
        super.onResume()
        // Repaint View-side window chrome; the Compose tree re-skins via ThemeEngine.
        val palette = ThemeEngine.palette(this)
        if (appliedPalette != null && palette !== appliedPalette) {
            ThemeSupport.reapplyWindow(this)
            appliedPalette = palette
        }
        // A hot reload (scope toggle, module update) can have landed while the
        // window was backgrounded; the Compose tree re-skins and re-reads its
        // own state on return.
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_STATE_TAB, homeTab.name)
        outState.putString(KEY_STATE_QUERY, currentQuery)
        outState.putBoolean(KEY_STATE_SEARCHING, searching)
        outState.putBoolean(KEY_STATE_MULTI_SELECT, multiSelectMode)
        outState.putBoolean(KEY_STATE_SHOW_SYSTEM, showSystemApps)
        if (multiSelectMode) {
            outState.putStringArrayList(KEY_STATE_SELECTION, ArrayList(selectedPkgs))
        }
    }

    /** Restore search text and pending batch selection after recreation. */
    private fun restoreUiState(saved: Bundle?) {
        if (saved == null) {
            return
        }
        showSystemApps = saved.getBoolean(KEY_STATE_SHOW_SYSTEM, showSystemApps)
        currentQuery = saved.getString(KEY_STATE_QUERY) ?: ""
        if (saved.getBoolean(KEY_STATE_MULTI_SELECT, false)) {
            enterMultiSelect(null)
            saved.getStringArrayList(KEY_STATE_SELECTION)?.let { selection ->
                // Restored whole, as before: the list has not been scanned yet at
                // this point, so filtering by "is it loaded" would drop the
                // selection outright.
                selectedPkgs.clear()
                selectedPkgs.addAll(selection)
            }
            pushUiState()
            return
        }
        if (saved.getBoolean(KEY_STATE_SEARCHING, false)) {
            enterSearch()
        }
        filterApps(currentQuery)
    }

    /** Reuse the previous scan cache after a config change; false means rescan. */
    private fun restoreAppListFromCache(): Boolean {
        val cached = sAppScanCache ?: return false
        if (sAppScanCacheShowSystemApps != showSystemApps) {
            return false
        }
        applyAppSnapshot(ArrayList(cached), true)
        reloadAllowlist()
        return true
    }

    /** Post to the UI thread only while the Activity is alive. */
    private fun runOnUiThreadSafe(action: Runnable) {
        runOnUiThread {
            if (isFinishing || isDestroyed) {
                return@runOnUiThread
            }
            action.run()
        }
    }

    override fun onDestroy() {
        cancelEmptyListMessage()
        uiScope.cancel()
        pendingFilter?.let {
            uiHandler.removeCallbacks(it)
            pendingFilter = null
        }
        store?.shutdown()
        if (isFinishing) {
            // Leaving for real rather than being rebuilt: drop the scan cache so
            // the icons it pins are released with the screen.
            sAppScanCache = null
        }
        backInvokedCallback?.let {
            try {
                onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it)
            } catch (ignored: Throwable) {
            }
        }
        super.onDestroy()
    }

    /** Title becomes an inline search field; everything else is state-driven. */
    private fun enterSearch() {
        if (multiSelectMode) {
            exitMultiSelect()
        }
        searching = true
        updateBackCallback()
        // Keep list height stable so the scrollbar does not jump when IME opens.
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN)
        pushUiState()
    }

    private fun exitSearch() {
        searching = false
        updateBackCallback()
        // Leaving search disposes the field, which drops focus and lowers the
        // IME on its own; clearing the state is all that is left to do.
        currentQuery = ""
        filterApps("")
    }

    /** After several quick manual checks, advertise multi-select once. */
    private fun perhapsAdvertiseMultiSelect() {
        if (multiSelectKnown) {
            return
        }
        val now = SystemClock.uptimeMillis()
        if (now - rapidCheckStartMs > RAPID_CHECK_WINDOW_MS) {
            rapidCheckStartMs = now
            rapidCheckCount = 0
        }
        rapidCheckCount++
        if (rapidCheckCount >= RAPID_CHECK_HINT_AT) {
            multiSelectKnown = true
            // Where batch mode is entered differs by look: long-press under
            // Material, the top-bar 批量操作 icon under Miuix, so the hint names
            // the door that actually exists.
            val tipRes = if (UiStyle.of(ThemePrefs.uiStyle(this)).isMiuixBased) {
                R.string.multi_select_tip_miuix
            } else {
                R.string.multi_select_tip
            }
            showMessage(getString(tipRes))
        }
    }

    private fun enterMultiSelect(firstPackage: String?) {
        // The gesture is known from here on: stop advertising it.
        multiSelectKnown = true
        if (searching) {
            searching = false
            currentQuery = ""
            filterApps("")
        }
        multiSelectMode = true
        updateBackCallback()
        selectedPkgs.clear()
        // Selection is staging only: empty from the top bar, the pressed row
        // alone from a long-press. Existing allowlist state stays a separate
        // readout (checked flag), never folded into the selection.
        selectedPkgs.addAll(AppListSelection.initialSelection(firstPackage))
        pushUiState()
    }

    private fun exitMultiSelect() {
        multiSelectMode = false
        updateBackCallback()
        selectedPkgs.clear()
        pushUiState()
    }

    /** All currently visible (filtered) rows are selected → show deselect-all icon. */
    private fun isAllVisibleSelected(): Boolean {
        return AppListSelection.allVisibleSelected(filteredApps, selectedPkgs)
    }

    /** Select-all / deselect-all toggle for visible rows. */
    private fun toggleSelectAllVisible() {
        if (!multiSelectMode) {
            return
        }
        val next = AppListSelection.toggleAllVisible(filteredApps, selectedPkgs)
        selectedPkgs.clear()
        selectedPkgs.addAll(next)
        pushUiState()
    }

    /** Apply a batch action to the staged selection; unselected rows are untouched. */
    private fun applyBatchAllowlist(add: Boolean) {
        if (!multiSelectMode) {
            return
        }
        if (selectedPkgs.isEmpty()) {
            showMessage(getString(R.string.batch_nothing_selected))
            return
        }
        val result = AppListSelection.batchApply(allApps, selectedPkgs, allowlist, add)
        if (result.changed) {
            for (app in allApps) {
                if (app.packageName in result.changedPackages) {
                    app.checked = add
                }
            }
            allowlist = result.allowlist
            updateAllowlist()
            showMessage(getString(R.string.batch_added))
        }
        refreshVisibleRows()
        exitMultiSelect()
    }

    /** Search text callback; coalesces keystrokes into one filter pass. */
    private fun onQueryTextChange(newText: String?) {
        currentQuery = newText ?: ""
        // Coalesce: one pass walks every app twice, and the list cannot usefully
        // change faster than the user reads it, so a burst of keystrokes costs
        // one filter instead of one per character.
        pendingFilter?.let { uiHandler.removeCallbacks(it) }
        val query = currentQuery
        val filter = Runnable {
            pendingFilter = null
            filterApps(query)
        }
        pendingFilter = filter
        uiHandler.postDelayed(filter, FILTER_DEBOUNCE_MS)
    }

    private fun filterApps(query: String?) {
        filteredApps.clear()
        filteredApps.addAll(AppListSelection.visible(allApps, query, excludeMiPushApps))
        // filteredApps is a snapshot list: this is what recomposes the rows.
        maybeShowNoFcmApps()
        pushUiState()
    }

    /** Empty list after a full scan with the MiPush filter on; delayed so a rescan can cancel. */
    private fun maybeShowNoFcmApps() {
        cancelEmptyListMessage()
        if (!packagesReady) {
            return
        }
        if (currentQuery.isNotEmpty()) {
            return
        }
        if (filteredApps.isNotEmpty() || allApps.isEmpty()) {
            return
        }
        // With the filter off an empty list means the scan found nothing, and
        // blaming the filter for that would be wrong.
        if (!excludeMiPushApps) {
            return
        }
        emptyListMessagePosted = true
        uiHandler.postDelayed(emptyListMessageRunnable, 1500)
    }

    private fun cancelEmptyListMessage() {
        if (emptyListMessagePosted) {
            uiHandler.removeCallbacks(emptyListMessageRunnable)
            emptyListMessagePosted = false
        }
    }

    private fun openFcmDiagnostics() {
        val intent = Intent()
        intent.setClassName("com.google.android.gms", "com.google.android.gms.gcm.GcmDiagnostics")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
        } catch (t: Throwable) {
            try {
                val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                fallback.data = Uri.parse("package:com.google.android.gms")
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(fallback)
            } catch (t2: Throwable) {
                showMessage(getString(R.string.fcm_diagnostics_not_found))
            }
        }
    }

    /**
     * Launcher shortcut entry: these actions carry no extras and only navigate
     * or open GMS diagnostics, so an external explicit launch has no state or
     * data side effect beyond the same navigation the launcher shortcut does.
     */
    private fun handleShortcutIntent(intent: Intent?) {
        when (intent?.action) {
            ACTION_FCM_DIAGNOSTICS -> openFcmDiagnostics()
            // The settings shortcut lands on the home's 设置 tab — the full
            // shell (bottom bar, this look's chrome), never a bare page.
            // Covers both entries: cold start (onCreate's call, after the
            // saved tab would have won) and a relaunch over the live task
            // (onNewIntent — singleTask routes the second launch here).
            ACTION_OPEN_SETTINGS -> selectTab(HomeTab.Settings)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // A shortcut names a home tab, so any open sub-page is dropped first;
        // a plain launcher-intent reuse names no tab and leaves the stack alone.
        val action = intent.action
        if (action != ACTION_FCM_DIAGNOSTICS && action != ACTION_OPEN_SETTINGS) return
        navigator?.popToMain()
        handleShortcutIntent(intent)
    }

    private fun sortApps() {
        allApps.sortWith { a, b -> AppListSelection.compareEntries(a, b) }
    }

    private fun initXposedService() {
        try {
            val listener = object : XposedServiceHelper.OnServiceListener {
                override fun onServiceBind(service: XposedService) {
                    boundService = service
                    moduleActive = true
                    moduleApiVersion = service.apiVersion
                    moduleManagerVersion = runCatching {
                        // Version alone: the row is already titled "Framework", the
                        // framework name would say it twice.
                        "${service.frameworkVersion} (${service.frameworkVersionCode})"
                    }.getOrDefault("")
                    runOnUiThreadSafe {
                        // Publish the bound remote preferences for other screens.
                        Prefs.setRemote(remotePrefs())
                        // Remote prefs are the source of truth once bound.
                        reloadAllowlist()
                        loadApps()
                    }
                }

                override fun onServiceDied(service: XposedService) {
                    if (boundService === service) {
                        boundService = null
                        moduleActive = false
                        moduleApiVersion = 0
                        moduleManagerVersion = ""
                        Prefs.setRemote(null)
                    }
                }
            }
            XposedServiceHelper.registerListener(listener)
        } catch (ignored: Throwable) {
        }
    }

    /**
     * The status card's tap-to-recheck: registers the listener again, which
     * makes the helper re-run its bind handshake — the same path a fresh
     * process takes. The helper has no unregister, so the old listener stays
     * on the list; both fire on the next bind, and their side effects
     * (publish prefs, reload the list) are idempotent, so the only cost is
     * one redundant reload on the success path.
     */
    fun recheckModuleActive() {
        initXposedService()
    }

    private fun remotePrefs(): SharedPreferences? {
        val service = xposedService ?: return null
        return try {
            service.getRemotePreferences(Prefs.GROUP_CONFIG)
        } catch (e: Throwable) {
            null
        }
    }

    private fun reloadAllowlist() {
        val prefs = remotePrefs()
        // Keys of experiments this version no longer has, dropped from both
        // copies before anything reads them — see [Prefs.dropRetiredConfigKeys].
        // Called with a null handle too, so the mirror is cleaned even when the
        // module service never binds.
        Prefs.dropRetiredConfigKeys(this, prefs)
        if (prefs == null) return
        AllowlistSync.restorePendingWrites(this, prefs)
        val resolution = AllowlistSync.resolveAllowlist(
            hasPendingPush = Prefs.hasPendingPush(this),
            current = allowlist,
            remote = Prefs.readAllowlist(prefs),
            local = Prefs.readLocalAllowlist(this)
        )
        resolution.writeRemote?.let { Prefs.writeAllowlist(this, prefs, it) }
        resolution.writeLocalMirror?.let { Prefs.writeLocalAllowlist(this, it) }
        allowlist = resolution.allowlist
        for (app in allApps) {
            app.checked = AppListSelection.isChecked(app.packageName, allowlist, autoCheckedVirtual)
        }
        sortApps()
        filterApps(currentQuery)
        // Reconcile the auto-check pair with the remote group first: the hook only
        // reads the remote copy, so the checkbox must draw what the hook sees, not
        // what a possibly stale local mirror remembers.
        val remoteEnabled = try {
            prefs.getBoolean(Prefs.KEY_AUTO_CHECK_NEW, false)
        } catch (t: Throwable) {
            false
        }
        val remoteBaseline = try {
            prefs.getStringSet(Prefs.KEY_AUTO_CHECK_BASELINE, null)?.let { HashSet(it) }
        } catch (t: Throwable) {
            null
        }
        val autoResolution = AllowlistSync.resolveAutoCheck(
            hasPendingPush = Prefs.hasPendingAutoCheckPush(this),
            localEnabled = Prefs.readLocalAutoCheckNew(this),
            localBaseline = Prefs.readLocalAutoCheckBaseline(this),
            remoteEnabled = remoteEnabled,
            remoteBaseline = remoteBaseline
        )
        autoResolution.writeRemote?.let {
            Prefs.writeAutoCheckEnable(this, prefs, it.enabled, it.baseline)
        } ?: autoResolution.writeLocalMirror?.let {
            Prefs.writeLocalAutoCheck(this, it.enabled, it.baseline)
        }
        autoCheckEnabled = autoResolution.enabled
        autoCheckBaseline = autoResolution.baseline
        val wideningActive = autoCheckEnabled && autoCheckBaseline != null
        // Refresh the widening mirror: the switch may have been flipped on the
        // settings page since the last pass (the fields above were seeded
        // at create time), and a row the hook now serves must draw checked
        // before the user asks why. The FCM half of the answer comes from the
        // package manager, so it runs off the main thread; until it lands the
        // previous virtual set (or none) is drawn.
        if (wideningActive) {
            recomputeAutoCheckedVirtual()
        } else if (autoCheckedVirtual.isNotEmpty()) {
            // Switch went off: rows checked only by the widening go back to
            // unchecked (the materialized members stay checked — they are on
            // the allowlist for real now).
            autoCheckedVirtual = emptySet()
            for (app in allApps) {
                if (app.checked && !allowlist.contains(app.packageName)) {
                    app.checked = false
                }
            }
            refreshVisibleRows()
        }
    }

    private fun updateAllowlist() {
        // Remote prefs are what the hooks read, so the write takes effect
        // immediately with no refresh and no restart. When the module service is
        // not bound yet, writeAllowlist keeps the change in the mirror and flags
        // it so the next bind pushes it up rather than losing it.
        Prefs.writeAllowlist(this, remotePrefs(), allowlist)
    }

    /**
     * What a row's checkbox shows: the real allowlist, plus — while the
     * auto-check switch is on — the widening the hook applies. One predicate
     * for every checked-assignment on this screen so a row can never disagree
     * with the gate that actually wakes its app.
     */
    private fun effectiveChecked(packageName: String): Boolean {
        return AppListSelection.isChecked(packageName, allowlist, autoCheckedVirtual)
    }

    /**
     * Re-derive [autoCheckedVirtual] from the package manager: the FCM client
     * scan (the same shared [FcmAppScan] the hook runs) minus the baseline,
     * minus what is already on the allowlist for real. Runs off the main
     * thread, lands on the UI thread through the standard safe-post.
     *
     * Generation-guarded against a full [loadApps] that may have started
     * meanwhile: the loser walks away, the full scan computes the same set
     * itself. Baseline read again at apply time so a switch flip that happened
     * during the scan cannot widen with a stale exemption set.
     */
    private fun recomputeAutoCheckedVirtual() {
        val generation = appScanGeneration.get()
        Thread {
            try {
                val fcm = FcmAppScan.queryFcmPackages(packageManager) { label, t ->
                    Log.w(TAG_UI, label, t)
                }
                if (appScanGeneration.get() != generation) {
                    return@Thread
                }
                runOnUiThreadSafe {
                    val baseline = autoCheckBaseline ?: return@runOnUiThreadSafe
                    if (!autoCheckEnabled) {
                        return@runOnUiThreadSafe
                    }
                    val virtual = AppListSelection.virtualChecked(
                        fcm = fcm,
                        baseline = baseline,
                        allowlist = allowlist,
                        selfPackage = packageName
                    )
                    if (virtual != autoCheckedVirtual) {
                        autoCheckedVirtual = virtual
                        for (app in allApps) {
                            app.checked = effectiveChecked(app.packageName)
                        }
                        sortApps()
                        filterApps(currentQuery)
                    }
                }
            } catch (t: Throwable) {
                // Same reasoning as [loadApps]' catch: swallowed here would
                // leave rows drawing one way while the hook serves another.
                Log.w(TAG_UI, "Failed to compute the auto-checked apps", t)
            }
        }.start()
    }

    /** True while `generation` is still the newest scan. */
    private fun isLatestScan(generation: Int): Boolean {
        return appScanGeneration.get() == generation
    }

    private fun loadApps() {
        val showSys = showSystemApps
        val allow = HashSet(allowlist)
        val emptyUi = allApps.isEmpty()
        val generation = appScanGeneration.incrementAndGet()
        Thread {
            val pm = packageManager
            try {
                val selected = ArrayList<AppListStore.AppEntry>()
                for (pkg in allow) {
                    val ai = try {
                        pm.getApplicationInfo(pkg, 0)
                    } catch (e: PackageManager.NameNotFoundException) {
                        // Not visible under the declared queries — an allowlist
                        // entry that declares no push component. It stays in the
                        // allowlist and keeps working; it just has no row.
                        continue
                    }
                    val entry = AppListStore.AppEntry(pkg, ai.loadLabel(pm).toString())
                    entry.checked = true
                    selected.add(entry)
                }
                selected.sortWith { a, b -> AppListSelection.compareEntries(a, b) }
                // First open only: show allowlisted apps before the full query returns.
                if (emptyUi && selected.isNotEmpty() && isLatestScan(generation)) {
                    runOnUiThreadSafe { applyAppSnapshot(selected, false) }
                }

                // No permission anywhere: the manifest declares the push actions
                // and visibility filtering returns exactly the apps that declare
                // them — the only apps an FCM wake allowlist can mean anything
                // for. See the <queries> block in AndroidManifest.xml.
                val support = AppScan.scanPushSupport(pm) { label, t ->
                    Log.w(TAG_UI, label, t)
                }
                // A newer scan started while this one was querying; its answer
                // is already on the way, so abandon the rest of the work.
                if (!isLatestScan(generation)) {
                    return@Thread
                }
                // The auto-check widening, computed from the same scan the
                // rows come from and by the same rule the hook applies (see
                // [AllowlistGate]): FCM clients minus the baseline, minus what
                // is checked for real. Rows in this set draw checked while the
                // switch is on — the checkbox answers what system_server
                // answers, not merely what this screen remembers.
                val baseline = autoCheckBaseline
                val virtual = if (autoCheckEnabled && baseline != null) {
                    AppListSelection.virtualChecked(
                        fcm = support.fcm,
                        baseline = baseline,
                        allowlist = allow,
                        selfPackage = packageName
                    )
                } else {
                    emptySet<String>()
                }
                val result = ArrayList<AppListStore.AppEntry>()
                for (pkg in support.fcm) {
                    val ai = try {
                        pm.getApplicationInfo(pkg, 0)
                    } catch (e: PackageManager.NameNotFoundException) {
                        // Resolved by the query but not by name: query quirk,
                        // drop the row rather than guess at its label.
                        continue
                    }
                    if (ai.packageName == packageName) {
                        continue
                    }
                    if (!showSys && AppScan.isSystemApp(ai)) {
                        continue
                    }
                    val entry = AppListStore.AppEntry(ai.packageName, ai.loadLabel(pm).toString())
                    entry.supportMiPush = support.miPush.contains(ai.packageName)
                    if (AppScan.EXEMPT_PACKAGES.contains(ai.packageName)) {
                        entry.exempt = true
                    }
                    result.add(entry)
                }
                for (app in result) {
                    app.checked = AppListSelection.isChecked(app.packageName, allow, virtual)
                }
                result.sortWith { a, b -> AppListSelection.compareEntries(a, b) }
                // Remember the scan for a configuration change.
                if (result.isNotEmpty() && isLatestScan(generation)) {
                    sAppScanCache = ArrayList(result)
                    sAppScanCacheShowSystemApps = showSys
                }
                runOnUiThreadSafe {
                    if (!isLatestScan(generation)) {
                        return@runOnUiThreadSafe
                    }
                    autoCheckedVirtual = virtual
                    applyAppSnapshot(result, true)
                    // Xposed remote prefs may bind after the first package query;
                    // re-read allowlist so checked apps stay on top after update.
                    reloadAllowlist()
                }
            } catch (t: Throwable) {
                // The queries are binder calls; they can fail. Swallowed here
                // would leave the refresh spinner running forever with no list
                // and no way back but killing the app, so the failure is logged
                // and the spinner is stopped below.
                Log.w(TAG_UI, "Failed to load the app list", t)
            } finally {
                runOnUiThreadSafe {
                    // A newer scan is still running and owns the indicator.
                    if (isLatestScan(generation)) {
                        refreshing = false
                    }
                }
            }
        }.start()
    }

    /**
     * Swap the visible list once. Skips pushing when nothing changed, so a
     * refresh does not recompose — and therefore does not "flash" — for nothing.
     *
     * Scroll position: rows are keyed by package name, and that is not the whole
     * story — a keyed `LazyColumn` keeps the first visible *row* in place when
     * the order changes, not the index, so a check that moves a row moves the
     * viewport with it. For a refresh that is exactly the wrong outcome (the
     * unchecked row drops to its alphabetical place and drags the page down);
     * the list therefore goes back to the top when the refresh ends. See the
     * `LaunchedEffect` in `MainScreen`.
     */
    private fun applyAppSnapshot(next: List<AppListStore.AppEntry>, stopRefresh: Boolean) {
        // Always re-sync from the live allowlist — loadApps may have started
        // before libxposed bound and read remote prefs. The widening rides
        // along: a row the hook serves draws checked regardless of which pass
        // is landing on the screen.
        val live = allowlist
        for (app in next) {
            app.checked = AppListSelection.isChecked(app.packageName, live, autoCheckedVirtual)
        }
        val ordered = ArrayList(next)
        ordered.sortWith { a, b -> AppListSelection.compareEntries(a, b) }

        val changed = !AppListSelection.sameSnapshot(allApps, ordered)
        if (stopRefresh) {
            packagesReady = true
        }
        if (changed) {
            allApps.clear()
            allApps.addAll(ordered)
            filterApps(currentQuery)
        } else if (stopRefresh) {
            maybeShowNoFcmApps()
        }

        if (stopRefresh) {
            refreshing = false
            // TalkBack: the pull-to-refresh indicator is visual-only.
            A11yUtils.announce(appListHost, getString(R.string.app_list_refreshed))
        }
    }

    companion object {
        private const val TAG_UI = "HyperGreeze"

        /**
         * The settings page's auto-check toggle. Lives on the companion because
         * the flip happens with the 应用 page (and its instance state) out of
         * sight — the screen talks to prefs and the package manager directly,
         * and this page re-derives its rows on the next [reloadAllowlist] pass.
         * The decision itself lives in [AllowlistSync.toggleAutoCheck].
         */
        fun handleAutoCheckToggle(context: Context, checked: Boolean) {
            val remote = try {
                boundService?.getRemotePreferences(Prefs.GROUP_CONFIG)
            } catch (ignored: Throwable) {
                null
            }
            AllowlistSync.toggleAutoCheck(
                context = context,
                remotePrefs = remote,
                checked = checked,
                scanFcm = {
                    FcmAppScan.queryFcmPackages(context.packageManager) { label, t ->
                        Log.w(TAG_UI, label, t)
                    }
                },
                onScanError = { message, t -> Log.w(TAG_UI, message, t) }
            )
        }

        /**
         * The bound libxposed service, at process level: the helper delivers its
         * binder to a listener exactly once and never re-delivers, so the answer
         * must outlive the Activity that happened to receive it — an instance
         * recreated by a dark-mode toggle reads it back in the property
         * initialisers and keeps showing 已激活 instead of waiting for a bind
         * callback that can never come again.
         */
        private var boundService: XposedService? = null

        /**
         * The tab the current process was last showing, read back when the
         * SYSTEM rebuilds this Activity inside the SAME process — the per-app
         * language switch does exactly that (LocaleManager recreates the
         * activity, process untouched). Without it the rebuild reset the tab to
         * the default and the screen visibly jumped to 主页 mid-switch; dark
         * mode never showed this because its path re-skins without recreating.
         * Process death clears it by nature — a task rebuilt from storage still
         * lands on the default, which is the policy this holder preserves.
         */
        private var retainedTab: HomeTab? = null

        /** Launcher shortcut: open GMS FCM diagnostics. */
        const val ACTION_FCM_DIAGNOSTICS = "io.github.iamqwert.hypergreeze.FCM_DIAGNOSTICS"

        /** The settings shortcut's action: open the home on the 设置 tab. */
        const val ACTION_OPEN_SETTINGS = "io.github.iamqwert.hypergreeze.OPEN_SETTINGS"

        private const val RAPID_CHECK_WINDOW_MS = 12000L
        private const val RAPID_CHECK_HINT_AT = 4

        private const val KEY_STATE_TAB = "state_tab"
        private const val KEY_STATE_QUERY = "state_query"
        private const val KEY_STATE_SEARCHING = "state_searching"
        private const val KEY_STATE_MULTI_SELECT = "state_multi_select"
        private const val KEY_STATE_SELECTION = "state_selection"
        private const val KEY_STATE_SHOW_SYSTEM = "state_show_system"

        /** Typing is coalesced over this window: one filter pass per burst, not per key. */
        private const val FILTER_DEBOUNCE_MS = 150L

        /**
         * Last full package scan, reused across a configuration change. A rotation or
         * a theme/language rebuild recreates this activity, and re-running
         * `getInstalledPackages()` plus a label load per app to produce a
         * result that cannot have changed is the most expensive thing this screen
         * does. Dropped in [onDestroy] when the screen is really finishing, so
         * the icons it pins go with it and a fresh open always re-scans.
         */
        @Volatile
        private var sAppScanCache: List<AppListStore.AppEntry>? = null

        @Volatile
        private var sAppScanCacheShowSystemApps = false
    }
}
