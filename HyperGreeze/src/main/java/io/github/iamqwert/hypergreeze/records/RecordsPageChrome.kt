@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package io.github.iamqwert.hypergreeze.records

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.ui.AdaptiveGlassSegmentedTabRow
import io.github.iamqwert.hypergreeze.ui.LocalTopAppBarBackdrop
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Deeper than the official 80dp: gives the pull indicator clean breathing room. */
internal val PULL_INDICATOR_THRESHOLD = 120.dp

/** Max travel that leaves the official 48dp LoadingIndicator cleanly framed. */
internal val PULL_INDICATOR_MAX_DISTANCE = 96.dp

/** `hypergreeze-diagnostics-20261024-2230.txt` — sorts by time in any picker. */
internal fun exportFileName(): String {
    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
    return "hypergreeze-diagnostics-$stamp.txt"
}

internal val EventTab.labelRes: Int
    get() = when (this) {
        EventTab.All -> R.string.records_tab_all
        EventTab.Connection -> R.string.records_tab_connection
        EventTab.Heartbeat -> R.string.records_tab_heartbeat
        EventTab.Push -> R.string.records_tab_push
        EventTab.Sleep -> R.string.records_tab_sleep
        EventTab.Error -> R.string.records_tab_error
    }

/** Material Symbols fill1 glyph per category tab. */
private val EventTab.symbolRes: Int
    get() = when (this) {
        EventTab.All -> R.drawable.ic_overview
        EventTab.Connection -> R.drawable.ic_lan
        EventTab.Heartbeat -> R.drawable.ic_ecg_heart
        EventTab.Push -> R.drawable.ic_notifications_active
        EventTab.Sleep -> R.drawable.ic_snooze
        EventTab.Error -> R.drawable.ic_error
    }

internal val EventTab.emptyRes: Int
    get() = when (this) {
        EventTab.All -> R.string.records_no_events
        EventTab.Connection -> R.string.records_tab_empty_connection
        EventTab.Heartbeat -> R.string.records_tab_empty_heartbeat
        EventTab.Push -> R.string.records_tab_empty_push
        EventTab.Sleep -> R.string.records_tab_empty_sleep
        EventTab.Error -> R.string.records_tab_empty_error
    }

/**
 * Six-category strip used in the full events secondary page ([RecordsEventsScreen]).
 * Miuix uses [AdaptiveGlassSegmentedTabRow]; Material uses six icon-only
 * connected toggle buttons with accessible tooltips.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun EventsTabRow(
    selected: EventTab,
    onSelect: (EventTab) -> Unit,
    modifier: Modifier = Modifier,
    surfaceAlpha: Float = 0f,
) {
    val labels = EventTab.entries.map { stringResource(it.labelRes) }
    if (LocalUiStyle.current.isMiuixBased) {
        AdaptiveGlassSegmentedTabRow(
            tabs = labels,
            selectedIndex = selected.ordinal,
            onSelect = { onSelect(EventTab.entries[it]) },
            backdrop = LocalTopAppBarBackdrop.current,
            surfaceAlpha = surfaceAlpha,
            modifier = modifier,
        )
        return
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        EventTab.entries.forEachIndexed { index, tab ->
            val checked = tab == selected
            val label = labels[index]
            val shapes = when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                EventTab.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            Box(modifier = Modifier.weight(1f)) {
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                        TooltipAnchorPosition.Below
                    ),
                    tooltip = { PlainTooltip { Text(label) } },
                    state = rememberTooltipState(),
                ) {
                    FilledTonalToggleButton(
                        checked = checked,
                        onCheckedChange = { if (it) onSelect(tab) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { role = Role.Tab },
                        shapes = shapes,
                        contentPadding = PaddingValues(horizontal = 4.dp),
                    ) {
                        Icon(
                            painter = painterResource(tab.symbolRes),
                            contentDescription = label,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
