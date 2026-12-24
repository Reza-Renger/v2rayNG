package com.v2ray.ang.ui.mobile

import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.extension.toSpeedString
import com.v2ray.ang.handler.CleanIpScanner
import com.v2ray.ang.ui.mobile.base.BaseComponentActivity
import com.v2ray.ang.ui.mobile.compose.AppCard
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.CardTitle
import com.v2ray.ang.ui.mobile.compose.ControlShape
import com.v2ray.ang.ui.mobile.compose.NavigationBarsSpacer
import com.v2ray.ang.ui.mobile.compose.PingText
import com.v2ray.ang.vm.ToolsViewModel

class ToolsActivity : BaseComponentActivity() {
    private val viewModel: ToolsViewModel by viewModels()

    @Composable
    override fun ScreenContent() {
        ToolsScreen(viewModel, onBackClick = { finish() })
    }
}

@Composable
private fun ToolsScreen(viewModel: ToolsViewModel, onBackClick: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            AppTopBar(title = stringResource(R.string.gb_tools), onBackClick = onBackClick, isLoading = isLoading)
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ToolCard(stringResource(R.string.gb_auto_title), stringResource(R.string.gb_auto_text)) {
                ToolButton(stringResource(R.string.gb_auto_create), enabled = !isLoading, onClick = viewModel::createAutomaticServer)
            }
            ToolCard(stringResource(R.string.gb_speed_title), stringResource(R.string.gb_speed_text)) {
                SpeedLine(stringResource(R.string.gb_download), state.downloadSpeed)
                SpeedLine(stringResource(R.string.gb_upload), state.uploadSpeed)
                if (state.speedFailed) {
                    Text(
                        text = stringResource(R.string.gb_speed_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                ToolButton(
                    stringResource(if (state.isMeasuring) R.string.gb_speed_running else R.string.gb_speed_start),
                    enabled = !state.isMeasuring,
                    onClick = viewModel::measureSpeed
                )
            }
            ToolCard(stringResource(R.string.gb_scan_title), stringResource(R.string.gb_scan_text)) {
                ToolButton(
                    stringResource(if (state.isScanning) R.string.gb_scan_stop else R.string.gb_scan_start),
                    enabled = true,
                    onClick = viewModel::toggleScan
                )
                if (state.scanned > 0) {
                    Text(
                        text = stringResource(R.string.gb_scan_progress, state.scanned, CleanIpScanner.CANDIDATES),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                state.cleanIps.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(item.address, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        PingText(item.millis)
                        TextButton(onClick = { viewModel.useAddress(item.address) }, enabled = !isLoading) {
                            Text(stringResource(R.string.gb_scan_use))
                        }
                    }
                }
            }
            NavigationBarsSpacer()
        }
    }
}

@Composable
private fun ToolCard(title: String, text: String, content: @Composable ColumnScope.() -> Unit) {
    AppCard(Modifier.widthIn(max = 560.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CardTitle(title)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
private fun ToolButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, shape = ControlShape, modifier = Modifier.fillMaxWidth()) {
        Text(text)
    }
}

@Composable
private fun SpeedLine(label: String, bytesPerSecond: Long?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(bytesPerSecond?.toSpeedString() ?: "\u2014", style = MaterialTheme.typography.titleSmall)
    }
}
