package io.github.pendiego.tidemark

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
private fun GuideStep(number: Int, text: String, content: @Composable ColumnScope.() -> Unit = {}) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier.size(28.dp).background(SurfaceWarm, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "$number", style = MaterialTheme.typography.labelLarge, color = Ink)
        }
        Column(
            modifier = Modifier.weight(1f).padding(top = 2.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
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
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceWarm)
                .padding(16.dp),
        ) {
            Text(text = text, style = style.copy(fontFamily = FontFamily.Monospace), color = Ink)
        }
    }
}

@Composable
internal fun ClaudeSheet(
    token: String,
    onTokenChange: (String) -> Unit,
    busy: Boolean,
    error: String,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppSheet(onDismiss = onDismiss) {
        SheetTitle(stringResource(R.string.claude_login_title))
        GuideStep(1, stringResource(R.string.claude_step_1)) {
            CodeBox("claude setup-token", MaterialTheme.typography.bodyLarge)
        }
        GuideStep(2, stringResource(R.string.claude_step_2))
        GuideStep(3, stringResource(R.string.claude_step_3)) {
            OutlinedTextField(
                value = token,
                onValueChange = onTokenChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.claude_login_token_label)) },
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(12.dp),
                colors = appFieldColors(),
                trailingIcon = {
                    val clipboard = LocalClipboardManager.current
                    TextAction(
                        text = stringResource(R.string.claude_login_paste),
                        onClick = {
                            clipboard.getText()?.text?.takeIf { it.isNotEmpty() }?.let(onTokenChange)
                        },
                    )
                },
            )
        }
        PrimaryButton(
            text = stringResource(if (busy) R.string.status_connecting else R.string.claude_login_connect),
            enabled = !busy && token.isNotBlank(),
            onClick = onSubmit,
        )
        if (error.isNotBlank()) ErrorText(error)
        CenteredNote(stringResource(R.string.claude_login_private))
    }
}

@Composable
internal fun CodexSheet(
    code: String?,
    status: String,
    failed: Boolean,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppSheet(onDismiss = onDismiss) {
        SheetTitle(stringResource(R.string.codex_login_title))
        if (code != null) {
            GuideStep(1, stringResource(R.string.codex_step_1)) {
                CodeBox(code, MaterialTheme.typography.headlineSmall)
            }
        } else if (!failed) {
            Text(
                text = stringResource(R.string.codex_login_requesting),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedInk,
            )
        }
        GuideStep(2, stringResource(R.string.codex_step_2))
        GuideStep(3, stringResource(R.string.codex_step_3))
        if (failed) {
            PrimaryButton(text = stringResource(R.string.codex_login_retry), onClick = onRetry)
        } else {
            PrimaryButton(
                text = stringResource(R.string.codex_login_open),
                enabled = code != null,
                onClick = onOpen,
            )
        }
        if (status.isNotBlank()) {
            if (failed) ErrorText(status) else CenteredNote(status)
        }
        CenteredNote(stringResource(R.string.codex_login_help))
        SecondaryButton(text = stringResource(R.string.codex_login_cancel), onClick = onDismiss)
    }
}
