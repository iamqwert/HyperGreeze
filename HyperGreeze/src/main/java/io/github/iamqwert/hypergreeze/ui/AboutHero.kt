package io.github.iamqwert.hypergreeze.ui

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode as ComposeBlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.AppearanceState
import io.github.iamqwert.hypergreeze.theme.LocalAppShapes
import io.github.iamqwert.hypergreeze.theme.LocalIsExpressive
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Fixed about hero under the Miuix look: icon, app name and release tag. The
 * list scrolls over it, while [scrollProgressProvider] fades the three stages
 * in order (tag, wordmark, mark) using ink alpha rather than graphics layers —
 * layer-bearing nodes on this hero mis-drew on scroll.
 */
@Composable
internal fun AboutHeroMiuix(
    versionTag: String,
    /** The page's one clock: the scroll fraction over the spacer's height. */
    scrollProgressProvider: () -> Float,
    topPadding: Dp,
    onColumnHeight: (Dp) -> Unit
) {
    val density = LocalDensity.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Top air belongs to the column; the gap under the tag belongs to the spacer.
            .padding(
                top = topPadding + 40.dp + 52.dp,
                start = WindowInsets.displayCutout.asPaddingValues()
                    .calculateLeftPadding(LayoutDirection.Ltr),
                end = WindowInsets.displayCutout.asPaddingValues()
                    .calculateRightPadding(LayoutDirection.Ltr)
            )
            // Report the column's own height (padding excluded) for the spacer.
            .onSizeChanged { size ->
                with(density) { onColumnHeight(size.height.toDp()) }
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val backdrop = LocalMiuixGlassBackdrop.current
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        val nameGlass = if (backdrop == null) {
            Modifier
        } else {
            Modifier.textureBlur(
                backdrop = backdrop,
                shape = RoundedCornerShape(16.dp),
                blurRadius = NAME_BLUR_RADIUS,
                colors = BlurColors(
                    blendColors = if (isDark) LOGO_BLEND_DARK else LOGO_BLEND_LIGHT
                ),
                contentBlendMode = ComposeBlendMode.DstIn,
                enabled = true
            )
        }
        val iconProgress =
            ((scrollProgressProvider() - 0.35f) / 0.15f).coerceIn(0f, 1f)
        val nameInk = MiuixTheme.colorScheme.onBackground
        if (backdrop != null) {
            // Monochrome mark sampled through the same DstIn blur as the wordmark.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
                    .then(nameGlass),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_monochrome),
                    contentDescription = null,
                    alpha = nameInk.alpha * (1f - iconProgress),
                    modifier = Modifier.requiredSize(172.dp)
                )
            }
        } else {
            // Blur off: full-colour launcher icon instead.
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = rememberLauncherIconPainter(),
                    contentDescription = null,
                    alpha = 1f - iconProgress,
                    modifier = Modifier.size(88.dp)
                )
            }
        }
        // Fade through ink alpha (not a layer) so the glass mask follows the
        // wordmark; the node stays full-width and layer-free for the blur.
        val nameProgress =
            ((scrollProgressProvider() - 0.20f) / 0.15f).coerceIn(0f, 1f)
        MiuixText(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 5.dp)
                .then(nameGlass),
            text = stringResource(R.string.launcher_name),
            color = nameInk.copy(alpha = nameInk.alpha * (1f - nameProgress)),
            fontWeight = FontWeight.Bold,
            fontSize = 35.sp,
            textAlign = TextAlign.Center
        )
        // Multiply the token's own alpha; replacing it would paint the tag
        // opaque and drop the intended grey.
        val tagProgress =
            ((scrollProgressProvider() - 0.05f) / 0.15f).coerceIn(0f, 1f)
        val tagInk = MiuixTheme.colorScheme.onSurfaceVariantSummary
        MiuixText(
            modifier = Modifier.fillMaxWidth(),
            text = versionTag,
            color = tagInk.copy(alpha = tagInk.alpha * (1f - tagProgress)),
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
    }
}

/** The wordmark glass's blur radius, in the blur library's own units (matches miuix demo). */
private const val NAME_BLUR_RADIUS = 100f

/** Ink blend passes for the glass wordmark on light and dark pages. */
private val LOGO_BLEND_LIGHT = listOf(
    BlendColorEntry(Color(0xcc4a4a4a), BlurBlendMode.ColorBurn),
    BlendColorEntry(Color(0xff4f4f4f), BlurBlendMode.LinearLight),
    BlendColorEntry(Color(0xff1af200), BlurBlendMode.Lab)
)
private val LOGO_BLEND_DARK = listOf(
    BlendColorEntry(Color(0xe6a1a1a1), BlurBlendMode.ColorDodge),
    BlendColorEntry(Color(0x4de6e6e6), BlurBlendMode.LinearLight),
    BlendColorEntry(Color(0xff1af500), BlurBlendMode.Lab)
)

/**
 * The adaptive launcher icon rasterised once — [painterResource] refuses an
 * [android.graphics.drawable.AdaptiveIconDrawable] — so the hero can wear the
 * full-colour icon the home screen shows, not just its monochrome foreground.
 *
 * The home screen's 24dp-on-88dp corner rounding is baked into the raster
 * itself (the same 24/88 ratio the Miuix hero wears): masking here, in the
 * canvas, keeps every consumer of this painter layer-free — a Compose-side
 * clip on the hero's mark mis-drew its first frame in the overlay.
 */
@Composable
private fun rememberLauncherIconPainter(): androidx.compose.ui.graphics.painter.Painter {
    val context = LocalContext.current
    val dynamicIcon by AppearanceState.dynamicLauncherIcon
    val nightMode = androidx.compose.ui.platform.LocalConfiguration.current.uiMode and
        Configuration.UI_MODE_NIGHT_MASK
    return remember(dynamicIcon, nightMode) {
        val resId = if (dynamicIcon) R.mipmap.ic_launcher_dynamic else R.mipmap.ic_launcher
        val drawable = androidx.core.content.ContextCompat.getDrawable(
            context, resId
        ) ?: error("no launcher icon")
        val side = 432 // 108dp at 4x: plenty for a 74dp mark
        val bitmap = android.graphics.Bitmap.createBitmap(
            side, side, android.graphics.Bitmap.Config.ARGB_8888
        )
        val canvas = android.graphics.Canvas(bitmap)
        // 24dp rounding on an 88dp mark, scaled to this raster.
        val radius = side * (24f / 88f)
        // The FULL adaptive canvas, drawn as-is. A launcher-viewport crop
        // (middle 72dp of the 108dp canvas) was tried and rejected: this
        // icon's foreground is drawn past the AOSP safe zone, and the ROM's
        // own mask is wider than 72dp anyway, so the crop clipped the mark
        // mid-shape. The home screen's exact mask is the launcher's private
        // geometry — not recoverable from the public APIs — so the raster
        // shows every pixel the icon's designer drew, and the rounding below
        // is the only mask applied.
        drawable.setBounds(0, 0, side, side)
        drawable.draw(canvas)
        // The rounding goes in as an anti-aliased alpha mask, not a
        // `clipPath`: a software-canvas clip is aliased — every edge pixel is
        // either kept whole or dropped — and against the page's moving
        // gradient that hard edge read as a rough outline around the mark.
        // Painting the rounded rect through DST_IN keeps the icon wherever the
        // mask is opaque and scales the boundary pixels' alpha by the mask's
        // own anti-aliased coverage, so the edge dissolves into the page.
        val mask = android.graphics.Path().apply {
            addRoundRect(
                android.graphics.RectF(0f, 0f, side.toFloat(), side.toFloat()),
                radius, radius, android.graphics.Path.Direction.CW
            )
        }
        val maskPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            @Suppress("DEPRECATION")
            xfermode = android.graphics.PorterDuffXfermode(
                android.graphics.PorterDuff.Mode.DST_IN
            )
        }
        canvas.drawPath(mask, maskPaint)
        androidx.compose.ui.graphics.painter.BitmapPainter(bitmap.asImageBitmap())
    }
}

/**
 * The same hero under the Material look: the launcher icon as the home screen
 * shows it (rasterised once by [rememberLauncherIconPainter]), name and release
 * tag in M3 type.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AboutHeroMaterial(versionTag: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Shared 126dp air between the release tag and the card below.
            .padding(top = 32.dp, bottom = 126.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = rememberLauncherIconPainter(),
            contentDescription = null,
            modifier = Modifier
                .size(80.dp)
                // The shape system, not a call-site literal: 16dp under the
                // 2021 spec, 20dp under Expressive — the hero plate keeps the
                // same radius language as every card on the page.
                .clip(LocalAppShapes.current.card)
        )
        Text(
            modifier = Modifier.padding(top = 12.dp),
            text = stringResource(R.string.launcher_name),
            style = if (LocalIsExpressive.current) {
                MaterialTheme.typography.headlineMediumEmphasized
            } else {
                MaterialTheme.typography.headlineMedium
            }
        )
        Text(
            text = versionTag,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
