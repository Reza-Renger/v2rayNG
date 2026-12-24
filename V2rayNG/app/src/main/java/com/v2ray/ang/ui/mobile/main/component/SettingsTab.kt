package com.v2ray.ang.ui.mobile.main.component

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.compose.AppCard
import com.v2ray.ang.ui.mobile.compose.AppDivider
import com.v2ray.ang.ui.mobile.compose.CardTitle
import com.v2ray.ang.ui.mobile.compose.ControlShape
import com.v2ray.ang.ui.mobile.compose.ThemeManager

private val themeModes = listOf(
    "0" to R.string.gb_theme_system,
    "1" to R.string.gb_theme_light,
    "2" to R.string.gb_theme_dark,
    "3" to R.string.gb_theme_amoled,
)

@Composable
internal fun SettingsTab(onNavigate: (MainDestination) -> Unit, modifier: Modifier = Modifier) {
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

/** Selection changes only colors, never the size. */
@Composable
internal fun ChoiceButton(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        shape = ControlShape,
        color = if (selected) colors.primaryContainer else colors.surface,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outlineVariant)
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
                Row(
                    modifier = Modifier
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(destination.iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(destination.labelRes), style = MaterialTheme.typography.bodyLarge)
                        if (hint != null) {
                            Text(
                                text = stringResource(hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
