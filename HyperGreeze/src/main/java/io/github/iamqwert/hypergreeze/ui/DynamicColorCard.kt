package io.github.iamqwert.hypergreeze.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.mcu.Hct
import io.github.iamqwert.hypergreeze.theme.LocalAppSurfaces

/**
 * Material 3 Dynamic Color switch + custom seed grid.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DynamicColorCard(
    dynamic: Boolean,
    seed: Int,
    first: Boolean,
    last: Boolean,
    onDynamicChange: (Boolean) -> Unit,
    onSeedChange: (Int) -> Unit,
) {
    val shape = connectedGroupShape(first, last)
    val motion = MaterialTheme.motionScheme
    val stateLine = stringResource(
        if (dynamic) R.string.about_sub_dynamic_color_on else R.string.about_sub_dynamic_color_off
    )
    val view = LocalView.current
    val toggle: () -> Unit = {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        onDynamicChange(!dynamic)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = LocalAppSurfaces.current.card,
        shape = shape,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .toggleable(
                        value = dynamic,
                        role = Role.Switch,
                        onValueChange = { toggle() },
                    )
                    .heightIn(min = 72.dp)
                    .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RowIcon(painter = painterResource(R.drawable.ic_colorize))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.dynamic_color),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stateLine,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Switch(
                    modifier = Modifier.padding(start = 12.dp),
                    checked = dynamic,
                    onCheckedChange = { toggle() },
                    colors = appSwitchColors(),
                    thumbContent = { SwitchThumbMark(checked = dynamic) },
                )
            }
            AnimatedVisibility(
                visible = !dynamic,
                enter = expandVertically(animationSpec = motion.defaultSpatialSpec()) +
                    fadeIn(animationSpec = motion.defaultEffectsSpec()),
                exit = shrinkVertically(animationSpec = motion.defaultSpatialSpec()) +
                    fadeOut(animationSpec = motion.defaultEffectsSpec()),
            ) {
                SeedGrid(
                    selected = seed,
                    onPick = onSeedChange,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun SeedGrid(selected: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val names = stringArrayResource(R.array.seed_color_names)
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns = (maxWidth / SEED_MIN_TOUCH_TARGET).toInt().coerceIn(1, SEED_COLUMNS)
        val cell = maxOf(SEED_MIN_TOUCH_TARGET, maxWidth / columns)
        val dot = minOf(44.dp, cell - 8.dp)
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SEED_COLORS.withIndex().toList().chunked(columns).forEach { row ->
                Row {
                    row.forEach { (index, color) ->
                        val isSelected = color == selected
                        val label = names.getOrNull(index) ?: ""
                        Box(
                            modifier = Modifier
                                .size(cell)
                                .clip(CircleShape)
                                .semantics {
                                    if (label.isNotEmpty()) {
                                        contentDescription = label
                                    }
                                }
                                .selectable(
                                    selected = isSelected,
                                    role = Role.RadioButton,
                                    onClick = { onPick(color) },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            SeedDot(seed = color, selected = isSelected, dotSize = dot)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeedDot(seed: Int, selected: Boolean, dotSize: Dp) {
    val ringColor = MaterialTheme.colorScheme.primary
    val tones = remember(seed) { seedTones(seed) }
    Canvas(modifier = Modifier.size(dotSize)) {
        val stroke = 2.dp.toPx()
        val radius = size.minDimension / 2f - stroke
        val cx = size.width / 2f
        val cy = size.height / 2f
        val box = Size(radius * 2f, radius * 2f)
        val corner = Offset(cx - radius, cy - radius)
        drawCircle(color = tones.light, radius = radius, center = Offset(cx, cy))
        drawArc(
            color = tones.mid, startAngle = 0f, sweepAngle = 90f, useCenter = true,
            topLeft = corner, size = box,
        )
        drawArc(
            color = tones.dark, startAngle = 90f, sweepAngle = 180f, useCenter = true,
            topLeft = corner, size = box,
        )
        if (selected) {
            drawCircle(
                color = ringColor, radius = radius + stroke / 2f,
                center = Offset(cx, cy), style = Stroke(width = stroke),
            )
            val check = Path().apply {
                val kx = cx - radius * 0.45f
                moveTo(kx - radius * 0.28f, cy)
                lineTo(kx - radius * 0.05f, cy + radius * 0.23f)
                lineTo(kx + radius * 0.36f, cy - radius * 0.26f)
            }
            drawPath(
                path = check, color = Color.White,
                style = Stroke(
                    width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round,
                ),
            )
        }
    }
}

private class SeedTones(val dark: Color, val mid: Color, val light: Color)

private fun seedTones(seed: Int): SeedTones {
    val hct = Hct.fromInt(seed)
    val hue = hct.hue
    val chroma = maxOf(hct.chroma, 8.0)
    return SeedTones(
        dark = Color(Hct.from(hue, chroma, 40.0).toInt()),
        mid = Color(Hct.from(hue, chroma, 80.0).toInt()),
        light = Color(Hct.from(hue, chroma, 90.0).toInt()),
    )
}

private val SEED_COLORS = intArrayOf(
    0xFF6750A4.toInt(),
    0xFFB3261E.toInt(),
    0xFFBF360C.toInt(),
    0xFFE65100.toInt(),
    0xFF9A6200.toInt(),
    0xFF827717.toInt(),
    0xFF558B2F.toInt(),
    0xFF2E7D32.toInt(),
    0xFF006A6A.toInt(),
    0xFF00838F.toInt(),
    0xFF0277BD.toInt(),
    0xFF0B57D0.toInt(),
    0xFF3949AB.toInt(),
    0xFF5E35B1.toInt(),
    0xFFAD1457.toInt(),
    0xFF5F5E62.toInt(),
)

private const val SEED_COLUMNS = 6
private val SEED_MIN_TOUCH_TARGET = 48.dp
