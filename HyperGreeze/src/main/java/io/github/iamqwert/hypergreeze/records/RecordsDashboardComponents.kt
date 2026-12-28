@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package io.github.iamqwert.hypergreeze.records

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import androidx.graphics.shapes.Morph
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.LocalAppSurfaces
import io.github.iamqwert.hypergreeze.theme.LocalIsExpressive
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.theme.emphasizedTitleLarge
import io.github.iamqwert.hypergreeze.ui.AdaptiveGlassSegmentedTabRow
import io.github.iamqwert.hypergreeze.ui.GROUP_ROW_GAP
import io.github.iamqwert.hypergreeze.ui.LocalTopAppBarBackdrop
import io.github.iamqwert.hypergreeze.ui.MiuixMetrics
import io.github.iamqwert.hypergreeze.ui.connectedGroupShape
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

private val HEALTH_GREEN = Color(0xFF2E9E5B)
private val HEALTH_AMBER = Color(0xFFE8A33D)
private val HEALTH_RED = Color(0xFFE51C23)

/**
 * L1 Hero card: answers "is the FCM link healthy right now?" in one glance.
 *
 * Strictly read-only (no click action). Under M3E uses a morphing
 * [MaterialShapes] organic badge with vibrant tonal container pairing and
 * expressive emphasized typography; under miuiX uses a calm HyperOS squircle
 * [Card] with semantic status dot and [MiuixTheme.textStyles].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LinkHealthHeroCard(
    verdict: LinkHealthVerdict,
    verdictDetail: String?,
    fetchedAt: Long,
    stale: Boolean,
    loading: Boolean,
    problemRes: Int?,
    modifier: Modifier = Modifier
) {
    val title = when (verdict.level) {
        LinkHealthLevel.Healthy -> stringResource(R.string.records_hero_healthy)
        LinkHealthLevel.Flaky -> stringResource(R.string.records_hero_flaky)
        LinkHealthLevel.Connecting -> stringResource(R.string.records_hero_connecting)
        LinkHealthLevel.Disconnected -> stringResource(R.string.records_hero_disconnected)
        LinkHealthLevel.Unknown -> stringResource(R.string.records_hero_unknown)
    }
    val updatedLabel = when {
        fetchedAt == 0L -> stringResource(R.string.records_never)
        stale -> stringResource(
            R.string.records_updated_stale,
            stringResource(R.string.records_updated_at, timeOf(fetchedAt))
        )
        else -> stringResource(R.string.records_updated_at, timeOf(fetchedAt))
    }
    val subtitle = when {
        loading -> stringResource(R.string.records_loading)
        problemRes != null -> stringResource(problemRes)
        verdictDetail != null -> verdictDetail
        else -> updatedLabel
    }

    val chips = buildList {
        if (verdict.uptimeLabel.isNotEmpty()) {
            add(stringResource(R.string.records_hero_chip_uptime, verdict.uptimeLabel))
        }
        if (verdictDetail != null && fetchedAt > 0L) {
            add(updatedLabel)
        }
    }

    if (LocalUiStyle.current.isMiuixBased) {
        MiuixLinkHealthHero(
            level = verdict.level,
            title = title,
            subtitle = subtitle,
            chips = chips,
            isErrorSubtitle = problemRes != null,
            modifier = modifier
        )
        return
    }

    val expressive = LocalIsExpressive.current
    val motion = MaterialTheme.motionScheme
    val targetContainer = when (verdict.level) {
        LinkHealthLevel.Healthy -> MaterialTheme.colorScheme.primaryContainer
        LinkHealthLevel.Flaky, LinkHealthLevel.Connecting -> MaterialTheme.colorScheme.tertiaryContainer
        LinkHealthLevel.Disconnected -> MaterialTheme.colorScheme.errorContainer
        LinkHealthLevel.Unknown -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val targetBadgeContainer = when (verdict.level) {
        LinkHealthLevel.Healthy -> MaterialTheme.colorScheme.primary
        LinkHealthLevel.Flaky, LinkHealthLevel.Connecting -> MaterialTheme.colorScheme.tertiary
        LinkHealthLevel.Disconnected -> MaterialTheme.colorScheme.error
        LinkHealthLevel.Unknown -> MaterialTheme.colorScheme.outline
    }
    val onContainer = when (verdict.level) {
        LinkHealthLevel.Healthy -> MaterialTheme.colorScheme.onPrimaryContainer
        LinkHealthLevel.Flaky, LinkHealthLevel.Connecting -> MaterialTheme.colorScheme.onTertiaryContainer
        LinkHealthLevel.Disconnected -> MaterialTheme.colorScheme.onErrorContainer
        LinkHealthLevel.Unknown -> MaterialTheme.colorScheme.onSurface
    }
    val onBadge = when (verdict.level) {
        LinkHealthLevel.Healthy -> MaterialTheme.colorScheme.onPrimary
        LinkHealthLevel.Flaky, LinkHealthLevel.Connecting -> MaterialTheme.colorScheme.onTertiary
        LinkHealthLevel.Disconnected -> MaterialTheme.colorScheme.onError
        LinkHealthLevel.Unknown -> MaterialTheme.colorScheme.surface
    }

    val container by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = motion.defaultEffectsSpec(),
        label = "recordsHeroContainer"
    )
    val badgeBg by animateColorAsState(
        targetValue = targetBadgeContainer,
        animationSpec = motion.defaultEffectsSpec(),
        label = "recordsHeroBadgeBg"
    )
    val badgeMorph = remember {
        Morph(start = MaterialShapes.Cookie6Sided, end = MaterialShapes.Cookie9Sided)
    }
    val morphProgress by animateFloatAsState(
        targetValue = if (verdict.level == LinkHealthLevel.Healthy) 1f else 0f,
        animationSpec = motion.defaultSpatialSpec(),
        label = "recordsHeroMorph"
    )
    val badgeShape = if (expressive) HeroMorphShape(badgeMorph, morphProgress) else CircleShape
    val heroIcon = when (verdict.level) {
        LinkHealthLevel.Healthy -> R.drawable.ic_status_enabled
        LinkHealthLevel.Flaky, LinkHealthLevel.Connecting -> R.drawable.ic_ecg_heart
        LinkHealthLevel.Disconnected -> R.drawable.ic_error
        LinkHealthLevel.Unknown -> R.drawable.ic_insights
    }

    Surface(
        color = container,
        shape = RoundedCornerShape(if (expressive) 28.dp else 20.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(badgeShape)
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(heroIcon),
                        contentDescription = null,
                        tint = onBadge,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = onContainer,
                        style = emphasizedTitleLarge(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        color = onContainer.copy(alpha = 0.82f),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (chips.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    chips.forEach { label ->
                        Surface(
                            color = onContainer.copy(alpha = 0.10f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = label,
                                color = onContainer,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MiuixLinkHealthHero(
    level: LinkHealthLevel,
    title: String,
    subtitle: String,
    chips: List<String>,
    isErrorSubtitle: Boolean,
    modifier: Modifier = Modifier
) {
    val dotColor = when (level) {
        LinkHealthLevel.Healthy -> HEALTH_GREEN
        LinkHealthLevel.Flaky, LinkHealthLevel.Connecting -> HEALTH_AMBER
        LinkHealthLevel.Disconnected -> HEALTH_RED
        LinkHealthLevel.Unknown -> MiuixTheme.colorScheme.outline
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = MiuixMetrics.CardRadius,
        insideMargin = PaddingValues(16.dp),
        colors = CardDefaults.defaultColors()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(dotColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                MiuixText(
                    text = title,
                    fontSize = MiuixTheme.textStyles.title3.fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                MiuixText(
                    text = subtitle,
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                    color = if (isErrorSubtitle) HEALTH_RED else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (chips.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                chips.forEach { label ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MiuixTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        MiuixText(
                            text = label,
                            fontSize = MiuixTheme.textStyles.footnote1.fontSize,
                            color = MiuixTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * L2 Bento stats grid: compact stability pulse tile and push delivery summary.
 * Tapping the push tile opens the read-only push health detail page.
 */
@Composable
internal fun RecordsBentoGrid(
    pulseSlots: List<PulseSlot>,
    pushStats: List<AppPushStat>,
    appLabels: Map<String, String>,
    onOpenPushHealth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gap = if (LocalUiStyle.current.isMiuixBased) MiuixMetrics.PageGap else 12.dp
    var numberBaselineGap by remember { mutableStateOf<Dp?>(null) }
    val totalDelivered = remember(pushStats) { pushStats.sumOf { it.deliveredCount } }
    val topPushApp = remember(pushStats, appLabels) {
        pushStats.firstOrNull()?.let { appLabels[it.packageName] ?: it.packageName }
    }
    val pushValue = totalDelivered.toString()
    val pushSub = if (topPushApp != null) {
        stringResource(R.string.records_bento_push_top, topPushApp)
    } else {
        stringResource(R.string.records_bento_push_empty)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(gap)
    ) {
        StabilityPulseCard(
            slots = pulseSlots,
            barsBottomGap = numberBaselineGap,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
        BentoMetricTile(
            title = stringResource(R.string.records_bento_push_title),
            value = pushValue,
            subtitle = pushSub,
            iconRes = R.drawable.ic_notifications_active,
            accentColor = MaterialTheme.colorScheme.tertiary,
            onClick = onOpenPushHealth,
            onValueBaselineGap = { measured ->
                if (numberBaselineGap == null ||
                    abs(numberBaselineGap!!.value - measured.value) > 0.01f
                ) {
                    numberBaselineGap = measured
                }
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}

@Composable
private fun BentoMetricTile(
    title: String,
    value: String,
    subtitle: String,
    iconRes: Int,
    accentColor: Color,
    onClick: () -> Unit,
    onValueBaselineGap: (Dp) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val mainHeight = with(density) { 36.sp.toDp() }
    if (LocalUiStyle.current.isMiuixBased) {
        Card(
            modifier = modifier,
            cornerRadius = MiuixMetrics.CardRadius,
            insideMargin = PaddingValues(16.dp),
            colors = CardDefaults.defaultColors(),
            pressFeedbackType = PressFeedbackType.Sink,
            onClick = onClick
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiuixText(
                    text = title,
                    fontSize = MiuixTheme.textStyles.footnote1.fontSize,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Next),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(mainHeight),
                contentAlignment = Alignment.BottomStart
            ) {
                MiuixText(
                    text = value,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    onTextLayout = { layout ->
                        onValueBaselineGap(
                            with(density) {
                                (layout.size.height - layout.lastBaseline)
                                    .coerceAtLeast(0f)
                                    .toDp()
                            }
                        )
                    }
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            MiuixText(
                text = subtitle,
                fontSize = MiuixTheme.textStyles.footnote1.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        return
    }

    val shape = RoundedCornerShape(if (LocalIsExpressive.current) 24.dp else 18.dp)
    Surface(
        color = LocalAppSurfaces.current.card,
        shape = shape,
        modifier = modifier
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(mainHeight),
                contentAlignment = Alignment.BottomStart
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    onTextLayout = { layout ->
                        onValueBaselineGap(
                            with(density) {
                                (layout.size.height - layout.lastBaseline)
                                    .coerceAtLeast(0f)
                                    .toDp()
                            }
                        )
                    }
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}


/**
 * Compact stability pulse tile: one pill bar per trailing hour over the last
 * 8 hours (oldest left → newest right). Purely read-only; sized to pair with
 * the push tile in the Bento row.
 */
@Composable
internal fun StabilityPulseCard(
    slots: List<PulseSlot>,
    barsBottomGap: Dp?,
    modifier: Modifier = Modifier
) {
    val errorHours = remember(slots) { slots.count { it.status == PulseStatus.Error } }
    val summary = if (errorHours == 0) {
        stringResource(R.string.records_pulse_summary_ok)
    } else {
        stringResource(R.string.records_pulse_summary_warn, errorHours)
    }
    val miuix = LocalUiStyle.current.isMiuixBased
    val mainHeight = with(LocalDensity.current) { 36.sp.toDp() }
    val emptyBarColor = if (miuix) {
        MiuixTheme.colorScheme.outline.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    val bars: @Composable () -> Unit = {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = barsBottomGap ?: 0.dp)
                .height(26.dp)
        ) {
            val count = slots.size.coerceAtLeast(1)
            val gapPx = 4.dp.toPx()
            val barWidth = ((size.width - gapPx * (count - 1)) / count).coerceAtLeast(1.5f)
            val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
            slots.forEachIndexed { index, slot ->
                val color = when (slot.status) {
                    PulseStatus.Healthy -> HEALTH_GREEN
                    PulseStatus.Watch -> HEALTH_AMBER
                    PulseStatus.Error -> HEALTH_RED
                    PulseStatus.NoData -> emptyBarColor
                }
                val heightFraction = when (slot.status) {
                    PulseStatus.NoData -> 0.42f
                    PulseStatus.Healthy -> 0.78f
                    PulseStatus.Watch -> 0.90f
                    PulseStatus.Error -> 1.0f
                }
                val barHeight = size.height * heightFraction
                val top = size.height - barHeight
                val left = index * (barWidth + gapPx)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = corner
                )
            }
        }
    }

    if (miuix) {
        Card(
            modifier = modifier,
            cornerRadius = MiuixMetrics.CardRadius,
            insideMargin = PaddingValues(16.dp),
            colors = CardDefaults.defaultColors()
        ) {
            MiuixText(
                text = stringResource(R.string.records_pulse_title),
                fontSize = MiuixTheme.textStyles.footnote1.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(mainHeight),
                contentAlignment = Alignment.BottomStart
            ) {
                bars()
            }
            Spacer(modifier = Modifier.height(4.dp))
            MiuixText(
                text = summary,
                fontSize = MiuixTheme.textStyles.footnote1.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        return
    }

    val shape = RoundedCornerShape(if (LocalIsExpressive.current) 24.dp else 18.dp)
    Surface(
        color = LocalAppSurfaces.current.card,
        shape = shape,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_ecg_heart),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.records_pulse_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(mainHeight),
                contentAlignment = Alignment.BottomStart
            ) {
                bars()
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact 3-way filter strip for the main page's curated activity feed.
 * M3E uses a Connected Button Group; miuiX uses its official [TabRow].
 */
@Composable
internal fun FeedFilterStrip(
    selected: FeedFilter,
    onSelect: (FeedFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val labels = listOf(
        stringResource(R.string.records_feed_curated),
        stringResource(R.string.records_feed_push),
        stringResource(R.string.records_feed_error)
    )
    if (LocalUiStyle.current.isMiuixBased) {
        AdaptiveGlassSegmentedTabRow(
            tabs = labels,
            selectedIndex = selected.ordinal,
            onSelect = { onSelect(FeedFilter.entries[it]) },
            backdrop = LocalTopAppBarBackdrop.current,
            surfaceAlpha = 0f,
            modifier = modifier.fillMaxWidth()
        )
        return
    }
    val expressive = LocalIsExpressive.current
    val labelStyle = if (expressive) {
        MaterialTheme.typography.labelLargeEmphasized
    } else {
        MaterialTheme.typography.labelLarge
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        FeedFilter.entries.forEachIndexed { index, filter ->
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                FeedFilter.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            FilledTonalToggleButton(
                checked = filter == selected,
                onCheckedChange = { if (it) onSelect(filter) },
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.Tab },
                shapes = shapes
            ) {
                Text(
                    text = labels[index],
                    style = labelStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Renders one [FeedItem] in the main curated feed or grouped events view. */
@Composable
internal fun CuratedFeedRow(
    item: FeedItem,
    appLabels: Map<String, String>,
    uptimes: Map<GcmEvent, Long>,
    arrivals: Map<GcmEvent, Long>,
    first: Boolean,
    last: Boolean
) {
    when (item) {
        is FeedItem.Single -> EventRow(
            event = item.event,
            appLabel = appLabels[eventPackage(item.event)].orEmpty(),
            uptimeSeconds = uptimes[item.event],
            arrivalMs = arrivals[item.event],
            first = first,
            last = last
        )
        is FeedItem.PushBundle -> EventRow(
            event = item.primary,
            appLabel = appLabels[item.packageName].orEmpty(),
            uptimeSeconds = null,
            arrivalMs = arrivals[item.primary],
            first = first,
            last = last
        )
        is FeedItem.ReconnectBurst -> {
            val title = if (item.recovered) {
                stringResource(R.string.records_feed_burst_recovered, item.count)
            } else {
                stringResource(R.string.records_feed_burst_active, item.count)
            }
            SummaryFeedCard(
                title = title,
                timestampMs = item.ts,
                severity = item.severity,
                first = first,
                last = last
            )
        }
    }
}

@Composable
private fun SummaryFeedCard(
    title: String,
    timestampMs: Long,
    severity: EventSeverity,
    first: Boolean,
    last: Boolean
) {
    val miuix = LocalUiStyle.current.isMiuixBased
    val shape = connectedGroupShape(first, last)
    val dotColor = when (severity) {
        EventSeverity.Normal -> HEALTH_GREEN
        EventSeverity.Watch -> HEALTH_AMBER
        EventSeverity.Error -> HEALTH_RED
        EventSeverity.Unknown -> if (miuix) {
            MiuixTheme.colorScheme.outline
        } else {
            MaterialTheme.colorScheme.outline
        }
    }
    val timeColor = if (miuix) {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val time = timeShort(timestampMs)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (!miuix && !last) Modifier.padding(bottom = GROUP_ROW_GAP) else Modifier)
            .clip(shape),
        color = LocalAppSurfaces.current.card,
        shape = shape
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(10.dp))
            if (miuix) {
                MiuixText(
                    text = title,
                    fontSize = 15.sp,
                    color = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                MiuixText(
                    text = time,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = timeColor
                )
            } else {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelSmall,
                    color = timeColor
                )
            }
        }
    }
}

/** Local shape adapter for M3E [Morph] polygon badges (mirrors ModuleStatusScreen). */
private class HeroMorphShape(
    private val morph: Morph,
    private val progress: Float
) : Shape {
    private val matrix = Matrix()

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        matrix.reset()
        matrix.scale(size.width, size.height)
        val path = morph.toPath(progress = progress)
        path.transform(matrix)
        return Outline.Generic(path)
    }
}
