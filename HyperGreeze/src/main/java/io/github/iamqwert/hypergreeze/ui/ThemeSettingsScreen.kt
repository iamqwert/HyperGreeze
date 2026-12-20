package io.github.iamqwert.hypergreeze.ui

import android.content.res.Configuration
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider as MaterialSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.Prefs
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.mcu.Scheme
import io.github.iamqwert.hypergreeze.theme.AppearanceState
import io.github.iamqwert.hypergreeze.theme.HyperGreezeTheme
import io.github.iamqwert.hypergreeze.theme.LocalAppSurfaces
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.theme.MIUIX_ACCENT_OPTIONS
import io.github.iamqwert.hypergreeze.theme.ThemePrefs
import io.github.iamqwert.hypergreeze.theme.emphasizedBodyLarge
import io.github.iamqwert.hypergreeze.theme.emphasizedValueStyle
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider
import top.yukonga.miuix.kmp.basic.SliderDefaults as MiuixSliderDefaults
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassTextFieldDefaults
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Dedicated Theme Settings page aligned with MIUIX demo's `ThemeSettingsPage`:
 *  - Top: side-by-side Light / Dark preview cards + standalone Follow System switch;
 *  - Middle: Dynamic Color section (Miuix: Monet switch → Key Color → Palette Style / Color Spec;
 *    Material 3: DynamicColorCard with seed grid + Palette Style + Color Spec);
 *  - Bottom: Appearance & Interaction section (UI Style + Predictive Back).
 */
@Composable
fun ThemeSettingsScreen(
    onBack: () -> Unit,
    onAppearanceChange: () -> Unit,
    onPredictiveBackChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    PageScaffold(
        titleRes = R.string.theme_settings,
        onBack = onBack,
        modifier = modifier,
    ) { innerPadding ->
        val listState = rememberPageListState()
        ThemeSettingsBody(
            onAppearanceChange = onAppearanceChange,
            onPredictiveBackChange = onPredictiveBackChange,
            listState = listState,
            topPadding = innerPadding.calculateTopPadding(),
            bottomPadding = innerPadding.calculateBottomPadding(),
        )
        MiuixScrollBar(
            listState = listState,
            modifier = Modifier.align(Alignment.CenterEnd),
            top = innerPadding.calculateTopPadding(),
            bottom = innerPadding.calculateBottomPadding(),
        )
    }
}

@Composable
private fun ThemeSettingsBody(
    onAppearanceChange: () -> Unit,
    onPredictiveBackChange: (Boolean) -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState,
    topPadding: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val themeMode by AppearanceState.themeMode
    val uiStyle by AppearanceState.uiStyle
    val dynamic by AppearanceState.dynamicColor
    val seed by AppearanceState.seedColor
    val miuixMonet by AppearanceState.miuixMonet
    val miuixAccent by AppearanceState.miuixAccent
    val paletteStyle by AppearanceState.paletteStyle
    val colorSpec by AppearanceState.colorSpec
    val enableBlur by AppearanceState.enableBlur
    val enablePageUserScroll by AppearanceState.enablePageUserScroll
    val pagerGestureMode by AppearanceState.pagerGestureMode
    val densityScale by AppearanceState.densityScale
    val enableSwipeBack by AppearanceState.enableSwipeBack
    val startTab by AppearanceState.startTab
    val startTabEntries = HomeTab.entries.map { stringResource(it.titleRes) }
    var predictiveBack by remember { mutableStateOf(Prefs.readPredictiveBack(context)) }

    val miuixStyle = uiStyle != ThemePrefs.UI_STYLE_MATERIAL
    val isSystem = themeMode == ThemePrefs.MODE_SYSTEM
    val isDark = remember(context, themeMode) { ThemePrefs.isDark(context) }

    val styleEntries = stringArrayResource(R.array.palette_style_entries)
    val specEntries = stringArrayResource(R.array.color_spec_entries)
    val accentEntries = stringArrayResource(R.array.miuix_accent_entries)
    val pagerGestureEntries = stringArrayResource(R.array.pager_gesture_mode_entries)
    val accentValues = remember { listOf(0) + MIUIX_ACCENT_OPTIONS.toList() }

    val paletteVariants = Scheme.Variant.entries.filter {
        when (colorSpec) {
            ThemePrefs.SPEC_2025 -> it.supportsExpressive2025
            ThemePrefs.SPEC_2026 -> true
            else -> it != Scheme.Variant.CMF
        }
    }
    val paletteStyleNow = variantAt(paletteStyle)
    val specValues = listOf(ThemePrefs.SPEC_2021, ThemePrefs.SPEC_2025, ThemePrefs.SPEC_2026)

    val inset = pageHorizontalInset()
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .listScrollEndHaptic()
            .padding(start = inset, end = inset),
        state = listState,
        contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding),
    ) {
        // 1. Light / Dark preview cards (aligned with MIUIX ThemeSettingsPage)
        item(key = "themePreview") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 12.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemeModePreviewCard(
                    title = stringResource(R.string.light_mode),
                    dark = false,
                    isSelected = !isDark,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        AppearanceState.setThemeMode(context, ThemePrefs.MODE_LIGHT)
                        onAppearanceChange()
                    },
                    modifier = Modifier.weight(1f),
                )
                ThemeModePreviewCard(
                    title = stringResource(R.string.dark_mode),
                    dark = true,
                    isSelected = isDark,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        AppearanceState.setThemeMode(context, ThemePrefs.MODE_DARK)
                        onAppearanceChange()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 2. Standalone Follow System switch card
        item(key = "followSystem") {
            SettingsGroup {
                SettingsSwitchCard(
                    iconRes = R.drawable.ic_brightness_auto,
                    title = stringResource(R.string.follow_system),
                    description = "",
                    checked = isSystem,
                    onCheckedChange = { followSystem ->
                        val nextMode = if (followSystem) {
                            ThemePrefs.MODE_SYSTEM
                        } else if (isDark) {
                            ThemePrefs.MODE_DARK
                        } else {
                            ThemePrefs.MODE_LIGHT
                        }
                        AppearanceState.setThemeMode(context, nextMode)
                        onAppearanceChange()
                    },
                    first = true,
                    last = true,
                )
            }
        }

        // 3. Dynamic Color section
        item(key = "dynamicColorSection") {
            SectionTitle(R.string.theme_section_dynamic_color)
            SettingsGroup {
                if (miuixStyle) {
                    val showAdvanced = miuixMonet && miuixAccent != 0
                    SettingsSwitchCard(
                        iconRes = R.drawable.ic_colorize,
                        title = stringResource(R.string.miuix_monet_dynamic_color),
                        description = stringResource(R.string.about_sub_miuix_monet),
                        checked = miuixMonet,
                        onCheckedChange = { checked ->
                            AppearanceState.setMiuixMonet(context, checked)
                            onAppearanceChange()
                        },
                        first = true,
                        last = !miuixMonet,
                    )
                    if (miuixMonet) {
                        PopupCard(
                            iconRes = R.drawable.ic_palette_style,
                            title = stringResource(R.string.miuix_accent),
                            subtitle = stringResource(R.string.about_sub_miuix_accent),
                            entries = accentEntries.toList(),
                            currentIndex = accentValues.indexOf(miuixAccent)
                                .takeIf { it >= 0 } ?: 0,
                            first = false,
                            last = !showAdvanced,
                            onPick = { index ->
                                AppearanceState.setMiuixAccent(context, accentValues[index])
                                onAppearanceChange()
                            },
                        )
                    }
                    if (showAdvanced) {
                        PopupCard(
                            iconRes = R.drawable.ic_palette_style,
                            title = stringResource(R.string.palette_style),
                            subtitle = stringResource(R.string.about_sub_palette_style),
                            entries = paletteVariants.map { styleEntries[it.ordinal] },
                            currentIndex = paletteVariants.indexOf(paletteStyleNow)
                                .coerceAtLeast(0),
                            first = false,
                            last = false,
                            enabled = colorSpec != ThemePrefs.SPEC_2026,
                            onPick = { index ->
                                AppearanceState.setPaletteStyle(context, paletteVariants[index])
                                onAppearanceChange()
                            },
                        )
                        PopupCard(
                            iconRes = R.drawable.ic_color_spec,
                            title = stringResource(R.string.color_spec),
                            subtitle = stringResource(R.string.about_sub_color_spec),
                            entries = specValues.map { specEntries[it] },
                            currentIndex = specValues.indexOf(colorSpec).coerceAtLeast(0),
                            first = false,
                            last = true,
                            onPick = { index ->
                                AppearanceState.setSpecVersion(context, specValues[index])
                                onAppearanceChange()
                            },
                        )
                    }
                } else {
                    DynamicColorCard(
                        dynamic = dynamic,
                        seed = seed,
                        first = true,
                        last = false,
                        onDynamicChange = { checked ->
                            AppearanceState.setDynamicColor(context, checked)
                            onAppearanceChange()
                        },
                        onSeedChange = { color ->
                            AppearanceState.setSeedColor(context, color)
                            onAppearanceChange()
                        },
                    )
                    PopupCard(
                        iconRes = R.drawable.ic_palette_style,
                        title = stringResource(R.string.palette_style),
                        subtitle = stringResource(R.string.about_sub_palette_style),
                        entries = paletteVariants.map { styleEntries[it.ordinal] },
                        currentIndex = paletteVariants.indexOf(paletteStyleNow).coerceAtLeast(0),
                        first = false,
                        last = false,
                        enabled = colorSpec != ThemePrefs.SPEC_2026,
                        onPick = { index ->
                            AppearanceState.setPaletteStyle(context, paletteVariants[index])
                            onAppearanceChange()
                        },
                    )
                    PopupCard(
                        iconRes = R.drawable.ic_color_spec,
                        title = stringResource(R.string.color_spec),
                        subtitle = stringResource(R.string.about_sub_color_spec),
                        entries = specValues.map { specEntries[it] },
                        currentIndex = specValues.indexOf(colorSpec).coerceAtLeast(0),
                        first = false,
                        last = true,
                        onPick = { index ->
                            AppearanceState.setSpecVersion(context, specValues[index])
                            onAppearanceChange()
                        },
                    )
                }
            }
        }

        // 4. Appearance & Interaction section (aligned with MIUIX ThemeSettingsPage)
        item(key = "appearanceSection") {
            SectionTitle(R.string.theme_section_appearance)
            SettingsGroup {
                if (miuixStyle) {
                    SettingsSwitchCard(
                        iconRes = R.drawable.ic_tune,
                        title = stringResource(R.string.enable_blur_effect),
                        description = "",
                        checked = enableBlur,
                        onCheckedChange = { checked ->
                            AppearanceState.setEnableBlur(context, checked)
                            onAppearanceChange()
                        },
                        first = true,
                        last = false,
                    )
                    SettingsSwitchCard(
                        iconRes = R.drawable.ic_swipe_left,
                        title = stringResource(R.string.enable_page_user_scroll),
                        description = "",
                        checked = enablePageUserScroll,
                        onCheckedChange = { checked ->
                            AppearanceState.setEnablePageUserScroll(context, checked)
                        },
                        first = false,
                        last = false,
                    )
                    if (enablePageUserScroll) {
                        PopupCard(
                            iconRes = R.drawable.ic_tune,
                            title = stringResource(R.string.pager_gesture_mode),
                            subtitle = "",
                            entries = pagerGestureEntries.toList(),
                            currentIndex = pagerGestureMode.coerceIn(0, pagerGestureEntries.lastIndex),
                            first = false,
                            last = false,
                            onPick = { index ->
                                AppearanceState.setPagerGestureMode(context, index)
                            },
                        )
                    }
                }
                GlobalScaleCard(
                    densityScale = densityScale,
                    onDensityScaleChange = { nextScale ->
                        AppearanceState.setDensityScale(context, nextScale)
                    },
                    first = !miuixStyle,
                    last = true,
                )
            }
        }

        // 5. Navigation section (Enable Swipe Back + Predictive Back + Startup Page)
        item(key = "navigationSection") {
            SectionTitle(R.string.theme_section_navigation)
            SettingsGroup {
                SettingsSwitchCard(
                    iconRes = R.drawable.ic_swipe_right,
                    title = stringResource(R.string.enable_swipe_back),
                    description = stringResource(R.string.about_sub_enable_swipe_back),
                    checked = enableSwipeBack,
                    onCheckedChange = { checked ->
                        AppearanceState.setEnableSwipeBack(context, checked)
                    },
                    first = true,
                    last = false,
                )
                SettingsSwitchCard(
                    iconRes = R.drawable.ic_swipe_left,
                    title = stringResource(R.string.predictive_back),
                    description = stringResource(R.string.about_sub_predictive_back),
                    checked = predictiveBack,
                    onCheckedChange = { checked ->
                        Prefs.writePredictiveBack(context, checked)
                        predictiveBack = checked
                        onPredictiveBackChange(checked)
                    },
                    first = false,
                    last = false,
                )
                PopupCard(
                    iconRes = R.drawable.ic_home_filled,
                    title = stringResource(R.string.start_page),
                    subtitle = stringResource(R.string.about_sub_start_page),
                    entries = startTabEntries,
                    currentIndex = startTab.coerceIn(0, startTabEntries.lastIndex),
                    first = false,
                    last = true,
                    onPick = { index -> AppearanceState.setStartTab(context, index) },
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun variantAt(index: Int): Scheme.Variant {
    val values = Scheme.Variant.entries
    return if (index >= 0 && index < values.size) values[index] else Scheme.Variant.TONAL_SPOT
}

private val DENSITY_SCALE_KEY_POINTS = listOf(80f, 90f, 100f, 110f)

/**
 * Global density scale preference aligned with MIUIX demo's `GlobalScalePreference`:
 * slider with 80/90/100/110% key points plus tap-to-open numeric input dialog.
 */
@Composable
private fun GlobalScaleCard(
    densityScale: Float,
    onDensityScaleChange: (Float) -> Unit,
    first: Boolean,
    last: Boolean,
) {
    val minPct = (ThemePrefs.MIN_DENSITY_SCALE * 100f).roundToInt().toFloat()
    val maxPct = (ThemePrefs.MAX_DENSITY_SCALE * 100f).roundToInt().toFloat()
    var draftPercent by remember { mutableFloatStateOf((densityScale * 100f).roundToInt().toFloat()) }
    var showDialog by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }
    // State-based Material slider (M3 1.5.0): the thumb reads [SliderState], so every
    // external write to [draftPercent] has to move the state as well.
    val materialSliderState = rememberSliderState(
        value = draftPercent.coerceIn(minPct, maxPct),
        trackRange = minPct..maxPct,
    )

    LaunchedEffect(densityScale) {
        val percent = (densityScale * 100f).roundToInt().toFloat()
        draftPercent = percent
        materialSliderState.value = percent.coerceIn(minPct, maxPct)
    }

    fun commitPercent(percent: Float) {
        val clamped = percent.roundToInt().coerceIn(minPct.toInt(), maxPct.toInt())
        val normalized = ThemePrefs.normalizeDensityScale(clamped / 100f)
        draftPercent = (normalized * 100f).roundToInt().toFloat()
        materialSliderState.value = draftPercent.coerceIn(minPct, maxPct)
        onDensityScaleChange(normalized)
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = connectedGroupShape(first, last, pressed = pressed)
    val label = "${draftPercent.roundToInt()}%"

    if (LocalUiStyle.current.isMiuixBased) {
        MiuixCardSurface(shape = shape) {
            ArrowPreference(
                title = stringResource(R.string.global_scale),
                endActions = {
                    MiuixText(
                        text = label,
                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    )
                },
                bottomAction = {
                    MiuixSlider(
                        value = draftPercent.coerceIn(minPct, maxPct),
                        onValueChange = { draftPercent = it },
                        modifier = Modifier.fillMaxWidth(),
                        valueRange = minPct..maxPct,
                        onValueChangeFinished = { commitPercent(draftPercent) },
                        showKeyPoints = true,
                        keyPoints = DENSITY_SCALE_KEY_POINTS,
                        magnetThreshold = 0.01f,
                        hapticEffect = MiuixSliderDefaults.SliderHapticEffect.Step,
                    )
                },
                onClick = {
                    inputText = draftPercent.roundToInt().toString()
                    showDialog = true
                },
                holdDownState = showDialog,
            )
        }
    } else {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = LocalAppSurfaces.current.card,
            shape = shape,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        onClick = {
                            inputText = draftPercent.roundToInt().toString()
                            showDialog = true
                        }
                    )
                    .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RowIcon(painter = painterResource(R.drawable.ic_zoom_in))
                    Text(
                        text = stringResource(R.string.global_scale),
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = emphasizedBodyLarge(),
                    )
                    Text(
                        text = label,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = emphasizedValueStyle(),
                    )
                }
                MaterialSlider(
                    state = materialSliderState,
                    // State-based Slider only calls back when onValueChange is
                    // non-null (it does not move SliderState.value itself), so
                    // the draft AND the state have to be written here or the
                    // thumb freezes in place.
                    onValueChange = {
                        draftPercent = it
                        materialSliderState.value = it
                    },
                    onValueChangeFinished = { commitPercent(materialSliderState.value) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showDialog) {
        val isMiuix = LocalUiStyle.current.isMiuixBased
        val miuixScaleState = rememberTextFieldState(initialText = inputText)
        val materialScaleState = rememberTextFieldState(initialText = inputText)
        var inputError by remember { mutableStateOf(false) }
        val minValue = minPct.toInt()
        val maxValue = maxPct.toInt()
        val errorText = stringResource(R.string.global_scale_invalid, minValue, maxValue)
        // 一旦重新编辑就撤下错误提示：错误只在“确认”那一刻对当前输入成立。
        val currentText = if (isMiuix) miuixScaleState.text else materialScaleState.text
        LaunchedEffect(currentText) {
            if (inputError) inputError = false
        }
        AppDialog(
            onDismissRequest = { showDialog = false },
            title = stringResource(R.string.global_scale),
            confirmLabel = stringResource(android.R.string.ok),
            onConfirm = {
                val raw = if (isMiuix) {
                    miuixScaleState.text.toString()
                } else {
                    materialScaleState.text.toString()
                }
                // 超出 80%–110% 时不再静默夹到边界，而是留在对话框里报错，
                // 让用户看到并改正；只有合法值才提交并关闭。
                val parsed = raw.trim().toIntOrNull()
                if (parsed == null || parsed < minValue || parsed > maxValue) {
                    inputError = true
                } else {
                    commitPercent(parsed.toFloat())
                    showDialog = false
                }
            },
            dismissLabel = stringResource(android.R.string.cancel),
            onDismiss = { showDialog = false },
            dismissOnConfirm = false,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppText(
                    text = stringResource(R.string.global_scale_summary),
                    color = if (isMiuix) {
                        MiuixTheme.colorScheme.onSurfaceVariantSummary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    style = pageProseStyle(),
                )
                if (isMiuix) {
                    GlassTextField(
                        state = miuixScaleState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (inputError) {
                                    Modifier.border(
                                        width = 1.dp,
                                        color = MiuixTheme.colorScheme.error,
                                        shape = RoundedCornerShape(
                                            GlassTextFieldDefaults.CornerRadius
                                        ),
                                    )
                                } else {
                                    Modifier
                                }
                            ),
                        colors = GlassTextFieldDefaults.textFieldColors(
                            borderColor = if (inputError) {
                                MiuixTheme.colorScheme.error
                            } else {
                                MiuixTheme.colorScheme.primary
                            },
                        ),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        inputTransformation = InputTransformation {
                            if (length > 3 || asCharSequence().any { !it.isDigit() }) {
                                revertAllChanges()
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        trailingIcon = {
                            MiuixText(
                                text = "%",
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                            )
                        },
                    )
                    if (inputError) {
                        MiuixText(
                            text = errorText,
                            color = MiuixTheme.colorScheme.error,
                            style = MiuixTheme.textStyles.body2,
                        )
                    }
                } else {
                    OutlinedTextField(
                        state = materialScaleState,
                        modifier = Modifier.fillMaxWidth(),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        inputTransformation = InputTransformation {
                            if (length > 3 || asCharSequence().any { !it.isDigit() }) {
                                revertAllChanges()
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        suffix = { Text("%") },
                        isError = inputError,
                        supportingText = if (inputError) {
                            { Text(errorText) }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

@Preview(name = "ThemeSettings — light", showBackground = true)
@Preview(
    name = "ThemeSettings — dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ThemeSettingsScreenPreview() {
    HyperGreezeTheme {
        Surface {
            ThemeSettingsScreen(
                onBack = {},
                onAppearanceChange = {},
                onPredictiveBackChange = {}
            )
        }
    }
}
