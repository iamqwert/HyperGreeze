package io.github.iamqwert.hypergreeze.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import io.github.iamqwert.hypergreeze.MainActivity
import io.github.iamqwert.hypergreeze.Prefs
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.theme.AppearanceState
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import io.github.iamqwert.hypergreeze.theme.ThemePrefs

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AboutBatterySection() {
    val context = LocalContext.current
    val motion = MaterialTheme.motionScheme
    // Read once per screen: the hook side owns the live value, and the mirror
    // is only the answer the UI last left behind (same rule as other settings
    // mirrors).
    var wechatDozeKeepout by remember { mutableStateOf(Prefs.readLocalWechatDozeKeepout(context)) }
    // 移动数据子开关只在 WiFi 主开关开启时展示并生效。
    var sleepKeepalive by remember { mutableStateOf(Prefs.readLocalSleepKeepalive(context)) }
    var sleepKeepaliveData by remember {
        mutableStateOf(
            Prefs.readLocalSleepKeepalive(context) && Prefs.readLocalSleepKeepaliveData(context)
        )
    }
    // 电池与后台：微信保活、夜间休眠不断网主/子开关、系统电池用量与自启动入口。
    SectionTitle(R.string.about_section_battery)
    SettingsGroup {
        SettingsSwitchCard(
            iconRes = R.drawable.ic_energy_program_time_used,
            title = stringResource(R.string.experiment_wechat_doze_keepout),
            description = stringResource(R.string.experiment_wechat_doze_keepout_desc),
            checked = wechatDozeKeepout,
            onCheckedChange = { checked ->
                Prefs.writeWechatDozeKeepout(context, Prefs.remote(), checked)
                wechatDozeKeepout = checked
            },
            first = true,
            last = false
        )
        // 夜间休眠不断开 WiFi 是主开关，下面的移动数据行由它展开；
        // 关闭主开关时同时把移动数据子开关写回关闭，避免留下看不到
        // 却在 hook 侧仍生效的残留。
        //
        // 主从两行包在同一个 Column 里：Material 的 SettingsGroup 自身
        // 有 spacedBy(2dp)，若把展开行直接作为它的孩子，主到子会先
        // 拿到组缝 2dp、再叠加内容里的 GroupRowGap 变成 4dp。包成一块
        // 后组缝只落在块与前后行之间，块内由 GroupRowGap 提供唯一一道
        // 2dp，并在退出动画里随内容折叠。
        Column {
            SettingsSwitchCard(
                iconRes = R.drawable.ic_signal_wifi_3_bar_lock,
                title = stringResource(R.string.experiment_sleep_keepalive),
                description = stringResource(R.string.experiment_sleep_keepalive_desc),
                checked = sleepKeepalive,
                onCheckedChange = { checked ->
                    Prefs.writeSleepKeepalive(context, Prefs.remote(), checked)
                    // 关闭主开关时子项跟着关；主刚从关打开时也写回一次，
                    // 清掉旧配置里残留的单开 data 键。
                    val data = checked && sleepKeepaliveData
                    Prefs.writeSleepKeepaliveData(context, Prefs.remote(), data)
                    sleepKeepaliveData = data
                    sleepKeepalive = checked
                },
                first = false,
                last = false
            )
            CapturedAnimatedVisibility(
                visible = sleepKeepalive,
                enter = expandVertically(
                    expandFrom = Alignment.Top,
                    animationSpec = motion.defaultSpatialSpec()
                ) + fadeIn(animationSpec = motion.defaultEffectsSpec()),
                exit = shrinkVertically(
                    shrinkTowards = Alignment.Top,
                    animationSpec = motion.defaultSpatialSpec()
                ) + fadeOut(animationSpec = motion.defaultEffectsSpec())
            ) {
                Column {
                    GroupRowGap()
                    SettingsSwitchCard(
                        iconRes = R.drawable.ic_network_locked,
                        title = stringResource(R.string.experiment_sleep_keepalive_data),
                        description = stringResource(
                            R.string.experiment_sleep_keepalive_data_desc
                        ),
                        checked = sleepKeepaliveData,
                        onCheckedChange = { checked ->
                            Prefs.writeSleepKeepaliveData(context, Prefs.remote(), checked)
                            sleepKeepaliveData = checked
                        },
                        first = false,
                        last = false
                    )
                }
            }
        }
        NavCard(
            iconRes = R.drawable.ic_battery_profile,
            title = stringResource(R.string.about_battery_aosp_usage),
            subtitle = stringResource(R.string.about_battery_aosp_usage_desc),
            onClick = {
                try {
                    context.startActivity(
                        Intent().setClassName(
                            "com.android.settings",
                            "com.android.settings.Settings\$AppBatteryUsageActivity"
                        )
                    )
                } catch (ignored: ActivityNotFoundException) {
                    Toast.makeText(
                        context,
                        R.string.about_battery_aosp_usage_missing,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            first = false,
            last = false
        )
        // 自启动管理入口：只跳转手机管家页面。
        NavCard(
            iconRes = R.drawable.ic_autostart_manage,
            title = stringResource(R.string.experiment_wake_autostart_write),
            subtitle = stringResource(R.string.experiment_wake_autostart_write_desc),
            onClick = {
                try {
                    context.startActivity(
                        Intent().setClassName(
                            "com.miui.securitycenter",
                            "com.miui.permcenter.autostart.AutoStartManagementActivity"
                        )
                    )
                } catch (ignored: ActivityNotFoundException) {
                    Toast.makeText(
                        context,
                        R.string.experiment_autostart_entry_missing,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            first = false,
            last = true
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AboutNetworkSection() {
    val context = LocalContext.current
    val motion = MaterialTheme.motionScheme
    var wifiWeakSignalRelaxed by remember {
        mutableStateOf(Prefs.readLocalWifiWeakSignalSwitchRelaxed(context))
    }
    var wifiWeakSignalFloor by remember {
        mutableIntStateOf(Prefs.readLocalWifiWeakSignalFloor(context))
    }
    val wifiFloorRange = Prefs.WIFI_WEAK_SIGNAL_FLOOR_MIN..Prefs.WIFI_WEAK_SIGNAL_FLOOR_MAX
    val wifiFloorKeyPoints = remember(wifiFloorRange) {
        (Prefs.WIFI_WEAK_SIGNAL_FLOOR_MIN..Prefs.WIFI_WEAK_SIGNAL_FLOOR_MAX step 5).toList()
    }
    val onWifiFloorChange: (Int) -> Unit = { picked ->
        Prefs.writeWifiWeakSignalFloor(context, Prefs.remote(), picked)
        wifiWeakSignalFloor = picked
    }
    // 「网络连接」区：弱 WiFi 保持连接与阈值子项。
    SectionTitle(R.string.experiment_section_network)
    Column {
        SettingsSwitchCard(
            iconRes = R.drawable.ic_network_manage,
            title = stringResource(R.string.experiment_wifi_weak_signal_relaxed),
            description = stringResource(R.string.experiment_wifi_weak_signal_relaxed_desc),
            checked = wifiWeakSignalRelaxed,
            onCheckedChange = { checked ->
                Prefs.writeWifiWeakSignalSwitchRelaxed(context, Prefs.remote(), checked)
                wifiWeakSignalRelaxed = checked
            },
            // 下面的阈值行是本行的同组伙伴：它出现的整段时间里，主行让出
            // 底角，两张卡读作一个块。
            last = !wifiWeakSignalRelaxed
        )
        CapturedAnimatedVisibility(
            visible = wifiWeakSignalRelaxed,
            enter = expandVertically(
                expandFrom = Alignment.Top,
                animationSpec = motion.defaultSpatialSpec()
            ) + fadeIn(animationSpec = motion.defaultEffectsSpec()),
            exit = shrinkVertically(
                shrinkTowards = Alignment.Top,
                animationSpec = motion.defaultSpatialSpec()
            ) + fadeOut(animationSpec = motion.defaultEffectsSpec())
        ) {
            Column {
                GroupRowGap()
                // 阈值两观感都用连续滑杆（30–50，带刻度）。
                if (LocalUiStyle.current.isMiuixBased) {
                    MiuixSliderCard(
                        title = stringResource(R.string.experiment_wifi_weak_signal_floor),
                        summary = stringResource(
                            R.string.experiment_wifi_weak_signal_floor_desc
                        ),
                        value = wifiWeakSignalFloor,
                        valueRange = wifiFloorRange,
                        keyPoints = wifiFloorKeyPoints,
                        onValueChangeFinished = onWifiFloorChange,
                        first = false,
                        last = true
                    )
                } else {
                    MaterialSliderCard(
                        iconRes = R.drawable.ic_tune,
                        title = stringResource(R.string.experiment_wifi_weak_signal_floor),
                        description = stringResource(
                            R.string.experiment_wifi_weak_signal_floor_desc
                        ),
                        value = wifiWeakSignalFloor,
                        valueRange = wifiFloorRange,
                        keyPoints = wifiFloorKeyPoints,
                        onValueChangeFinished = onWifiFloorChange,
                        first = false,
                        last = true
                    )
                }
            }
        }
    }
}

@Composable
internal fun AboutAutoCheckSection() {
    val context = LocalContext.current
    // 自动勾选影响应用页的勾选来源（见 AllowlistGate）。
    var autoCheckNew by remember { mutableStateOf(Prefs.readLocalAutoCheckNew(context)) }
    // 自动勾选：它改变的是「哪些应用算已勾选」，所以贴着白名单自己的
    // 行为，而不是某个 ROM 门。没有空白名单提示——它就是那份名单虚拟
    // 成员的来源。
    SectionTitle(R.string.experiment_section_auto_check)
    SettingsGroup {
        SettingsSwitchCard(
            iconRes = R.drawable.ic_library_add_check,
            title = stringResource(R.string.experiment_auto_check_new),
            description = stringResource(R.string.experiment_auto_check_new_desc),
            checked = autoCheckNew,
            onCheckedChange = { checked ->
                MainActivity.handleAutoCheckToggle(context, checked)
                autoCheckNew = checked
            }
        )
    }
}

@Composable
internal fun AboutDebugSection() {
    val context = LocalContext.current
    var debugLog by remember {
        mutableStateOf(Prefs.readLocalDebugLog(context))
    }
    // 记录页归档的行数上限：纯本地值，钩子侧不读，所以没有 remote 镜像要同步。
    var recordRows by remember { mutableIntStateOf(Prefs.readRecordRows(context)) }
    // 「事件记录上限行数」的下拉：标签数组与 [Prefs.RECORD_ROWS_CHOICES] 同序。
    val recordRowsEntries = stringArrayResource(R.array.record_rows_entries)
    // One merged section: the debug switch on top (a pure emission
    // toggle — nothing here changes what a hook decides, only whether
    // the log line describing it is written out), the records cap
    // below. No confirm dialog, no allowlist dependency in either row.
    SectionTitle(R.string.about_section_experiment_debug)
    SettingsGroup {
        SettingsSwitchCard(
            // Style-dependent icon: under Material 3 the row carries the
            // filled bug_report glyph — the "log a defect report" reading —
            // while the MIUIX style keeps the diagnostics glyph it shares
            // with the module-status page.
            iconRes = if (AppearanceState.uiStyle.intValue == ThemePrefs.UI_STYLE_MATERIAL) {
                R.drawable.ic_bug_report
            } else {
                R.drawable.ic_fcm_diagnostics
            },
            title = stringResource(R.string.experiment_debug_log),
            description = stringResource(R.string.experiment_debug_log_desc),
            checked = debugLog,
            onCheckedChange = { checked ->
                Prefs.writeDebugLog(context, Prefs.remote(), checked)
                debugLog = checked
            },
            first = true,
            last = false
        )
        PopupCard(
            iconRes = R.drawable.ic_event_note,
            title = stringResource(R.string.record_rows_limit),
            subtitle = stringResource(R.string.record_rows_limit_desc),
            entries = recordRowsEntries.toList(),
            // 档位没在菜单里时（旧值或数组被改过）落到默认档，而不是显示 -1。
            currentIndex = Prefs.RECORD_ROWS_CHOICES
                .indexOf(recordRows)
                .takeIf { it >= 0 }
                ?: Prefs.RECORD_ROWS_CHOICES.indexOf(Prefs.DEFAULT_RECORD_ROWS),
            first = false,
            last = true,
            onPick = { index ->
                val rows = Prefs.RECORD_ROWS_CHOICES[index]
                Prefs.writeRecordRows(context, rows)
                recordRows = rows
            }
        )
    }
}
