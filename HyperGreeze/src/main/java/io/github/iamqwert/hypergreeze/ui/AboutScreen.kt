package io.github.iamqwert.hypergreeze.ui

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.AppLocale
import io.github.iamqwert.hypergreeze.LauncherIcon
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.AppearanceState
import io.github.iamqwert.hypergreeze.theme.HyperGreezeTheme
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.theme.ThemePrefs
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi

/** Settings screen: appearance, per-feature sections, links and update check. */
data class AboutActions(
    val onViewSource: () -> Unit,
    val onHelp: () -> Unit = {},
    /** Opens the GPL-3.0 licence text — the 「许可证」 row. */
    val onLicense: () -> Unit,
    val onLicenses: () -> Unit,
    val onThemeSettings: () -> Unit = {},
    /** Runs the update check; [report] carries back which answer to show. */
    val onCheckUpdate: (report: (UpdateOutcome) -> Unit) -> Unit,
    /** Opens the release page for the update just offered, and clears the badge. */
    val onUpdateOpen: () -> Unit,
    /** Version line, read from PackageManager — the update check's own source. */
    val versionLine: String,
    /** Hero release tag: version name plus the version code, e.g. "v4.8.0 (61)". */
    val versionTag: String,
    /** Repaint View-side chrome (window background, back-preview snapshot). */
    val onAppearanceChange: () -> Unit,
    /** Hands the new 预测性返回 value to the owner of the `NavDisplay`. */
    val onPredictiveBackChange: (Boolean) -> Unit
)

/** Three distinct manual update-check answers: available, none, failed. */
sealed interface UpdateOutcome {
    /** Already on the newest release. */
    data object None : UpdateOutcome

    /** The check did not complete — no network, or nothing parseable came back. */
    data object Error : UpdateOutcome

    /** A newer release exists; [version] is what the offer names and [releaseNotes] is its body. */
    data class Available(
        val version: String,
        val releaseNotes: String = ""
    ) : UpdateOutcome
}

/** Theme modes in array order, i.e. [ThemePrefs.MODE_SYSTEM]..[ThemePrefs.MODE_DARK]. */
private val ALL_THEME_MODES = listOf(0, 1, 2)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    actions: AboutActions,
    modifier: Modifier = Modifier,
    /** False hides the back control: the bottom-nav tab hosts this page. */
    showBack: Boolean = true,
    /** False drops the「关于」section (it lives on the M3 home's own 关于 tab). */
    showProjectSection: Boolean = true,
    /**
     * The M3 feedback surface. Owned by the caller — the messages come from
     * there — and hosted here, because this is the tree on screen.
     */
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    PageScaffold(
        titleRes = R.string.settings,
        onBack = onBack,
        modifier = modifier,
        showBack = showBack,
        snackbarHostState = snackbarHostState,
        // Bar carries no action icon.
        actions = {}
    ) { innerPadding ->
        // Hoisted out of [AboutBody] for the indicator: the bar has to ride the
        // body box beside the list, and the box is this lambda's own scope.
        val listState = rememberPageListState()
        AboutBody(
            actions = actions,
            snackbarHostState = snackbarHostState,
            showProjectSection = showProjectSection,
            listState = listState,
            // The list spans the full body and takes the bar's height as
            // contentPadding, so rows scroll UNDER the title bar's glass
            // instead of stopping at its edge (see PageScaffold).
            topPadding = innerPadding.calculateTopPadding(),
            bottomPadding = innerPadding.calculateBottomPadding()
        )
        // Miuix scroll indicator.
        MiuixScrollBar(
            listState = listState,
            modifier = Modifier.align(Alignment.CenterEnd),
            top = innerPadding.calculateTopPadding(),
            bottom = innerPadding.calculateBottomPadding()
        )
    }
}

/** About page: source, licence, component list and user guide. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalScrollBarApi::class)
@Composable
fun AboutTabScreen(
    onBack: () -> Unit,
    actions: AboutActions,
    modifier: Modifier = Modifier,
    /**
     * The M3 feedback surface. Owned by the caller — the messages come from
     * there — and hosted here, because this is the tree on screen.
     */
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    val miuix = LocalUiStyle.current.isMiuixBased
    val blurEnabled = isMiuixBlurActive()
    // Shared backdrop for the hero and glass cards; blur off falls back to plain surfaces.
    val glassBackdrop = rememberLayerBackdrop()
    val activeBackdrop = if (miuix && blurEnabled) glassBackdrop else null
    // Fixed hero sits behind the list; a transparent spacer lets cards scroll
    // over it while scrollProgress drives the staged fade (tag → wordmark → mark).
    val listState = rememberPageListState()
    val scrollProgress by remember {
        computedStateOf {
            when {
                listState.firstVisibleItemIndex > 0 -> 1f

                else -> {
                    val spacer = listState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.key == LOGO_SPACER_KEY }
                    if (spacer != null && spacer.size > 0) {
                        (listState.firstVisibleItemScrollOffset.toFloat() / spacer.size)
                            .coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                }
            }
        }
    }
    // Height of the logo column, measured after first layout.
    var logoHeightDp by remember { mutableStateOf(300.dp) }

    CompositionLocalProvider(
        LocalMiuixGlassBackdrop provides activeBackdrop
    ) {
        PageScaffold(
            titleRes = R.string.nav_about,
            onBack = onBack,
            modifier = modifier,
            snackbarHostState = snackbarHostState,
            // Miuix-only mesh background, fading out with the hero.
            background = if (miuix) {
                {
                    MiuixBgEffectBackground(
                        modifier = if (activeBackdrop != null) {
                            Modifier.layerBackdrop(activeBackdrop)
                        } else {
                            Modifier
                        },
                        alpha = { 1f - scrollProgress }
                    )
                }
            } else {
                null
            },
            // Provider so scroll frames recompose only the bar's title slot.
            barScrollProgress = if (miuix) {
                { scrollProgress }
            } else {
                null
            },
            // The compact bar itself — without this the scaffold would keep the
            // standard large title even with a travel supplied (the records
            // page's shape; see PageScaffold.compactBar).
            compactBar = miuix
        ) { innerPadding ->
            val barTop = innerPadding.calculateTopPadding()
            Box(modifier = Modifier.fillMaxSize()) {
                // Fixed hero under the scrolling list.
                if (miuix) {
                    AboutHeroMiuix(
                        versionTag = actions.versionTag,
                        scrollProgressProvider = { scrollProgress },
                        topPadding = barTop,
                        onColumnHeight = { logoHeightDp = it }
                    )
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .listScrollEndHaptic()
                        .pageOverscroll()
                        // Miuix cards carry their own 12dp inset; Material insets the list.
                        .padding(
                            start = if (miuix) 0.dp else pageHorizontalInset(),
                            end = if (miuix) 0.dp else pageHorizontalInset()
                        ),
                    state = listState,
                    overscrollEffect = rememberPageOverscrollEffect(),
                    // The card column owns the bottom gap, including floating-bar clearance.
                    contentPadding = PaddingValues(top = barTop)
                ) {
                    if (miuix) {
                        // Transparent spacer keeping the standing hero's height;
                        // its measured height also drives the fade clock.
                        item(key = LOGO_SPACER_KEY) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(logoHeightDp + 52.dp + 40.dp + 126.dp)
                            )
                        }
                    } else {
                        // Material hero is an ordinary item under its own large title.
                        item {
                            AboutHeroMaterial(versionTag = actions.versionTag)
                        }
                    }
                    // One viewport of column under the cards keeps the list
                    // scrollable on every screen and makes the collapse reachable.
                    item(key = ABOUT_SECTION_KEY) {
                        Box {
                            Spacer(Modifier.fillParentMaxHeight())
                            Column(
                                modifier = Modifier.padding(
                                    bottom = innerPadding.calculateBottomPadding() +
                                        if (miuix) 0.dp else 12.dp
                                )
                            ) {
                                AboutProjectSection(
                                    actions = actions,
                                    snackbarHostState = snackbarHostState,
                                    aboutOnly = true
                                )
                            }
                        }
                    }
                }
                if (miuix) {
                    VerticalScrollBar(
                        adapter = rememberScrollBarAdapter(listState),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight(),
                        trackPadding = PaddingValues(
                            top = barTop,
                            bottom = innerPadding.calculateBottomPadding()
                        )
                    )
                }
            }
        }
    }
}

/** The key of the list's transparent spacer — [scrollProgress]'s denominator. */
private const val LOGO_SPACER_KEY = "logoSpacer"

/** The key of the cards' item, the one viewport of column under the hero. */
private const val ABOUT_SECTION_KEY = "about"

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AboutBody(
    actions: AboutActions,
    snackbarHostState: SnackbarHostState,
    showProjectSection: Boolean,
    /**
     * The page's list state, owned by the caller because the scroll indicator
     * has to sit beside the list in the body box rather than inside it — two
     * siblings cannot share one `remember` unless the scope above both holds it.
     */
    listState: LazyListState,
    topPadding: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Everything appearance-related reads its live value straight from
    // [AppearanceState] — the Compose state layer over ThemePrefs — so there is
    // no remembered mirror to keep in step: a setter writes the pref, the state
    // every reader subscribes to, and the palette engine in one call. The
    // non-appearance values keep local state: the launcher-icon visibility is a
    // system-side setting with no palette behind it, and the update badge is
    // screen state by definition.
    var hideIcon by remember { mutableStateOf(LauncherIcon.isHidden(context)) }

    val themeMode by AppearanceState.themeMode
    val uiStyle by AppearanceState.uiStyle
    val miuixMonet by AppearanceState.miuixMonet
    val miuixStyle = uiStyle != ThemePrefs.UI_STYLE_MATERIAL

    val modeEntries = stringArrayResource(R.array.theme_mode_entries)
    val miuixModeEntries = stringArrayResource(R.array.miuix_theme_mode_entries)
    val uiStyleEntries = stringArrayResource(R.array.ui_style_entries)
    // 语言下拉：选项是各自的原生名（简体中文 / English），不翻译，所以这份
    // 数组只有 values/ 一份定义。
    val languageEntries = stringArrayResource(R.array.language_entries)

    val themeSummary = run {
        val modeIndex = ALL_THEME_MODES.indexOf(themeMode).coerceAtLeast(0)
        if (miuixStyle) {
            miuixModeEntries.getOrNull(modeIndex + if (miuixMonet) ALL_THEME_MODES.size else 0)
        } else {
            modeEntries.getOrNull(modeIndex)
        } ?: ""
    }

    val hideText = stringResource(R.string.hide_icon_toast)
    val showText = stringResource(R.string.show_icon_toast)
    val dynamicIconOnText = stringResource(R.string.dynamic_icon_on_toast)
    val dynamicIconOffText = stringResource(R.string.dynamic_icon_off_toast)
    val dynamicLauncherIcon by AppearanceState.dynamicLauncherIcon
    // Read here, in composition, not inside show(): LocalUiStyle.current is a
    // @Composable read and show() is a plain function.
    val miuixNow = LocalUiStyle.current.isMiuixBased

    fun show(text: String) {
        if (miuixNow) {
            // This look's one-line acknowledgment is the system toast, not the
            // Material bar at the page's foot.
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            // One line at a time: the message replacing the current one should
            // not have to wait out its predecessor's four seconds first.
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(text)
        }
    }

    val inset = pageHorizontalInset()
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .listScrollEndHaptic()
            .padding(start = inset, end = inset),
        // The four appearance menus all re-skin the app on a pick, so this page is
        // the one place a menu could visibly throw the reader back to the start.
        state = listState,
        // The gesture-hint strip is scroll-through, not a hard stop: rows pass
        // under it while scrolling and only rest that far above the edge. The
        // top inset rides here (not on the modifier) so rows pass under the
        // glass bar while scrolling.
        contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding)
    ) {
        item {
            SectionTitle(R.string.about_section_display, first = true)
            SettingsGroup {
                SettingsSwitchCard(
                    iconRes = R.drawable.ic_hide_icon,
                    title = stringResource(R.string.hide_launcher_icon),
                    description = "",
                    stateLine = stringResource(R.string.about_sub_hide_icon_on),
                    stateLineOff = stringResource(R.string.about_sub_hide_icon_off),
                    checked = hideIcon,
                    onCheckedChange = { checked ->
                        LauncherIcon.setHidden(context, checked)
                        show(if (checked) hideText else showText)
                        hideIcon = checked
                    },
                    first = true,
                    last = false
                )
                SettingsSwitchCard(
                    iconRes = R.drawable.ic_dynamic_color,
                    title = stringResource(R.string.dynamic_launcher_icon),
                    description = if (hideIcon) {
                        stringResource(R.string.about_sub_dynamic_icon_hidden)
                    } else {
                        ""
                    },
                    stateLine = if (hideIcon) {
                        null
                    } else {
                        stringResource(R.string.about_sub_dynamic_icon_on)
                    },
                    stateLineOff = if (hideIcon) {
                        null
                    } else {
                        stringResource(R.string.about_sub_dynamic_icon_off)
                    },
                    checked = dynamicLauncherIcon,
                    enabled = !hideIcon,
                    onCheckedChange = { checked ->
                        LauncherIcon.setDynamicIcon(context, checked)
                        show(if (checked) dynamicIconOnText else dynamicIconOffText)
                    },
                    first = false,
                    last = false
                )
                // 语言选择交给平台的 LocaleManager：写下去系统自己持久化并重建
                // 界面，本应用不落偏好。未选择时的默认（ currentIndex 的取值）
                // 走资源回退——values/ 英文、values-zh/ 简体中文，任意中文变体
                // 的系统都读到简体。
                PopupCard(
                    iconRes = R.drawable.ic_language,
                    title = stringResource(R.string.language),
                    subtitle = stringResource(R.string.about_sub_language),
                    entries = languageEntries.toList(),
                    currentIndex = AppLocale.current(context),
                    first = false,
                    last = true,
                    onPick = { index -> AppLocale.apply(context, index) }
                )
            }
        }

        item {
            SectionTitle(R.string.about_section_theme)
            SettingsGroup {
                PopupCard(
                    iconRes = R.drawable.ic_ui_style,
                    title = stringResource(R.string.ui_style),
                    subtitle = stringResource(R.string.about_sub_ui_style),
                    entries = uiStyleEntries.toList(),
                    currentIndex = if (miuixStyle) 1 else 0,
                    first = true,
                    last = false,
                    onPick = { index ->
                        AppearanceState.setUiStyle(context, index)
                        actions.onAppearanceChange()
                    }
                )
                NavCard(
                    iconRes = R.drawable.ic_theme_mode,
                    title = stringResource(R.string.theme_settings),
                    subtitle = themeSummary,
                    first = false,
                    last = true,
                    onClick = actions.onThemeSettings
                )
            }
        }

        item {
            AboutBatterySection()
        }

        item {
            AboutNetworkSection()
        }

        item {
            AboutAutoCheckSection()
        }

        item {
            AboutDebugSection()
        }

        if (showProjectSection) {
            item {
                AboutProjectSection(
                    actions = actions,
                    snackbarHostState = snackbarHostState
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Preview(name = "About — light", showBackground = true)
@Preview(
    name = "About — dark intent",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun AboutScreenPreview() {
    HyperGreezeTheme {
        Surface {
            AboutScreen(
                onBack = {},
                actions = AboutActions(
                    onViewSource = {},
                    onLicense = {},
                    onLicenses = {},
                    onCheckUpdate = {},
                    onUpdateOpen = {},
                    versionLine = "当前版本 4.8.0 (61)",
                    versionTag = "v4.8.0 (61)",
                    onAppearanceChange = {},
                    onPredictiveBackChange = {}
                )
            )
        }
    }
}
