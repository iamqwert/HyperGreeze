package io.github.iamqwert.hypergreeze.theme

/**
 * Accent colours offered under the Miuix look while 莫奈颜色 is on: Material
 * 500 tones plus a sakura pink. The first menu entry ("跟随壁纸") is not a
 * colour; it is the stored 0 meaning no pick, so the menu builds it in front
 * of this array.
 *
 * Used by the appearance page (menu entries) and [MiuixStyleTheme] (key colour
 * fed to Miuix's Monet engine), which must stay in the same order.
 */
val MIUIX_ACCENT_OPTIONS: IntArray = intArrayOf(
    0xFFF44336.toInt(), // red
    0xFFE91E63.toInt(), // pink
    0xFF9C27B0.toInt(), // purple
    0xFF673AB7.toInt(), // deep purple
    0xFF3F51B5.toInt(), // indigo
    0xFF2196F3.toInt(), // blue
    0xFF00BCD4.toInt(), // cyan
    0xFF009688.toInt(), // teal
    0xFF4FAF50.toInt(), // green
    0xFFFFEB3B.toInt(), // yellow
    0xFFFFC107.toInt(), // amber
    0xFFFF9800.toInt(), // orange
    0xFF795548.toInt(), // brown
    0xFF607D8F.toInt(), // blue grey
    0xFFFF9CA8.toInt(), // sakura
)
