package io.github.iamqwert.hypergreeze.ui

import java.util.Locale

/**
 * The apps page's list policy: ordering, filtering, selection and the batch
 * actions. Pure functions over [AppListStore.AppEntry] so the rules can be
 * checked on the JVM instead of only through the Activity.
 */
internal object AppListSelection {

    /** Checked rows first, then label (case-insensitive), then package name. */
    fun compareEntries(a: AppListStore.AppEntry, b: AppListStore.AppEntry): Int {
        if (a.checked != b.checked) {
            return if (a.checked) -1 else 1
        }
        val c = a.label.compareTo(b.label, ignoreCase = true)
        return if (c != 0) c else a.packageName.compareTo(b.packageName)
    }

    /**
     * Rows visible under the search text and the MiPush filter.
     *
     * Already checked apps stay: dropping them would hide a choice the user has
     * already made — it would remain in the allowlist, still costing what the
     * filter is meant to save, with no row left to undo it from.
     */
    fun visible(
        apps: List<AppListStore.AppEntry>,
        query: String?,
        dropMiPush: Boolean
    ): List<AppListStore.AppEntry> {
        // Locale.ROOT: the default locale would fold "I" to "ı" under a Turkish
        // locale and silently stop matching package names that contain it.
        val lower = if (!query.isNullOrEmpty()) query.lowercase(Locale.ROOT) else null
        return apps.filter { app ->
            if (dropMiPush && app.supportMiPush && !app.checked) return@filter false
            lower == null ||
                app.label.lowercase(Locale.ROOT).contains(lower) ||
                app.packageName.lowercase(Locale.ROOT).contains(lower)
        }
    }

    /** Row-level comparison used to skip a refresh that would change nothing. */
    fun sameSnapshot(a: List<AppListStore.AppEntry>, b: List<AppListStore.AppEntry>): Boolean {
        if (a.size != b.size) {
            return false
        }
        for (i in a.indices) {
            val x = a[i]
            val y = b[i]
            if (x.packageName != y.packageName || x.checked != y.checked ||
                x.supportMiPush != y.supportMiPush || x.label != y.label
            ) {
                return false
            }
        }
        return true
    }

    /** Row checkbox: real allowlist membership or the auto-check widening. */
    fun isChecked(packageName: String, allowlist: Set<String>, virtual: Set<String>): Boolean {
        return allowlist.contains(packageName) || virtual.contains(packageName)
    }

    /** The widening's virtual members: FCM clients minus baseline, real list, self. */
    fun virtualChecked(
        fcm: Set<String>,
        baseline: Set<String>,
        allowlist: Set<String>,
        selfPackage: String
    ): Set<String> {
        val v = HashSet(fcm)
        v.removeAll(baseline)
        v.removeAll(allowlist)
        v.remove(selfPackage)
        return v
    }

    /** Staging set when entering multi-select: the long-pressed row only, else empty. */
    fun initialSelection(firstPackage: String?): LinkedHashSet<String> {
        val selected = LinkedHashSet<String>()
        if (firstPackage != null) {
            selected.add(firstPackage)
        }
        return selected
    }

    /** Every visible row is staged → the top bar shows the deselect-all icon. */
    fun allVisibleSelected(visible: List<AppListStore.AppEntry>, selected: Set<String>): Boolean {
        if (visible.isEmpty()) {
            return false
        }
        return visible.all { selected.contains(it.packageName) }
    }

    /** Select-all / deselect-all toggle over visible rows; exempt rows stay out. */
    fun toggleAllVisible(
        visible: List<AppListStore.AppEntry>,
        selected: Set<String>
    ): LinkedHashSet<String> {
        val next = LinkedHashSet(selected)
        if (allVisibleSelected(visible, selected)) {
            for (app in visible) {
                next.remove(app.packageName)
            }
        } else {
            for (app in visible) {
                if (!app.exempt) {
                    next.add(app.packageName)
                }
            }
        }
        return next
    }

    /**
     * Batch action over the staged selection: add the selected rows to the
     * allowlist or remove them. Rows outside the selection are untouched, and
     * exempt rows are neither members nor stageable.
     */
    class BatchResult(
        val allowlist: Set<String>,
        val changedPackages: Set<String>
    ) {
        val changed: Boolean get() = changedPackages.isNotEmpty()
    }

    fun batchApply(
        apps: List<AppListStore.AppEntry>,
        selected: Set<String>,
        allowlist: Set<String>,
        add: Boolean
    ): BatchResult {
        val newAllow = HashSet(allowlist)
        val changed = LinkedHashSet<String>()
        if (selected.isEmpty()) {
            return BatchResult(newAllow, changed)
        }
        for (app in apps) {
            if (app.exempt || app.packageName !in selected) {
                continue
            }
            if (add && !app.checked) {
                newAllow.add(app.packageName)
                changed.add(app.packageName)
            } else if (!add && app.checked) {
                newAllow.remove(app.packageName)
                changed.add(app.packageName)
            }
        }
        return BatchResult(newAllow, changed)
    }
}
