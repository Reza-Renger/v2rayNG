package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.compose.ControlShape
import com.v2ray.ang.ui.mobile.compose.FlagIcon
import com.v2ray.ang.ui.mobile.compose.PingText
import com.v2ray.ang.ui.mobile.compose.ProtocolTag

/** Arabic and Persian keyboards produce different letters for the same word. */
internal fun normalizeForSearch(text: String): String = text.lowercase()
    .replace('\u064A', '\u06CC')
    .replace('\u0643', '\u06A9')

/** Every word of [query] has to appear somewhere in [text]. */
internal fun matchesAllWords(text: String, query: String): Boolean {
    val normalized = normalizeForSearch(text)
    return normalizeForSearch(query).split(' ').all { it in normalized }
}

internal fun ServerRowUiModel.matchesSearch(query: String): Boolean =
    matchesAllWords("$remarks ${profile.server.orEmpty()} ${profile.configType.name}", query)

/** Full-screen list with a search box; one tap picks a server. */
@Composable
internal fun ServerPicker(
    title: String,
    servers: List<ServerRowUiModel>,
    currentGuid: String?,
    onPick: (ServerRowUiModel) -> Unit,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val visible = remember(servers, query) { servers.filter { it.matchesSearch(query) } }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 16.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(painterResource(R.drawable.ic_arrow_back_24dp), contentDescription = stringResource(R.string.acc_back))
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.gb_search_servers)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_search_24dp), contentDescription = null) },
                    singleLine = true,
                    shape = ControlShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
                if (visible.isEmpty()) {
                    Text(
                        text = stringResource(R.string.gb_no_server_found),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 16.dp)
                ) {
                    items(visible, key = { it.guid }) { row ->
                        CompactServerRow(row = row, selected = row.guid == currentGuid, onClick = { onPick(row) })
                    }
                }
            }
        }
    }
}

/** Flag, name, protocol and ping in one line of fixed height. */
@Composable
internal fun CompactServerRow(
    row: ServerRowUiModel,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = ControlShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlagIcon(row.countryCode)
            Text(
                text = row.displayName,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            ProtocolTag(row.profile.configType.name)
            PingText(row.testDelayMillis)
        }
    }
}
