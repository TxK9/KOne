package io.nekohasekai.sfa.compose.screen.dashboard

import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import androidx.camera.lifecycle.ProcessCameraProvider
import android.os.MessageQueue
import android.os.Looper
import android.content.pm.PackageManager
import android.Manifest
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import io.nekohasekai.sfa.compose.theme.KnineDropdownMenu as DropdownMenu
import io.nekohasekai.sfa.compose.theme.controlGlass
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import io.nekohasekai.sfa.compose.theme.BackdropIcon as Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import io.nekohasekai.sfa.compose.theme.BackdropText as Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.nekohasekai.sfa.R
import io.nekohasekai.sfa.compose.component.RemoteControlMenuItems
import io.nekohasekai.sfa.compose.component.rememberRemoteServers
import io.nekohasekai.sfa.compose.navigation.NewProfileArgs
import io.nekohasekai.sfa.compose.theme.LocalBackdrop
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.utils.RemoteControlManager
import io.nekohasekai.sfa.compose.base.UiEvent
import kotlinx.coroutines.launch

private enum class DashboardImport { Scan, Samples }

data class CardRenderItem(val cards: List<CardGroup>, val isRow: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    serviceStatus: Status = Status.Stopped,
    showStartFab: Boolean = false,
    showStatusBar: Boolean = false,
    onOpenNewProfile: (NewProfileArgs) -> Unit = {},
    viewModel: DashboardViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var requestedImport by remember { mutableStateOf<DashboardImport?>(null) }
    val remoteServer by RemoteControlManager.remoteServer.collectAsState()
    val remoteConnected by RemoteControlManager.isConnected.collectAsState()
    val isRemote = remoteServer != null
    val exit by rememberExitIp(uiState.selectedProfileId, serviceStatus, uiState.selectedClashMode, isRemote, viewModel.commandClient)
    val exitIp = exit.info?.ip
    val remoteServers by rememberRemoteServers()
    var showOthersMenu by remember { mutableStateOf(false) }
    // The dashboard panel keeps importing and adding categories in this menu, out of the photo.
    val kninePanel = LocalBackdrop.current != null && !isRemote
    val appContext = LocalContext.current.applicationContext
    DisposableEffect(kninePanel, appContext) {
        val queue = Looper.myQueue()
        val warmScanner = MessageQueue.IdleHandler {
            // Only the scanner binds a capture session. Here CameraX caches device characteristics.
            if (kninePanel && ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                try {
                    ProcessCameraProvider.getInstance(appContext)
                } catch (_: RuntimeException) {
                    // A deliberate scan retries initialization and presents its usual error if needed.
                }
            }
            false
        }
        queue.addIdleHandler(warmScanner)
        onDispose { queue.removeIdleHandler(warmScanner) }
    }
    var addCategoryRequested by remember { mutableStateOf(false) }
    // The ways to import bloom out of the menu button.
    var menuAnchor by remember { mutableStateOf(Offset.Zero) }

    OverrideTopBar {
        TopAppBar(
            title = {
                androidx.compose.foundation.layout.Column {
                    // Over the city the name is a quiet masthead: small capitals, widely spaced.
                    if (kninePanel) {
                        Text(
                            stringResource(R.string.app_name).uppercase(),
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 5.sp),
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                        )
                    } else {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    }
                    // Over the city the name alone: the tab already says where this is.
                    if (!kninePanel) Text(stringResource(R.string.title_dashboard), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            actions = {
                Row(
                    Modifier.padding(end = if (kninePanel) 10.dp else 0.dp)
                        // Clear glass over the city, like the sheets: a faint tint and the rim, nothing frosted.
                        .then(if (kninePanel) Modifier.controlGlass(knineTone(), opacity = 0.40f, clear = true) else Modifier),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (kninePanel && uiState.profiles.isNotEmpty()) {
                        IconButton(onClick = { requestedImport = DashboardImport.Scan }) {
                            Icon(Icons.Outlined.QrCodeScanner, stringResource(R.string.kone_scan_import), modifier = Modifier.size(21.dp))
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { showOthersMenu = true },
                            modifier = Modifier.onGloballyPositioned { menuAnchor = it.boundsInRoot().center },
                        ) {
                            Icon(
                                imageVector = if (kninePanel) Icons.Default.MoreHoriz else Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.title_others),
                            )
                        }
                        DropdownMenu(
                            expanded = showOthersMenu,
                            onDismissRequest = { showOthersMenu = false },
                        ) {
                            if (kninePanel) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.kone_import_other)) },
                                    // The menu's own ink, like every line laid over the city.
                                    leadingIcon = { Icon(imageVector = Icons.Default.ContentPaste, contentDescription = null) },
                                    onClick = {
                                        showOthersMenu = false
                                        viewModel.showAddProfileSheet()
                                    },
                                )
                                if (io.nekohasekai.sfa.BuildConfig.DEBUG) {
                                    DropdownMenuItem(text = { Text(stringResource(R.string.kone_import_samples)) }, onClick = {
                                        showOthersMenu = false
                                        requestedImport = DashboardImport.Samples
                                    })
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.kone_dashboard_add_category)) },
                                    leadingIcon = { Icon(imageVector = Icons.Default.Add, contentDescription = null) },
                                    onClick = {
                                        showOthersMenu = false
                                        addCategoryRequested = true
                                    },
                                )
                            } else {
                                // Dashboard items arrange the card list, which the dashboard panel replaces.
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.dashboard_items)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.GridView,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    },
                                    onClick = {
                                        showOthersMenu = false
                                        viewModel.toggleCardSettingsDialog()
                                    },
                                )
                            }
                            RemoteControlMenuItems(
                                servers = remoteServers,
                                onAction = { showOthersMenu = false },
                            )
                        }
                    }
                }
            },
        )
    }

    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Show dashboard settings bottom sheet
    if (uiState.showCardSettingsDialog) {
        DashboardSettingsBottomSheet(
            sheetState = sheetState,
            visibleCards = uiState.visibleCards,
            cardOrder = uiState.cardOrder,
            onToggleCard = viewModel::toggleCardVisibility,
            onReorderCards = viewModel::reorderCards,
            onResetOrder = viewModel::resetCardOrder,
            onDismiss = {
                scope.launch {
                    sheetState.hide()
                    viewModel.closeCardSettingsDialog()
                }
            },
        )
    }

    if (isRemote && !remoteConnected) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
        return
    }

    if (kninePanel) {
        // Dashboard UI: one panel over the whole photograph instead of the card list.
        ProfilesCard(
            profiles = uiState.profiles,
            selectedProfileId = uiState.selectedProfileId,
            isLoading = uiState.isLoading,
            showAddProfileSheet = uiState.showAddProfileSheet,
            showProfilePickerSheet = uiState.showProfilePickerSheet,
            updatingProfileId = uiState.updatingProfileId,
            updatedProfileId = uiState.updatedProfileId,
            serviceStatus = serviceStatus,
            exitIp = exitIp,
            onProfileSelected = viewModel::selectProfile,
            onProfileEdit = viewModel::editProfile,
            onProfileDelete = viewModel::deleteProfile,
            onProfileShare = viewModel::shareProfile,
            onProfileShareURL = viewModel::shareProfileURL,
            onProfileUpdate = viewModel::updateProfile,
            onProfileMove = viewModel::moveProfile,
            onShowAddProfileSheet = viewModel::showAddProfileSheet,
            onHideAddProfileSheet = viewModel::hideAddProfileSheet,
            onShowProfilePickerSheet = viewModel::showProfilePickerSheet,
            onHideProfilePickerSheet = viewModel::hideProfilePickerSheet,
            onOpenNewProfile = onOpenNewProfile,
            panel = { imports ->
                androidx.compose.runtime.LaunchedEffect(requestedImport) {
                    when (requestedImport) {
                        DashboardImport.Scan -> imports.scan()
                        DashboardImport.Samples -> imports.samples?.invoke()
                        null -> return@LaunchedEffect
                    }
                    requestedImport = null
                }
                KnineDashboard(
                    uiState = uiState,
                    serviceStatus = serviceStatus,
                    actions = KnineDashboardActions(
                        start = { viewModel.sendGlobalEvent(UiEvent.RequestStartService) },
                        stop = { viewModel.toggleService() },
                        select = viewModel::selectProfile,
                        edit = viewModel::editProfile,
                        delete = viewModel::deleteProfile,
                        selectMode = viewModel::selectClashMode,
                        toggleSystemProxy = viewModel::toggleSystemProxy,
                        import = viewModel::showAddProfileSheet,
                    ),
                    addCategoryRequested = addCategoryRequested,
                    onAddCategoryShown = { addCategoryRequested = false },
                    imports = imports,
                    importAnchor = menuAnchor,
                    onImportClosed = viewModel::hideAddProfileSheet,
                    exit = exit,
                )
            },
        )
        return
    }

    val scaffoldPadding = LocalScaffoldPadding.current

    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        val bottomPadding = when {
            showStartFab -> 0.dp
            showStatusBar -> 0.dp
            else -> 0.dp
        }
        LazyColumn(
            modifier =
            Modifier
                .fillMaxSize()
                .padding(scaffoldPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            // Dynamic dashboard cards
            // Show cards when service is running OR if it's the Profiles card (always available)
            val serviceRunning = uiState.isStatusVisible

            // Filter cards based on availability
            val actuallyVisibleCards =
                uiState.visibleCards.filter { cardGroup ->
                    when {
                        // The remote dashboard only renders cards backed by the
                        // command protocol: profiles and system proxy are
                        // operations on the local device.
                        isRemote ->
                            cardGroup != CardGroup.Profiles &&
                                cardGroup != CardGroup.SystemProxy &&
                                serviceRunning &&
                                isCardAvailableWhenServiceRunning(cardGroup, uiState)

                        cardGroup == CardGroup.Profiles -> true // Profiles card is always available
                        else -> serviceRunning && isCardAvailableWhenServiceRunning(cardGroup, uiState)
                    }
                }.toSet()

            // Process cards to group half-width cards together
            val cardRenderItems =
                processCardsForRendering(
                    cardOrder = uiState.cardOrder,
                    visibleCards = actuallyVisibleCards,
                )

            items(cardRenderItems) { renderItem ->
                if (renderItem.isRow && renderItem.cards.size >= 2) {
                    // Render two half-width cards in a row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        renderItem.cards.forEach { cardGroup ->
                            DashboardCardRenderer(
                                cardGroup = cardGroup,
                                uiState = uiState,
                                serviceStatus = serviceStatus,
                                onConnectRequested = { viewModel.sendGlobalEvent(UiEvent.RequestStartService) },
                                onClashModeSelected = viewModel::selectClashMode,
                                onSystemProxyToggle = viewModel::toggleSystemProxy,
                                // Profile card specific props
                                profiles = uiState.profiles,
                                selectedProfileId = uiState.selectedProfileId,
                                exitIp = exitIp,
                                isLoading = uiState.isLoading,
                                showAddProfileSheet = uiState.showAddProfileSheet,
                                showProfilePickerSheet = uiState.showProfilePickerSheet,
                                updatingProfileId = uiState.updatingProfileId,
                                updatedProfileId = uiState.updatedProfileId,
                                onProfileSelected = viewModel::selectProfile,
                                onProfileEdit = viewModel::editProfile,
                                onProfileDelete = viewModel::deleteProfile,
                                onProfileShare = viewModel::shareProfile,
                                onProfileShareURL = viewModel::shareProfileURL,
                                onProfileUpdate = viewModel::updateProfile,
                                onProfileMove = viewModel::moveProfile,
                                onShowAddProfileSheet = viewModel::showAddProfileSheet,
                                onHideAddProfileSheet = viewModel::hideAddProfileSheet,
                                onShowProfilePickerSheet = viewModel::showProfilePickerSheet,
                                onHideProfilePickerSheet = viewModel::hideProfilePickerSheet,
                                onOpenNewProfile = onOpenNewProfile,
                                commandClient = viewModel.commandClient,
                                modifier =
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            )
                        }
                    }
                } else {
                    // Render single card (full-width or single half-width)
                    renderItem.cards.forEach { cardGroup ->
                        DashboardCardRenderer(
                            cardGroup = cardGroup,
                            uiState = uiState,
                            serviceStatus = serviceStatus,
                            onConnectRequested = { viewModel.sendGlobalEvent(UiEvent.RequestStartService) },
                            onClashModeSelected = viewModel::selectClashMode,
                            onSystemProxyToggle = viewModel::toggleSystemProxy,
                            // Profile card specific props
                            profiles = uiState.profiles,
                            selectedProfileId = uiState.selectedProfileId,
                            exitIp = exitIp,
                            isLoading = uiState.isLoading,
                            showAddProfileSheet = uiState.showAddProfileSheet,
                            showProfilePickerSheet = uiState.showProfilePickerSheet,
                            updatingProfileId = uiState.updatingProfileId,
                            updatedProfileId = uiState.updatedProfileId,
                            onProfileSelected = viewModel::selectProfile,
                            onProfileEdit = viewModel::editProfile,
                            onProfileDelete = viewModel::deleteProfile,
                            onProfileShare = viewModel::shareProfile,
                            onProfileShareURL = viewModel::shareProfileURL,
                            onProfileUpdate = viewModel::updateProfile,
                            onProfileMove = viewModel::moveProfile,
                            onShowAddProfileSheet = viewModel::showAddProfileSheet,
                            onHideAddProfileSheet = viewModel::hideAddProfileSheet,
                            onShowProfilePickerSheet = viewModel::showProfilePickerSheet,
                            onHideProfilePickerSheet = viewModel::hideProfilePickerSheet,
                            onOpenNewProfile = onOpenNewProfile,
                            commandClient = viewModel.commandClient,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Process cards for rendering, grouping consecutive cards of the same pair group into rows
 */
fun processCardsForRendering(
    cardOrder: List<CardGroup>,
    visibleCards: Set<CardGroup>,
): List<CardRenderItem> {
    val renderItems = mutableListOf<CardRenderItem>()
    val visibleOrderedCards = cardOrder.filter { visibleCards.contains(it) }

    var i = 0
    while (i < visibleOrderedCards.size) {
        val currentCard = visibleOrderedCards[i]
        val pairGroup = currentCard.pairGroup
        val nextCard = visibleOrderedCards.getOrNull(i + 1)

        if (pairGroup != null && nextCard?.pairGroup == pairGroup) {
            renderItems.add(
                CardRenderItem(
                    cards = listOf(currentCard, nextCard),
                    isRow = true,
                ),
            )
            i += 2
            continue
        }

        renderItems.add(
            CardRenderItem(
                cards = listOf(currentCard),
                isRow = false,
            ),
        )
        i++
    }

    return renderItems
}

/**
 * Determine if a service-dependent card has data available to display.
 * This function is only relevant when the service is running.
 * Note: Profiles card is always available and should not use this function.
 */
fun isCardAvailableWhenServiceRunning(cardGroup: CardGroup, uiState: DashboardUiState): Boolean = when (cardGroup) {
    CardGroup.ClashMode -> uiState.clashModeVisible
    CardGroup.UploadTraffic -> uiState.trafficVisible
    CardGroup.DownloadTraffic -> uiState.trafficVisible
    CardGroup.Debug -> true // Debug info is always available when service is running
    CardGroup.Connections -> uiState.trafficVisible
    CardGroup.SystemProxy -> uiState.systemProxyVisible
    CardGroup.Profiles -> true // This shouldn't be called for Profiles, but return true for safety
}
