package io.github.iamqwert.hypergreeze.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.LocalAppShapes
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.theme.ThemeEngine
import io.github.iamqwert.hypergreeze.theme.toComposeColorScheme
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.squircle.isSquircleEnabled
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Light / Dark preview card:
 *  - MIUIX: matches MIUIX demo's `ThemeModePreview` (blue-cyan HyperOS wallpaper
 *    gradient with translucent glass cards and a 3dp primary border when selected).
 *  - Material 3 Expressive: live Tonal Surface miniature rendered directly from
 *    [ThemeEngine.paletteForDarkMode] so switching Dynamic Color, custom seed,
 *    palette style or color spec updates both light and dark thumbnails in real time.
 */
@Composable
internal fun ThemeModePreviewCard(
    title: String,
    dark: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isMiuix = LocalUiStyle.current.isMiuixBased
    if (!isMiuix) {
        MaterialThemeModePreviewCard(
            title = title,
            dark = dark,
            isSelected = isSelected,
            onClick = onClick,
            modifier = modifier,
        )
        return
    }
    val squircle = isSquircleEnabled()
    val outerShape = MiuixGroupShape(26.dp, 26.dp, 26.dp, 26.dp, squircle = squircle)
    val innerShape = MiuixGroupShape(20.dp, 20.dp, 20.dp, 20.dp, squircle = squircle)
    val borderColor = if (isSelected) MiuixTheme.colorScheme.primary else Color.Transparent
    val labelColor = if (isSelected) {
        MiuixTheme.colorScheme.primary
    } else {
        MiuixTheme.colorScheme.onSurfaceSecondary
    }

    Column(
        modifier = modifier
            .semantics(mergeDescendants = true) {
                role = Role.RadioButton
                selected = isSelected
            }
            .clip(outerShape)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .border(width = 3.dp, color = borderColor, shape = outerShape)
                .padding(6.dp),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.15f)
                    .clip(innerShape),
            ) {
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF406EFF), Color(0xFF55B9FA))),
                )
                val unitX = size.width / 680f
                val unitY = size.height / 680f
                val cornerUnit = minOf(unitX, unitY)
                val panelColor = if (dark) {
                    Color.Black.copy(alpha = 0.2f)
                } else {
                    Color.White.copy(alpha = 0.2f)
                }
                val lineColor = if (dark) {
                    Color.White.copy(alpha = 0.35f)
                } else {
                    Color(0xFF285ABC).copy(alpha = 0.6f)
                }
                for (top in listOf(148f, 356f)) {
                    drawRoundRect(
                        color = panelColor,
                        topLeft = Offset(48f * unitX, top * unitY),
                        size = Size(584f * unitX, 176f * unitY),
                        cornerRadius = CornerRadius(44f * cornerUnit),
                    )
                    for ((offset, width) in listOf(52f to 460f, 100f to 312f)) {
                        drawRoundRect(
                            color = lineColor,
                            topLeft = Offset(112f * unitX, (top + offset) * unitY),
                            size = Size(width * unitX, 24f * unitY),
                            cornerRadius = CornerRadius(12f * cornerUnit),
                        )
                    }
                }
            }
        }
        MiuixText(
            text = title,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            color = labelColor,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MaterialThemeModePreviewCard(
    title: String,
    dark: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val generation = ThemeEngine.generation
    val previewScheme = remember(context, dark, generation) {
        try {
            ThemeEngine.paletteForDarkMode(context, dark).toComposeColorScheme()
        } catch (_: Throwable) {
            if (dark) darkColorScheme() else lightColorScheme()
        }
    }
    val cardShape = LocalAppShapes.current.card
    val outerBorderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        Color.Transparent
    }
    val innerOutlineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    val labelColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier
            .semantics(mergeDescendants = true) {
                role = Role.RadioButton
                selected = isSelected
            }
            .clip(cardShape)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .border(width = 2.5.dp, color = outerBorderColor, shape = cardShape)
                .padding(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.15f)
                    .clip(cardShape)
                    .border(
                        width = if (isSelected) 0.dp else 1.dp,
                        color = if (isSelected) Color.Transparent else innerOutlineColor,
                        shape = cardShape,
                    ),
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val uX = size.width / 680f
                    val uY = size.height / 590f
                    val uR = minOf(uX, uY)

                    // M3E surface background
                    drawRect(color = previewScheme.surface)

                    // Top app bar title bar + trailing action dot
                    drawRoundRect(
                        color = previewScheme.onSurface.copy(alpha = 0.72f),
                        topLeft = Offset(52f * uX, 56f * uY),
                        size = Size(210f * uX, 30f * uY),
                        cornerRadius = CornerRadius(15f * uR),
                    )
                    drawCircle(
                        color = previewScheme.surfaceContainerHighest,
                        radius = 22f * uR,
                        center = Offset(604f * uX, 71f * uY),
                    )

                    // Primary hero / status container card (M3E tonal emphasis)
                    drawRoundRect(
                        color = previewScheme.primaryContainer,
                        topLeft = Offset(48f * uX, 126f * uY),
                        size = Size(584f * uX, 178f * uY),
                        cornerRadius = CornerRadius(52f * uR),
                    )
                    // Hero title + subtitle lines
                    drawRoundRect(
                        color = previewScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        topLeft = Offset(94f * uX, 174f * uY),
                        size = Size(280f * uX, 26f * uY),
                        cornerRadius = CornerRadius(13f * uR),
                    )
                    drawRoundRect(
                        color = previewScheme.onPrimaryContainer.copy(alpha = 0.45f),
                        topLeft = Offset(94f * uX, 224f * uY),
                        size = Size(196f * uX, 20f * uY),
                        cornerRadius = CornerRadius(10f * uR),
                    )
                    // Mini M3 switch on the right side of the hero card
                    drawRoundRect(
                        color = previewScheme.primary,
                        topLeft = Offset(492f * uX, 190f * uY),
                        size = Size(96f * uX, 52f * uY),
                        cornerRadius = CornerRadius(26f * uR),
                    )
                    drawCircle(
                        color = previewScheme.onPrimary,
                        radius = 19f * uR,
                        center = Offset(562f * uX, 216f * uY),
                    )

                    // Secondary settings/list card
                    drawRoundRect(
                        color = previewScheme.surfaceContainerHigh,
                        topLeft = Offset(48f * uX, 330f * uY),
                        size = Size(444f * uX, 148f * uY),
                        cornerRadius = CornerRadius(44f * uR),
                    )
                    // Leading tonal icon badge
                    drawCircle(
                        color = previewScheme.secondaryContainer,
                        radius = 30f * uR,
                        center = Offset(108f * uX, 404f * uY),
                    )
                    drawRoundRect(
                        color = previewScheme.onSurface.copy(alpha = 0.72f),
                        topLeft = Offset(164f * uX, 374f * uY),
                        size = Size(236f * uX, 24f * uY),
                        cornerRadius = CornerRadius(12f * uR),
                    )
                    drawRoundRect(
                        color = previewScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        topLeft = Offset(164f * uX, 418f * uY),
                        size = Size(164f * uX, 18f * uY),
                        cornerRadius = CornerRadius(9f * uR),
                    )

                    // M3E squircle-rounded FAB beside the lower card
                    drawRoundRect(
                        color = previewScheme.tertiaryContainer,
                        topLeft = Offset(516f * uX, 344f * uY),
                        size = Size(116f * uX, 116f * uY),
                        cornerRadius = CornerRadius(38f * uR),
                    )
                    drawRoundRect(
                        color = previewScheme.onTertiaryContainer,
                        topLeft = Offset(552f * uX, 396f * uY),
                        size = Size(44f * uX, 12f * uY),
                        cornerRadius = CornerRadius(6f * uR),
                    )
                    drawRoundRect(
                        color = previewScheme.onTertiaryContainer,
                        topLeft = Offset(568f * uX, 380f * uY),
                        size = Size(12f * uX, 44f * uY),
                        cornerRadius = CornerRadius(6f * uR),
                    )

                    // Bottom floating navigation pill indicator
                    drawRoundRect(
                        color = previewScheme.surfaceContainerHighest,
                        topLeft = Offset(140f * uX, 508f * uY),
                        size = Size(400f * uX, 52f * uY),
                        cornerRadius = CornerRadius(26f * uR),
                    )
                    drawRoundRect(
                        color = previewScheme.secondaryContainer,
                        topLeft = Offset(160f * uX, 518f * uY),
                        size = Size(112f * uX, 32f * uY),
                        cornerRadius = CornerRadius(16f * uR),
                    )
                }
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
        Text(
            text = title,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            color = labelColor,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}
