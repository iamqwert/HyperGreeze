@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package io.github.iamqwert.hypergreeze.records

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.FcmAppScan
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.LocalAppSurfaces
import io.github.iamqwert.hypergreeze.theme.LocalIsExpressive
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.theme.emphasizedBodyLarge
import io.github.iamqwert.hypergreeze.ui.GroupRow
import io.github.iamqwert.hypergreeze.ui.MiuixMetrics
import io.github.iamqwert.hypergreeze.ui.PageScaffold
import io.github.iamqwert.hypergreeze.ui.SectionTitle
import io.github.iamqwert.hypergreeze.ui.SettingsGroup
import io.github.iamqwert.hypergreeze.ui.pageHorizontalInset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Shared read-only archive cache so secondary detail routes open instantaneously
 * with the same archive the main records dashboard just displayed.
 */
internal object RecordsSessionCache {
    @Volatile
    var latestArchive: RecordsStore.Archive? = null
}

@Composable
private fun rememberSharedArchive(): RecordsStore.Archive {
    val context = LocalContext.current
    var archive by remember {
        mutableStateOf(
            RecordsSessionCache.latestArchive ?: RecordsStore.Archive(
                snapshot = null,
                fetchedAt = 0L,
                events = emptyList()
            )
        )
    }
    LaunchedEffect(Unit) {
        if (RecordsSessionCache.latestArchive == null) {
            val loaded = withContext(Dispatchers.IO) { RecordsStore.load(context) }
            RecordsSessionCache.latestArchive = loaded
            archive = loaded
        }
    }
    return archive
}

/**
 * Secondary Page 1: Push profile & per-app health check (strictly read-only).
 *
 * Shows per-app delivery bar ranking, quota-capped apps, declared-not-registered
 * apps, and client queue / affinity summary — never jumps to system settings or
 * modifies device state.
 */
@Composable
fun RecordsPushHealthScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val archive = rememberSharedArchive()
    val snapshot = archive.snapshot
    val inset = pageHorizontalInset()
    val miuix = LocalUiStyle.current.isMiuixBased

    val pushStats = remember(archive.events) { RecordsAnalytics.buildPushStats(archive.events) }
    val declaredFcm = remember(snapshot?.queuedPackages) {
        val queued = snapshot?.queuedPackages.orEmpty()
        if (queued.isEmpty()) emptySet() else runCatching {
            FcmAppScan.queryFcmPackages(context.packageManager) { _, _ -> }
        }.getOrDefault(emptySet())
    }
    val pushDiff = remember(declaredFcm, snapshot?.queuedPackages) {
        val queued = snapshot?.queuedPackages.orEmpty()
        if (declaredFcm.isEmpty() || queued.isEmpty()) null else PushHealth.compare(declaredFcm, queued)
    }
    val appLabels = remember(pushStats, snapshot?.queuedPackages, snapshot?.affinityScores, pushDiff, archive.standbyBuckets) {
        val pm = context.packageManager
        val pkgs = buildSet {
            pushStats.forEach { add(it.packageName) }
            snapshot?.queuedPackages?.let { addAll(it) }
            snapshot?.affinityScores?.forEach { add(it.packageName) }
            pushDiff?.let { addAll(it.declaredOnly); addAll(it.registeredOnly) }
            addAll(archive.standbyBuckets.keys)
        }
        pkgs.associateWith { pkg ->
            runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrDefault(pkg)
        }
    }

    PageScaffold(
        titleRes = R.string.records_detail_push_title,
        onBack = onBack,
        showBack = true,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = inset,
                    top = innerPadding.calculateTopPadding(),
                    end = inset,
                    bottom = innerPadding.calculateBottomPadding() + 16.dp
                )
        ) {
            SectionTitle(R.string.records_detail_push_ranking, first = true)
            if (pushStats.isEmpty()) {
                SettingsGroup {
                    DetailInfoRow(
                        label = stringResource(R.string.records_bento_push_title),
                        value = stringResource(R.string.records_detail_push_empty),
                        first = true,
                        last = true
                    )
                }
            } else {
                val maxCount = pushStats.maxOf { it.totalCount }.coerceAtLeast(1)
                PushRankingCard(
                    stats = pushStats.take(12),
                    maxCount = maxCount,
                    appLabels = appLabels,
                    miuix = miuix
                )
            }

            if (snapshot != null) {
                val queueRows = pushAppConfigRows(snapshot, appLabels, archive.standbyBuckets, pushDiff)
                if (queueRows.isNotEmpty()) {
                    SectionTitle(R.string.records_detail_health_queue_title)
                    SettingsGroup {
                        queueRows.forEachIndexed { idx, (label, value) ->
                            DetailInfoRow(
                                label = label,
                                value = value,
                                first = idx == 0,
                                last = idx == queueRows.lastIndex
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PushRankingCard(
    stats: List<AppPushStat>,
    maxCount: Int,
    appLabels: Map<String, String>,
    miuix: Boolean
) {
    val content: @Composable () -> Unit = {
        stats.forEachIndexed { index, stat ->
            val name = appLabels[stat.packageName] ?: stat.packageName
            val fraction = (stat.totalCount.toFloat() / maxCount.toFloat()).coerceIn(0.06f, 1f)
            val meta = buildList {
                add(stringResource(R.string.records_detail_push_count, stat.deliveredCount))
                if (stat.failedCount > 0) {
                    add(stringResource(R.string.records_detail_push_failed, stat.failedCount))
                }
                stat.avgArrivalMs?.let {
                    add(stringResource(R.string.records_detail_push_avg_ms, it))
                }
            }.joinToString(" · ")

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (miuix) {
                        MiuixText(
                            text = name,
                            fontSize = MiuixTheme.textStyles.headline1.fontSize,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        MiuixText(
                            text = meta,
                            fontSize = MiuixTheme.textStyles.footnote1.fontSize,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                    } else {
                        Text(
                            text = name,
                            style = emphasizedBodyLarge(),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (miuix) MiuixTheme.colorScheme.outline.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (miuix) MiuixTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.primary
                            )
                    )
                }
            }
            if (index < stats.lastIndex) {
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (miuix) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = MiuixMetrics.CardRadius,
            insideMargin = PaddingValues(16.dp),
            colors = CardDefaults.defaultColors()
        ) {
            content()
        }
    } else {
        Surface(
            color = LocalAppSurfaces.current.card,
            shape = RoundedCornerShape(if (LocalIsExpressive.current) 24.dp else 18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                content()
            }
        }
    }
}

/**
 * Secondary Page 2: Full categorized activity timeline with six category tabs.
 * Strictly read-only.
 */
@Composable
fun RecordsEventsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val archive = rememberSharedArchive()
    val inset = pageHorizontalInset()
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val selectedTab = EventTab.entries[selectedTabIndex.coerceIn(EventTab.entries.indices)]
    val classes = remember(archive.events) {
        archive.events.associateWith { EventTaxonomy.classes(it) }
    }

    PageScaffold(
        titleRes = R.string.records_detail_events_title,
        onBack = onBack,
        showBack = true,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            EventsTabRow(
                selected = selectedTab,
                onSelect = { selectedTabIndex = it.ordinal },
                modifier = Modifier.padding(start = inset, top = 6.dp, end = inset, bottom = 8.dp)
            )
            EventsContent(
                archive = archive,
                selected = selectedTab,
                classes = classes,
                inset = inset,
                bottomPad = innerPadding.calculateBottomPadding() + 16.dp,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Secondary Page 0: Module guard interventions since boot.
 * Strictly read-only breakdown of the four lock-free hook counters.
 */
@Composable
fun RecordsGuardStatsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val archive = rememberSharedArchive()
    val stats = archive.guardStats
    val inset = pageHorizontalInset()
    val miuix = LocalUiStyle.current.isMiuixBased

    PageScaffold(
        titleRes = R.string.records_bento_guard_title,
        onBack = onBack,
        showBack = true,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = inset,
                    top = innerPadding.calculateTopPadding() + 4.dp,
                    end = inset,
                    bottom = innerPadding.calculateBottomPadding() + 16.dp
                )
        ) {
            GuardSummaryCard(stats = stats)

            SectionTitle(R.string.records_guard_breakdown_section)
            if (stats == null || stats.isEmpty) {
                SettingsGroup {
                    GroupRow(first = true, last = true, onClick = null) {
                        val emptyDesc = stringResource(R.string.records_guard_empty_desc)
                        if (miuix) {
                            MiuixText(
                                text = emptyDesc,
                                fontSize = MiuixTheme.textStyles.body2.fontSize,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                        } else {
                            Text(
                                text = emptyDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                val items = listOf(
                    Triple(
                        R.string.records_guard_freeze,
                        R.string.records_guard_freeze_desc,
                        stats.freezeExempts
                    ),
                    Triple(
                        R.string.records_guard_broadcast,
                        R.string.records_guard_broadcast_desc,
                        stats.broadcastGuards
                    ),
                    Triple(
                        R.string.records_guard_alarm,
                        R.string.records_guard_alarm_desc,
                        stats.alarmGuards
                    ),
                    Triple(
                        R.string.records_guard_sleep,
                        R.string.records_guard_sleep_desc,
                        stats.sleepWakelockGuards
                    )
                )
                SettingsGroup {
                    items.forEachIndexed { index, (titleRes, descRes, count) ->
                        GuardCounterRow(
                            title = stringResource(titleRes),
                            description = stringResource(descRes),
                            count = count,
                            first = index == 0,
                            last = index == items.lastIndex
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GuardSummaryCard(
    stats: GuardStatsSnapshot?,
    modifier: Modifier = Modifier
) {
    val totalText = stats?.total?.toString() ?: "—"
    val subtitle = when {
        stats == null || stats.isEmpty -> stringResource(R.string.records_bento_guard_empty)
        stats.sinceMs > 0L -> stringResource(R.string.records_guard_since, timeOf(stats.sinceMs))
        else -> stringResource(R.string.records_bento_guard_sub_all)
    }

    if (LocalUiStyle.current.isMiuixBased) {
        Card(
            modifier = modifier.fillMaxWidth(),
            cornerRadius = MiuixMetrics.CardRadius,
            insideMargin = PaddingValues(16.dp),
            colors = CardDefaults.defaultColors()
        ) {
            MiuixText(
                text = stringResource(R.string.records_guard_total),
                fontSize = MiuixTheme.textStyles.footnote1.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
            Spacer(modifier = Modifier.height(6.dp))
            MiuixText(
                text = totalText,
                fontSize = MiuixTheme.textStyles.title2.fontSize,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            MiuixText(
                text = subtitle,
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }
        return
    }

    val shape = RoundedCornerShape(if (LocalIsExpressive.current) 28.dp else 20.dp)
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = shape,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.records_guard_total),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = totalText,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
            )
        }
    }
}

@Composable
private fun GuardCounterRow(
    title: String,
    description: String,
    count: Long,
    first: Boolean,
    last: Boolean
) {
    val miuix = LocalUiStyle.current.isMiuixBased
    GroupRow(first = first, last = last, onClick = null) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (miuix) {
                    MiuixText(
                        text = title,
                        fontSize = MiuixTheme.textStyles.headline1.fontSize,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurface
                    )
                    MiuixText(
                        text = description,
                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                } else {
                    Text(
                        text = title,
                        style = emphasizedBodyLarge(),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            if (miuix) {
                MiuixText(
                    text = count.toString(),
                    fontSize = MiuixTheme.textStyles.title4.fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.primary
                )
            } else {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/**
 * Secondary Page 3: Raw GMS link & transport parameters.
 * Strictly read-only; app-level push lists live in [RecordsPushHealthScreen],
 * and boot guard counters live in [RecordsGuardStatsScreen].
 */
@Composable
fun RecordsDetailsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val archive = rememberSharedArchive()
    val snapshot = archive.snapshot
    val inset = pageHorizontalInset()

    PageScaffold(
        titleRes = R.string.records_detail_params_title,
        onBack = onBack,
        showBack = true,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = inset,
                    top = innerPadding.calculateTopPadding(),
                    end = inset,
                    bottom = innerPadding.calculateBottomPadding() + 16.dp
                )
        ) {
            if (snapshot != null) {
                val lastClose = remember(archive.events) {
                    archive.events.firstNotNullOfOrNull { event ->
                        if (EventTaxonomy.kindOf(event) != GcmEvent.EventKind.ServerClose) {
                            return@firstNotNullOfOrNull null
                        }
                        GcmDumpParser.parseClose(event.text)?.let { it.code to event.ts }
                    }
                }
                val updatedValue = when {
                    archive.fetchedAt == 0L -> stringResource(R.string.records_never)
                    archive.isStale(System.currentTimeMillis()) -> stringResource(
                        R.string.records_updated_stale,
                        timeOf(archive.fetchedAt)
                    )
                    else -> timeOf(archive.fetchedAt)
                }
                DetailConfigSection(
                    titleRes = R.string.records_section_connection,
                    rows = connectionConfigRows(
                        snapshot = snapshot,
                        lastClose = lastClose,
                        stateDetail = connectionVerdictDetail(archive),
                        updatedValue = updatedValue
                    ),
                    first = true
                )
                DetailConfigSection(R.string.records_section_network, networkConfigRows(snapshot))
                DetailConfigSection(R.string.records_section_heartbeat, heartbeatConfigRows(snapshot))
                DetailConfigSection(R.string.records_section_push, pushTransportConfigRows(snapshot))
                DetailConfigSection(R.string.records_section_error, errorConfigRows(snapshot))
            }
        }
    }
}

@Composable
private fun DetailConfigSection(
    titleRes: Int,
    rows: List<Pair<String, String>>,
    first: Boolean = false
) {
    if (rows.isEmpty()) return
    SectionTitle(titleRes, first = first)
    SettingsGroup {
        rows.forEachIndexed { index, (label, value) ->
            DetailInfoRow(
                label = label,
                value = value,
                first = index == 0,
                last = index == rows.lastIndex
            )
        }
    }
}

@Composable
private fun DetailInfoRow(
    label: String,
    value: String,
    first: Boolean,
    last: Boolean
) {
    GroupRow(first = first, last = last, onClick = null) {
        Column {
            if (LocalUiStyle.current.isMiuixBased) {
                MiuixText(
                    text = label,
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
                    text = label,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = emphasizedBodyLarge()
                )
                Text(
                    text = value,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
