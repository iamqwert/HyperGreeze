package io.github.iamqwert.hypergreeze.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppListSelectionTest {

    private fun app(
        pkg: String,
        label: String = pkg,
        checked: Boolean = false,
        miPush: Boolean = false,
        exempt: Boolean = false
    ): AppListStore.AppEntry = AppListStore.AppEntry(pkg, label).apply {
        this.checked = checked
        supportMiPush = miPush
        this.exempt = exempt
    }

    @Test
    fun compareEntriesOrdersCheckedFirstThenLabelThenPackage() {
        val checkedZ = app("z.pkg", label = "zeta", checked = true)
        val alpha = app("a.pkg", label = "alpha")
        assertTrue(AppListSelection.compareEntries(checkedZ, alpha) < 0)

        val beta = app("b.pkg", label = "Beta")
        assertTrue(AppListSelection.compareEntries(alpha, beta) < 0)

        val sameLabelB = app("b.pkg", label = "Same")
        val sameLabelA = app("a.pkg", label = "Same")
        assertTrue(AppListSelection.compareEntries(sameLabelA, sameLabelB) < 0)
    }

    @Test
    fun visibleAppliesQueryToLabelAndPackageAndKeepsCheckedMiPushRows() {
        val miPushUnchecked = app("com.push", label = "Push App", miPush = true)
        val miPushChecked = app("com.keep", label = "Keep Me", checked = true, miPush = true)
        val plain = app("com.plain", label = "Delta")
        val apps = listOf(miPushUnchecked, miPushChecked, plain)

        assertEquals(
            listOf("com.keep", "com.plain"),
            AppListSelection.visible(apps, null, dropMiPush = true).map { it.packageName }
        )
        assertEquals(
            apps,
            AppListSelection.visible(apps, "", dropMiPush = false)
        )
        assertEquals(
            listOf("com.plain"),
            AppListSelection.visible(apps, "del", dropMiPush = false).map { it.packageName }
        )
        assertEquals(
            listOf("com.plain"),
            AppListSelection.visible(apps, "PLAIN", dropMiPush = false).map { it.packageName }
        )
        assertTrue(AppListSelection.visible(apps, "no-match", dropMiPush = false).isEmpty())
    }

    @Test
    fun sameSnapshotComparesOrderPackageLabelCheckedAndMiPush() {
        val a = app("a", label = "A")
        val b = app("b", label = "B")
        assertTrue(AppListSelection.sameSnapshot(listOf(a, b), listOf(app("a", "A"), app("b", "B"))))

        assertFalse(AppListSelection.sameSnapshot(listOf(a), listOf(a, b)))
        assertFalse(AppListSelection.sameSnapshot(listOf(a, b), listOf(b, a)))
        assertFalse(AppListSelection.sameSnapshot(listOf(a), listOf(app("a", "A2"))))
        assertFalse(AppListSelection.sameSnapshot(listOf(a), listOf(app("a", "A", checked = true))))
        assertFalse(AppListSelection.sameSnapshot(listOf(a), listOf(app("a", "A", miPush = true))))
    }

    @Test
    fun isCheckedAcceptsRealOrVirtualMembership() {
        assertTrue(AppListSelection.isChecked("a", setOf("a"), emptySet()))
        assertTrue(AppListSelection.isChecked("a", emptySet(), setOf("a")))
        assertFalse(AppListSelection.isChecked("a", setOf("b"), setOf("c")))
    }

    @Test
    fun virtualCheckedRemovesBaselineAllowlistAndSelf() {
        val virtual = AppListSelection.virtualChecked(
            fcm = setOf("gms", "base", "real", "fresh", "self"),
            baseline = setOf("base"),
            allowlist = setOf("real"),
            selfPackage = "self"
        )
        assertEquals(setOf("gms", "fresh"), virtual)
    }

    @Test
    fun initialSelectionMirrorsCheckedNonexemptRowsAndAddsPressedRow() {
        val apps = listOf(
            app("a", checked = true),
            app("b"),
            app("c", checked = true, exempt = true),
            app("d", checked = true)
        )
        assertEquals(
            listOf("a", "d"),
            AppListSelection.initialSelection(apps, firstPackage = null).toList()
        )
        assertEquals(
            listOf("a", "d", "pressed"),
            AppListSelection.initialSelection(apps, firstPackage = "pressed").toList()
        )
    }

    @Test
    fun allVisibleSelectedRequiresNonEmptyAndEveryRowStaged() {
        val visible = listOf(app("a"), app("b"))
        assertFalse(AppListSelection.allVisibleSelected(emptyList(), setOf("a")))
        assertFalse(AppListSelection.allVisibleSelected(visible, setOf("a")))
        assertTrue(AppListSelection.allVisibleSelected(visible, setOf("a", "b", "hidden")))
    }

    @Test
    fun toggleAllVisibleSelectsAndDeselectsOnlyVisibleNonexemptRows() {
        val visible = listOf(app("a", exempt = true), app("b"), app("c"))

        val all = AppListSelection.toggleAllVisible(visible, setOf("hidden"))
        assertEquals(listOf("hidden", "b", "c"), all.toList())

        val cleared = AppListSelection.toggleAllVisible(
            listOf(app("b"), app("c")),
            linkedSetOf("hidden", "b", "c")
        )
        assertEquals(listOf("hidden"), cleared.toList())

        val partial = AppListSelection.toggleAllVisible(listOf(app("b"), app("c")), setOf("b"))
        assertEquals(listOf("b", "c"), partial.toList())
    }

    @Test
    fun batchEditAddsRemovesSkipsExemptAndKeepsOtherAllowlistEntries() {
        val a = app("a", checked = false)
        val b = app("b", checked = true)
        val c = app("c", checked = true, exempt = true)
        val edit = AppListSelection.batchEdit(
            apps = listOf(a, b, c),
            selected = setOf("a", "unknown"),
            allowlist = setOf("b", "c", "kept")
        )

        assertTrue(edit.changed)
        assertEquals(mapOf("a" to true, "b" to false), edit.checkedUpdates)
        assertEquals(setOf("a", "c", "kept"), edit.allowlist)
    }

    @Test
    fun batchEditIsNoOpWhenSelectionMatchesCheckedRows() {
        val edit = AppListSelection.batchEdit(
            apps = listOf(app("a", checked = true), app("b")),
            selected = setOf("a"),
            allowlist = setOf("a")
        )
        assertFalse(edit.changed)
        assertTrue(edit.checkedUpdates.isEmpty())
        assertEquals(setOf("a"), edit.allowlist)
    }
}
