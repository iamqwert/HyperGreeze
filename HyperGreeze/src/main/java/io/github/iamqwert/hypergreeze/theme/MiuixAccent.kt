package io.github.iamqwert.hypergreeze.theme

/**
 * Accent colours offered under the Miuix look while 莫奈颜色 is on, mirroring
 * the MIUIX demo's `KeyColors` (example/shared/src/commonMain/kotlin/ui/Theme.kt)
 * in order and value. The first menu entry ("跟随壁纸") is not a colour; it is
 * the stored 0 meaning no pick, so the menu builds it in front of this array.
 *
 * Used by the appearance page (menu entries) and [MiuixStyleTheme] (key colour
 * fed to Miuix's Monet engine), which must stay in the same order.
 */
val MIUIX_ACCENT_OPTIONS: IntArray = intArrayOf(
    0xFF3482FF.toInt(), // blue
    0xFF36D167.toInt(), // green
    0xFF7C4DFF.toInt(), // purple
    0xFFFFB21D.toInt(), // yellow
    0xFFFF5722.toInt(), // orange
    0xFFE91E63.toInt(), // pink
    0xFF00BCD4.toInt(), // teal
)
