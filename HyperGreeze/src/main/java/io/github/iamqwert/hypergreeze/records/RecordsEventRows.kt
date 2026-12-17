package io.github.iamqwert.hypergreeze.records

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.iamqwert.hypergreeze.theme.LocalAppSurfaces
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.ui.GROUP_ROW_GAP
import io.github.iamqwert.hypergreeze.ui.connectedGroupShape
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun EmptyEventsRow(tab: EventTab, emptyRes: Int) {
    EventCard(first = true, last = true) {
        PlainInfoRow(
            label = stringResource(tab.labelRes),
            value = stringResource(emptyRes)
        )
    }
}

/**
 * Flat card for recycled event rows: a `textureBlur` layer inside LazyColumn
 * crashed on node reuse (`measure is called on a deactivated node`).
 */
@Composable
private fun EventCard(
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = connectedGroupShape(first, last)
    // No layer: shape carries the Miuix corners, fill stays flat.
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape),
        color = LocalAppSurfaces.current.card,
        shape = shape
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 56.dp)
                // 16dp matches the M3 card content padding on both looks.
                .padding(16.dp)
        ) {
            content()
        }
    }
}

/** The plain two-line body of [EventCard] — no glass, no SubcomposeLayout. */
@Composable
private fun PlainInfoRow(label: String, value: String) {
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
                style = MaterialTheme.typography.bodyLarge
            )
            // bodyLarge 24 + bodyMedium 20 + 14/14 padding = the 72dp two-line token.
            Text(
                text = value,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

/**
 * One event row: severity dot and title on the left, clock on the right, on
 * one centre line. Not tappable and does not expand; the title carries all.
 */
@Composable
internal fun EventRow(
    event: GcmEvent,
    appLabel: String,
    first: Boolean,
    last: Boolean,
    /** Seconds the connection had been up when this close ended it; null when unknown. */
    uptimeSeconds: Long? = null,
    /** Milliseconds since the message arrived at this 回执 / 完成 row; null when unknown. */
    arrivalMs: Long? = null
) {
    val miuix = LocalUiStyle.current.isMiuixBased
    val strings = rememberEventText()
    val kind = remember(event.ts, event.text, event.kind) {
        EventTaxonomy.kindOf(event)
    }
    val time = timeShort(event.ts)
    val timeColor = if (miuix) {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    // Push-chain rows invert the hierarchy: the app's display name is the
    // title and the stage (接收/回执/成功/失败/无响应/通知已代发) reads as a
    // qualifier, so a column of delivery events scans by subject first. The
    // measured duration, the receiver's error code and the broadcast priority
    // all fold into that qualifier — they are the three things a delivery row
    // is read for.
    val pushStage = pushStageLabelRes(kind)
    val pushStageSuffix = pushStageSuffix(event, kind, arrivalMs)
    EventCard(
        first = first,
        last = last,
        // Under M3 the connected-group idiom is a stack of separate cards over
        // the 2dp seam ([GROUP_ROW_GAP], [SettingsGroup]'s own arrangement);
        // the Miuix look fuses a group into one flush card. The list used to
        // fuse rows under BOTH looks, so the M3 reader got one long slab with
        // no air between its entries — the entries now breathe the way the
        // status page's groups always have.
        modifier = if (!miuix && !last) {
            Modifier.padding(bottom = GROUP_ROW_GAP)
        } else {
            Modifier
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(severityColor(EventTaxonomy.severity(event, kind)))
            )
            Spacer(modifier = Modifier.width(10.dp))
            if (pushStage != null) {
                PushTitleLine(
                    appLabel = appLabel,
                    fallbackPackage = eventPackage(event).orEmpty(),
                    kind = kind,
                    stageSuffix = pushStageSuffix,
                    modifier = Modifier.weight(1f)
                )
            } else {
                val title = eventTitle(event, kind, uptimeSeconds, strings)
                if (miuix) {
                    MiuixText(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal,
                        color = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Text(
                        text = title,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (miuix) {
                MiuixText(
                    text = time,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = timeColor
                )
            } else {
                // labelSmall is M3's 11sp role — the size this line always
                // wanted — so the scale is unchanged while the weight and the
                // 0.5sp tracking come from the type scale instead of being
                // absent. The monospace family is dropped with it: M3 has no
                // monospace role, and the font's own figures are tabular, so
                // stacked timestamps still line up.
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelSmall,
                    color = timeColor
                )
            }
        }
    }
}

/**
 * The dot colour = how much the row deserves attention, not which stage it
 * belongs to. The stage is already the tab; the colour's only job is to answer
 * "do I need to look at this" while reading 全部. Four levels, three fixed
 * inks and the theme's own outline for the fourth so it follows the look.
 *
 * Error used to be the theme's `error` role, and that was the one level where
 * following the theme got it wrong: an 8 dp dot is pure signal, and M3's
 * dynamic error in the dark is tone 80 — a pale pink that reads as the
 * quietest ink on the page while marking the one row that wants attention. The
 * same event then looked like two different severities depending on the look,
 * because Miuix's own error stays saturated. A fixed red is now used by both
 * looks: it is chosen for an 8 dp dot on a light or dark page (~4:1 either
 * way), not for text, which is why the push stage's 11 sp error text keeps
 * reading the theme's role — text has a contrast floor the dot does not.
 */
private val SEVERITY_ERROR_INK = Color(0xFFE51C23)

@Composable
private fun severityColor(severity: EventSeverity): Color {
    val miuix = LocalUiStyle.current.isMiuixBased
    return when (severity) {
        EventSeverity.Normal -> Color(0xFF2E9E5B)
        EventSeverity.Watch -> Color(0xFFE8A33D)
        EventSeverity.Error -> SEVERITY_ERROR_INK
        EventSeverity.Unknown -> if (miuix) {
            MiuixTheme.colorScheme.outline
        } else {
            MaterialTheme.colorScheme.outline
        }
    }
}

/**
 * A push-chain row's title line: the app's display name leads and the stage
 * (接收/回执/完成/失败/无响应) follows in small secondary ink — the "who" is
 * the subject, the event kind reads as a qualifier. Anomalous stages (失败 /
 * 无响应) take the error ink so they survive a scan of the 异常 tab.
 *
 * **The name owns the line.** A row used to lay the two out as `weight` plus a
 * trailing text, which meant the qualifier took its natural width first and the
 * name wrapped into whatever was left: `Google Play 服务` came out as `Google` /
 * `Play 服务` — the subject of the row broken in half to make room for its own
 * adverb. [TitleAndQualifier] measures the name first instead, so the rule is
 * the one the eye expects: the name gets the whole width and stays on one line,
 * the qualifier sits after it when it still fits, and drops *below* the name
 * when it does not. Neither half may wrap internally — a qualifier squeezed
 * into the leftover column was the same bug wearing the other hat — so a name
 * longer than the row truncates rather than reflows, which is the only case
 * where anything is lost, and then only the tail of a display name the row
 * cannot show anyway.
 */
@Composable
private fun PushTitleLine(
    appLabel: String,
    fallbackPackage: String,
    kind: GcmEvent.EventKind,
    stageSuffix: String,
    modifier: Modifier = Modifier
) {
    val miuix = LocalUiStyle.current.isMiuixBased
    val name = appLabel.ifEmpty { fallbackPackage.ifEmpty { "—" } }
    val stageRes = pushStageLabelRes(kind) ?: return
    val anomalous = kind == GcmEvent.EventKind.BroadcastFailed ||
        kind == GcmEvent.EventKind.BroadcastNoResponse
    val stageColor = when {
        anomalous && miuix -> MiuixTheme.colorScheme.error
        anomalous -> MaterialTheme.colorScheme.error
        miuix -> MiuixTheme.colorScheme.onSurfaceVariantSummary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val stage = stringResource(stageRes) + stageSuffix
    TitleAndQualifier(
        modifier = modifier,
        title = {
            if (miuix) {
                MiuixText(
                    text = name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = name,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        qualifier = {
            if (miuix) {
                MiuixText(
                    text = stage,
                    fontSize = 11.sp,
                    color = stageColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                // One role, not a role plus an override: the qualifier used to
                // wear bodySmall's tracking and line height with an 11sp size
                // forced on top, which is neither style. labelSmall is the
                // 11sp role itself.
                Text(
                    text = stage,
                    color = stageColor,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    )
}

/**
 * A title and its qualifier on one line while both fit, the qualifier below the
 * title when they do not.
 *
 * A [Row] cannot express this: it measures the unweighted child first, so the
 * qualifier kept its width and the title got the remainder — the wrap that
 * started this. A [FlowRow] cannot either, and for a subtler reason: it
 * measures a later child against the space *left on the line*, and a text that
 * can be squeezed always fits that constraint, so it ellipsizes in the leftover
 * column instead of moving down.
 *
 * So both halves are measured against the whole line here, and the placement is
 * decided from those two numbers. The title is measured first and may use every
 * pixel; the qualifier joins it only if it still fits after it. Their own
 * single-line settings ([TextOverflow.Ellipsis], no soft wrap) keep either one
 * from reflowing into a second line of its own — a two-line title was the
 * original complaint, and a two-line qualifier in a sliver of a column would be
 * the same complaint again.
 *
 * The reported width is the whole allotted line, never the sum of the two
 * halves: the caller gives this a `weight`, and a narrower report would let the
 * row's clock slide away from the right edge.
 */
@Composable
private fun TitleAndQualifier(
    modifier: Modifier = Modifier,
    gap: Dp = 6.dp,
    lineGap: Dp = 2.dp,
    title: @Composable () -> Unit,
    qualifier: @Composable () -> Unit
) {
    // One content slot holding both halves, so the policy sees a flat list: the
    // multi-content overload would hand each half over as its own slot list.
    Layout(
        modifier = modifier,
        content = {
            title()
            qualifier()
        }
    ) { measurables, constraints ->
        val lineWidth = constraints.maxWidth
        val titlePlaceable = measurables[0].measure(Constraints(maxWidth = lineWidth))
        val qualifierPlaceable = measurables[1].measure(Constraints(maxWidth = lineWidth))
        val gapPx = gap.roundToPx()
        val lineGapPx = lineGap.roundToPx()
        val sharedLine = titlePlaceable.width + gapPx + qualifierPlaceable.width <= lineWidth
        val width = if (constraints.hasBoundedWidth) {
            lineWidth
        } else if (sharedLine) {
            titlePlaceable.width + gapPx + qualifierPlaceable.width
        } else {
            maxOf(titlePlaceable.width, qualifierPlaceable.width)
        }
        val height = if (sharedLine) {
            maxOf(titlePlaceable.height, qualifierPlaceable.height)
        } else {
            titlePlaceable.height + lineGapPx + qualifierPlaceable.height
        }
        layout(width, height) {
            if (sharedLine) {
                titlePlaceable.placeRelative(0, (height - titlePlaceable.height) / 2)
                qualifierPlaceable.placeRelative(
                    titlePlaceable.width + gapPx,
                    (height - qualifierPlaceable.height) / 2
                )
            } else {
                titlePlaceable.placeRelative(0, 0)
                qualifierPlaceable.placeRelative(0, titlePlaceable.height + lineGapPx)
            }
        }
    }
}
