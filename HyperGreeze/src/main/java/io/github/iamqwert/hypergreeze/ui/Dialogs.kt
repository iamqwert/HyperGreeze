package io.github.iamqwert.hypergreeze.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.iamqwert.hypergreeze.AppLocale
import io.github.iamqwert.hypergreeze.R
import io.github.iamqwert.hypergreeze.ReleaseNoteLine
import io.github.iamqwert.hypergreeze.ReleaseNotes
import io.github.iamqwert.hypergreeze.theme.LocalAppSurfaces
import io.github.iamqwert.hypergreeze.theme.LocalIsExpressive
import io.github.iamqwert.hypergreeze.theme.LocalUiStyle
import kotlin.math.max
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Dialog in the current look: Material uses [androidx.compose.material3.AlertDialog],
 * Miuix uses [MiuixTextButton]-based dialogs with dismiss first and the primary
 * confirm last. [content] overrides [text] for rich bodies such as licence text
 * and release notes.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppDialog(
    onDismissRequest: () -> Unit,
    title: String,
    text: String? = null,
    confirmLabel: String? = null,
    onConfirm: () -> Unit = {},
    dismissLabel: String? = null,
    onDismiss: () -> Unit = {},
    // An optional third action for the Material branch's bottom row (the
    // licence sheet's 查看源代码): it renders inside the confirm slot,
    // leading the confirm, so the primary action keeps the row's trailing
    // end. The Miuix branch ignores it — Miuix dialogs
    // that need an extra action lay their own foot row (MiuixLicenseDialog).
    neutralButton: (@Composable () -> Unit)? = null,
    /**
     * False keeps the dialog open after [onConfirm] — the caller validates the
     * input and closes the dialog itself on success. Defaults to true, the
     * contract every other caller relies on (confirm dismisses). Sits before
     * [content] so the trailing content lambda keeps binding to it.
     */
    dismissOnConfirm: Boolean = true,
    content: (@Composable () -> Unit)? = null
) {
    if (LocalUiStyle.current.isMiuixBased) {
        GlassDialog(
            show = true,
            title = title,
            backdrop = LocalPageBackdrop.current,
            onDismissRequest = onDismissRequest,
        ) {
            Column {
                if (content != null) {
                    content()
                } else if (text != null) {
                    AppText(
                        text = text,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = pageProseStyle(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (dismissLabel != null) {
                        GlassDialogButton(
                            onClick = {
                                onDismiss()
                                onDismissRequest()
                            },
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Normal,
                        ) {
                            MiuixText(
                                text = dismissLabel,
                                style = MiuixTheme.textStyles.button,
                            )
                        }
                    }
                    if (confirmLabel != null) {
                        GlassDialogButton(
                            onClick = {
                                onConfirm()
                                if (dismissOnConfirm) onDismissRequest()
                            },
                            modifier = Modifier.weight(1f),
                            role = GlassDialogButtonRole.Primary,
                        ) {
                            MiuixText(
                                text = confirmLabel,
                                style = MiuixTheme.textStyles.button,
                            )
                        }
                    }
                }
            }
        }
        return
    }
    val expressive = LocalIsExpressive.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismissRequest,
        // Popup level, like every panel drawn over the page: M3's dialog default
        // is a tone *below* the page on this ramp, so the dialog would sit behind
        // the surface it is drawn over.
        containerColor = LocalAppSurfaces.current.popup,
        title = {
            Text(
                text = title,
                style = if (expressive) {
                    MaterialTheme.typography.headlineSmallEmphasized
                } else {
                    MaterialTheme.typography.headlineSmall
                }
            )
        },
        text = {
            if (content != null) {
                content()
            } else if (text != null) {
                Text(text)
            }
        },
        // Contract parity with the Miuix branch above: callers hand the action
        // itself and the dialog always ends with onDismissRequest — a bare
        // onConfirm/onDismiss leaves the dialog on screen (only the system
        // back gesture could close it).
        confirmButton = {
            // The neutral action lives in the confirm slot, leading it: the
            // M3 dialog keeps the primary action at the row's trailing end,
            // so a third action belongs to its left — parking the neutral in
            // the dismiss slot instead put it PAST the confirm at the far
            // edge, and the licence sheet's 查看源代码 outranked 关闭.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                neutralButton?.invoke()
                if (confirmLabel != null) {
                    TextButton(
                        onClick = {
                            onConfirm()
                            if (dismissOnConfirm) onDismissRequest()
                        },
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(confirmLabel) }
                }
            }
        },
        dismissButton = {
            if (dismissLabel != null) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onDismissRequest()
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(dismissLabel) }
            }
        }
    )
}

/**「发现新版本」dialog: version line plus localized, scrollable release notes. */
@Composable
fun UpdateOfferDialog(
    version: String,
    notes: String,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit
) {
    val context = LocalContext.current
    val chinese = AppLocale.current(context) == AppLocale.INDEX_CHINESE
    val section = remember(notes, chinese) { ReleaseNotes.forLanguage(notes, chinese) }
    val lines = remember(section) { ReleaseNotes.parseLines(section) }
    val isMiuix = LocalUiStyle.current.isMiuixBased
    val proseColor = if (isMiuix) {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val headingColor = if (isMiuix) {
        MiuixTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    AppDialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.update_found_title),
        confirmLabel = stringResource(R.string.update_open),
        onConfirm = onConfirm,
        dismissLabel = stringResource(android.R.string.cancel),
        content = {
            Column(modifier = Modifier.fillMaxWidth()) {
                AppText(
                    text = stringResource(R.string.update_found, version),
                    color = proseColor,
                    style = pageProseStyle(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (lines.isEmpty()) {
                    AppText(
                        text = stringResource(R.string.update_notes_unavailable),
                        color = proseColor,
                        style = pageProseStyle(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        lines.forEachIndexed { index, line ->
                            when (line) {
                                is ReleaseNoteLine.Section -> {
                                    AppText(
                                        text = line.text,
                                        color = headingColor,
                                        style = pageProseStyle().copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        modifier = Modifier.padding(
                                            top = if (index == 0) 0.dp else 12.dp,
                                            bottom = 4.dp
                                        )
                                    )
                                }

                                is ReleaseNoteLine.Bullet -> {
                                    Row(modifier = Modifier.padding(vertical = 3.dp)) {
                                        AppText(
                                            text = "•",
                                            color = proseColor,
                                            style = pageProseStyle(),
                                            modifier = Modifier.padding(end = 8.dp)
                                        )
                                        AppAnnotatedText(
                                            text = releaseNoteInline(line.text),
                                            color = proseColor,
                                            style = pageProseStyle(),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                is ReleaseNoteLine.Paragraph -> {
                                    AppAnnotatedText(
                                        text = releaseNoteInline(line.text),
                                        color = proseColor,
                                        style = pageProseStyle(),
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}

/** Text primitive for an already-styled [AnnotatedString], in either look. */
@Composable
private fun AppAnnotatedText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = TextStyle.Default
) {
    if (LocalUiStyle.current.isMiuixBased) {
        MiuixText(
            text = text,
            modifier = modifier,
            color = color,
            style = style
        )
    } else {
        Text(
            text = text,
            modifier = modifier,
            color = color,
            style = style
        )
    }
}

private fun releaseNoteInline(text: String): AnnotatedString = buildAnnotatedString {
    var bold = false
    val chunk = StringBuilder()
    fun flush() {
        if (chunk.isEmpty()) return
        if (bold) pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
        append(chunk.toString())
        if (bold) pop()
        chunk.setLength(0)
    }
    var i = 0
    while (i < text.length) {
        if (text.startsWith("**", i)) {
            flush()
            bold = !bold
            i += 2
            continue
        }
        if (text[i] == '`') {
            i++
            continue
        }
        chunk.append(text[i])
        i++
    }
    flush()
}
