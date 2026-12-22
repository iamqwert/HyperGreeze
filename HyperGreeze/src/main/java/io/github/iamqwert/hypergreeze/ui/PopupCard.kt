package io.github.iamqwert.hypergreeze.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * A row whose tap opens a menu: the current value sits on the right in the
 * accent, and the menu marks it with the stock selected-item tone. The View
 * version built the panel by hand inside the window; a [DropdownMenu] does the
 * positioning.
 *
 * The menu must stay as narrow as its widest label. A [Modifier.fillMaxWidth]
 * row inside it makes the popup as wide as the window, and a window-wide menu
 * no longer fits beside its anchor — the position provider then falls back to
 * the window's own left margin, which is what put the panel out beside the
 * card instead of under it.
 */
@Composable
internal fun PopupCard(
    iconRes: Int,
    title: String,
    subtitle: String,
    entries: List<String>,
    currentIndex: Int,
    first: Boolean,
    last: Boolean,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    // False dims the row to M3's disabled ink, removes click affordance and
    // marks it disabled for accessibility. Used by the palette row while
    // Spec 2026 is in effect (locked to CMF).
    enabled: Boolean = true
) {
    SettingsMenuCard(
        iconRes = iconRes,
        title = title,
        description = subtitle,
        entries = entries,
        currentIndex = currentIndex,
        onPick = onPick,
        modifier = modifier,
        first = first,
        last = last,
        enabled = enabled,
        alignValueToSwitchSlot = false
    )
}
