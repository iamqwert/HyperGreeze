package io.github.iamqwert.hypergreeze.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.UpdateChecker
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * The「关于」card. Self-contained — it carries the update state the settings
 * body used to hold, because on the M3 home it is the whole「关于」tab.
 *
 * In [aboutOnly] mode it shows the three project rows: source, licence and
 * open-source licences. The full settings page also shows the update check.
 */
@Composable
internal fun AboutProjectSection(
    actions: AboutActions,
    snackbarHostState: SnackbarHostState,
    aboutOnly: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var updateBadge by remember { mutableStateOf(UpdateChecker.isUpdateAvailable(context)) }
    // The offer, while it is on screen. Keeping it in the section rather than
    // the Activity is what makes the dialog a Compose dialog: it is screen
    // state, and the Activity only supplies the URL it would open.
    var updateOffer by remember { mutableStateOf<UpdateOutcome.Available?>(null) }

    val checkingText = stringResource(R.string.update_checking)
    val noneText = stringResource(R.string.update_none)
    val errorText = stringResource(R.string.update_error)
    // Read here, in composition, not inside show(): LocalUiStyle.current is a
    // @Composable read and show() is a plain function.
    val miuixNow = LocalUiStyle.current.isMiuixBased

    fun show(text: String) {
        if (miuixNow) {
            // This look's one-line acknowledgment is the system toast, not the
            // Material bar at the page's foot.
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            // One line at a time: the message replacing the current one should
            // not have to wait out its predecessor's four seconds first.
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(text)
        }
    }

    updateOffer?.let { offer ->
        UpdateOfferDialog(
            version = offer.version,
            notes = offer.releaseNotes,
            onDismissRequest = { updateOffer = null },
            // The badge is cleared where the URL is opened, so the stored flag
            // and what is on screen can only move together.
            onConfirm = {
                updateBadge = false
                actions.onUpdateOpen()
            }
        )
    }

    // Miuix draws the rows as two plain cards (title + right-end value);
    // Material keeps its single group card.
    if (LocalUiStyle.current.isMiuixBased) {
        Column {
            GlassCard(
                modifier = Modifier.padding(horizontal = MiuixMetrics.PageInset)
            ) {
                ArrowPreference(
                    title = stringResource(R.string.view_source_code),
                    onClick = actions.onViewSource,
                    endActions = { AboutRowValue("GitHub") }
                )
                ArrowPreference(
                    title = stringResource(R.string.help_guide),
                    onClick = actions.onHelp,
                    endActions = { AboutRowValue("GitHub") }
                )
            }
            GlassCard(
                modifier = Modifier
                    .padding(horizontal = MiuixMetrics.PageInset)
                    .padding(top = MiuixMetrics.PageGap)
            ) {
                ArrowPreference(
                    title = stringResource(R.string.about_license),
                    onClick = actions.onLicense,
                    endActions = { AboutRowValue("GPL-3.0") }
                )
                ArrowPreference(
                    title = stringResource(R.string.open_source_licenses),
                    onClick = actions.onLicenses
                )
            }
            Spacer(modifier = Modifier.height(MiuixMetrics.PageGap))
        }
        return
    }
    SettingsGroup {
        if (!aboutOnly) {
            NavCard(
                iconRes = R.drawable.ic_check_update,
                title = stringResource(R.string.check_for_updates),
                subtitle = stringResource(R.string.check_for_updates_sub),
                onClick = {
                    show(checkingText)
                    actions.onCheckUpdate { outcome ->
                        updateBadge = outcome is UpdateOutcome.Available
                        when (outcome) {
                            UpdateOutcome.None -> show(noneText)
                            UpdateOutcome.Error -> show(errorText)
                            is UpdateOutcome.Available -> updateOffer = outcome
                        }
                    }
                },
                first = true,
                last = false,
                trailing = {
                    if (updateBadge) {
                        val badgeDesc = stringResource(R.string.update_badge_desc)
                        Box(
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .size(8.dp)
                                // Colour alone says nothing to a screen reader;
                                // see the same badge on the home page.
                                .semantics { contentDescription = badgeDesc }
                                .background(MaterialTheme.colorScheme.error, CircleShape)
                        )
                    }
                }
            )
            NavCard(
                iconRes = R.drawable.ic_view_source,
                title = stringResource(R.string.view_source_code),
                subtitle = "",
                onClick = actions.onViewSource,
                first = false,
                last = false,
                trailing = { AboutRowValue("GitHub") }
            )
        } else {
            NavCard(
                iconRes = R.drawable.ic_view_source,
                title = stringResource(R.string.view_source_code),
                subtitle = "",
                onClick = actions.onViewSource,
                first = true,
                last = false,
                trailing = { AboutRowValue("GitHub") }
            )
        }
        NavCard(
            iconRes = R.drawable.ic_help,
            title = stringResource(R.string.help_guide),
            subtitle = "",
            onClick = actions.onHelp,
            first = false,
            last = false,
            trailing = { AboutRowValue("GitHub") }
        )
        NavCard(
            iconRes = R.drawable.ic_license,
            title = stringResource(R.string.about_license),
            subtitle = "",
            onClick = actions.onLicense,
            first = false,
            last = false,
            trailing = { AboutRowValue("GPL-3.0") }
        )
        NavCard(
            iconRes = R.drawable.ic_description,
            title = stringResource(R.string.open_source_licenses),
            subtitle = "",
            onClick = actions.onLicenses,
            first = false,
            last = true
        )
    }
}

/** Quiet right-end value for an about row (e.g. "GitHub", "GPL-3.0"). */
@Composable
private fun AboutRowValue(text: String) {
    if (LocalUiStyle.current.isMiuixBased) {
        MiuixText(
            text = text,
            fontSize = MiuixTheme.textStyles.body2.fontSize,
            color = MiuixTheme.colorScheme.onSurfaceVariantActions
        )
    } else {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
