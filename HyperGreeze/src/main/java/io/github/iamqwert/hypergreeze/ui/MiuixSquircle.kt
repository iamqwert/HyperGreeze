package io.github.iamqwert.hypergreeze.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.squircle.addSquircleRect

/**
 * A group card's corners, as the Miuix look draws them: **continuous curvature**,
 * not a circular arc.
 *
 * The library's own `Card` is filled through `Modifier.squircleSurface`, whose
 * silhouette is the superellipse HyperOS draws everywhere — a squircle reaches
 * nearer the corner point than a `RoundedCornerShape` of the same radius, so at
 * 16dp a corner cut as an arc looks shaved next to a library card on the same
 * screen. Every card this app drew by hand was an arc, which made the app's own
 * rows the odd ones out on a page of `ArrowPreference`s.
 *
 * It is done in [createOutline] rather than by applying the squircle modifiers
 * at the call sites, and that is the load-bearing decision:
 *
 * - The same value has to reach `Surface`, `Modifier.clip` **and**
 *   `Modifier.textureBlur`, which only takes a `Shape`. A shape that *is* the
 *   squircle makes all three agree by construction; a modifier applied around
 *   them would mask the result but leave the blur's own fill an arc.
 * - A path costs no render layer. The glass cards already pay for one layer
 *   each to sample the backdrop, and a list keeps a card per visible row — a
 *   second mask layer per row would be the expensive way to move an edge
 *   0.6dp outward.
 *
 * [squircle] is the caller's reading of the library's own global switch
 * (`LocalSquircleEnabled` && the platform's runtime-shader check) — a path can
 * be drawn without a shader, but on a build where the library itself falls back
 * to arcs, matching it matters more than being prettier than it. The contour
 * itself comes from `Path.addSquircleRect`, so hand-drawn cards stay in lockstep
 * with the library's own squircle silhouette across updates.
 */
@Immutable
class MiuixGroupShape(
    val topStart: Dp,
    val topEnd: Dp,
    val bottomEnd: Dp,
    val bottomStart: Dp,
    private val squircle: Boolean = true,
) : Shape {

    private val rounded = RoundedCornerShape(topStart, topEnd, bottomEnd, bottomStart)

    /**
     * Every corner square — an inner row of a connected group. There is no
     * silhouette to shave, so this is a rectangle and no path is built.
     */
    val isSquare: Boolean
        get() = topStart == 0.dp && topEnd == 0.dp && bottomEnd == 0.dp && bottomStart == 0.dp

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        if (!squircle || isSquare || size.width <= 0f || size.height <= 0f) {
            return rounded.createOutline(size, layoutDirection, density)
        }
        // The radii follow the start/end sides, exactly as RoundedCornerShape's
        // own outline does: an RTL layout mirrors the two that are not equal.
        val mirrored = layoutDirection == LayoutDirection.Rtl
        val topLeft: Float
        val topRight: Float
        val bottomRight: Float
        val bottomLeft: Float
        with(density) {
            topLeft = (if (mirrored) topEnd else topStart).toPx()
            topRight = (if (mirrored) topStart else topEnd).toPx()
            bottomRight = (if (mirrored) bottomStart else bottomEnd).toPx()
            bottomLeft = (if (mirrored) bottomEnd else bottomStart).toPx()
        }
        return Outline.Generic(
            Path().apply {
                addSquircleRect(
                    width = size.width,
                    height = size.height,
                    topLeft = topLeft,
                    topRight = topRight,
                    bottomRight = bottomRight,
                    bottomLeft = bottomLeft,
                )
            }
        )
    }

    // `Shape` is compared by identity everywhere it is remembered, and a fresh
    // instance is built on every recomposition of a row — without these two the
    // call sites would see a new shape each time and rebuild their outline.
    override fun equals(other: Any?): Boolean = other is MiuixGroupShape &&
        other.topStart == topStart && other.topEnd == topEnd &&
        other.bottomEnd == bottomEnd && other.bottomStart == bottomStart &&
        other.squircle == squircle

    override fun hashCode(): Int {
        var result = topStart.hashCode()
        result = 31 * result + topEnd.hashCode()
        result = 31 * result + bottomEnd.hashCode()
        result = 31 * result + bottomStart.hashCode()
        result = 31 * result + squircle.hashCode()
        return result
    }
}
