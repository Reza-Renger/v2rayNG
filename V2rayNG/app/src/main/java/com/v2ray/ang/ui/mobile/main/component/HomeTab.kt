package com.v2ray.ang.ui.mobile.main.component

import android.os.SystemClock
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import com.v2ray.ang.dto.ConnectionTestResult
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.extension.toSpeedString
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.ui.mobile.compose.AppCard
import com.v2ray.ang.ui.mobile.compose.AppDivider
import com.v2ray.ang.ui.mobile.compose.CardTitle
import com.v2ray.ang.ui.mobile.compose.ConfirmDialog
import com.v2ray.ang.ui.mobile.compose.ControlShape
import com.v2ray.ang.ui.mobile.compose.FlagBadge
import com.v2ray.ang.ui.mobile.compose.FlagIcon
import com.v2ray.ang.ui.mobile.compose.IconBadge
import com.v2ray.ang.ui.mobile.compose.PingText
import com.v2ray.ang.ui.mobile.compose.successColor
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.MainUiState
import com.v2ray.ang.ui.mobile.main.TrafficSample
import com.v2ray.ang.ui.mobile.main.TrafficUiState
import com.v2ray.ang.vm.MainViewModel
import java.util.Locale
import kotlinx.coroutines.delay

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
    var isPickingRegion by rememberSaveable { mutableStateOf(false) }
    val isTwoStage = uiState.twoStage.enabled && !uiState.isPsiphonChained && !uiState.isPsiphonCarried
    var sameAddressPick by remember { mutableStateOf<MainAction?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val cardWidth = Modifier.widthIn(max = 560.dp)
        PsiphonCard(
            uiState = uiState,
            selected = selected,
            onAction = onAction,
            onPickRegion = { isPickingRegion = true },
            modifier = cardWidth
        )
        ConnectHero(
            uiState = uiState,
            traffic = traffic,
            hasServer = selected != null,
            onAction = onAction,
            onPickServer = { picker = if (isTwoStage) PickerTarget.SecondStage else PickerTarget.Server },
            modifier = cardWidth
        )
        if (servers.isEmpty()) {
            EmptyCard(onAction, cardWidth)
        } else {
            ServerCard(
                uiState = uiState,
                selected = selected,
                first = first,
                onPick = { picker = it },
                onPickRegion = { isPickingRegion = true },
                onDisableTwoStage = { onAction(MainAction.DisableTwoStage) },
                modifier = cardWidth
            )
        }
        if (uiState.isRunning) TrafficCard(traffic, cardWidth)
        QuickActions(onAction, onOpenTools, cardWidth)
        QuickServersCard(
            servers = remember(servers) { quickServers(servers) },
            selectedGuid = uiState.selectedGuid,
            onSelect = { onAction(MainAction.SelectServer(it)) },
            onOpenServers = onOpenServers,
            modifier = cardWidth
        )
    }

    if (isPickingRegion) {
        PsiphonRegionDialog(
            region = uiState.psiphon.region,
            onPick = {
                isPickingRegion = false
                if (it != uiState.psiphon.region) onAction(MainAction.SetPsiphonRegion(it))
            },
            onDismiss = { isPickingRegion = false }
        )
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
private fun ConnectHero(
    uiState: MainUiState,
    traffic: TrafficUiState,
    hasServer: Boolean,
    onAction: (MainAction) -> Unit,
    onPickServer: () -> Unit,
    modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    val result = uiState.lastConnection
    val isAnswering = uiState.isRunning && result != null && result.delayMillis >= 0L
    val isFailing = uiState.isRunning && result != null && result.delayMillis < 0L
    val statusText = stringResource(
        when {
            uiState.isStarting -> R.string.gb_connecting
            uiState.isBlocked -> R.string.gb_blocked_title
            !uiState.isRunning -> R.string.gb_disconnected
            result == null -> R.string.gb_checking
            isFailing -> R.string.gb_no_answer
            else -> R.string.gb_connected
        }
    )
    val accent by animateColorAsState(
        targetValue = when {
            uiState.isBlocked && !uiState.isStarting || isFailing -> colors.error
            isAnswering -> successColor()
            else -> colors.primary
        },
        label = "accent"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val center = Offset(size.width / 2, BUTTON_CENTER.toPx())
                val radius = GLOW_RADIUS.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.20f), accent.copy(alpha = 0f)),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }
            .padding(top = 20.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PowerButton(
            isOn = uiState.isRunning,
            isStarting = uiState.isStarting,
            accent = accent,
            canStop = uiState.isRunning || uiState.isPsiphonConnecting,
            enabled = uiState.isPsiphonConnecting || (hasServer || uiState.isRunning) && !uiState.isStarting,
            onClick = { onAction(MainAction.ToggleService) }
        )
        Text(
            text = statusText,
            modifier = Modifier.padding(top = 16.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (isAnswering || isFailing || uiState.isBlocked) accent else colors.onSurface,
            textAlign = TextAlign.Center
        )
        when {
            uiState.isBlocked && !uiState.isStarting -> {
                HeroHint(stringResource(R.string.gb_blocked_text))
                FilledTonalButton(
                    onClick = { onAction(MainAction.StopBlocking) },
                    shape = ControlShape,
                    modifier = Modifier.padding(top = 12.dp)
                ) {
                    Text(stringResource(R.string.gb_blocked_allow))
                }
            }

            uiState.isRunning -> {
                SessionTimer(traffic.snapshot?.sessionStart)
                if (isFailing) {
                    TextButton(onClick = onPickServer) { Text(stringResource(R.string.gb_try_another)) }
                } else {
                    AddressRow(result)
                }
            }

            uiState.isPsiphonConnecting -> HeroHint(stringResource(R.string.gb_psiphon_connecting))
            hasServer -> HeroHint(stringResource(R.string.gb_tap_to_connect))
        }
    }
}

private val BUTTON_SIZE = 176.dp
private val BUTTON_CENTER = 20.dp + BUTTON_SIZE / 2
private val GLOW_RADIUS = 190.dp

@Composable
private fun HeroHint(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 8.dp, start = 8.dp, end = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

/** Country, address and delay of the exit. The row keeps its height while they are still unknown. */
@Composable
private fun AddressRow(result: ConnectionTestResult?) {
    Row(
        modifier = Modifier
            .padding(top = 4.dp)
            .heightIn(min = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val address = result?.ipAddress
        if (address != null) {
            FlagIcon(result?.country)
            Text(
                text = address,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            PingText(result?.delayMillis ?: 0L)
        } else {
            Text(
                text = stringResource(R.string.gb_ip_pending),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** States change only colors and the moving arc, never the size. */
@Composable
private fun PowerButton(
    isOn: Boolean,
    isStarting: Boolean,
    accent: Color,
    canStop: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(BUTTON_SIZE), contentAlignment = Alignment.Center) {
        val angle = if (isStarting) rememberRingAngle() else 0f
        Canvas(Modifier.fillMaxSize()) {
            val width = 6.dp.toPx()
            val inset = width / 2
            drawCircle(accent.copy(alpha = 0.25f), radius = size.minDimension / 2 - inset, style = Stroke(width))
            if (isStarting) {
                drawArc(
                    color = accent,
                    startAngle = angle - 90f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - width, size.height - width),
                    style = Stroke(width, cap = StrokeCap.Round)
                )
            }
        }
        Surface(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(136.dp),
            shape = CircleShape,
            color = if (isOn) accent else colors.surface
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_gb_power),
                    contentDescription = stringResource(if (canStop) R.string.gb_disconnect else R.string.gb_connect),
                    tint = when {
                        isOn -> colors.background
                        enabled || isStarting -> accent
                        else -> colors.outline
                    },
                    modifier = Modifier.size(56.dp)
                )
            }
        }
    }
}

@Composable
private fun rememberRingAngle(): Float {
    val angle by rememberInfiniteTransition(label = "ring").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1100, easing = LinearEasing)),
        label = "angle"
    )
    return angle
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
        modifier = Modifier.padding(top = 2.dp),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1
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
    onPickRegion: () -> Unit,
    onDisableTwoStage: () -> Unit,
    modifier: Modifier
) {
    val twoStage = uiState.twoStage
    val isPsiphonChained = uiState.isPsiphonChained
    val isPsiphonCarried = uiState.isPsiphonCarried
    val isTwoStage = twoStage.enabled && !isPsiphonChained && !isPsiphonCarried
    AppCard(modifier) {
        if (isPsiphonChained) {
            StageRow(
                label = stringResource(R.string.gb_stage_first),
                row = null,
                fallbackName = stringResource(R.string.gb_psiphon),
                countryCode = uiState.psiphon.region,
                onClick = onPickRegion
            )
            AppDivider(Modifier.padding(horizontal = 16.dp))
        }
        if (isTwoStage) {
            StageRow(
                label = stringResource(R.string.gb_stage_first),
                row = first,
                fallbackName = twoStage.firstName,
                onClick = { onPick(PickerTarget.FirstStage) }
            )
            AppDivider(Modifier.padding(horizontal = 16.dp))
        }
        StageRow(
            label = stringResource(
                when {
                    isPsiphonCarried -> R.string.gb_stage_first
                    isTwoStage || isPsiphonChained -> R.string.gb_stage_second
                    else -> R.string.gb_server
                }
            ),
            row = selected,
            fallbackName = "",
            onClick = { onPick(if (isTwoStage) PickerTarget.SecondStage else PickerTarget.Server) }
        )
        if (isPsiphonCarried) {
            AppDivider(Modifier.padding(horizontal = 16.dp))
            StageRow(
                label = stringResource(R.string.gb_stage_second),
                row = null,
                fallbackName = stringResource(R.string.gb_psiphon),
                countryCode = uiState.psiphon.region,
                onClick = onPickRegion
            )
        }
        // Psiphon is one of the two stages already.
        if (isPsiphonChained || isPsiphonCarried) return@AppCard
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
private fun StageRow(
    label: String,
    row: ServerRowUiModel?,
    fallbackName: String,
    countryCode: String? = row?.countryCode,
    onClick: () -> Unit
) {
    Surface(onClick = onClick, color = Color.Transparent, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlagBadge(countryCode)
            Column(Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = row?.displayName ?: fallbackName.ifEmpty { stringResource(R.string.gb_not_chosen) },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (row != null) PingText(row.testDelayMillis)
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
private fun TrafficCard(traffic: TrafficUiState, modifier: Modifier) {
    val downColor = MaterialTheme.colorScheme.primary
    val upColor = successColor()
    AppCard(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TrafficColumn(
                    R.drawable.ic_gb_down, stringResource(R.string.gb_download), traffic.snapshot?.downSpeed ?: 0L,
                    traffic.snapshot?.downTotal ?: 0L, downColor, Modifier.weight(1f)
                )
                TrafficColumn(
                    R.drawable.ic_gb_up, stringResource(R.string.gb_upload), traffic.snapshot?.upSpeed ?: 0L,
                    traffic.snapshot?.upTotal ?: 0L, upColor, Modifier.weight(1f)
                )
            }
            TrafficChart(traffic.samples, downColor, upColor)
        }
    }
}

@Composable
private fun TrafficColumn(@DrawableRes icon: Int, label: String, speed: Long, total: Long, color: Color, modifier: Modifier) {
    Column(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Text(
            text = speed.toSpeedString(),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
        val stroke = 2.dp.toPx()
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
        val area = line { it.down }.apply {
            lineTo(size.width, size.height)
            lineTo(startX, size.height)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(downColor.copy(alpha = 0.22f), downColor.copy(alpha = 0f))))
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
            TextButton(onClick = onOpenServers, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(stringResource(R.string.gb_all_servers))
            }
        }
    }
}

@Composable
private fun QuickActions(onAction: (MainAction) -> Unit, onOpenTools: () -> Unit, modifier: Modifier) {
    AppCard(modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val cell = Modifier.weight(1f)
            QuickAction(R.drawable.ic_stopwatch_24dp, stringResource(R.string.gb_test_all), { onAction(MainAction.TestRealAllServers) }, cell)
            QuickAction(R.drawable.ic_copy, stringResource(R.string.gb_paste_config), { onAction(MainAction.ImportClipboard) }, cell)
            QuickAction(R.drawable.ic_scan_24dp, stringResource(R.string.gb_scan_qr), { onAction(MainAction.ImportQRcode) }, cell)
            QuickAction(R.drawable.ic_gb_bolt, stringResource(R.string.gb_tools), onOpenTools, cell)
        }
    }
}

@Composable
private fun QuickAction(@DrawableRes icon: Int, text: String, onClick: () -> Unit, modifier: Modifier) {
    Surface(onClick = onClick, modifier = modifier, shape = ControlShape, color = Color.Transparent) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconBadge(icon)
            // Two lines for everyone, so the four actions stay level in every language.
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
