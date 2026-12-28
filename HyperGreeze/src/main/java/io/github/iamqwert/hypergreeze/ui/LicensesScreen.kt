package io.github.iamqwert.hypergreeze.ui

import android.content.Context
import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import androidx.compose.ui.graphics.luminance
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.theme.UiStyle
import io.github.iamqwert.hypergreeze.UiUtils
import io.github.iamqwert.hypergreeze.theme.HyperGreezeTheme
import io.github.iamqwert.hypergreeze.theme.LocalAppSurfaces
import io.github.iamqwert.hypergreeze.theme.LocalIsExpressive
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.launch

/** Open-source license list: project name + license, with a detail dialog. */
@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun LicensesScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    var openSheet by remember { mutableStateOf<LicenseSheet?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // Read here, in composition — LocalUiStyle.current is a @Composable read
    // and the dialog's callback below is a plain lambda.
    val miuixNow = LocalUiStyle.current.isMiuixBased

    // Opens a repository, with the page's fallback when nothing can take the
    // URL: a system toast under Miuix, a snackbar under Material. It backs both
    // a licence dialog's 查看源代码 and, directly, any row that ships no licence
    // text yet still links to its repository.
    val openUrl: (String) -> Unit = { url ->
        // Dismiss any open dialog first: a toast/snackbar raised while it is up
        // would be drawn behind the dialog window and never seen.
        openSheet = null
        if (!UiUtils.openUrl(context, url)) {
            if (miuixNow) {
                Toast.makeText(context, url, Toast.LENGTH_SHORT).show()
            } else {
                scope.launch { snackbarHostState.showSnackbar(url) }
            }
        }
    }

    PageScaffold(
        titleRes = R.string.licenses_title,
        onBack = onBack,
        modifier = modifier,
        snackbarHostState = snackbarHostState
    ) { innerPadding ->
        val listState = rememberPageListState()
        LicensesBody(
            // Content padding so rows scroll under the glass bar.
            topPadding = innerPadding.calculateTopPadding(),
            bottomPadding = innerPadding.calculateBottomPadding(),
            listState = listState,
            onOpenSheet = { openSheet = it },
            onOpenUrl = openUrl
        )
        // Miuix scroll indicator beside the list.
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
        // Inside the scaffold subtree so the Miuix overlay dialog finds its popup host.
        openSheet?.let { sheet ->
            LicenseDialog(
                sheet = sheet,
                onDismiss = { openSheet = null },
                onOpenSource = openUrl
            )
        }
    }
}

/** One license body waiting to be shown, with the repository that ships it. */
private data class LicenseSheet(val title: String, val rawRes: Int, val url: String?)

@Composable
private fun LicensesBody(
    topPadding: Dp,
    bottomPadding: Dp,
    listState: LazyListState,
    onOpenSheet: (LicenseSheet) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val miuixRows = LocalUiStyle.current.isMiuixBased

    val inset = pageHorizontalInset()
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .listScrollEndHaptic()
            .padding(start = inset, end = inset),
        state = listState,
        // The gesture-hint strip is scroll-through, not a hard stop. The top
        // inset rides here (not on the modifier) so rows pass under the glass
        // bar while scrolling.
        contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding)
    ) {
        item {
            SectionTitle(R.string.licenses_section_deps, first = true)
            SettingsGroup {
                DEPS.forEachIndexed { index, dep ->
                    val name = dep[0]
                    val version = dep[1]
                    val license = dep[2]
                    val url = dep[3]
                    val first = index == 0
                    val last = index == DEPS.lastIndex
                    GroupRow(first = first, last = last, onClick = {
                        onOpenSheet(LicenseSheet(name, licenseRawFor(name, license), url))
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                // A name that would crowd the version truncates instead of
                                // wrapping; the version sits on its own line, flush under
                                // the name, with the license following.
                                AppText(
                                    text = name,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = pageBodyStyle(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row {
                                    if (version.isNotEmpty()) {
                                        AppText(
                                            text = version,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = pageSecondaryStyle()
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    AppText(
                                        text = license,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = pageSecondaryStyle()
                                    )
                                }
                            }
                            if (miuixRows) {
                                MiuixChevron()
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionTitle(R.string.licenses_section_refs)
            SettingsGroup {
                REFERENCES.forEachIndexed { index, ref ->
                    val name = ref[0]
                    val license = ref[1]
                    val url = ref[2]
                    val first = index == 0
                    val last = index == REFERENCES.lastIndex
                    // 「—」 marks a repository that ships no LICENSE file, so there
                    // is no text to open a sheet for. Such a row is inert only when
                    // it also has no link; with a URL the tap opens the repository
                    // directly, same as a 查看源代码.
                    val noLicense = license == "—"
                    val hasUrl = url.isNotEmpty()
                    val click: () -> Unit = when {
                        noLicense && hasUrl -> ({ onOpenUrl(url) })
                        noLicense -> ({})
                        else -> ({
                            onOpenSheet(LicenseSheet(name, licenseRawFor(name, license), url))
                        })
                    }
                    GroupRow(first = first, last = last, onClick = click) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                AppText(
                                    text = name,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = pageBodyStyle()
                                )
                                AppText(
                                    text = license,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = pageSecondaryStyle()
                                )
                            }
                            // The door mark shows whenever the tap leads somewhere —
                            // a licence sheet, or the repository link on a
                            // no-licence row. A truly inert (no link, no licence)
                            // row wears none.
                            if (miuixRows && (!noLicense || hasUrl)) {
                                MiuixChevron()
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

/** Full license text dialog. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LicenseDialog(
    sheet: LicenseSheet,
    onDismiss: () -> Unit,
    onOpenSource: (String) -> Unit
) {
    val context = LocalContext.current
    val body = remember(sheet.rawRes) { readLicenseText(context, sheet.rawRes) }
    val sourceLabel = stringResource(R.string.view_source_code)
    val closeLabel = stringResource(R.string.dialog_close)

    // Under Miuix this is InstallerX's licence dialog, not the generic one: the
    // text rides in a card on the dialog's raised container, scrolls inside it
    // with Miuix's own overscroll, and the actions are two full-width Miuix
    // buttons at the foot. Under Material it uses BasicAlertDialog so the
    // title-to-body and body-to-actions spacing stay balanced.
    if (LocalUiStyle.current.isMiuixBased) {
        MiuixLicenseDialog(
            sheet = sheet,
            body = body,
            sourceLabel = sourceLabel,
            closeLabel = closeLabel,
            onDismiss = onDismiss,
            onOpenSource = onOpenSource
        )
        return
    }
    MaterialLicenseDialog(
        sheet = sheet,
        body = body,
        sourceLabel = sourceLabel,
        closeLabel = closeLabel,
        onDismiss = onDismiss,
        onOpenSource = onOpenSource
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MaterialLicenseDialog(
    sheet: LicenseSheet,
    body: String,
    sourceLabel: String,
    closeLabel: String,
    onDismiss: () -> Unit,
    onOpenSource: (String) -> Unit
) {
    val expressive = LocalIsExpressive.current
    // Cap the body to a share of the host window height; measure the window, not the
    // configuration (split-screen). Zero means unmeasured yet — leave uncapped.
    val density = LocalDensity.current
    val bodyHeight = with(density) {
        val px = LocalWindowInfo.current.containerSize.height
        if (px <= 0) Dp.Infinity else (px * 0.55f).toDp()
    }
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(min = 280.dp, max = 560.dp),
            shape = AlertDialogDefaults.shape,
            color = LocalAppSurfaces.current.popup,
            tonalElevation = AlertDialogDefaults.TonalElevation,
        ) {
            Column(
                modifier = Modifier.padding(
                    start = 24.dp,
                    top = 24.dp,
                    end = 24.dp,
                    bottom = 12.dp
                )
            ) {
                Text(
                    text = sheet.title,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = if (expressive) {
                        MaterialTheme.typography.headlineSmallEmphasized
                    } else {
                        MaterialTheme.typography.headlineSmall
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
                SelectionContainer {
                    AppText(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = bodyHeight)
                            .verticalScroll(rememberScrollState()),
                        // readLicenseText appends a trailing newline; trim it here
                        // so short licences (e.g. MIT) do not add an extra blank
                        // line below the body under Material.
                        text = body.trimEnd(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = pageProseStyle(),
                        textAlign = TextAlign.Start
                    )
                }
                // Keep the gap above the action row (body -> buttons) equal to
                // the gap below it (buttons -> dialog bottom edge).
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    sheet.url?.let { url ->
                        OutlinedButton(
                            onClick = { onOpenSource(url) },
                            modifier = Modifier.weight(1f),
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Text(sourceLabel)
                        }
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = if (sheet.url != null) {
                            Modifier.weight(1f)
                        } else {
                            Modifier.fillMaxWidth()
                        },
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(closeLabel)
                    }
                }
            }
        }
    }
}

/** Join hard-wrapped 70-column LICENSE lines within paragraphs; strip BOM. */
private fun readLicenseText(context: Context, rawRes: Int): String {
    val raw = try {
        context.resources.openRawResource(rawRes).use { input ->
            input.readBytes().toString(StandardCharsets.UTF_8)
        }
    } catch (t: Throwable) {
        return ""
    }
    val text = raw.trimStart('\uFEFF').replace("\r\n", "\n").replace('\r', '\n')
    // These forks' LICENSE files carry two separate copyright lines. Joining
    // every line inside a paragraph merges the notices into one sentence,
    // which no longer matches the file shown on GitHub. Keep those copies
    // verbatim; the other single-copyright licences still get their hard wraps
    // joined for the phone's narrower text column.
    if (rawRes == R.raw.license_mit_onijiang0_fcmfix ||
        rawRes == R.raw.license_mit_zopulus_fcmfix_coloros17
    ) {
        return text.trim() + "\n"
    }
    return text
        .split(Regex("\n[ \t]*\n"))
        .joinToString("\n\n") { block ->
            block.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" ")
        }
        .trim() + "\n"
}

/** Maps a license row to its bundled LICENSE body; internal for unit tests. */
internal fun licenseRawFor(name: String, licenseLabel: String): Int = when {
    name == "Kr328/HyperOSFCMFix" -> R.raw.license_mit_hyperosfcmfix
    name == "ReedGAOOO/FCMGuard-HyperOS" -> R.raw.license_mit_fcmguard
    name == "1812z/HyperIsland" -> R.raw.license_mit_hyperisland
    name == "E3N-glotm/HyperOS-FCM-Unified-Guard" -> R.raw.license_mit_unifiedguard
    name == "ByteJuno/fcmfix-coloros" -> R.raw.license_mit_fcmfix_coloros
    name == "kooritea/fcmfix" -> R.raw.license_mit_fcmfix
    name == "onijiang0/fcmfix" -> R.raw.license_mit_onijiang0_fcmfix
    name == "zopulus/fcmfix-coloros17" -> R.raw.license_mit_zopulus_fcmfix_coloros17
    licenseLabel.contains("Apache") -> R.raw.license_apache2
    licenseLabel.contains("GPL") -> R.raw.license_gpl3
    licenseLabel.contains("MIT") -> R.raw.license_mit
    // JUnit is EPL-1.0, and the fallback below is Apache — without this branch the
    // row would have shown the wrong licence text under a correct-looking label.
    // Both spellings are accepted because SPDX ships the short form ("EPL-1.0",
    // "EPL-2.0") that carries no "Eclipse" substring.
    licenseLabel.contains("Eclipse") || licenseLabel.contains("EPL-") -> R.raw.license_epl1
    else -> R.raw.license_apache2
}

@Preview(name = "Licenses — light", showBackground = true)
@Preview(
    name = "Licenses — dark intent",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun LicensesScreenPreview() {
    HyperGreezeTheme {
        Surface {
            LicensesScreen(onBack = {})
        }
    }
}

private const val ANDROIDX_URL = "https://github.com/androidx/androidx"
private const val MCU_URL = "https://github.com/material-foundation/material-color-utilities"

/**
 * name, version ("" if none), license label, project URL.
 *
 * One row per third-party **project**, not per Gradle module: AndroidX is one
 * project with one licence and one repository, so its rows name the runtime
 * modules this app is built on rather than every transitive artifact. Versions
 * are resolved from `releaseRuntimeClasspath` and checked against the classes
 * surviving in `mapping/release/mapping.txt`.
 *
 * Omitted on purpose: BOMs and Gradle constraints (nothing to attribute), and
 * artifacts with no classes in the APK (`listenablefuture`, `jspecify`,
 * `org.jetbrains:annotations`, `kotlinx-collections-immutable`,
 * `poko-annotations`). AndroidX transitive families (graphics, savedstate,
 * emoji2, profileinstaller, startup, ...) belong to the same AndroidX project
 * and licence as the rows above.
 *
 * Special rows kept for attribution: JUnit is test-scope only; libxposed API is
 * compile-time only; Material Color Utilities is vendored under `mcu/`.
 */
private val DEPS = arrayOf(
    arrayOf("AndroidX Activity", "1.13.0", "Apache License 2.0", ANDROIDX_URL),
    arrayOf("AndroidX Annotation", "1.10.0", "Apache License 2.0", ANDROIDX_URL),
    arrayOf("AndroidX Arch Core", "2.2.0", "Apache License 2.0", ANDROIDX_URL),
    arrayOf("AndroidX Collection", "1.7.0", "Apache License 2.0", ANDROIDX_URL),
    arrayOf("AndroidX Compose Foundation", "1.14.0-alpha03", "Apache License 2.0", ANDROIDX_URL),
    arrayOf("AndroidX Compose Material3", "1.6.0-alpha03", "Apache License 2.0", ANDROIDX_URL),
    arrayOf("AndroidX Compose UI", "1.14.0-alpha03", "Apache License 2.0", ANDROIDX_URL),
    arrayOf("AndroidX Core", "1.20.0-rc01", "Apache License 2.0", ANDROIDX_URL),
    arrayOf("AndroidX Interpolator", "1.0.0", "Apache License 2.0", ANDROIDX_URL),
    // Miuix's responsive-layout chain (`material3-window-size-class`): real
    // runtime code in the APK (window + window-core).
    arrayOf("AndroidX Window", "1.5.0", "Apache License 2.0", ANDROIDX_URL),
    // Test scope only — nothing from it ships in the APK; listed because it is
    // a third-party project in the build with its own licence.
    arrayOf("JUnit", "4.13.2", "Eclipse Public License 1.0", "https://github.com/junit-team/junit4"),
    arrayOf("Kotlin Stdlib", "2.5.0", "Apache License 2.0", "https://github.com/JetBrains/kotlin"),
    // UpdateChecker's network check runs on Dispatchers.IO, so this is real runtime code in the APK.
    arrayOf(
        "Kotlinx Coroutines",
        "1.11.0",
        "Apache License 2.0",
        "https://github.com/Kotlin/kotlinx.coroutines"
    ),
    // Route keys are @Serializable and the back stack is persisted by serializing
    // them, so the runtime is load-bearing.
    arrayOf(
        "Kotlinx Serialization",
        "1.13.0",
        "Apache License 2.0",
        "https://github.com/Kotlin/kotlinx.serialization"
    ),
    arrayOf("libxposed API", "102.0.0", "Apache License 2.0", "https://github.com/libxposed/api"),
    arrayOf("libxposed Interface", "102.0.0", "Apache License 2.0", "https://github.com/libxposed"),
    arrayOf("libxposed Service", "102.0.0", "Apache License 2.0", "https://github.com/libxposed/service"),
    arrayOf("Lifecycle Common", "2.11.0", "Apache License 2.0", ANDROIDX_URL),
    arrayOf("Lifecycle Runtime", "2.11.0", "Apache License 2.0", ANDROIDX_URL),
    // Vendored source under mcu/ (no Gradle artifact) — listed for attribution.
    arrayOf("Material Color Utilities", "", "Apache License 2.0", MCU_URL),
    // What Miuix derives its Monet schemes from (莫奈颜色); ships alongside the
    // vendored colour utilities above, each dressing a different half of the UI.
    arrayOf(
        "Material Kolor Color Utilities",
        "6.1.0",
        "Apache License 2.0",
        "https://github.com/jordond/materialkolor"
    ),
    // The Miuix look (界面风格 = Miuix): one row for the project though it ships
    // as several artifacts (miuix-ui, miuix-preference, miuix-icons-symbol, ...).
    arrayOf(
        "Miuix",
        "0.9.5-rc07",
        "Apache License 2.0",
        "https://github.com/compose-miuix-ui/miuix"
    ),
    // What Miuix hooks predictive back through on Android.
    arrayOf("NavigationEvent", "1.2.0", "Apache License 2.0", ANDROIDX_URL),
    arrayOf("VersionedParcelable", "1.1.1", "Apache License 2.0", ANDROIDX_URL),
)

/** name, license label, project URL. */
private val REFERENCES = arrayOf(
    // The batch mode's bar and row language — the entry beside the overflow,
    // close/select-all/overflow on the selection bar, a checkbox on the row —
    // follows this app's design.
    arrayOf("1812z/HyperIsland", "MIT License", "https://github.com/1812z/HyperIsland"),
    arrayOf("250king/HyperOS_FCM_Live", "GPL-3.0", "https://github.com/250king/HyperOS_FCM_Live"),
    // Same MIUIX / soft-glass family — the row links to its releases page.
    arrayOf("AritxOnly/F1Info", "GPL-3.0", "https://github.com/AritxOnly/F1Info/releases"),
    arrayOf("billtv/HyperOS_FCM_Live", "GPL-3.0", "https://github.com/billtv/HyperOS_FCM_Live"),
    // A sibling repair in the same family as the ColorOS row at the foot of this
    // list: FCM tuned for ColorOS 16/17 (国行), derived from kooritea/fcmfix.
    arrayOf("ByteJuno/fcmfix-coloros", "MIT License", "https://github.com/ByteJuno/fcmfix-coloros"),
    arrayOf("dingwen07/hyperos-fcm-fix", "GPL-3.0", "https://github.com/dingwen07/hyperos-fcm-fix"),
    // The sibling implementation P7 was measured against: the same delivery chain,
    // repaired without a hook framework — static patches on services/miui-services plus a
    // shell-side connection guard (DNS-aware probing, soft reconnect, a Box port
    // exception). Reading it is what produced this module's alarm-cadence verdict,
    // and the parts it can do that a hook cannot — iptables and dumpsys — are
    // recorded here as the boundary rather than attempted.
    arrayOf(
        "E3N-glotm/HyperOS-FCM-Unified-Guard",
        "MIT License",
        "https://github.com/E3N-glotm/HyperOS-FCM-Unified-Guard"
    ),
    arrayOf(
        "google/material-design-icons",
        "Apache License 2.0",
        "https://github.com/google/material-design-icons"
    ),
    arrayOf("HappyMax0/FCMPushViewer", "Apache License 2.0", "https://github.com/HappyMax0/FCMPushViewer"),
    // Rust daemon + Root/Shizuku Settings reconciliation; the MILLET write
    // stability/verification check is adapted from its engine.
    arrayOf("HCen229/Hyper-FCM", "GPL-3.0", "https://github.com/HCen229/Hyper-FCM"),
    arrayOf("Howard20181/HyperOS_FCM_Live", "GPL-3.0", "https://github.com/Howard20181/HyperOS_FCM_Live"),
    arrayOf("Kr328/HyperOSFCMFix", "MIT License", "https://github.com/Kr328/HyperOSFCMFix"),
    arrayOf("Kwensiu/DPIS", "GPL-3.0", "https://github.com/Kwensiu/DPIS"),
    // The retired GCM reconnect repair (4.1.1) followed this module's catch-up
    // shape: a stale-connection check after the heartbeat timer's countdown
    // expires, then a GCM_RECONNECT broadcast.
    arrayOf("kooritea/fcmfix", "MIT License", "https://github.com/kooritea/fcmfix"),
    // The title-bar glass ([MiuixGlassTopAppBar]) is this app's own app-bar
    // construction: the list underlaps the bar, and that underlap is what the
    // blur samples.
    arrayOf("LibChecker/LibChecker", "GPL-3.0", "https://github.com/LibChecker/LibChecker"),
    arrayOf("tiann/KernelSU", "GPL-3.0", "https://github.com/tiann/KernelSU"),
    // MIT LICENSE now ships in the repository, with kooritea's copyright kept
    // alongside onijiang0's modification notice — so the row opens its own
    // licence sheet instead of just linking to the project.
    arrayOf("onijiang0/fcmfix", "MIT License", "https://github.com/onijiang0/fcmfix"),
    arrayOf("ReedGAOOO/FCMGuard-HyperOS", "MIT License", "https://github.com/ReedGAOOO/FCMGuard-HyperOS"),
    arrayOf("reF1nd/HyperOS_FCM_Live", "GPL-3.0", "https://github.com/reF1nd/HyperOS_FCM_Live"),
    // The idea to put the settings icon at the home bar's leading edge came
    // from this manager's own leading-edge placement.
    arrayOf("Replica0110/Lyrico", "Apache License 2.0", "https://github.com/Replica0110/Lyrico"),
    arrayOf("wxxsfxyzm/InstallerX-Revived", "GPL-3.0", "https://github.com/wxxsfxyzm/InstallerX-Revived"),
    // The home shell's bottom-bar tab typography — the icon-and-label pill the
    // Miuix docked bar wears — is this client's PillTabItem recipe, ported.
    arrayOf("YuKongA/Mishka", "GPL-3.0", "https://github.com/YuKongA/Mishka"),
    // A sibling repair in the same family: FCM tuned for ColorOS 17. Its MIT
    // LICENSE keeps both kooritea's and ByteJuno's copyright lines, so the row
    // opens its own licence sheet like the other MIT references.
    arrayOf("zopulus/fcmfix-coloros17", "MIT License", "https://github.com/zopulus/fcmfix-coloros17"),
    arrayOf("zuohl/HyperOS_FCM_Live", "GPL-3.0", "https://github.com/zuohl/HyperOS_FCM_Live"),
)

/**
 * Miuix chevron, matching ArrowPreference's 10×16 footprint and quiet grey.
 */
@Composable
private fun MiuixChevron() {
    val flipModifier = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
        Modifier.graphicsLayer { scaleX = -1f }
    } else {
        Modifier
    }
    Image(
        modifier = Modifier
            .size(width = 10.dp, height = 16.dp)
            .wrapContentSize(unbounded = true)
            .size(width = 12.dp, height = 32.dp)
            .then(flipModifier),
        painter = rememberSymbolPainter(MiuixIcons.Symbol.Next, weight = SymbolWeights.Light),
        contentDescription = null,
        colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurfaceVariantActions)
    )
}

/**
 * Miuix licence dialog: scrollable card capped at a share of the window, with
 * 查看源代码 / 关闭 buttons below. No SelectionContainer — long-press selection
 * paints a stray dark blob in the dialog window.
 */
@Composable
private fun MiuixLicenseDialog(
    sheet: LicenseSheet,
    body: String,
    sourceLabel: String,
    closeLabel: String,
    onDismiss: () -> Unit,
    onOpenSource: (String) -> Unit
) {
    GlassDialog(
        show = true,
        title = sheet.title,
        backdrop = LocalPageBackdrop.current,
        onDismissRequest = onDismiss,
    ) {
        val density = LocalDensity.current
        val containerSize = LocalContainerSize.current ?: LocalWindowInfo.current.containerSize
        val bodyHeight = with(density) {
            val px = containerSize.height
            if (px <= 0) Dp.Infinity else (px * 0.45f).toDp()
        }
        val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
        val nestedCardColor = MiuixTheme.colorScheme.onBackground.copy(
            alpha = if (isDark) 36f / 255f else 15f / 255f,
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            MiuixCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = bodyHeight),
                colors = MiuixCardDefaults.defaultColors(color = nestedCardColor),
            ) {
                AppText(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    text = body,
                    color = MiuixTheme.colorScheme.onSurfaceContainer,
                    style = pageProseStyle(),
                    textAlign = TextAlign.Start
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (sheet.url != null) {
                    GlassDialogButton(
                        modifier = Modifier.weight(1f),
                        role = GlassDialogButtonRole.Normal,
                        onClick = { onOpenSource(sheet.url) },
                    ) {
                        MiuixText(
                            text = sourceLabel,
                            style = MiuixTheme.textStyles.button,
                        )
                    }
                }
                GlassDialogButton(
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Primary,
                    onClick = onDismiss,
                ) {
                    MiuixText(
                        text = closeLabel,
                        style = MiuixTheme.textStyles.button,
                    )
                }
            }
        }
    }
}
