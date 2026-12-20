package io.github.iamqwert.hypergreeze.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider as MaterialSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.theme.LocalAppSurfaces
import io.github.iamqwert.hypergreeze.theme.emphasizedLabelLarge
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.SliderDefaults as MiuixSliderDefaults
import top.yukonga.miuix.kmp.preference.SliderPreference

/**
 * Miuix numeric slider row. `steps = 0` keeps the value continuous; [keyPoints]
 * only draws tick marks and lightly magnets near them. Writes on release so a
 * drag does not broadcast to the hook on every frame.
 */
@Composable
fun MiuixSliderCard(
    title: String,
    value: Int,
    valueRange: IntRange,
    onValueChangeFinished: (Int) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    keyPoints: List<Int> = emptyList(),
    first: Boolean = true,
    last: Boolean = true
) {
    val floor = valueRange.first
    val ceil = valueRange.last.coerceAtLeast(floor)
    if (ceil <= floor) return
    val coerced = value.coerceIn(floor, ceil)
    val keyPointValues = remember(keyPoints) { keyPoints.map { it.toFloat() } }
    // Re-seat the thumb only when the stored value changes, not every drag frame.
    var draft by remember(valueRange, coerced) { mutableFloatStateOf(coerced.toFloat()) }
    val settled = draft.roundToInt().coerceIn(floor, ceil)
    MiuixCardSurface(shape = connectedGroupShape(first, last), modifier = modifier) {
        SliderPreference(
            value = draft,
            onValueChange = { draft = it },
            onValueChangeFinished = {
                draft = settled.toFloat()
                if (settled != coerced) onValueChangeFinished(settled)
            },
            title = title,
            summary = summary,
            valueText = settled.toString(),
            valueRange = floor.toFloat()..ceil.toFloat(),
            // 0 steps keeps the scale continuous; the marks come from keyPoints.
            steps = 0,
            showKeyPoints = keyPointValues.isNotEmpty(),
            keyPoints = keyPointValues.takeIf { it.isNotEmpty() },
            magnetThreshold = 0.01f,
            hapticEffect = MiuixSliderDefaults.SliderHapticEffect.Step
        )
    }
}

/**
 * Material 3E counterpart of [MiuixSliderCard]. `steps = 0` keeps the drag
 * continuous, so [keyPoints] are drawn as stop dots on the track instead of
 * using `steps` (which would quantize the drag).
 */
@Composable
fun MaterialSliderCard(
    iconRes: Int,
    title: String,
    description: String,
    value: Int,
    valueRange: IntRange,
    onValueChangeFinished: (Int) -> Unit,
    modifier: Modifier = Modifier,
    keyPoints: List<Int> = emptyList(),
    first: Boolean = true,
    last: Boolean = true
) {
    val floor = valueRange.first
    val ceil = valueRange.last.coerceAtLeast(floor)
    if (ceil <= floor) return
    val coerced = value.coerceIn(floor, ceil)
    val sliderState = rememberSliderState(
        value = coerced.toFloat(),
        steps = 0,
        trackRange = floor.toFloat()..ceil.toFloat(),
    )
    LaunchedEffect(coerced) {
        sliderState.value = coerced.toFloat()
    }
    val keyFractions = remember(keyPoints, floor, ceil) {
        val span = (ceil - floor).toFloat()
        keyPoints.filter { it in floor..ceil }.map { (it - floor) / span }
    }
    val sliderColors = SliderDefaults.colors()
    val settled = sliderState.value.roundToInt().coerceIn(floor, ceil)
    val shape = connectedGroupShape(first, last)
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = LocalAppSurfaces.current.card,
        shape = shape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RowIcon(painter = painterResource(iconRes))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (description.isNotEmpty()) {
                        Text(
                            // Two-line item: title 24 + summary 20 + 14/14 is
                            // the 72dp token, so no gap between the lines.
                            text = description,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = pageSecondaryStyle(),
                        )
                    }
                }
                Text(
                    text = settled.toString(),
                    modifier = Modifier.padding(start = 12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    style = emphasizedLabelLarge(),
                )
            }
            MaterialSlider(
                state = sliderState,
                // State-based Slider only calls back and does not write
                // SliderState.value itself.
                onValueChange = { sliderState.value = it },
                onValueChangeFinished = {
                    val picked = sliderState.value.roundToInt().coerceIn(floor, ceil)
                    sliderState.value = picked.toFloat()
                    if (picked != coerced) onValueChangeFinished(picked)
                },
                colors = sliderColors,
                // `steps` would quantize the drag, so draw key-point dots on the
                // track manually. Track ends are inset by the rounded corner.
                track = { state ->
                    SliderDefaults.Track(
                        sliderState = state,
                        colors = sliderColors,
                        modifier = if (keyFractions.isEmpty()) {
                            Modifier
                        } else {
                            Modifier.drawWithContent {
                                drawContent()
                                val corner = size.height / 2f
                                val start = corner
                                val end = size.width - corner
                                val activeFraction = state.coercedValueAsFraction
                                keyFractions.forEach { fraction ->
                                    drawCircle(
                                        color = if (fraction <= activeFraction) {
                                            sliderColors.activeTickColor
                                        } else {
                                            sliderColors.inactiveTickColor
                                        },
                                        radius = SliderDefaults.TickSize.toPx() / 2f,
                                        center = Offset(
                                            x = start + (end - start) * fraction,
                                            y = size.height / 2f
                                        )
                                    )
                                }
                            }
                        }
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )
        }
    }
}
