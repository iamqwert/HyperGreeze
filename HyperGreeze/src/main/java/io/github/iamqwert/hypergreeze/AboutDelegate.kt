package io.github.iamqwert.hypergreeze

import android.util.Log
import androidx.activity.ComponentActivity
import io.github.iamqwert.hypergreeze.ui.UpdateOutcome
import io.github.iamqwert.hypergreeze.theme.ThemeSupport

/**
 * Everything the settings screen needs from an Activity, in one object.
 *
 * The screen ([AboutScreen]) is pure Compose: the rows, menus and the update
 * offer all live there. But some of what it asks for only an Activity can do —
 * the update check is a network call whose release it offers must open with
 * `startActivity`, and a theme change has a View-side half no recomposition
 * reaches. That half used to live in an Activity of its own; the settings page
 * is now a tab of [MainActivity] (and a page pushed over it), so the capability
 * lives here and the host holds one instance.
 *
 * Feedback routes through the [showMessage] lambda: each host acknowledges in
 * its own shell — the Miuix look toasts and the Material look snackbar-hosts.
 */
class AboutDelegate(
    private val activity: ComponentActivity,
    private val showMessage: (String) -> Unit
) {

    /**
     * Where the release the check just offered lives. Held here rather than on
     * the screen because opening it launches another app, which only the host
     * Activity can do.
     */
    private var pendingDownloadUrl: String? = null

    /**
     * The version line is bound from PackageManager — the same source the
     * update check compares against — so it cannot drift the way a hard-coded
     * string did.
     */
    fun versionLine(): String {
        val info = try {
            activity.packageManager.getPackageInfo(activity.packageName, 0)
        } catch (t: Throwable) {
            Log.w(TAG, "Cannot read own package info", t)
            null
        }
        val name = info?.versionName ?: return ""
        return activity.getString(R.string.about_sub_check_update, name, info.longVersionCode)
    }

    /**
     * The hero's release tag in the reference about page's format:
     * "v4.2.0 (54)" — version name plus the version code in parentheses.
     */
    fun versionTag(): String = try {
        val info = activity.packageManager.getPackageInfo(activity.packageName, 0)
        "v${info.versionName} (${info.longVersionCode})"
    } catch (t: Throwable) {
        Log.w(TAG, "Cannot read own package info", t)
        ""
    }

    /**
     * Runs the check and hands the answer straight back to the screen, which
     * decides what it looks like. This side keeps only the two things the
     * screen cannot hold: the URL to open, and the badge flag that is cleared
     * when that URL is opened.
     */
    fun checkForUpdates(report: (UpdateOutcome) -> Unit) {
        UpdateChecker.checkAsync(activity, object : UpdateChecker.Callback {
            override fun onResult(
                updateAvailable: Boolean,
                latestVersion: String,
                downloadUrl: String,
                releaseNotes: String
            ) {
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) {
                        return@runOnUiThread
                    }
                    if (!updateAvailable) {
                        report(UpdateOutcome.None)
                        return@runOnUiThread
                    }
                    pendingDownloadUrl = downloadUrl
                    report(UpdateOutcome.Available(latestVersion, releaseNotes))
                }
            }

            override fun onError() {
                activity.runOnUiThread {
                    if (activity.isFinishing || activity.isDestroyed) {
                        return@runOnUiThread
                    }
                    report(UpdateOutcome.Error)
                }
            }
        })
    }

    /** Opens the release the check offered, and drops the badge with it. */
    fun openPendingUpdate() {
        val url = pendingDownloadUrl ?: return
        pendingDownloadUrl = null
        UpdateChecker.clearBadge(activity)
        openLink(url)
    }

    /**
     * Opens a link, and says so in the page when nothing can take it. The URL
     * itself is the message: a device with no browser can still be shown where
     * it was meant to go.
     */
    fun openLink(url: String) {
        if (!UiUtils.openUrl(activity, url)) {
            showMessage(url)
        }
    }

    /**
     * In-place re-skin. The palette invalidation itself lives in the
     * [AppearanceState] setters — each appearance write bumps ThemeEngine's
     * generation counter and the Compose tree follows it — so what is left here
     * is the View-side half no recomposition reaches: the window chrome repaint.
     * The old path was `recreate()` — a whole-window rebuild that read as a
     * visible jump every time an appearance menu option was picked.
     */
    fun applyAppearanceChange() {
        ThemeSupport.reapplyWindow(activity)
    }

    companion object {
        private const val TAG = "AboutDelegate"

        const val REPO_URL = "https://github.com/iamqwert/HyperGreeze"

        /** The GPL-3.0 licence text — the about page's licence rows open it. */
        const val GPL3_URL = "https://www.gnu.org/licenses/gpl-3.0.txt"

        /**
         * Online help, opened in the browser from the top-bar help icon and
         * from the "help" launcher shortcut (see [ShortcutPublisher]).
         *
         * The in-app help page was removed on purpose: its text had to be kept
         * in sync with `Hooker` by hand, which drifted more than once. Keeping
         * a single copy in the repository means a wording fix ships without an
         * APK release. Point this at a URL that renders Markdown.
         */
        private const val HELP_URL_ZH = "https://github.com/iamqwert/HyperGreeze/blob/main/HELP.md"
        private const val HELP_URL_EN = "https://github.com/iamqwert/HyperGreeze/blob/main/HELP_EN.md"

        /**
         * The help doc in the app's current display language — the guide is
         * bilingual, and the entry point must match what the reader is reading
         * the rest of the UI in.
         */
        fun helpUrl(context: android.content.Context): String =
            if (AppLocale.current(context) == AppLocale.INDEX_ENGLISH) HELP_URL_EN else HELP_URL_ZH
    }
}
