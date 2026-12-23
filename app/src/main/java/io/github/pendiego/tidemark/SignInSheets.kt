package io.github.pendiego.tidemark

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.pendiego.tidemark.data.Provider
import io.github.pendiego.tidemark.design.AppSheet
import io.github.pendiego.tidemark.design.AppTextField
import io.github.pendiego.tidemark.design.CenteredNote
import io.github.pendiego.tidemark.design.ErrorText
import io.github.pendiego.tidemark.design.Ink
import io.github.pendiego.tidemark.design.MutedInk
import io.github.pendiego.tidemark.design.PrimaryButton
import io.github.pendiego.tidemark.design.SecondaryButton
import io.github.pendiego.tidemark.design.SheetTitle
import io.github.pendiego.tidemark.design.Space
import io.github.pendiego.tidemark.design.SurfaceWarm
import io.github.pendiego.tidemark.design.TextAction
import io.github.pendiego.tidemark.design.code

@Composable
private fun GuideStep(number: Int, text: String, content: @Composable ColumnScope.() -> Unit = {}) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.m)) {
        Box(
            modifier = Modifier.size(28.dp).background(SurfaceWarm, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "$number", style = MaterialTheme.typography.labelLarge, color = Ink)
        }
        Column(
            modifier = Modifier.weight(1f).padding(top = 2.dp),
            verticalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            Text(text = text, style = MaterialTheme.typography.bodyLarge, color = Ink)
            content()
        }
    }
}

@Composable
private fun CodeBox(text: String, style: TextStyle) {
    SelectionContainer {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(SurfaceWarm)
                .padding(Space.l),
        ) {
            Text(text = text, style = style.code(), color = Ink)
        }
    }
}

@Composable
private fun TokenField(
    label: String,
    token: String,
    onTokenChange: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    AppTextField(
        value = token,
        onValueChange = onTokenChange,
        label = label,
        visualTransformation = PasswordVisualTransformation(),
        trailingIcon = {
            TextAction(
                text = stringResource(R.string.login_paste),
                onClick = {
                    clipboard.getText()?.text?.takeIf { it.isNotEmpty() }?.let(onTokenChange)
                },
            )
        },
    )
}

@Composable
internal fun TokenSheet(
    provider: Provider,
    token: String,
    onTokenChange: (String) -> Unit,
    busy: Boolean,
    error: String,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    AppSheet(onDismiss = onDismiss) {
        SheetTitle(stringResource(R.string.accounts_connect, provider.title))
        if (provider == Provider.OpenCode) {
            GuideStep(1, stringResource(R.string.opencode_step_1)) {
                TextAction(
                    text = stringResource(R.string.opencode_open_console),
                    alignStart = true,
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(OPENCODE_CONSOLE_URL)))
                        }
                    },
                )
            }
            GuideStep(2, stringResource(R.string.opencode_step_2))
            GuideStep(3, stringResource(R.string.opencode_step_3)) {
                TokenField(stringResource(R.string.opencode_token_label), token, onTokenChange)
            }
        } else {
            GuideStep(1, stringResource(R.string.claude_step_1)) {
                CodeBox("claude setup-token", MaterialTheme.typography.bodyLarge)
            }
            GuideStep(2, stringResource(R.string.claude_step_2))
            GuideStep(3, stringResource(R.string.claude_step_3)) {
                TokenField(stringResource(R.string.claude_login_token_label), token, onTokenChange)
            }
        }
        PrimaryButton(
            text = stringResource(if (busy) R.string.status_connecting else R.string.login_connect),
            enabled = !busy && token.isNotBlank(),
            onClick = onSubmit,
        )
        if (error.isNotBlank()) ErrorText(error)
        CenteredNote(stringResource(R.string.login_private))
    }
}

private const val OPENCODE_CONSOLE_URL = "https://opencode.ai/console"

@Composable
internal fun DeviceSheet(
    provider: Provider,
    code: String?,
    status: String,
    failed: Boolean,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppSheet(onDismiss = onDismiss) {
        SheetTitle(stringResource(R.string.accounts_connect, provider.title))
        if (code != null) {
            GuideStep(1, stringResource(R.string.device_step_1)) {
                CodeBox(code, MaterialTheme.typography.headlineSmall)
            }
        } else if (!failed) {
            Text(
                text = stringResource(R.string.device_login_requesting),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedInk,
            )
        }
        GuideStep(2, stringResource(if (provider == Provider.Copilot) R.string.copilot_step_2 else R.string.codex_step_2))
        GuideStep(3, stringResource(R.string.device_step_3))
        if (failed) {
            PrimaryButton(text = stringResource(R.string.device_login_retry), onClick = onRetry)
        } else {
            PrimaryButton(
                text = stringResource(R.string.device_login_open),
                enabled = code != null,
                onClick = onOpen,
            )
        }
        if (status.isNotBlank()) {
            if (failed) ErrorText(status) else CenteredNote(status)
        }
        CenteredNote(
            stringResource(if (provider == Provider.Copilot) R.string.copilot_login_note else R.string.codex_login_help),
        )
        SecondaryButton(text = stringResource(R.string.device_login_cancel), onClick = onDismiss)
    }
}
