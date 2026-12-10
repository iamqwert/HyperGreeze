package io.github.iamqwert.hypergreeze.theme

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.WindowInsetsController

/**
 * Hooks the runtime palette into an Activity:
 * - [attach] forces light/dark when the user overrides the system mode, by
 *   rewriting the night flag of the base configuration;
 * - [onCreate] hydrates [AppearanceState] and paints the window chrome.
 *
 * There is deliberately no `LayoutInflater` factory or Material Views
 * `DynamicColors` hook here any more: all screens are pure Compose driven by
 * [ThemeEngine] / [AppPalette] / MiuixTheme, and the window background + system
 * bar appearance are painted directly by [applyWindow].
 */
object ThemeSupport {

    /** Call from `Activity.attachBaseContext`. Forces light/dark when pinned. */
    @JvmStatic
    fun attach(base: Context): Context {
        val mode = ThemePrefs.themeMode(base)
        if (mode == ThemePrefs.MODE_SYSTEM) {
            return base
        }
        val config = Configuration(base.resources.configuration)
        config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            if (mode == ThemePrefs.MODE_DARK) {
                Configuration.UI_MODE_NIGHT_YES
            } else {
                Configuration.UI_MODE_NIGHT_NO
            }
        return base.createConfigurationContext(config)
    }

    /** Call before `setContentView`. Must never throw: UI setup is best-effort. */
    @JvmStatic
    fun onCreate(activity: Activity) {
        // Sync the Compose-visible appearance state with disk before any
        // composable reads it — see [AppearanceState].
        AppearanceState.hydrate(activity)
        // Same rule as [reapplyWindow] below: under a Miuix-dressed look the
        // window background belongs to MiuixStyleTheme's side effect, which
        // paints Miuix's own surface. Painting the M3 engine's page colour here
        // would hand the cold start a pink-tinted band until the first frame
        // repaints it; leaving the theme's static page colour (what the splash
        // already wears) keeps the launch frame consistent instead. The bar-icon
        // appearance still comes out right: the night theme declares
        // `windowLightStatusBar=false`, and `attach` rewrites uiMode before the
        // theme resolves.
        if (UiStyle.of(ThemePrefs.uiStyle(activity)).isMiuixBased) return
        val palette = try {
            ThemeEngine.palette(activity)
        } catch (ignored: Throwable) {
            return
        }
        try {
            applyWindow(activity, palette.pageBg, palette.dark)
        } catch (ignored: Throwable) {
        }
    }

    /**
     * Re-apply the window chrome against the *current* palette, for in-place
     * theme switches. [onCreate] paints the window once at inflation time;
     * after [ThemeEngine.invalidate] the Compose tree re-skins itself (keyed
     * on the engine's generation counter), but the window background and the
     * bar-icon appearance are View-side state that nothing recomposes — so
     * the appearance change path calls this instead of [Activity.recreate],
     * which rebuilt the whole window and read as a jump on every menu pick.
     */
    @JvmStatic
    fun reapplyWindow(activity: Activity) {
        // Under a Miuix-dressed look the window background belongs to
        // MiuixStyleTheme's side effect, which paints Miuix's OWN surface —
        // this overload paints the M3 engine's page colour (a pink-tinted
        // white under the stock palette), and the side effect's last-painted
        // guard then never restores Miuix's grey, because from its side
        // nothing changed. The mismatch is invisible while every page covers
        // the window, but the home pager's overscroll at the outer tabs pulls
        // the pages aside and the pink band shows through. Defer to the theme
        // path instead: any appearance change under this look bumps
        // ThemeEngine's generation, recomposes the theme, and the side effect
        // repaints with Miuix's colours.
        if (UiStyle.of(ThemePrefs.uiStyle(activity)).isMiuixBased) return
        val palette = try {
            ThemeEngine.palette(activity)
        } catch (ignored: Throwable) {
            return
        }
        try {
            applyWindow(activity, palette.pageBg, palette.dark)
        } catch (ignored: Throwable) {
        }
    }

    /**
     * The same window chrome, painted from colours the caller already has.
     *
     * Under the Miuix look the page colour is Miuix's, not the engine's, and the
     * window background is the only thing behind the status bar and the gesture
     * strip once the app is edge-to-edge — so a look that moves the palette has to
     * move this with it or the bars keep wearing the old one. The Compose theme
     * calls this from a side effect; it cannot be recomposed into the window, which
     * is View-side state nothing in the tree draws.
     */
    @JvmStatic
    fun reapplyWindow(activity: Activity, surface: Int, dark: Boolean) {
        try {
            applyWindow(activity, surface, dark)
        } catch (ignored: Throwable) {
        }
    }

    private fun applyWindow(activity: Activity, surface: Int, dark: Boolean) {
        val window = activity.window ?: return
        // The window background is what shows through the system-bar areas, so
        // it has to be the page colour: Android 15 (API 35) forces edge-to-edge
        // and draws both bars transparent, which makes this drawable the only
        // thing covering the status bar and the gesture/home-indicator strip.
        window.setBackgroundDrawable(ColorDrawable(surface))
        // Belt and braces for the same reason: if a ROM still honours these two,
        // leaving them at the theme's opaque values paints a solid band over the
        // page colour under the status bar and the home indicator. Transparent
        // makes the window background above the only thing there.
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = Color.TRANSPARENT
        // On API 35+ the platform draws the bars transparent for a targeting app
        // and setBackgroundDrawable above is what shows through them. The two
        // setters are deprecated, but a ROM that still reads them would otherwise
        // paint the theme's opaque values over the page colour, so they are forced
        // transparent as well rather than left to chance. The contrast/divider
        // calls stay: they are not deprecated, and disabling the scrim is what
        // keeps the home-indicator strip from reading as a detached grey band.
        @Suppress("DEPRECATION")
        window.isStatusBarContrastEnforced = false
        window.isNavigationBarContrastEnforced = false
        @Suppress("DEPRECATION")
        window.navigationBarDividerColor = Color.TRANSPARENT

        // The decor view has to be installed before the insets controller can
        // be reached. This runs from onCreate, before setContentView, so
        // PhoneWindow.mDecorView is still null — and getInsetsController()
        // dereferences it unconditionally, which crashed the app on launch.
        // Calling getDecorView() creates the decor on demand.
        window.decorView

        // Bar icon appearance follows the *runtime* palette, not the system
        // setting, because the user can force light/dark inside the app.
        val controller = window.insetsController
        if (controller != null) {
            val appearance = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            controller.setSystemBarsAppearance(if (dark) 0 else appearance, appearance)
        }
    }
}
