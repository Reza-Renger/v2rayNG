package com.v2ray.ang.ui.mobile.main.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.ui.mobile.compose.AppCard
import com.v2ray.ang.ui.mobile.compose.AppDivider
import com.v2ray.ang.ui.mobile.compose.CardTitle
import com.v2ray.ang.ui.mobile.compose.ControlShape
import com.v2ray.ang.ui.mobile.compose.IconBadge
import com.v2ray.ang.ui.mobile.compose.ThemeManager
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.MainUiState

private val themeModes = listOf(
    "0" to R.string.gb_theme_system,
    "1" to R.string.gb_theme_light,
    "2" to R.string.gb_theme_dark,
    "3" to R.string.gb_theme_amoled,
)

@Composable
internal fun SettingsTab(
    uiState: MainUiState,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val themeMode by ThemeManager.themeMode.collectAsStateWithLifecycle()
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val cardWidth = Modifier.widthIn(max = 560.dp)
        KillSwitchCard(uiState.killSwitch, onAction, cardWidth)
        AppCard(cardWidth) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CardTitle(stringResource(R.string.gb_theme))
                themeModes.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (value, label) ->
                            ChoiceButton(
                                text = stringResource(label),
                                selected = themeMode == value,
                                onClick = { ThemeManager.setThemeMode(value) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
        DestinationCard(
            listOf(
                MainDestination.Settings to R.string.gb_settings_core_hint,
                MainDestination.Routing to R.string.gb_settings_routing_hint,
                MainDestination.PerAppProxy to R.string.gb_settings_apps_hint,
                MainDestination.UserAssets to R.string.gb_settings_assets_hint,
            ), onNavigate, cardWidth
        )
        DestinationCard(
            listOf(
                MainDestination.Tools to R.string.gb_settings_tools_hint,
                MainDestination.BackupRestore to R.string.gb_settings_backup_hint,
                MainDestination.Logcat to R.string.gb_settings_logs_hint,
                MainDestination.About to null,
            ), onNavigate, cardWidth
        )
    }
}

@Composable
private fun KillSwitchCard(enabled: Boolean, onAction: (MainAction) -> Unit, modifier: Modifier) {
    // Read again each time the tab opens; the mode is changed on another screen.
    val available = remember { SettingsManager.isVpnMode() && !SettingsManager.isRootMode() }
    AppCard(modifier) {
        SettingRow(
            icon = R.drawable.ic_gb_shield,
            title = stringResource(R.string.gb_kill_switch),
            text = stringResource(if (available) R.string.gb_kill_switch_text else R.string.gb_kill_switch_vpn_only)
        ) {
            Switch(
                checked = enabled && available,
                enabled = available,
                onCheckedChange = { onAction(MainAction.SetKillSwitch(it)) }
            )
        }
        AppDivider(Modifier.padding(horizontal = 16.dp))
        Surface(onClick = { onAction(MainAction.OpenVpnSettings) }, color = Color.Transparent) {
            SettingRow(
                icon = R.drawable.ic_lock_24dp,
                title = stringResource(R.string.gb_kill_switch_system),
                text = stringResource(R.string.gb_kill_switch_system_text)
            ) { Chevron() }
        }
    }
}

@Composable
private fun Chevron() {
    Icon(
        painter = painterResource(R.drawable.ic_gb_chevron),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp)
    )
}

@Composable
private fun SettingRow(@DrawableRes icon: Int, title: String, text: String?, trailing: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (text != null) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing()
    }
}

/** Selection changes only colors, never the size. */
@Composable
internal fun ChoiceButton(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        shape = ControlShape,
        color = if (selected) colors.primaryContainer else colors.surfaceVariant,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        border = BorderStroke(1.5.dp, if (selected) colors.primary else Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 44.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

@Composable
private fun DestinationCard(
    items: List<Pair<MainDestination, Int?>>,
    onNavigate: (MainDestination) -> Unit,
    modifier: Modifier
) {
    AppCard(modifier) {
        items.forEachIndexed { index, (destination, hint) ->
            if (index > 0) AppDivider(Modifier.padding(horizontal = 16.dp))
            Surface(onClick = { onNavigate(destination) }, color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
                SettingRow(
                    icon = destination.iconRes,
                    title = stringResource(
                        when (destination) {
                            // The tab itself is already called Settings.
                            MainDestination.Settings -> R.string.gb_settings_advanced
                            MainDestination.Logcat -> R.string.gb_settings_logs
                            else -> destination.labelRes
                        }
                    ),
                    text = hint?.let { stringResource(it) }
                ) { Chevron() }
            }
        }
    }
}
