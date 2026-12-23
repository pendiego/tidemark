package io.github.pendiego.tidemark

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import io.github.pendiego.tidemark.data.Account
import io.github.pendiego.tidemark.data.AccountUsage
import io.github.pendiego.tidemark.data.Provider
import io.github.pendiego.tidemark.design.AppIcons
import io.github.pendiego.tidemark.design.AppSheet
import io.github.pendiego.tidemark.design.BrandIcon
import io.github.pendiego.tidemark.design.IconButtonInset
import io.github.pendiego.tidemark.design.Ink
import io.github.pendiego.tidemark.design.MutedInk
import io.github.pendiego.tidemark.design.PaperCard
import io.github.pendiego.tidemark.design.ScreenColumn
import io.github.pendiego.tidemark.design.SecondaryButton
import io.github.pendiego.tidemark.design.SheetOption
import io.github.pendiego.tidemark.design.SheetTitle
import io.github.pendiego.tidemark.design.Space
import io.github.pendiego.tidemark.design.StatusInk
import io.github.pendiego.tidemark.design.ViewHeading
import io.github.pendiego.tidemark.design.icon

@Composable
internal fun AccountsScreen(
    accounts: List<AccountUsage>,
    onAdd: (Provider) -> Unit,
    onReconnect: (Account) -> Unit,
    onFeature: (Account) -> Unit,
    onHide: (Account) -> Unit,
    onSetActive: (Account) -> Unit,
    onRename: (Account) -> Unit,
    onRemove: (Account) -> Unit,
) {
    var optionsId by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }

    ScreenColumn(rememberScrollState(), gap = Space.l) {
        if (accounts.isEmpty()) {
            FirstUse(onAdd)
        } else {
            Text(
                text = stringResource(R.string.accounts_title),
                style = MaterialTheme.typography.headlineMedium,
                color = Ink,
            )
            Provider.entries.forEach { provider ->
                val own = accounts.filter { it.account.provider == provider }
                own.forEach { usage ->
                    val placement = listOfNotNull(
                        stringResource(R.string.accounts_featured)
                            .takeIf { usage.slotted && accounts.any { !it.slotted } },
                        stringResource(R.string.accounts_active).takeIf { usage.active && own.size > 1 },
                    ).joinToString(" · ")
                    AccountCard(
                        usage = usage,
                        placement = placement,
                        onOptions = { optionsId = usage.account.id },
                        onReconnect = { onReconnect(usage.account) },
                    )
                }
            }
            SecondaryButton(text = stringResource(R.string.accounts_add_any), onClick = { adding = true })
        }
        PrivacyNote()
    }

    accounts.firstOrNull { it.account.id == optionsId }?.let { usage ->
        val account = usage.account
        fun choose(action: (Account) -> Unit) {
            optionsId = null
            action(account)
        }
        AppSheet(onDismiss = { optionsId = null }) {
            SheetTitle(account.name)
            if (!usage.slotted) {
                SheetOption(stringResource(R.string.accounts_feature)) { choose(onFeature) }
            } else {
                if (!usage.active) {
                    SheetOption(stringResource(R.string.accounts_set_active)) { choose(onSetActive) }
                }
                if (accounts.any { it.account.id != account.id && it.slotted }) {
                    SheetOption(stringResource(R.string.accounts_hide)) { choose(onHide) }
                }
            }
            SheetOption(stringResource(R.string.accounts_rename)) { choose(onRename) }
            SheetOption(stringResource(R.string.accounts_disconnect), danger = true) { choose(onRemove) }
        }
    }

    if (adding) {
        AppSheet(onDismiss = { adding = false }) {
            SheetTitle(stringResource(R.string.accounts_add_any))
            Provider.entries.forEach { provider ->
                SheetOption(provider.title, icon = provider.icon) {
                    adding = false
                    onAdd(provider)
                }
            }
        }
    }
}

@Composable
private fun AccountCard(
    usage: AccountUsage,
    placement: String,
    onOptions: () -> Unit,
    onReconnect: () -> Unit,
) {
    val account = usage.account
    val connected = usage.signedIn
    val stateColor = if (connected) StatusInk else MutedInk
    PaperCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Space.l, top = Space.l - IconButtonInset, end = Space.l - IconButtonInset, bottom = Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.m),
            ) {
                BrandIcon(account.provider.icon)
                Text(
                    text = account.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink,
                )
                IconButton(onClick = onOptions, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = AppIcons.More,
                        contentDescription = stringResource(R.string.accounts_options, account.name),
                        tint = Ink,
                    )
                }
            }
            Column(
                modifier = Modifier.padding(end = IconButtonInset),
                verticalArrangement = Arrangement.spacedBy(Space.s),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    Icon(
                        imageVector = if (connected) AppIcons.Check else AppIcons.Link,
                        contentDescription = null,
                        tint = stateColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(if (connected) R.string.accounts_connected else R.string.accounts_disconnected),
                        style = MaterialTheme.typography.labelLarge,
                        color = stateColor,
                    )
                }
                Text(
                    text = when (account.provider) {
                        Provider.Claude -> stringResource(
                            if (connected) R.string.accounts_claude_token_saved else R.string.accounts_claude_no_token,
                        )
                        Provider.Codex -> if (connected) {
                            stringResource(R.string.accounts_codex_plan, usage.planType).trim()
                        } else {
                            stringResource(R.string.accounts_codex_disconnected)
                        }
                        Provider.OpenCode -> stringResource(
                            if (connected) R.string.accounts_opencode_key_saved else R.string.accounts_opencode_no_key,
                        )
                        Provider.Copilot -> if (connected) {
                            stringResource(R.string.accounts_copilot_plan, usage.planType).trim()
                        } else {
                            stringResource(R.string.accounts_copilot_disconnected)
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedInk,
                )
                if (placement.isNotEmpty()) {
                    Text(
                        text = placement,
                        style = MaterialTheme.typography.labelLarge,
                        color = Ink,
                    )
                }
                if (!connected) {
                    SecondaryButton(text = stringResource(R.string.accounts_reconnect), onClick = onReconnect)
                }
            }
        }
    }
}

@Composable
internal fun PrivacyNote() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Icon(
            imageVector = AppIcons.Lock,
            contentDescription = null,
            tint = MutedInk,
            modifier = Modifier.padding(top = 2.dp).size(24.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(
                text = stringResource(R.string.accounts_privacy_title),
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
            )
            Text(
                text = stringResource(R.string.accounts_privacy_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedInk,
            )
        }
    }
}

@Composable
internal fun FirstUse(onConnect: (Provider) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.l)) {
        ViewHeading(stringResource(R.string.status_signed_out), stringResource(R.string.usage_connect_body))
        Provider.entries.forEach { provider ->
            ConnectCard(provider, onClick = { onConnect(provider) })
        }
    }
}

internal val Provider.connectBody: Int
    @StringRes get() = when (this) {
        Provider.Claude -> R.string.connect_claude_body
        Provider.Codex -> R.string.connect_codex_body
        Provider.OpenCode -> R.string.connect_opencode_body
        Provider.Copilot -> R.string.connect_copilot_body
    }

internal val Provider.disconnectBody: Int
    @StringRes get() = when (this) {
        Provider.Claude -> R.string.accounts_disconnect_claude_body
        Provider.Codex -> R.string.accounts_disconnect_codex_body
        Provider.OpenCode -> R.string.accounts_disconnect_opencode_body
        Provider.Copilot -> R.string.accounts_disconnect_copilot_body
    }
