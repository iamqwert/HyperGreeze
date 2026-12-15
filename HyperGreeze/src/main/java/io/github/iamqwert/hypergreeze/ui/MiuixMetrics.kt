package io.github.iamqwert.hypergreeze.ui

import androidx.compose.ui.unit.dp

/**
 * Miuix layout constants kept in one place so a library update is easy to
 * reconcile. Material values stay in MaterialTheme/LocalAppShapes.
 */
object MiuixMetrics {

    /** `CardDefaults.CornerRadius` — the radius a group's outer ends take. */
    val CardRadius = 16.dp

    /** Horizontal margin around a page's cards. */
    val PageInset = 12.dp

    /**
     * `BasicComponentDefaults.InsideMargin`'s horizontal value, and the vertical
     * margin a Miuix row is built on. The Material row sits 14dp — its own token
     * — so only the Miuix branch reads this.
     */
    val RowInsideMargin = 16.dp

    /** Gap between blocks of one page. */
    val PageGap = 12.dp

    /**
     * Unused tail space inside the library's refresh-header band. The library
     * lays it out at `circleSize + 36dp` but draws less, so the first list item
     * needs this offset to sit on the header's visible edge. Library internals
     * are not public; re-measure if the header changes.
     */
    val RefreshHeaderTail = 13.dp

    /** `SmallTitle`'s own inside margin: what a section header is drawn inside. */
    val SectionTitleStart = 16.dp
    val SectionTitleEnd = 8.dp

    /** Below the previous section's card, and below the top bar for the first. */
    val SectionTitleTop = 20.dp
    val SectionTitleTopFirst = 12.dp

    /** Above the cards the heading names. At 8 it read flush with them. */
    val SectionTitleBottom = 8.dp

    /**
     * The gap a pinned chrome bar leaves between itself and the content that
     * scrolls under it, on the Miuix looks (the apps page's search capsule and
     * the records page's strips). It lives inside the bar rather than in the
     * list's content padding because a padding only shows at rest: once the
     * list scrolls beneath the bar, the gap the eye reads is the bar's own
     * tail. 16dp matches the clearance the lists keep at their foot, so both
     * ends of a page read alike at rest and mid-scroll.
     */
    val ChromeBreath = 16.dp
}
