package io.github.pendiego.tidemark.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeText

class WearSettingsActivity : ComponentActivity() {
    private lateinit var store: WearSnapshotStore
    private lateinit var sync: WearPreferenceSync
    @StringRes private var syncStatus = R.string.wear_sync_synced

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = WearSnapshotStore(this)
        sync = WearPreferenceSync(this)
        if (!store.readAccounts().any { it.hasUsage }) WearSnapshotRequester(this).request()
        render()
    }

    private fun render() {
        setContent {
            WearSettingsScreen(
                preferences = store.preferences(),
                syncStatus = stringResource(syncStatus),
                onTileShowsSevenDayChange = { enabled ->
                    updatePreferences(tileShowsSevenDay = enabled)
                },
                onHighUsageAlertsChange = { enabled ->
                    updatePreferences(highUsageAlertsEnabled = enabled)
                },
            )
        }
    }

    private fun updatePreferences(
        tileShowsSevenDay: Boolean? = null,
        highUsageAlertsEnabled: Boolean? = null,
    ) {
        val current = store.preferences()
        val next = store.updatePreferences(
            tileShowsSevenDay = tileShowsSevenDay ?: current.tileShowsSevenDay,
            highUsageAlertsEnabled = highUsageAlertsEnabled ?: current.highUsageAlertsEnabled,
        )
        syncStatus = R.string.wear_sync_syncing
        render()
        sync.publish(
            next,
            onSuccess = {
                syncStatus = R.string.wear_sync_done
                runOnUiThread { render() }
            },
            onFailure = {
                syncStatus = R.string.wear_sync_failed
                runOnUiThread { render() }
            },
        )
    }
}

@Composable
private fun WearSettingsScreen(
    preferences: WearPreferences,
    syncStatus: String,
    onTileShowsSevenDayChange: (Boolean) -> Unit,
    onHighUsageAlertsChange: (Boolean) -> Unit,
) {
    TidemarkWearTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WearInk),
        ) {
            ScalingLazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                contentPadding = PaddingValues(top = 44.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                autoCentering = null,
            ) {
                item {
                    Text(
                        text = stringResource(R.string.wear_settings_title),
                        modifier = Modifier.padding(bottom = 2.dp),
                        color = WearSurface,
                        fontFamily = FontFamily.Serif,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                }
                item {
                    SettingRow(
                        name = stringResource(R.string.wear_setting_seven_day),
                        help = stringResource(R.string.wear_setting_seven_day_help),
                        checked = preferences.tileShowsSevenDay,
                        onCheckedChange = onTileShowsSevenDayChange,
                    )
                }
                item {
                    SettingRow(
                        name = stringResource(R.string.wear_setting_alerts),
                        help = stringResource(R.string.wear_setting_alerts_help),
                        checked = preferences.highUsageAlertsEnabled,
                        onCheckedChange = onHighUsageAlertsChange,
                    )
                }
                item {
                    Text(
                        text = syncStatus,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        color = WearSecondaryText,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            TimeText()
        }
    }
}

@Composable
private fun SettingRow(
    name: String,
    help: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WearTrack)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = WearSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(
                text = help,
                color = WearSecondaryText,
                fontSize = 10.sp,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        SwitchPill(checked = checked)
    }
}

@Composable
private fun SwitchPill(checked: Boolean) {
    Box(
        modifier = Modifier
            .size(width = 40.dp, height = 24.dp)
            .clip(CircleShape)
            .background(if (checked) WearAccent else WearInk)
            .border(1.dp, if (checked) WearAccent else WearMeta, CircleShape)
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(if (checked) WearInk else WearSecondaryText),
        )
    }
}
