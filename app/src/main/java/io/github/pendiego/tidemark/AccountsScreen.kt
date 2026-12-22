package io.github.pendiego.tidemark

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.pendiego.tidemark.data.Account
import io.github.pendiego.tidemark.data.AccountUsage
import io.github.pendiego.tidemark.data.Provider

@Composable
internal fun AccountsScreen(
    accounts: List<AccountUsage>,
    onAdd: (Provider) -> Unit,
    onReconnect: (Account) -> Unit,
    onSetActive: (Account) -> Unit,
    onRename: (Account) -> Unit,
    onRemove: (Account) -> Unit,
) {
    var optionsId by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 8.dp, bottom = bottomBarSpace()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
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
                    val featured = usage.slotted && usage.active
                    val showFeatured = featured && accounts.any {
                        it.account.id != usage.account.id && !(it.slotted && it.active)
                    }
                    AccountCard(
                        usage = usage,
                        featured = showFeatured,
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
            if (!(usage.slotted && usage.active)) {
                SheetOption(stringResource(R.string.accounts_feature)) { choose(onSetActive) }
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
    featured: Boolean,
    onOptions: () -> Unit,
    onReconnect: () -> Unit,
) {
    val account = usage.account
    val connected = usage.signedIn
    val stateColor = if (connected) StatusInk else MutedInk
    PaperCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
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
            if (featured) {
                Text(
                    text = stringResource(R.string.accounts_featured),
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

@Composable
private fun SheetOption(text: String, icon: Int? = null, danger: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) BrandIcon(icon)
        Text(text = text, style = MaterialTheme.typography.titleMedium, color = if (danger) DangerInk else Ink)
    }
}

@Composable
internal fun PrivacyNote() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = AppIcons.Lock,
            contentDescription = null,
            tint = MutedInk,
            modifier = Modifier.padding(top = 2.dp).size(24.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
