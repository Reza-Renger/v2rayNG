package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.ui.mobile.compose.AppCard
import com.v2ray.ang.ui.mobile.compose.CardTitle
import com.v2ray.ang.ui.mobile.compose.ControlShape
import com.v2ray.ang.ui.mobile.compose.DeleteConfirmDialog
import com.v2ray.ang.ui.mobile.compose.IconBadge
import com.v2ray.ang.ui.mobile.compose.QRCodeDialog
import com.v2ray.ang.util.Utils
import com.v2ray.ang.vm.SubscriptionsViewModel

/** Paste a link, press one button. Everything else is behind the menu of a subscription. */
@Composable
internal fun SubscriptionsTab(
    viewModel: SubscriptionsViewModel,
    onChanged: () -> Unit,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val subscriptions by viewModel.subsFlow.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val qrCode by viewModel.qrCode.collectAsStateWithLifecycle()
    var link by rememberSaveable { mutableStateOf("") }
    var deleting by remember { mutableStateOf<SubscriptionCache?>(null) }
    // The list can change in other screens, so it is read again whenever this tab opens.
    LaunchedEffect(Unit) { viewModel.reload() }
    val visible = subscriptions.filter { it.subscription.url.isNotEmpty() }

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
                CardTitle(stringResource(R.string.gb_sub_add_title))
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it },
                    placeholder = { Text(stringResource(R.string.gb_sub_link_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    shape = ControlShape,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        viewModel.quickAdd(link) {
                            link = ""
                            onChanged()
                        }
                    },
                    enabled = !isLoading,
                    shape = ControlShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.gb_sub_add))
                }
                Text(
                    text = stringResource(R.string.gb_sub_add_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (visible.isNotEmpty()) {
            OutlinedButton(
                onClick = { viewModel.updateSubscriptionsOnly(null, onChanged) },
                enabled = !isLoading,
                shape = ControlShape,
                modifier = cardWidth.fillMaxWidth()
            ) {
                Text(stringResource(R.string.gb_sub_update_all))
            }
        }
        visible.forEach { item ->
            key(item.guid) {
                SubscriptionCard(
                    item = item,
                    isLoading = isLoading,
                    onUpdate = { viewModel.updateSubscriptionsOnly(item.guid, onChanged) },
                    onToggle = { viewModel.update(item.guid, item.subscription.copy(enabled = !item.subscription.enabled)) },
                    onShare = { viewModel.shareQRCode(item.subscription.url) },
                    onCopy = { viewModel.shareClipboard(item.subscription.url) },
                    onEdit = { onEdit(item.guid) },
                    onDelete = { deleting = item },
                    modifier = cardWidth
                )
            }
        }
    }

    qrCode?.let { QRCodeDialog(bitmap = it, onDismiss = viewModel::dismissQRCode) }
    deleting?.let { item ->
        DeleteConfirmDialog(
            message = stringResource(R.string.confirm_delete_subscription_group),
            itemName = item.subscription.remarks,
            onConfirm = {
                viewModel.remove(item.guid)
                viewModel.reload()
                onChanged()
            },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun SubscriptionCard(
    item: SubscriptionCache,
    isLoading: Boolean,
    onUpdate: () -> Unit,
    onToggle: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    val subscription = item.subscription
    val details = when {
        !subscription.enabled -> stringResource(R.string.gb_sub_disabled)
        subscription.lastUpdated <= 0L -> stringResource(R.string.gb_sub_never_updated)
        else -> stringResource(R.string.gb_sub_updated, Utils.formatTimestamp(subscription.lastUpdated))
    }
    val usage = subscription.usageInfo?.let {
        val total = if (it.total > 0L) it.total.toTrafficString() else stringResource(R.string.sub_info_unlimited)
        stringResource(R.string.sub_info_traffic, it.used.toTrafficString(), total)
    }

    AppCard(modifier) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(R.drawable.ic_cloud_download_24dp)
            Column(Modifier.weight(1f)) {
                Text(
                    text = subscription.remarks,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(details, usage).joinToString("  \u00B7  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onUpdate, enabled = !isLoading && subscription.enabled) {
                Icon(painterResource(R.drawable.ic_gb_subs), contentDescription = stringResource(R.string.gb_sub_update))
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(painterResource(R.drawable.ic_more_vert_24dp), contentDescription = stringResource(R.string.acc_more))
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    val entries = listOf(
                        R.string.action_edit to onEdit,
                        (if (subscription.enabled) R.string.gb_sub_turn_off else R.string.gb_sub_turn_on) to onToggle,
                        R.string.share_subscription_qrcode to onShare,
                        R.string.share_subscription_clipboard to onCopy,
                        R.string.action_delete to onDelete,
                    )
                    entries.forEach { (label, action) ->
                        DropdownMenuItem(
                            text = { Text(stringResource(label)) },
                            onClick = {
                                menuOpen = false
                                action()
                            }
                        )
                    }
                }
            }
        }
    }
}
