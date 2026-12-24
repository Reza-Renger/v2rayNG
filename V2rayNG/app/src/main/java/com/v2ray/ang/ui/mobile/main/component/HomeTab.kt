package com.v2ray.ang.ui.mobile.main.component

import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.extension.toSpeedString
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.ui.mobile.compose.AppCard
import com.v2ray.ang.ui.mobile.compose.AppDivider
import com.v2ray.ang.ui.mobile.compose.CardTitle
import com.v2ray.ang.ui.mobile.compose.ConfirmDialog
import com.v2ray.ang.ui.mobile.compose.ControlShape
import com.v2ray.ang.ui.mobile.compose.FlagIcon
import com.v2ray.ang.ui.mobile.compose.PingText
import com.v2ray.ang.ui.mobile.compose.ProtocolTag
import com.v2ray.ang.ui.mobile.compose.colorPing
import com.v2ray.ang.ui.mobile.compose.colorPingRed
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.MainUiState
import com.v2ray.ang.ui.mobile.main.TrafficSample
import com.v2ray.ang.ui.mobile.main.TrafficUiState
import com.v2ray.ang.vm.MainViewModel
import kotlinx.coroutines.delay
import java.util.Locale

private const val QUICK_SERVER_COUNT = 5

private enum class PickerTarget { Server, FirstStage, SecondStage }

internal fun formatDuration(seconds: Long): String =
    String.format(Locale.getDefault(), "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)

/** Fastest answering servers first; notices and servers without a result are left out. */
internal fun quickServers(servers: List<ServerRowUiModel>, count: Int = QUICK_SERVER_COUNT): List<ServerRowUiModel> =
    servers.filter { it.testDelayMillis > 0L && !it.isNotice }
        .sortedBy { it.testDelayMillis }
        .take(count)

@Composable
internal fun HomeTab(
    viewModel: MainViewModel,
    uiState: MainUiState,
    onAction: (MainAction) -> Unit,
    onOpenTools: () -> Unit,
    onOpenServers: () -> Unit,
    modifier: Modifier = Modifier
) {
    val servers by viewModel.allServers.collectAsStateWithLifecycle()
    val traffic by viewModel.traffic.collectAsStateWithLifecycle()
    val selected = remember(servers, uiState.selectedGuid) { servers.firstOrNull { it.guid == uiState.selectedGuid } }
    val first = remember(servers, uiState.twoStage) { servers.firstOrNull { it.guid == uiState.twoStage.firstGuid } }
    var picker by rememberSaveable { mutableStateOf<PickerTarget?>(null) }
    var sameAddressPick by remember { mutableStateOf<MainAction?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val cardWidth = Modifier.widthIn(max = 560.dp)
        ConnectCard(uiState, traffic, hasServer = selected != null, onAction = onAction, modifier = cardWidth)
        if (servers.isEmpty()) {
            EmptyCard(onAction, cardWidth)
        } else {
            ServerCard(
                uiState = uiState,
                selected = selected,
                first = first,
                onPick = { picker = it },
                onDisableTwoStage = { onAction(MainAction.DisableTwoStage) },
                modifier = cardWidth
            )
        }
        TrafficCard(traffic, cardWidth)
        QuickServersCard(
            servers = remember(servers) { quickServers(servers) },
            selectedGuid = uiState.selectedGuid,
            onSelect = { onAction(MainAction.SelectServer(it)) },
            onOpenServers = onOpenServers,
            modifier = cardWidth
        )
        QuickActions(onAction, onOpenTools, cardWidth)
    }

    picker?.let { target ->
        val otherGuid = when (target) {
            PickerTarget.Server -> null
            PickerTarget.FirstStage -> uiState.selectedGuid
            PickerTarget.SecondStage -> if (uiState.twoStage.enabled) uiState.twoStage.firstGuid else uiState.selectedGuid
        }
        ServerPicker(
            title = stringResource(
                when (target) {
                    PickerTarget.Server -> R.string.gb_pick_server
                    PickerTarget.FirstStage -> R.string.gb_pick_first
                    PickerTarget.SecondStage -> R.string.gb_pick_second
                }
            ),
            servers = remember(servers, otherGuid, target) {
                servers.filter {
                    !it.isNotice && it.guid != otherGuid &&
                            (target == PickerTarget.Server || !it.profile.configType.isComplexType())
                }
            },
            currentGuid = when (target) {
                PickerTarget.Server -> uiState.selectedGuid
                PickerTarget.FirstStage -> uiState.twoStage.firstGuid
                PickerTarget.SecondStage ->
                    if (uiState.twoStage.enabled) uiState.selectedGuid else uiState.twoStage.lastSecondGuid
            },
            onPick = { row ->
                picker = null
                val action = when {
                    target == PickerTarget.FirstStage -> MainAction.SetFirstStage(row.guid)
                    target == PickerTarget.SecondStage && !uiState.twoStage.enabled -> MainAction.EnableTwoStage(row.guid)
                    else -> MainAction.SelectServer(row.guid)
                }
                val other = servers.firstOrNull { it.guid == otherGuid }
                if (other != null && other.profile.server == row.profile.server) {
                    sameAddressPick = action
                } else {
                    onAction(action)
                }
            },
            onDismiss = { picker = null }
        )
    }

    sameAddressPick?.let { action ->
        ConfirmDialog(
            message = stringResource(R.string.gb_chain_same_address),
            onConfirm = { onAction(action) },
            onDismiss = { sameAddressPick = null }
        )
    }
}

@Composable
private fun ConnectCard(
    uiState: MainUiState,
    traffic: TrafficUiState,
    hasServer: Boolean,
    onAction: (MainAction) -> Unit,
    modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    val result = uiState.lastConnection
    val (statusText, statusColor) = when {
        uiState.isStarting -> stringResource(R.string.gb_connecting) to colors.onSurfaceVariant
        !uiState.isRunning -> stringResource(R.string.gb_disconnected) to colors.onSurfaceVariant
        result == null -> stringResource(R.string.gb_checking) to colors.onSurfaceVariant
        result.delayMillis < 0L -> stringResource(R.string.gb_no_answer) to colorPingRed
        else -> stringResource(R.string.gb_connected) to colorPing
    }

    AppCard(modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                onClick = { onAction(MainAction.ToggleService) },
                enabled = (hasServer || uiState.isRunning) && !uiState.isStarting,
                modifier = Modifier.size(120.dp),
                shape = CircleShape,
                color = if (uiState.isRunning) colors.primary else colors.surfaceVariant,
                border = BorderStroke(1.dp, if (uiState.isRunning) colors.primary else colors.outlineVariant)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_gb_power),
                        contentDescription = stringResource(if (uiState.isRunning) R.string.gb_disconnect else R.string.gb_connect),
                        tint = if (uiState.isRunning) colors.onPrimary else colors.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }
            Text(
                text = statusText,
                modifier = Modifier.padding(top = 16.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = statusColor,
                textAlign = TextAlign.Center
            )
            SessionTimer(traffic.snapshot?.sessionStart)
            // Always present, so the card keeps its height when the address arrives.
            Row(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .heightIn(min = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val address = result?.ipAddress
                if (uiState.isRunning && address != null) {
                    FlagIcon(result.country)
                    Text(
                        text = address,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    PingText(result.delayMillis)
                } else {
                    Text(
                        text = stringResource(if (uiState.isRunning) R.string.gb_ip_pending else R.string.gb_tap_to_connect),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionTimer(sessionStart: Long?) {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(sessionStart) {
        while (sessionStart != null) {
            now = SystemClock.elapsedRealtime()
            delay(1000L)
        }
    }
    val seconds = if (sessionStart == null) 0L else ((now - sessionStart) / 1000L).coerceAtLeast(0L)
    Text(
        text = formatDuration(seconds),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun EmptyCard(onAction: (MainAction) -> Unit, modifier: Modifier) {
    AppCard(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CardTitle(stringResource(R.string.gb_no_servers_title))
            Text(
                text = stringResource(R.string.gb_no_servers_text),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = { onAction(MainAction.ImportClipboard) },
                shape = ControlShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.gb_paste_config))
            }
        }
    }
}

@Composable
private fun ServerCard(
    uiState: MainUiState,
    selected: ServerRowUiModel?,
    first: ServerRowUiModel?,
    onPick: (PickerTarget) -> Unit,
    onDisableTwoStage: () -> Unit,
    modifier: Modifier
) {
    val twoStage = uiState.twoStage
    AppCard(modifier) {
        if (twoStage.enabled) {
            StageRow(
                label = stringResource(R.string.gb_stage_first),
                row = first,
                fallbackName = twoStage.firstName,
                onClick = { onPick(PickerTarget.FirstStage) }
            )
            AppDivider(Modifier.padding(horizontal = 16.dp))
        }
        StageRow(
            label = stringResource(if (twoStage.enabled) R.string.gb_stage_second else R.string.gb_server),
            row = selected,
            fallbackName = "",
            onClick = { onPick(if (twoStage.enabled) PickerTarget.SecondStage else PickerTarget.Server) }
        )
        AppDivider(Modifier.padding(horizontal = 16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.gb_two_stage), style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = stringResource(if (twoStage.enabled) R.string.gb_two_stage_on else R.string.gb_two_stage_off),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = twoStage.enabled,
                enabled = twoStage.enabled || selected != null,
                onCheckedChange = { on -> if (on) onPick(PickerTarget.SecondStage) else onDisableTwoStage() }
            )
        }
    }
}

@Composable
private fun StageRow(label: String, row: ServerRowUiModel?, fallbackName: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlagIcon(row?.countryCode)
            Column(Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = row?.displayName ?: fallbackName.ifEmpty { stringResource(R.string.gb_not_chosen) },
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (row != null) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ProtocolTag(row.profile.configType.name)
                    if (row.testDelayMillis != 0L) PingText(row.testDelayMillis)
                }
            }
        }
    }
}

@Composable
private fun TrafficCard(traffic: TrafficUiState, modifier: Modifier) {
    val downColor = MaterialTheme.colorScheme.primary
    val upColor = MaterialTheme.colorScheme.onSurfaceVariant
    AppCard(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CardTitle(stringResource(R.string.gb_traffic))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TrafficColumn(
                    stringResource(R.string.gb_download), traffic.snapshot?.downSpeed ?: 0L,
                    traffic.snapshot?.downTotal ?: 0L, downColor, Modifier.weight(1f)
                )
                TrafficColumn(
                    stringResource(R.string.gb_upload), traffic.snapshot?.upSpeed ?: 0L,
                    traffic.snapshot?.upTotal ?: 0L, upColor, Modifier.weight(1f)
                )
            }
            TrafficChart(traffic.samples, downColor, upColor)
        }
    }
}

@Composable
private fun TrafficColumn(label: String, speed: Long, total: Long, color: Color, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
        Text(speed.toSpeedString(), style = MaterialTheme.typography.titleMedium, maxLines = 1)
        Text(
            text = stringResource(R.string.gb_total, total.toTrafficString()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TrafficChart(samples: List<TrafficSample>, downColor: Color, upColor: Color) {
    val base = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(72.dp)
    ) {
        val stroke = 1.5.dp.toPx()
        drawLine(base, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        if (samples.size < 2) return@Canvas
        // A floor keeps idle noise from filling the whole chart.
        val top = samples.maxOf { maxOf(it.up, it.down) }.coerceAtLeast(10_240L).toFloat()
        val step = size.width / (TrafficUiState.MAX_SAMPLES - 1)
        val startX = size.width - step * (samples.size - 1)
        fun line(value: (TrafficSample) -> Long) = Path().apply {
            samples.forEachIndexed { index, sample ->
                val x = startX + step * index
                val y = size.height - stroke - (size.height - 2 * stroke) * (value(sample) / top)
                if (index == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        val style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(line { it.up }, upColor, style = style)
        drawPath(line { it.down }, downColor, style = style)
    }
}

@Composable
private fun QuickServersCard(
    servers: List<ServerRowUiModel>,
    selectedGuid: String?,
    onSelect: (String) -> Unit,
    onOpenServers: () -> Unit,
    modifier: Modifier
) {
    if (servers.isEmpty()) return
    AppCard(modifier) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
            CardTitle(stringResource(R.string.gb_fastest), Modifier.padding(start = 8.dp, end = 8.dp, bottom = 4.dp))
            servers.forEach { row ->
                CompactServerRow(row = row, selected = row.guid == selectedGuid, onClick = { onSelect(row.guid) })
            }
            QuickButton(
                R.drawable.ic_gb_servers, stringResource(R.string.gb_all_servers), onOpenServers,
                Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 8.dp)
            )
        }
    }
}

@Composable
private fun QuickActions(onAction: (MainAction) -> Unit, onOpenTools: () -> Unit, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickButton(R.drawable.ic_scan_24dp, stringResource(R.string.gb_scan_qr), { onAction(MainAction.ImportQRcode) }, Modifier.weight(1f))
            QuickButton(R.drawable.ic_copy, stringResource(R.string.gb_paste_config), { onAction(MainAction.ImportClipboard) }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickButton(R.drawable.ic_stopwatch_24dp, stringResource(R.string.gb_test_all), { onAction(MainAction.TestRealAllServers) }, Modifier.weight(1f))
            QuickButton(R.drawable.ic_gb_bolt, stringResource(R.string.gb_tools), onOpenTools, Modifier.weight(1f))
        }
    }
}

@Composable
private fun QuickButton(@DrawableRes icon: Int, text: String, onClick: () -> Unit, modifier: Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ControlShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
