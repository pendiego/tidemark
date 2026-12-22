package io.github.pendiego.tidemark

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.pendiego.tidemark.data.AppLanguage

@Composable
internal fun SettingsScreen(
    language: String,
    onLanguageChange: (String) -> Unit,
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
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = Ink,
            )
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SectionTitle(stringResource(R.string.settings_alerts_section))
                PaperCard {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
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
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.settings_exact_alarm_note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedInk,
                        )
                        TextAction(
                            text = stringResource(R.string.settings_allow_exact_alarms),
                            onClick = onAllowExactAlarms,
                            trailingIcon = AppIcons.Arrow,
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SectionTitle(stringResource(R.string.settings_watch_section))
                PaperCard {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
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
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
            CenteredNote(stringResource(R.string.settings_unofficial_note))
        }
    }
}
