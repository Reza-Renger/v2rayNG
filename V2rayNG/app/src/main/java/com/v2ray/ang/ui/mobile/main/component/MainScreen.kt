package com.v2ray.ang.ui.mobile.main.component

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.R
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.ui.mobile.compose.AppTopBar
import com.v2ray.ang.ui.mobile.compose.QRCodeDialog
import com.v2ray.ang.ui.mobile.compose.SubscriptionUpdateDialog
import com.v2ray.ang.ui.mobile.compose.successColor
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.MainStatus
import com.v2ray.ang.ui.mobile.main.MainUiState
import com.v2ray.ang.vm.MainViewModel
import com.v2ray.ang.vm.SubscriptionsViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    mainViewModel: MainViewModel,
    subscriptionsViewModel: SubscriptionsViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
    onEditSubscription: (String) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(MainTab.Home) }
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val groups = uiState.groups
    val isLoading by mainViewModel.isLoading.collectAsStateWithLifecycle()
    val isRunning = uiState.isRunning
    val selectedGuid = uiState.selectedGuid
    val doubleColumnDisplay = uiState.doubleColumnDisplay
    val confirmRemove = uiState.confirmRemove
    val shareQRCodeBitmap = uiState.shareQRCodeBitmap

    val scope = rememberCoroutineScope()
    val searchQuery = uiState.searchQuery
    // The field keeps its own text: one that came back late from the view model would move the cursor.
    var searchText by rememberSaveable { mutableStateOf(searchQuery) }
    val search = { text: String ->
        searchText = text
        onAction(MainAction.Search(text))
    }
    BackHandler(enabled = tab != MainTab.Home) {
        if (tab == MainTab.Servers && searchText.isNotEmpty()) {
            search("")
        } else {
            tab = MainTab.Home
        }
    }
    var showDelAllConfirm by remember { mutableStateOf(false) }
    var showDelDuplicateConfirm by remember { mutableStateOf(false) }
    var showDelInvalidConfirm by remember { mutableStateOf(false) }
    var showSubscriptionUpdateDialog by remember { mutableStateOf(false) }
    var showRemoveConfirm by rememberSaveable(stateSaver = ServerDeleteTarget.Saver) {
        mutableStateOf<ServerDeleteTarget?>(null)
    }

    var shareTarget by remember { mutableStateOf<Triple<String, ProfileItem, Boolean>?>(null) }
    val removeServer: (String, String) -> Unit = { guid, profileName ->
        if (confirmRemove) {
            showRemoveConfirm = ServerDeleteTarget(guid, profileName)
        } else {
            onAction(MainAction.RemoveServer(guid))
        }
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { groups.size.coerceAtLeast(1) }
    )

    LaunchedEffect(groups, uiState.selectedGroupId) {
        if (groups.isEmpty()) return@LaunchedEffect
        val selectedIndex = groups.indexOfFirst { it.id == uiState.selectedGroupId }
            .takeIf { it >= 0 } ?: 0
        if (!pagerState.isScrollInProgress && pagerState.settledPage != selectedIndex) {
            pagerState.scrollToPage(selectedIndex)
        }
    }

    val latestGroups by rememberUpdatedState(groups)

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val currentGroups = latestGroups
                if (page in currentGroups.indices) {
                    onAction(MainAction.SelectGroup(currentGroups[page].id))
                }
            }
    }

    MainDialogs(
        showDelAllConfirm = showDelAllConfirm,
        onDismissDelAll = { showDelAllConfirm = false },
        onConfirmDelAll = { showDelAllConfirm = false; onAction(MainAction.RemoveAllServers) },
        showDelDuplicateConfirm = showDelDuplicateConfirm,
        onDismissDelDuplicate = { showDelDuplicateConfirm = false },
        onConfirmDelDuplicate = { showDelDuplicateConfirm = false; onAction(MainAction.RemoveDuplicateServers) },
        showDelInvalidConfirm = showDelInvalidConfirm,
        onDismissDelInvalid = { showDelInvalidConfirm = false },
        onConfirmDelInvalid = { showDelInvalidConfirm = false; onAction(MainAction.RemoveInvalidServers) },
        showRemoveConfirm = showRemoveConfirm,
        onDismissRemove = { showRemoveConfirm = null },
        onConfirmRemove = { guid -> showRemoveConfirm = null; onAction(MainAction.RemoveServer(guid)) }
    )

    if (shareTarget != null) {
        val (guid, profile, more) = shareTarget!!
        ShareMethodDialog(
            guid = guid,
            profile = profile,
            more = more,
            onDismiss = { shareTarget = null },
            onAction = onAction,
            onRemove = removeServer,
        )
    }
    if (shareQRCodeBitmap != null) {
        QRCodeDialog(bitmap = shareQRCodeBitmap, onDismiss = { onAction(MainAction.DismissQRCodeDialog) })
    }
    if (showSubscriptionUpdateDialog) {
        SubscriptionUpdateDialog(
            onLoadingStateChanged = { loading -> mainViewModel.setLoading(loading) },
            onUpdated = {
                onAction(MainAction.RefreshGroups)
                mainViewModel.refreshSelectedGuid()
            },
            onDismiss = { showSubscriptionUpdateDialog = false }
        )
    }

    // A new session is checked once, so the card shows whether the server really answers.
    val latestOnAction by rememberUpdatedState(onAction)
    LaunchedEffect(isRunning, uiState.lastConnection == null) {
        if (isRunning && uiState.lastConnection == null) {
            delay(FIRST_CHECK_DELAY_MS)
            // A result ends this effect; a lost one is asked for again.
            while (true) {
                latestOnAction(MainAction.TestCurrentServer)
                delay(CHECK_RETRY_MS)
            }
        }
    }

    Scaffold(
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
        topBar = {
            if (tab == MainTab.Servers) {
                MainTopBar(
                    isLoading = isLoading,
                    onAction = onAction,
                    onMoreMenuAction = { action ->
                        when (action) {
                            MainMoreMenuAction.RestartService -> onAction(MainAction.RestartService)
                            MainMoreMenuAction.DeleteAll -> showDelAllConfirm = true
                            MainMoreMenuAction.DeleteDuplicate -> showDelDuplicateConfirm = true
                            MainMoreMenuAction.DeleteInvalid -> showDelInvalidConfirm = true
                            MainMoreMenuAction.ExportAll -> onAction(MainAction.ExportAll)
                            MainMoreMenuAction.LocateSelected -> onAction(MainAction.LocateSelectedServer)
                            MainMoreMenuAction.SortByTestResults -> onAction(MainAction.SortByTestResults)
                            MainMoreMenuAction.TestAll -> onAction(MainAction.TestAllServers)
                            MainMoreMenuAction.TestAllRealPing -> onAction(MainAction.TestRealAllServers)
                            MainMoreMenuAction.UpdateSubscriptions -> onAction(MainAction.UpdateSubscriptions)
                            MainMoreMenuAction.UpdateSubscriptionsMore -> showSubscriptionUpdateDialog = true
                        }
                    }
                )
            } else {
                val subscriptionsLoading by subscriptionsViewModel.isLoading.collectAsStateWithLifecycle()
                AppTopBar(
                    title = if (tab == MainTab.Home) stringResource(R.string.app_name) else stringResource(tab.labelRes),
                    onBackClick = {},
                    isLoading = isLoading || subscriptionsLoading,
                    navigationIcon = { TopBarCat() },
                    actions = {
                        // The switch has no effect in the other run modes, so it is not promised there.
                        val holdsTraffic = remember(tab, uiState.killSwitch) { SettingsManager.isKillSwitchEnabled() }
                        if (tab == MainTab.Home && holdsTraffic) KillSwitchChip { tab = MainTab.Settings }
                    }
                )
            }
        },
        bottomBar = {
            Column {
                TestProgressLine(uiState)
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    MainTab.entries.forEach { item ->
                        NavigationBarItem(
                            selected = tab == item,
                            onClick = { tab = item },
                            icon = { Icon(painterResource(item.iconRes), contentDescription = null) },
                            label = { Text(stringResource(item.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val content = Modifier.padding(innerPadding)
        when (tab) {
            MainTab.Home -> HomeTab(
                viewModel = mainViewModel,
                uiState = uiState,
                onAction = onAction,
                onOpenTools = { onNavigate(MainDestination.Tools) },
                onOpenServers = { tab = MainTab.Servers },
                modifier = content
            )

            MainTab.Servers -> Column(content.fillMaxSize()) {
                SearchBox(
                    query = searchText,
                    onQueryChange = search,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp)
                )
                if (groups.size > 1) {
                    GroupTabBar(
                        groups = groups,
                        selectedTabIndex = pagerState.currentPage.coerceIn(0, groups.lastIndex),
                        mainViewModel = mainViewModel,
                        onTabClick = { targetIndex ->
                            scope.launch {
                                pagerState.navigateToPageOptimized(
                                    targetPage = targetIndex,
                                    animateAdjacentPage = true
                                )
                            }
                        }
                    )
                }
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    userScrollEnabled = true,
                    beyondViewportPageCount = 1,
                    key = { page -> groups.getOrNull(page)?.id ?: "group-page-$page" }
                ) { page ->
                    val group = groups.getOrNull(page) ?: return@HorizontalPager

                    GroupPagerPage(
                        groupId = group.id,
                        mainViewModel = mainViewModel,
                        selectedGuid = selectedGuid,
                        locateTarget = uiState.locateTarget,
                        doubleColumnDisplay = doubleColumnDisplay,
                        searchQuery = searchQuery,
                        onSelectServer = { guid -> onAction(MainAction.SelectServer(guid)) },
                        onEditServer = { guid, profile -> onAction(MainAction.EditServer(guid, profile)) },
                        onShareServer = { guid, profile ->
                            shareTarget = Triple(guid, profile, false)
                        },
                        onMoreServer = { guid, profile ->
                            shareTarget = Triple(guid, profile, true)
                        },
                        onRemoveServer = removeServer,
                        contentPadding = PaddingValues(bottom = 12.dp)
                    )
                }
            }

            MainTab.Subscriptions -> SubscriptionsTab(
                viewModel = subscriptionsViewModel,
                onChanged = {
                    onAction(MainAction.RefreshGroups)
                    mainViewModel.refreshSelectedGuid()
                },
                onEdit = onEditSubscription,
                modifier = content
            )

            MainTab.Settings -> SettingsTab(uiState, onAction, onNavigate, content)
        }
    }
}

private const val FIRST_CHECK_DELAY_MS = 1200L
private const val CHECK_RETRY_MS = 30_000L

private enum class MainTab(@DrawableRes val iconRes: Int, @StringRes val labelRes: Int) {
    Home(R.drawable.ic_gb_home, R.string.gb_tab_home),
    Servers(R.drawable.ic_gb_servers, R.string.gb_tab_servers),
    Subscriptions(R.drawable.ic_gb_subs, R.string.gb_tab_subscriptions),
    Settings(R.drawable.ic_settings_24dp, R.string.gb_tab_settings),
}

@Composable
private fun KillSwitchChip(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.padding(end = 16.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(R.drawable.ic_gb_shield), contentDescription = null, tint = successColor(), modifier = Modifier.size(16.dp))
            Text(stringResource(R.string.gb_kill_switch), style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

/** Progress of a test of many servers, visible on every tab. */
@Composable
private fun TestProgressLine(uiState: MainUiState) {
    val progress = (uiState.status as? MainStatus.TestProgress)?.progress ?: return
    Text(
        text = stringResource(R.string.gb_testing, progress),
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}
