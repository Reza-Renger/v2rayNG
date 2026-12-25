package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R
import com.v2ray.ang.handler.PsiphonManager
import com.v2ray.ang.ui.mobile.compose.AppCard
import com.v2ray.ang.ui.mobile.compose.AppDivider
import com.v2ray.ang.ui.mobile.compose.FlagIcon
import com.v2ray.ang.ui.mobile.compose.IconBadge
import com.v2ray.ang.ui.mobile.compose.SelectListDialog
import com.v2ray.ang.ui.mobile.compose.successColor
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.MainUiState
import java.text.Collator
import java.util.Locale

/**
 * Connects without a server of the user. The options stay folded away unless they matter: while Psiphon is
 * in use, or when there is no other way to connect.
 */
@Composable
internal fun PsiphonCard(
    uiState: MainUiState,
    selected: ServerRowUiModel?,
    onAction: (MainAction) -> Unit,
    onPickRegion: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val isActive = uiState.isPsiphonActive
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    val error = uiState.psiphonError
    val status = when {
        isActive && uiState.isRunning ->
            when {
                selected == null -> stringResource(R.string.gb_psiphon_connected)
                uiState.isPsiphonChained -> stringResource(R.string.gb_psiphon_connected_server, selected.displayName)
                uiState.isPsiphonCarried -> stringResource(R.string.gb_psiphon_connected_via, selected.displayName)
                else -> stringResource(R.string.gb_psiphon_connected)
            }

        isActive && uiState.isStarting -> stringResource(R.string.gb_psiphon_connecting)
        isActive -> stringResource(R.string.gb_blocked_title)
        error != null -> error
        else -> stringResource(R.string.gb_psiphon_text)
    }

    AppCard(modifier) {
        Surface(onClick = { isExpanded = !isExpanded }, color = Color.Transparent) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBadge(R.drawable.ic_gb_globe)
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.gb_psiphon),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            isActive && uiState.isRunning -> successColor()
                            isActive && !uiState.isStarting || !isActive && error != null -> colors.error
                            else -> colors.onSurfaceVariant
                        }
                    )
                }
                Switch(checked = isActive, onCheckedChange = { onAction(MainAction.SetPsiphon(it)) })
            }
        }
        AnimatedVisibility(visible = isExpanded || isActive || selected == null) {
            Column {
                AppDivider(Modifier.padding(horizontal = 16.dp))
                RegionRow(uiState.psiphon.region, onPickRegion)
                if (selected != null) {
                    if (uiState.psiphon.canUseServer && !uiState.psiphon.withServer) {
                        AppDivider(Modifier.padding(horizontal = 16.dp))
                        OptionRow(
                            title = stringResource(R.string.gb_psiphon_via),
                            text = stringResource(R.string.gb_psiphon_via_text),
                            isChecked = uiState.psiphon.viaServer,
                            onChange = { onAction(MainAction.SetPsiphonCarrier(it)) }
                        )
                    }
                    AppDivider(Modifier.padding(horizontal = 16.dp))
                    OptionRow(
                        title = stringResource(R.string.gb_psiphon_server),
                        text = stringResource(R.string.gb_psiphon_server_text),
                        isChecked = uiState.psiphon.withServer,
                        onChange = { onAction(MainAction.SetPsiphonServer(it)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun OptionRow(title: String, text: String, isChecked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = isChecked, onCheckedChange = onChange)
    }
}

@Composable
private fun RegionRow(region: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.gb_psiphon_region),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            if (region.isNotEmpty()) FlagIcon(region)
            Text(
                text = regionName(region),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                painter = painterResource(R.drawable.ic_gb_chevron),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun PsiphonRegionDialog(region: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val regions = remember(locale) {
        listOf("") + PsiphonManager.REGIONS.sortedWith(compareBy(Collator.getInstance(locale)) { countryName(it, locale) })
    }
    SelectListDialog(
        options = regions,
        optionText = { regionName(it) },
        onSelected = onPick,
        onDismiss = onDismiss,
        title = stringResource(R.string.gb_psiphon_region),
        selectedOption = region,
        showRadio = true
    )
}

@Composable
private fun regionName(region: String): String =
    if (region.isEmpty()) stringResource(R.string.gb_psiphon_auto)
    else countryName(region, LocalConfiguration.current.locales[0])

private fun countryName(code: String, locale: Locale): String =
    // Android has no country names in South Azerbaijani.
    Locale.Builder().setRegion(code).build().getDisplayCountry(if (locale.language == "azb") Locale.forLanguageTag("fa") else locale)
