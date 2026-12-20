package io.github.iamqwert.hypergreeze.ui

import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.UpdateChecker
import io.github.iamqwert.hypergreeze.theme.HyperGreezeTheme
import io.github.iamqwert.hypergreeze.theme.LocalAppShapes
import io.github.iamqwert.hypergreeze.theme.LocalIsExpressive
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.theme.UiStyle
import io.github.iamqwert.hypergreeze.theme.emphasizedBodyLarge
import io.github.iamqwert.hypergreeze.theme.emphasizedLabelLarge
import io.github.iamqwert.hypergreeze.theme.emphasizedTitleLarge
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * The「模块」tab of the M3 bottom navigation: what the module is and whether it
 * is working, in one glance.
 *
 * Two blocks: a hero card that answers "is it on?" — the libxposed service
 * binding is the activation signal, since the framework only hands it to an enabled
 * module — carrying the module version and the service's API badge on the
 * right, and a device section naming the machine the module runs on.
 *
 * Both shells host every tab through the same `tabContent`; only the chrome
 * around them differs, so this screen has no per-look page branch. The
 * settings live on their own tab, not in a second Activity.
 */
@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun ModuleStatusScreen(
    /** True once the libxposed service has bound — framework active + module enabled. */
    active: Boolean,
    /**
     * The libxposed service's API level, zero while no service is bound. The
     * hero wears it as a pill on the right only once it is real: a badge with
     * nothing behind it would be decoration, not information.
     */
    apiVersion: Int,
    /** "Framework x.y.z (build)" from the bound service, empty before it binds. */
    managerVersion: String,
    versionName: String,
    versionCode: Long,
    /** Opens the FCM diagnostics page. */
    onDiagnostics: () -> Unit,
    /** Opens the about page. */
    onAbout: () -> Unit,
    /** Runs the release check; the outcome comes back to this page to present. */
    onCheckUpdate: (report: (UpdateOutcome) -> Unit) -> Unit,
    /** Opens the release the check just offered, clearing the badge with it. */
    onUpdateOpen: () -> Unit,
    /** Re-runs the activation check — the tap target when the module reads inactive. */
    onRecheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    // The stored flag, so the dot survives a page rebuild; the check below is
    // what moves it (and the Activity clears the flag when the release opens).
    var updateBadge by remember { mutableStateOf(UpdateChecker.isUpdateAvailable(context)) }
    var updateOffer by remember { mutableStateOf<UpdateOutcome.Available?>(null) }
    // Whether the release check is in flight. Under Miuix the row answers with
    // the library's own spinner in its trailing slot; Material has no slot for
    // one and keeps its toast.
    var checking by remember { mutableStateOf(false) }
    val checkingText = stringResource(R.string.update_checking)
    val noneText = stringResource(R.string.update_none)
    val errorText = stringResource(R.string.update_error)
    val miuixNow = LocalUiStyle.current.isMiuixBased

    fun show(text: String) {
        if (miuixNow) {
            // This look's one-line acknowledgment is the system toast, not the
            // Material bar at the page's foot.
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(text)
        }
    }

    updateOffer?.let { offer ->
        UpdateOfferDialog(
            version = offer.version,
            notes = offer.releaseNotes,
            onDismissRequest = { updateOffer = null },
            onConfirm = {
                updateBadge = false
                onUpdateOpen()
            }
        )
    }

    PageScaffold(
        titleRes = R.string.nav_modules,
        onBack = {},
        showBack = false,
        modifier = modifier,
        snackbarHostState = snackbarHostState
    ) { innerPadding ->
        val inset = pageHorizontalInset()
        // Miuix uses 12dp card gaps; Material uses 16dp.
        val pageGap = if (LocalUiStyle.current.isMiuixBased) MiuixMetrics.PageGap else 16.dp
        val listState = rememberPageListState()
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                // This page can come up short of a screen (one hero card and a
                // handful of rows), and a short list has no boundary for the
                // theme's edge effect to answer. See [pageOverscroll].
                .pageOverscroll()
                .listScrollEndHaptic()
                .padding(start = inset, end = inset),
            // A tab switch re-skins nothing, but the saveable registry still
            // keeps the scroll position across window re-creations — the same
            // rule every page in this app runs on (see [rememberPageListState]).
            state = listState,
            // The other half of [pageOverscroll]: never two springs on one drag.
            overscrollEffect = rememberPageOverscrollEffect(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding()
            )
        ) {
            item {
                // Miuix adds 12dp under the bar; Material starts flush.
                Column(
                    modifier = Modifier.padding(
                        top = if (LocalUiStyle.current.isMiuixBased) MiuixMetrics.PageGap else 0.dp
                    )
                ) {
                    StatusHero(
                        active = active,
                        apiVersion = apiVersion,
                        versionName = versionName,
                        versionCode = versionCode,
                        onRecheck = onRecheck
                    )
                }
            }
            item {
                // No section title here — the home reads as one page, not a
                // settings form; a full gap separates hero from rows.
                Spacer(modifier = Modifier.height(pageGap))
                SettingsGroup {
                    InfoRow(
                        iconRes = R.drawable.ic_smartphone,
                        titleRes = R.string.status_device_name,
                        value = deviceName(),
                        first = true,
                        last = false
                    )
                    InfoRow(
                        iconRes = R.drawable.ic_memory,
                        titleRes = R.string.status_os_version,
                        value = osVersion(),
                        first = false,
                        last = false
                    )
                    InfoRow(
                        iconRes = R.drawable.ic_android,
                        titleRes = R.string.status_android_version,
                        value = androidVersion(),
                        first = false,
                        last = false
                    )
                    InfoRow(
                        iconRes = R.drawable.ic_extension,
                        titleRes = R.string.status_manager_version,
                        value = if (managerVersion.isEmpty()) {
                            stringResource(R.string.status_manager_missing)
                        } else {
                            managerVersion
                        },
                        first = false,
                        last = true
                    )
                }
            }
            // The doors the home keeps at the foot of the page: diagnostics
            // stands alone in its own group as before; the user guide joins
            // about in the second group — one card-pair, guide on top.
            item {
                Spacer(modifier = Modifier.height(pageGap))
                SettingsGroup {
                    NavCard(
                        iconRes = R.drawable.ic_fcm_diagnostics,
                        title = stringResource(R.string.shortcut_fcm_diagnostics_long),
                        subtitle = "",
                        onClick = onDiagnostics,
                        first = true,
                        last = true
                    )
                }
                Spacer(modifier = Modifier.height(pageGap))
                SettingsGroup {
                    // The same manual check the about page runs, with the
                    // stored badge riding before the chevron.
                    NavCard(
                        iconRes = R.drawable.ic_check_update,
                        title = stringResource(R.string.check_for_updates),
                        subtitle = "",
                        onClick = {
                            // Miuix: the spinner in the trailing slot IS the
                            // "checking" acknowledgement, so the toast would be
                            // the same news twice.
                            if (!miuixNow) show(checkingText)
                            checking = true
                            onCheckUpdate { outcome ->
                                checking = false
                                updateBadge = outcome is UpdateOutcome.Available
                                when (outcome) {
                                    UpdateOutcome.None -> show(noneText)
                                    UpdateOutcome.Error -> show(errorText)
                                    is UpdateOutcome.Available -> updateOffer = outcome
                                }
                            }
                        },
                        first = true,
                        last = false,
                        trailing = {
                            when {
                                // The busy state takes the slot under Miuix; Material
                                // acknowledges the check via Snackbar (see above) and
                                // must not render Miuix's indicator here.
                                checking && miuixNow -> CircularProgressIndicator(
                                    modifier = Modifier.padding(start = 8.dp),
                                    size = 18.dp,
                                    strokeWidth = 2.dp
                                )
                                !checking && updateBadge -> UpdateBadgeDot(
                                    description = stringResource(R.string.update_badge_desc),
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                    )
                    NavCard(
                        iconRes = R.drawable.ic_info,
                        title = stringResource(R.string.nav_about),
                        subtitle = "",
                        onClick = onAbout,
                        first = false,
                        last = true
                    )
                }
            }
        }
        // Miuix scroll indicator beside the list; Material keeps its own chrome.
        if (LocalUiStyle.current.isMiuixBased) {
            VerticalScrollBar(
                adapter = rememberScrollBarAdapter(listState),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight(),
                trackPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding(),
                    bottom = innerPadding.calculateBottomPadding()
                )
            )
        }
    }
}

/**
 * The activation card. The libxposed service binding is the whole verdict —
 * The framework binds it only for an enabled module in scope. One word answers it
 * (已激活 / 未激活), the version line sits underneath, and the service's API
 * level rides on the right as a pill.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatusHero(
    active: Boolean,
    apiVersion: Int,
    versionName: String,
    versionCode: Long,
    onRecheck: () -> Unit
) {
    if (LocalUiStyle.current.isMiuixBased) {
        MiuixStatusHero(
            active = active,
            apiVersion = apiVersion,
            versionName = versionName,
            versionCode = versionCode,
            onRecheck = onRecheck
        )
        return
    }
    val expressive = LocalIsExpressive.current
    val motion = MaterialTheme.motionScheme
    val container by animateColorAsState(
        targetValue = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.errorContainer
        },
        animationSpec = motion.defaultEffectsSpec(),
        label = "statusHeroContainer"
    )
    val badgeContainer by animateColorAsState(
        targetValue = if (active) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.error
        },
        animationSpec = motion.defaultEffectsSpec(),
        label = "statusHeroBadgeContainer"
    )
    val badgeInk = if (active) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onError
    }
    val badgeMorph = remember {
        Morph(start = MaterialShapes.Cookie6Sided, end = MaterialShapes.Cookie9Sided)
    }
    val badgeMorphProgress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = motion.defaultSpatialSpec(),
        label = "statusHeroBadgeMorph"
    )
    val badgeShape = if (!expressive) {
        CircleShape
    } else {
        // 同族饼干形：未激活是 Cookie6，激活形变为 Cookie9；形状只负责
        // 两态同一种 M3E 气质，状态仍由容器色与图标承载。
        MorphShape(badgeMorph, badgeMorphProgress)
    }
    val ink = if (active) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }
    val shape = LocalAppShapes.current.card
    Surface(
        color = container,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            // Inactive is a question the user wants answered again, not a
            // verdict: tapping re-runs the bind handshake (the framework's own
            // answer can lag a just-enabled module). Active needs no retry,
            // so the card stays inert.
            .then(
                if (!active) {
                    // Clip before clickable so the M3 ripple stays inside the
                    // rounded card (see ComposeTokens.kt red lines).
                    // Explicit Role.Button: the default Clickable role is
                    // already Button, so this is documentation, not a fix —
                    // the re-check card reads as a button to TalkBack either
                    // way. Stated so the contract survives a refactor to
                    // another gesture modifier that might not set a role.
                    Modifier
                        .clip(shape)
                        .clickable(role = Role.Button, onClick = onRecheck)
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 88.dp)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(badgeContainer, badgeShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(
                        if (active) R.drawable.ic_status_enabled else R.drawable.ic_status_not_active
                    ),
                    contentDescription = null,
                    tint = badgeInk,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(
                        if (active) R.string.status_activated else R.string.status_not_activated
                    ),
                    color = ink,
                    style = emphasizedTitleLarge()
                )
                Text(
                    text = stringResource(
                        R.string.status_version_line, versionName, versionCode
                    ),
                    // Full ink, no alpha cut: the sub-line's hierarchy comes
                    // from the type role itself. The 0.8f wash measured fine on
                    // common palettes but is an unpaired foreground — composited
                    // over the container it can slip under the 4.5:1 body-text
                    // floor on some seed/style combos (the same trap the red
                    // lines call out), while the paired role never does.
                    //
                    // bodyMedium, not bodySmall: this is the supporting line of
                    // a headline, the same slot a row's second line occupies, so
                    // it takes the same grade the rows read.
                    color = ink,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            if (apiVersion > 0) {
                // The service's API level: a quiet pill in the card's own ink,
                // not a colored chip — it is metadata, not an action.
                Surface(
                    color = ink.copy(alpha = 0.14f),
                    shape = CircleShape
                ) {
                    Text(
                        text = "API $apiVersion",
                        color = ink,
                        style = emphasizedLabelLarge(),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

/**
 * Miuix activation card: green container when active, oversized circled tick
 * watermark bleeding off the bottom-end corner, verdict, version and API lines.
 * Inactive uses the default surface and retries on tap.
 */
@Composable
private fun MiuixStatusHero(
    active: Boolean,
    apiVersion: Int,
    versionName: String,
    versionCode: Long,
    onRecheck: () -> Unit
) {
    // Which side of the fixed green pair to wear: the app's own palette owns
    // darkness (it can force dark against the system), so the page background's
    // luminance is the honest read — not isSystemInDarkTheme().
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = if (active) {
                CardDefaults.defaultColors(
                    color = if (dark) Color(0xFF1A3825) else Color(0xFFDFFAE4)
                )
            } else {
                CardDefaults.defaultColors()
            },
            onClick = { if (!active) onRecheck() },
            showIndication = !active,
            pressFeedbackType = PressFeedbackType.Tilt
        ) {
            Box {
                // Watermark bleeds past the bottom-end corner and clips there.
                val watermarkTint = if (active) {
                    Color(0xFF36D167)
                } else {
                    MiuixTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset(27.dp, 31.dp),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check_circle_outline),
                        contentDescription = null,
                        tint = watermarkTint,
                        modifier = Modifier.size(110.dp)
                    )
                }
                // Verdict and version anchored top-start; API level pinned bottom-start.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp, 14.dp),
                    contentAlignment = Alignment.TopStart
                ) {
                    Column {
                        MiuixText(
                            text = stringResource(
                                if (active) R.string.status_activated else R.string.status_not_activated
                            ),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        MiuixText(
                            text = stringResource(
                                R.string.status_card_version, versionName, versionCode
                            ),
                            fontSize = 15.sp
                        )
                    }
                }
                if (apiVersion > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp, 10.dp),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        MiuixText(
                            text = "API $apiVersion",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

/**
 * One informative device row. No click: the information is the whole feature,
 * and in M3 a state layer means "this activates something" — an empty handler
 * put a click action on the row's semantics and had a screen reader offer a
 * device property as a control. (This is the row family the records page's
 * config rows were modelled on; both lost the same no-op click.)
 */
@Composable
private fun InfoRow(
    iconRes: Int,
    titleRes: Int,
    value: String,
    first: Boolean,
    last: Boolean
) {
    GroupRow(first = first, last = last, onClick = null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RowIcon(painter = painterResource(iconRes))
            Column(modifier = Modifier.weight(1f)) {
                if (LocalUiStyle.current.isMiuixBased) {
                    // MiuixText keeps this look's typeface; material3 Text would
                    // fall back to the Material family.
                    MiuixText(
                        text = stringResource(titleRes),
                        fontSize = MiuixTheme.textStyles.headline1.fontSize,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurface
                    )
                    MiuixText(
                        text = value,
                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                } else {
                    Text(
                        text = stringResource(titleRes),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = emphasizedBodyLarge()
                    )
                    Text(
                        // Two-line item with no gap: pageSecondaryStyle is the
                        // list token's bodyMedium now, and 24 + 20 against the
                        // row's 14/14 lands on the 72dp token by itself.
                        text = value,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = pageSecondaryStyle()
                    )
                }
            }
        }
    }
}

// `deviceName()` / `osVersion()` / `androidVersion()` / `systemProperty()` now
// live in DeviceInfo.kt: the diagnostics export states the same three rows, and
// two copies would drift the moment a prop fallback changes.

/** M3E badge morph, scaled and centred into the badge box like `toShape`. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private class MorphShape(
    private val morph: Morph,
    private val progress: Float
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = morph.toPath(progress = progress, startAngle = 0)
        val matrix = Matrix()
        matrix.scale(size.width, size.height)
        path.transform(matrix)
        val bounds = path.getBounds()
        path.translate(
            Offset(
                size.width / 2f - bounds.center.x,
                size.height / 2f - bounds.center.y
            )
        )
        return Outline.Generic(path)
    }
}

@Preview(name = "ModuleStatus — light", showBackground = true)
@Preview(
    name = "ModuleStatus — dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ModuleStatusScreenPreview() {
    HyperGreezeTheme {
        Surface {
            ModuleStatusScreen(
                active = true,
                apiVersion = 102,
                managerVersion = "LSPosed 1.10.2",
                versionName = "5.0.0",
                versionCode = 70,
                onDiagnostics = {},
                onAbout = {},
                onCheckUpdate = {},
                onUpdateOpen = {},
                onRecheck = {}
            )
        }
    }
}
