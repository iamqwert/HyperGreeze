package io.github.iamqwert.hypergreeze.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The apps page's UI state: visible snapshot, search, pull-to-refresh, batch
 * staging and the top bar flags. Android-bound work (scan, allowlist, prefs,
 * window and back callbacks) stays in [io.github.iamqwert.hypergreeze.MainActivity].
 */
@Stable
internal class AppListStateHolder(
    private val settingsTitle: () -> String,
    private val batchOpsTitle: () -> String,
    private val selectedCountTitle: (Int) -> String
) {
    /** Snapshot list the rows compose from; mutate here to recompose. */
    val filteredApps = mutableStateListOf<AppListStore.AppEntry>()

    /** Compose reads these; every UI change goes through [pushUiState]. */
    var topBarState by mutableStateOf(MainTopBarState(title = ""))
        private set
    var multiSelectUi by mutableStateOf(false)
        private set
    var selectedUi by mutableStateOf<Set<String>>(emptySet())
        private set

    /** Pull-to-refresh is showing its indicator; the scan owns when it stops. */
    var refreshing by mutableStateOf(false)
        private set

    /** Live search text; Compose state so it survives the field leaving composition. */
    var currentQuery by mutableStateOf("")
        private set

    var searching = false
        private set
    var multiSelectMode = false
        private set

    /** Overflow: when true, apps that carry MiPush are left out of the list. */
    var showSystemApps = false
        private set
    var excludeMiPushApps = false
        private set

    /** Multi-select staging set. Applied to the allowlist only by a batch action. */
    private val selectedPkgs = LinkedHashSet<String>()

    /** Once multi-select is shown or used, the tip never nags again. */
    private var multiSelectKnown = false

    /** Start of the current burst of adds, and how many it holds (see RAPID_CHECK_*). */
    private var rapidCheckStartMs: Long = 0
    private var rapidCheckCount = 0

    fun setShowSystemApps(value: Boolean) {
        showSystemApps = value
    }

    fun setExcludeMiPushApps(value: Boolean) {
        excludeMiPushApps = value
    }

    fun updateQuery(text: String?) {
        currentQuery = text ?: ""
    }

    fun beginRefresh() {
        refreshing = true
    }

    fun endRefresh() {
        refreshing = false
    }

    /** Rebuild the visible snapshot from the full list and the current filter state. */
    fun replaceVisible(apps: List<AppListStore.AppEntry>, query: String?) {
        filteredApps.clear()
        filteredApps.addAll(AppListSelection.visible(apps, query, excludeMiPushApps))
    }

    /** Re-emit visible rows so they recompose with a changed allowlist state. */
    fun refreshVisibleRows() {
        if (filteredApps.isEmpty()) {
            return
        }
        val snapshot = filteredApps.toList()
        filteredApps.clear()
        filteredApps.addAll(snapshot)
    }

    /** Push UI flags into the one bar state object the Compose half reads. */
    fun pushUiState() {
        multiSelectUi = multiSelectMode
        selectedUi = HashSet(selectedPkgs)
        topBarState = MainTopBarState(
            title = if (multiSelectMode) {
                if (selectedPkgs.isEmpty()) {
                    batchOpsTitle()
                } else {
                    selectedCountTitle(selectedPkgs.size)
                }
            } else {
                settingsTitle()
            },
            searching = searching,
            multiSelect = multiSelectMode,
            allVisibleSelected = isAllVisibleSelected(),
            overflow = OverflowState(
                showSystemApps, excludeMiPushApps
            )
        )
    }

    fun enterSearch() {
        if (multiSelectMode) {
            multiSelectMode = false
            selectedPkgs.clear()
        }
        searching = true
        pushUiState()
    }

    fun exitSearch() {
        searching = false
        currentQuery = ""
    }

    /** Returns true when search was active and its query was cleared. */
    fun enterMultiSelect(firstPackage: String?): Boolean {
        // The gesture is known from here on: stop advertising it.
        multiSelectKnown = true
        val clearedSearch = searching
        if (searching) {
            searching = false
            currentQuery = ""
        }
        multiSelectMode = true
        // Selection is staging only: empty from the top bar, the pressed row
        // alone from a long-press. Existing allowlist state stays a separate
        // readout (checked flag), never folded into the selection.
        selectedPkgs.clear()
        selectedPkgs.addAll(AppListSelection.initialSelection(firstPackage))
        pushUiState()
        return clearedSearch
    }

    fun exitMultiSelect() {
        multiSelectMode = false
        selectedPkgs.clear()
        pushUiState()
    }

    fun toggleSelected(packageName: String) {
        if (!selectedPkgs.add(packageName)) {
            selectedPkgs.remove(packageName)
        }
        pushUiState()
    }

    /** Long-press drag selection only adds rows passed over; toggling is tap's job. */
    fun selectPackage(packageName: String) {
        if (selectedPkgs.add(packageName)) {
            pushUiState()
        }
    }

    /** Batch variant used during fast drag / auto-scroll selection to emit one UI update. */
    fun selectPackages(packages: Collection<String>) {
        var changed = false
        for (pkg in packages) {
            if (selectedPkgs.add(pkg)) changed = true
        }
        if (changed) {
            pushUiState()
        }
    }

    /** Replaces the staged selection wholesale (used by anchor-range drag select/deselect). */
    fun setSelection(packages: Collection<String>) {
        val next = LinkedHashSet(packages)
        if (next != selectedPkgs) {
            selectedPkgs.clear()
            selectedPkgs.addAll(next)
            pushUiState()
        }
    }

    /** Select-all / deselect-all toggle for visible rows. */
    fun toggleSelectAllVisible() {
        if (!multiSelectMode) {
            return
        }
        val next = AppListSelection.toggleAllVisible(filteredApps, selectedPkgs)
        selectedPkgs.clear()
        selectedPkgs.addAll(next)
        pushUiState()
    }

    fun hasSelection(): Boolean = selectedPkgs.isNotEmpty()

    fun selectionSnapshot(): Set<String> = LinkedHashSet(selectedPkgs)

    fun restoreSelection(packages: Collection<String>) {
        selectedPkgs.clear()
        selectedPkgs.addAll(packages)
    }

    fun toggleShowSystemApps() {
        showSystemApps = !showSystemApps
        pushUiState()
    }

    fun toggleExcludeMiPush() {
        excludeMiPushApps = !excludeMiPushApps
    }

    /**
     * After several quick manual checks, advertise multi-select once.
     * Returns true when the hint should be shown now.
     */
    fun recordManualCheck(nowMs: Long): Boolean {
        if (multiSelectKnown) {
            return false
        }
        if (nowMs - rapidCheckStartMs > RAPID_CHECK_WINDOW_MS) {
            rapidCheckStartMs = nowMs
            rapidCheckCount = 0
        }
        rapidCheckCount++
        if (rapidCheckCount >= RAPID_CHECK_HINT_AT) {
            multiSelectKnown = true
            return true
        }
        return false
    }

    /** All currently visible (filtered) rows are selected → show deselect-all icon. */
    private fun isAllVisibleSelected(): Boolean {
        return AppListSelection.allVisibleSelected(filteredApps, selectedPkgs)
    }

    private companion object {
        const val RAPID_CHECK_WINDOW_MS = 12000L
        const val RAPID_CHECK_HINT_AT = 4
    }
}
