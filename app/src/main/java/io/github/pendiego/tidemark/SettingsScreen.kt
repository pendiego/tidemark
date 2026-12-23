package io.github.pendiego.tidemark

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.pendiego.tidemark.data.AppLanguage
import io.github.pendiego.tidemark.design.AppIcons
import io.github.pendiego.tidemark.design.CenteredNote
import io.github.pendiego.tidemark.design.HorizontalRule
import io.github.pendiego.tidemark.design.Ink
import io.github.pendiego.tidemark.design.MutedInk
import io.github.pendiego.tidemark.design.PaperCard
import io.github.pendiego.tidemark.design.PrimaryButton
import io.github.pendiego.tidemark.design.ScreenColumn
import io.github.pendiego.tidemark.design.SectionTitle
import io.github.pendiego.tidemark.design.SegmentedSwitch
import io.github.pendiego.tidemark.design.SettingRow
import io.github.pendiego.tidemark.design.Space
import io.github.pendiego.tidemark.design.TextAction

@Composable
internal fun SettingsScreen(
    language: String,
    onLanguageChange: (String) -> Unit,
    currentVersion: String,
    updateVersion: String?,
    updateBusy: Boolean,
    updateStatus: String,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    twoAccounts: Boolean,
    tileShowsSevenDay: Boolean,
    highUsageAlertsEnabled: Boolean,
    paceAlertsEnabled: Boolean,
    renewalAlertsEnabled: Boolean,
    onTileShowsSevenDayChange: (Boolean) -> Unit,
    onHighUsageAlertsChange: (Boolean) -> Unit,
    onPaceAlertsChange: (Boolean) -> Unit,
    onRenewalAlertsChange: (Boolean) -> Unit,
    renewalOnTime: Boolean,
    onAllowExactAlarms: () -> Unit,
) {
    ScreenColumn(rememberScrollState(), gap = Space.xxl) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            color = Ink,
        )
        if (updateVersion != null) {
            PaperCard {
                Column(
                    modifier = Modifier.padding(Space.l),
                    verticalArrangement = Arrangement.spacedBy(Space.m),
                ) {
                    Text(
                        text = stringResource(R.string.update_available, updateVersion),
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                    )
                    Text(
                        text = stringResource(R.string.update_helper),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedInk,
                    )
                    PrimaryButton(
                        text = stringResource(R.string.update_install),
                        onClick = onInstallUpdate,
                        enabled = !updateBusy,
                    )
                    if (updateStatus.isNotBlank()) {
                        Text(
                            text = updateStatus,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedInk,
                        )
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Space.l)) {
            SectionTitle(stringResource(R.string.settings_alerts_section))
            PaperCard {
                Column(modifier = Modifier.padding(horizontal = Space.l)) {
                    SettingRow(
                        title = stringResource(R.string.settings_high_alerts_title),
                        helper = stringResource(R.string.settings_high_alerts_helper),
                        checked = highUsageAlertsEnabled,
                        onCheckedChange = onHighUsageAlertsChange,
                    )
                    HorizontalRule()
                    SettingRow(
                        title = stringResource(R.string.settings_pace_title),
                        helper = stringResource(R.string.settings_pace_helper),
                        checked = paceAlertsEnabled,
                        onCheckedChange = onPaceAlertsChange,
                    )
                    HorizontalRule()
                    SettingRow(
                        title = stringResource(R.string.settings_renewal_title),
                        helper = stringResource(R.string.settings_renewal_helper),
                        checked = renewalAlertsEnabled,
                        onCheckedChange = onRenewalAlertsChange,
                    )
                }
            }
            if (renewalAlertsEnabled && !renewalOnTime) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text(
                        text = stringResource(R.string.settings_exact_alarm_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedInk,
                    )
                    TextAction(
                        text = stringResource(R.string.settings_allow_exact_alarms),
                        onClick = onAllowExactAlarms,
                        alignStart = true,
                        trailingIcon = AppIcons.Arrow,
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Space.l)) {
            SectionTitle(stringResource(R.string.settings_watch_section))
            PaperCard {
                Column(modifier = Modifier.padding(horizontal = Space.l)) {
                    SettingRow(
                        title = stringResource(R.string.settings_tile_title),
                        helper = stringResource(
                            if (twoAccounts) R.string.settings_tile_helper_two else R.string.settings_tile_helper_one,
                        ),
                        checked = tileShowsSevenDay,
                        onCheckedChange = onTileShowsSevenDayChange,
                    )
                }
            }
        }
        if (AppLanguage.isSelectable()) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.l)) {
                SectionTitle(stringResource(R.string.settings_language_section))
                SegmentedSwitch(
                    options = listOf(
                        AppLanguage.SYSTEM to stringResource(R.string.language_system),
                        AppLanguage.PORTUGUESE to "Português",
                        AppLanguage.ENGLISH to "English",
                    ),
                    selected = language,
                    onSelect = onLanguageChange,
                )
                Text(
                    text = stringResource(R.string.settings_language_helper),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedInk,
                )
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            Text(
                text = stringResource(R.string.update_version, currentVersion),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedInk,
            )
            if (updateVersion == null) {
                TextAction(
                    text = stringResource(R.string.update_check),
                    onClick = { if (!updateBusy) onCheckUpdate() },
                )
                if (updateStatus.isNotBlank()) {
                    Text(
                        text = updateStatus,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedInk,
                    )
                }
            }
        }
        CenteredNote(stringResource(R.string.settings_unofficial_note))
    }
}
