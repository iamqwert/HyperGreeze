package io.github.iamqwert.hypergreeze.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppListStateHolderTest {

    private fun holder(): AppListStateHolder = AppListStateHolder(
        settingsTitle = { "Settings" },
        batchOpsTitle = { "Batch" },
        selectedCountTitle = { "Selected $it" }
    )

    private fun app(
        pkg: String,
        checked: Boolean = false,
        miPush: Boolean = false,
        exempt: Boolean = false
    ): AppListStore.AppEntry = AppListStore.AppEntry(pkg, pkg).apply {
        this.checked = checked
        supportMiPush = miPush
        this.exempt = exempt
    }

    @Test
    fun pushUiStatePublishesIdleTitleAndOverflowFlags() {
        val state = holder()
        state.pushUiState()

        assertEquals("Settings", state.topBarState.title)
        assertFalse(state.topBarState.searching)
        assertFalse(state.topBarState.multiSelect)
        assertFalse(state.topBarState.overflow.showSystemApps)
        assertFalse(state.topBarState.overflow.excludeMiPushApps)

        state.setShowSystemApps(true)
        state.setExcludeMiPushApps(true)
        state.pushUiState()
        assertTrue(state.topBarState.overflow.showSystemApps)
        assertTrue(state.topBarState.overflow.excludeMiPushApps)
    }

    @Test
    fun multiSelectStagesSelectionAndPushesTopBar() {
        val state = holder()
        state.filteredApps.addAll(listOf(app("a"), app("b"), app("c", exempt = true)))
        state.pushUiState()

        assertFalse(state.enterMultiSelect("a"))
        assertTrue(state.multiSelectMode)
        assertEquals(setOf("a"), state.selectedUi)
        assertEquals("Selected 1", state.topBarState.title)
        assertTrue(state.topBarState.multiSelect)

        state.toggleSelected("b")
        assertEquals(setOf("a", "b"), state.selectedUi)
        assertEquals("Selected 2", state.topBarState.title)

        state.toggleSelected("a")
        assertEquals(setOf("b"), state.selectedUi)

        state.exitMultiSelect()
        assertFalse(state.multiSelectMode)
        assertFalse(state.hasSelection())
        assertTrue(state.selectedUi.isEmpty())
        assertEquals("Settings", state.topBarState.title)
    }

    @Test
    fun selectAllVisibleTogglesNonexemptRowsOnly() {
        val state = holder()
        state.filteredApps.addAll(listOf(app("a"), app("b")))
        state.enterMultiSelect(null)

        state.toggleSelectAllVisible()
        assertEquals(setOf("a", "b"), state.selectedUi)

        state.toggleSelectAllVisible()
        assertTrue(state.selectedUi.isEmpty())

        val withExempt = holder()
        withExempt.filteredApps.addAll(listOf(app("a"), app("c", exempt = true)))
        withExempt.enterMultiSelect(null)
        withExempt.toggleSelectAllVisible()
        assertEquals(setOf("a"), withExempt.selectedUi)
    }

    @Test
    fun enterMultiSelectClearsActiveSearchAndQuery() {
        val state = holder()
        state.enterSearch()
        state.updateQuery("query")
        assertTrue(state.searching)
        assertEquals("query", state.currentQuery)
        assertTrue(state.topBarState.searching)

        assertTrue(state.enterMultiSelect(null))
        assertFalse(state.searching)
        assertEquals("", state.currentQuery)
        assertTrue(state.multiSelectMode)
        assertEquals("Batch", state.topBarState.title)
        assertTrue(state.selectedUi.isEmpty())
    }

    @Test
    fun exitSearchClearsQuery() {
        val state = holder()
        state.enterSearch()
        state.updateQuery("query")

        state.exitSearch()
        assertFalse(state.searching)
        assertEquals("", state.currentQuery)

        state.pushUiState()
        assertFalse(state.topBarState.searching)
    }

    @Test
    fun replaceVisibleAppliesQueryAndMiPushFilter() {
        val state = holder()
        val plain = app("plain")
        val miPushUnchecked = app("push", miPush = true)
        val miPushChecked = app("keep", checked = true, miPush = true)
        val apps = listOf(plain, miPushUnchecked, miPushChecked)

        state.setExcludeMiPushApps(true)
        state.replaceVisible(apps, null)
        assertEquals(listOf("plain", "keep"), state.filteredApps.map { it.packageName })

        state.replaceVisible(apps, "PLAIN")
        assertEquals(listOf("plain"), state.filteredApps.map { it.packageName })

        state.setExcludeMiPushApps(false)
        state.replaceVisible(apps, null)
        assertEquals(3, state.filteredApps.size)

        state.refreshVisibleRows()
        assertEquals(3, state.filteredApps.size)
    }

    @Test
    fun recordManualCheckFiresOnceAfterThresholdAndResetsOutsideWindow() {
        val state = holder()
        assertFalse(state.recordManualCheck(1_000))
        assertFalse(state.recordManualCheck(1_001))
        assertFalse(state.recordManualCheck(1_002))
        assertTrue(state.recordManualCheck(1_003))
        assertFalse(state.recordManualCheck(1_004))

        val windowed = holder()
        assertFalse(windowed.recordManualCheck(1_000))
        assertFalse(windowed.recordManualCheck(1_001))
        assertFalse(windowed.recordManualCheck(1_002))
        // 12001ms after the burst started: the window expired and the count restarts.
        assertFalse(windowed.recordManualCheck(13_001))
        assertFalse(windowed.recordManualCheck(13_002))
        assertFalse(windowed.recordManualCheck(13_003))
        assertTrue(windowed.recordManualCheck(13_004))
    }

    @Test
    fun restoreSelectionReplacesStagedPackagesInOrder() {
        val state = holder()
        state.enterMultiSelect("a")
        state.restoreSelection(listOf("x", "y"))
        assertEquals(listOf("x", "y"), state.selectionSnapshot().toList())
        assertTrue(state.hasSelection())

        state.restoreSelection(emptyList())
        assertFalse(state.hasSelection())
    }
}
