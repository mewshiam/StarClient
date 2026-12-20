package io.github.mewshiam.starclient.app.ui.home

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.mewshiam.starclient.app.ConnectionFormState
import io.github.mewshiam.starclient.app.MainTab
import io.github.mewshiam.starclient.app.R
import io.github.mewshiam.starclient.app.data.DeepLinkParser
import io.github.mewshiam.starclient.app.data.SavedServer
import io.github.mewshiam.starclient.app.data.ServerValidationError
import io.github.mewshiam.starclient.app.data.UserPreferences
import io.github.mewshiam.starclient.app.service.TeamSpeakServiceState
import io.github.mewshiam.starclient.app.ui.components.ConnectionPhasePill
import io.github.mewshiam.starclient.app.ui.components.LtrText
import io.github.mewshiam.starclient.app.ui.components.StarClientBrandBadge
import io.github.mewshiam.starclient.app.ui.settings.SettingsScreen
import io.github.mewshiam.starclient.app.ui.theme.AccentPreset
import io.github.mewshiam.starclient.app.ui.theme.AppThemeMode
import io.github.mewshiam.starclient.app.ui.theme.LocalStarColors
import io.github.mewshiam.starclient.app.service.MicrophoneMode
import io.github.mewshiam.starclient.audio.opus.SuppressionMode
import io.github.mewshiam.starclient.protocol.ConnectionPhase
import io.github.mewshiam.starclient.protocol.StreamPreset
import kotlinx.coroutines.launch

@Composable
fun HomeHubScreen(
    savedServers: List<SavedServer>,
    lastSelectedServerId: String?,
    activeTab: MainTab,
    onTabChanged: (MainTab) -> Unit,
    quickForm: ConnectionFormState,
    onQuickHostChanged: (String) -> Unit,
    onQuickPortChanged: (String) -> Unit,
    onQuickNoPortChanged: (Boolean) -> Unit,
    onQuickNicknameChanged: (String) -> Unit,
    onQuickPasswordChanged: (String) -> Unit,
    onQuickSaveToListChanged: (Boolean) -> Unit,
    onQuickServerNameChanged: (String) -> Unit,
    onQuickConnect: () -> Unit,
    onConnectToSavedServer: (SavedServer) -> Unit,
    onToggleFavoriteServer: (String) -> Unit,
    onDuplicateServer: (SavedServer) -> Unit,
    onOpenAddServer: () -> Unit,
    onOpenEditServer: (SavedServer) -> Unit,
    editingServer: SavedServer?,
    isCreatingNew: Boolean,
    onDismissEditor: () -> Unit,
    onSaveServer: (SavedServer, Boolean) -> Unit,
    onDeleteServer: (String) -> Unit,
    serviceState: TeamSpeakServiceState,
    onCancelConnection: () -> Unit,
    userPreferences: UserPreferences,
    suppressionMode: SuppressionMode,
    identityUid: String,
    onThemeModeChanged: (AppThemeMode) -> Unit,
    onAccentPresetChanged: (AccentPreset) -> Unit,
    onDynamicColorChanged: (Boolean) -> Unit,
    onCompactChannelListChanged: (Boolean) -> Unit,
    onDefaultNicknameChanged: (String) -> Unit,
    onDefaultMicModeChanged: (MicrophoneMode) -> Unit,
    onVadThresholdChanged: (Float) -> Unit,
    onSuppressionModeChanged: (SuppressionMode) -> Unit,
    onPttHapticChanged: (Boolean) -> Unit,
    onSingleTapJoinChanged: (Boolean) -> Unit,
    onConfirmChannelSwitchChanged: (Boolean) -> Unit,
    onConfirmDisconnectChanged: (Boolean) -> Unit,
    onKeepScreenOnChanged: (Boolean) -> Unit,
    onDefaultStreamPresetChanged: (StreamPreset) -> Unit,
    onAutoAcceptViewersDefaultChanged: (Boolean) -> Unit,
    onVoiceOverlayEnabledChanged: (Boolean) -> Unit,
    onOverlayOnlyInBackgroundChanged: (Boolean) -> Unit,
    onOverlayShowPttButtonChanged: (Boolean) -> Unit,
    onOverlayOpacityChanged: (Float) -> Unit,
    onExportIdentity: suspend () -> String,
    onImportIdentity: suspend (String) -> Boolean,
    onRegenerateIdentity: suspend () -> String,
    onExportBookmarks: suspend () -> String,
    onImportBookmarks: suspend (String) -> Int,
) {
    val starColors = LocalStarColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    if (editingServer != null) {
        ServerEditorDialog(
            initialServer = editingServer,
            isNew = isCreatingNew,
            onDismiss = onDismissEditor,
            onSave = onSaveServer,
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(starColors.canvas),
    ) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            containerColor = starColors.canvas,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Surface(
                    color = starColors.panel,
                    border = BorderStroke(0.5.dp, starColors.borderSubtle),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        StarClientBrandBadge(iconSize = 32.dp, showTagline = true)
                        ConnectionPhasePill(phase = serviceState.status.phase)
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = starColors.panel,
                        tonalElevation = 0.dp,
                    ) {
                        NavigationBarItem(
                            selected = activeTab == MainTab.SAVED_SERVERS,
                            onClick = { onTabChanged(MainTab.SAVED_SERVERS) },
                            icon = {
                                Icon(
                                    imageVector = if (activeTab == MainTab.SAVED_SERVERS) {
                                        Icons.Filled.Bookmark
                                    } else {
                                        Icons.Outlined.BookmarkBorder
                                    },
                                    contentDescription = null,
                                )
                            },
                            label = { Text(stringResource(R.string.nav_servers)) },
                        )
                        NavigationBarItem(
                            selected = activeTab == MainTab.QUICK_CONNECT,
                            onClick = { onTabChanged(MainTab.QUICK_CONNECT) },
                            icon = { Icon(Icons.Filled.Bolt, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_quick_connect)) },
                        )
                        NavigationBarItem(
                            selected = activeTab == MainTab.SETTINGS,
                            onClick = { onTabChanged(MainTab.SETTINGS) },
                            icon = {
                                Icon(
                                    imageVector = if (activeTab == MainTab.SETTINGS) {
                                        Icons.Filled.Settings
                                    } else {
                                        Icons.Outlined.Settings
                                    },
                                    contentDescription = null,
                                )
                            },
                            label = { Text(stringResource(R.string.nav_settings)) },
                        )
                    }
                }
            },
            floatingActionButton = {
                if (activeTab == MainTab.SAVED_SERVERS) {
                    FloatingActionButton(
                        onClick = onOpenAddServer,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.servers_add_button),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = starColors.panel,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(Modifier.height(12.dp))
                        NavigationRailItem(
                            selected = activeTab == MainTab.SAVED_SERVERS,
                            onClick = { onTabChanged(MainTab.SAVED_SERVERS) },
                            icon = { Icon(Icons.Filled.Bookmark, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_servers)) },
                        )
                        NavigationRailItem(
                            selected = activeTab == MainTab.QUICK_CONNECT,
                            onClick = { onTabChanged(MainTab.QUICK_CONNECT) },
                            icon = { Icon(Icons.Filled.Bolt, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_quick_connect)) },
                        )
                        NavigationRailItem(
                            selected = activeTab == MainTab.SETTINGS,
                            onClick = { onTabChanged(MainTab.SETTINGS) },
                            icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_settings)) },
                        )
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    val phase = serviceState.status.phase
                    val showStatusBanner = phase == ConnectionPhase.CONNECTING ||
                        phase == ConnectionPhase.RECONNECTING ||
                        phase == ConnectionPhase.ERROR ||
                        (phase == ConnectionPhase.DISCONNECTED && !serviceState.status.detail.isNullOrBlank())
                    if (showStatusBanner) {
                        ConnectionStatusBanner(
                            state = serviceState,
                            onCancel = onCancelConnection,
                        )
                    }

                    when (activeTab) {
                        MainTab.SAVED_SERVERS -> SavedServersPage(
                            servers = savedServers,
                            lastSelectedServerId = lastSelectedServerId,
                            onConnect = onConnectToSavedServer,
                            onToggleFavorite = onToggleFavoriteServer,
                            onDuplicate = onDuplicateServer,
                            onEdit = onOpenEditServer,
                            onDelete = onDeleteServer,
                            onAddServer = onOpenAddServer,
                            onShowSnackbar = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                            modifier = Modifier.fillMaxSize(),
                        )

                        MainTab.QUICK_CONNECT -> QuickConnectPage(
                            form = quickForm,
                            onHostChanged = onQuickHostChanged,
                            onPortChanged = onQuickPortChanged,
                            onNoPortChanged = onQuickNoPortChanged,
                            onNicknameChanged = onQuickNicknameChanged,
                            onPasswordChanged = onQuickPasswordChanged,
                            onSaveToListChanged = onQuickSaveToListChanged,
                            onServerNameChanged = onQuickServerNameChanged,
                            onConnect = onQuickConnect,
                            modifier = Modifier.fillMaxSize(),
                        )

                        MainTab.SETTINGS -> SettingsScreen(
                            preferences = userPreferences,
                            suppressionMode = suppressionMode,
                            identityUid = identityUid,
                            onThemeModeChanged = onThemeModeChanged,
                            onAccentPresetChanged = onAccentPresetChanged,
                            onDynamicColorChanged = onDynamicColorChanged,
                            onCompactChannelListChanged = onCompactChannelListChanged,
                            onDefaultNicknameChanged = onDefaultNicknameChanged,
                            onDefaultMicModeChanged = onDefaultMicModeChanged,
                            onVadThresholdChanged = onVadThresholdChanged,
                            onSuppressionModeChanged = onSuppressionModeChanged,
                            onPttHapticChanged = onPttHapticChanged,
                            onSingleTapJoinChanged = onSingleTapJoinChanged,
                            onConfirmChannelSwitchChanged = onConfirmChannelSwitchChanged,
                            onConfirmDisconnectChanged = onConfirmDisconnectChanged,
                            onKeepScreenOnChanged = onKeepScreenOnChanged,
                            onDefaultStreamPresetChanged = onDefaultStreamPresetChanged,
                            onAutoAcceptViewersDefaultChanged = onAutoAcceptViewersDefaultChanged,
                            onVoiceOverlayEnabledChanged = onVoiceOverlayEnabledChanged,
                            onOverlayOnlyInBackgroundChanged = onOverlayOnlyInBackgroundChanged,
                            onOverlayShowPttButtonChanged = onOverlayShowPttButtonChanged,
                            onOverlayOpacityChanged = onOverlayOpacityChanged,
                            onExportIdentity = onExportIdentity,
                            onImportIdentity = onImportIdentity,
                            onRegenerateIdentity = onRegenerateIdentity,
                            onExportBookmarks = onExportBookmarks,
                            onImportBookmarks = onImportBookmarks,
                            onShowFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionStatusBanner(
    state: TeamSpeakServiceState,
    onCancel: () -> Unit,
) {
    val starColors = LocalStarColors.current
    val isError = state.status.phase == ConnectionPhase.ERROR ||
        state.status.phase == ConnectionPhase.DISCONNECTED
    val targetHost = state.serverLabel.orEmpty()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (isError) MaterialTheme.colorScheme.errorContainer else starColors.card,
        border = BorderStroke(
            1.dp,
            if (isError) MaterialTheme.colorScheme.error.copy(alpha = 0.6f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!isError) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when (state.status.phase) {
                        ConnectionPhase.RECONNECTING -> stringResource(R.string.reconnecting_banner_title, targetHost)
                        ConnectionPhase.ERROR -> stringResource(R.string.status_error)
                        ConnectionPhase.DISCONNECTED -> stringResource(R.string.status_disconnected)
                        else -> stringResource(R.string.connecting_banner_title, targetHost)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                state.status.detail?.takeIf { it.isNotBlank() }?.let { detail ->
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            TextButton(onClick = onCancel) {
                Text(
                    text = stringResource(if (isError) R.string.action_close else R.string.action_cancel),
                )
            }
        }
    }
}

@Composable
private fun SavedServersPage(
    servers: List<SavedServer>,
    lastSelectedServerId: String?,
    onConnect: (SavedServer) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onDuplicate: (SavedServer) -> Unit,
    onEdit: (SavedServer) -> Unit,
    onDelete: (String) -> Unit,
    onAddServer: () -> Unit,
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val starColors = LocalStarColors.current
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filtered = remember(servers, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) servers
        else servers.filter {
            it.displayName.lowercase().contains(q) ||
                it.host.lowercase().contains(q) ||
                it.nickname.lowercase().contains(q)
        }
    }

    if (servers.isEmpty()) {
        Box(
            modifier = modifier.padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_starclient_mark),
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                )
                Text(
                    text = stringResource(R.string.servers_empty_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.servers_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(4.dp))
                Button(onClick = onAddServer) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.servers_add_button))
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "search_bar") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = { Text(stringResource(R.string.servers_search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = null)
                        }
                    }
                },
            )
        }

        items(filtered, key = { it.id }) { server ->
            SavedServerCard(
                server = server,
                isLastSelected = server.id == lastSelectedServerId,
                onConnect = { onConnect(server) },
                onToggleFavorite = { onToggleFavorite(server.id) },
                onDuplicate = { onDuplicate(server) },
                onEdit = { onEdit(server) },
                onDelete = { onDelete(server.id) },
                onShowSnackbar = onShowSnackbar,
            )
        }
    }
}

@Composable
private fun SavedServerCard(
    server: SavedServer,
    isLastSelected: Boolean,
    onConnect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDuplicate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onShowSnackbar: (String) -> Unit,
) {
    val starColors = LocalStarColors.current
    val clipboard = LocalClipboardManager.current
    val copiedMsg = stringResource(R.string.action_copied)
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onConnect),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = starColors.card),
        border = BorderStroke(
            width = 1.dp,
            color = if (isLastSelected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            } else {
                starColors.borderSubtle
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isLastSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    starColors.cardElevated
                },
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Dns,
                        contentDescription = null,
                        tint = if (isLastSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = server.name.ifBlank { server.host.ifBlank { stringResource(R.string.server_default_name) } },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (server.password.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = starColors.awayStatus,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }

                LtrText(
                    text = "${server.hostPortDisplay} · ${server.nickname}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                val lastConnText = if (server.lastConnectedAt > 0L) {
                    val rel = DateUtils.getRelativeTimeSpanString(
                        server.lastConnectedAt,
                        System.currentTimeMillis(),
                        DateUtils.MINUTE_IN_MILLIS,
                    ).toString()
                    stringResource(R.string.server_last_connected, rel)
                } else {
                    stringResource(R.string.server_never_connected)
                }
                Text(
                    text = lastConnText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
            }

            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (server.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = stringResource(R.string.server_favorite_toggle),
                    tint = if (server.isFavorite) starColors.awayStatus else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            FilledTonalButton(
                onClick = onConnect,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            }

            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Filled.MoreVert, contentDescription = null)
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_edit)) },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_duplicate)) },
                        leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onDuplicate()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_copy_link)) },
                        leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            clipboard.setText(AnnotatedString(DeepLinkParser.buildUri(server)))
                            onShowSnackbar(copiedMsg)
                        },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickConnectPage(
    form: ConnectionFormState,
    onHostChanged: (String) -> Unit,
    onPortChanged: (String) -> Unit,
    onNoPortChanged: (Boolean) -> Unit,
    onNicknameChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onSaveToListChanged: (Boolean) -> Unit,
    onServerNameChanged: (String) -> Unit,
    onConnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val starColors = LocalStarColors.current
    var showPassword by remember { mutableStateOf(false) }

    val hostError = form.submitted && form.host.trim().isEmpty()
    val portInt = form.port.toIntOrNull()
    val portError = form.submitted && !form.noPort && form.port.isNotBlank() && (portInt == null || portInt !in 1..65535)
    val nickError = form.submitted && form.nickname.trim().length !in 3..30

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = starColors.card),
            border = BorderStroke(1.dp, starColors.borderSubtle),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = form.host,
                        onValueChange = onHostChanged,
                        modifier = Modifier.weight(2f),
                        singleLine = true,
                        label = { Text(stringResource(R.string.field_host)) },
                        placeholder = { LtrText(stringResource(R.string.field_host_hint)) },
                        isError = hostError,
                        supportingText = if (hostError) {
                            { Text(stringResource(R.string.err_host_required)) }
                        } else null,
                    )
                    OutlinedTextField(
                        value = if (form.noPort) "" else form.port,
                        onValueChange = onPortChanged,
                        modifier = Modifier.weight(1f),
                        enabled = !form.noPort,
                        singleLine = true,
                        label = { Text(stringResource(R.string.field_port)) },
                        placeholder = { Text(stringResource(R.string.field_port_auto)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = portError,
                        supportingText = if (portError) {
                            { Text(stringResource(R.string.err_invalid_port)) }
                        } else null,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNoPortChanged(!form.noPort) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = form.noPort,
                        onCheckedChange = onNoPortChanged,
                    )
                    Text(
                        text = stringResource(R.string.field_no_port),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                OutlinedTextField(
                    value = form.nickname,
                    onValueChange = onNicknameChanged,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.field_nickname)) },
                    isError = nickError,
                    supportingText = if (nickError) {
                        { Text(stringResource(R.string.err_invalid_nickname)) }
                    } else null,
                )

                OutlinedTextField(
                    value = form.password,
                    onValueChange = onPasswordChanged,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.field_password)) },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = null,
                            )
                        }
                    },
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSaveToListChanged(!form.saveToList) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = form.saveToList,
                        onCheckedChange = onSaveToListChanged,
                    )
                    Text(
                        text = stringResource(R.string.field_save_to_bookmarks),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                if (form.saveToList) {
                    OutlinedTextField(
                        value = form.serverName,
                        onValueChange = onServerNameChanged,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.field_server_name)) },
                        placeholder = { Text(stringResource(R.string.field_server_name_hint)) },
                    )
                }

                Button(
                    onClick = onConnect,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.action_connect),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ServerEditorDialog(
    initialServer: SavedServer,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (SavedServer, Boolean) -> Unit,
) {
    val starColors = LocalStarColors.current
    var name by remember { mutableStateOf(initialServer.name) }
    var host by remember { mutableStateOf(initialServer.host) }
    var noPort by remember { mutableStateOf(initialServer.port == null) }
    var portText by remember { mutableStateOf(initialServer.port?.toString().orEmpty()) }
    var nickname by remember { mutableStateOf(initialServer.nickname) }
    var password by remember { mutableStateOf(initialServer.password) }
    var showPassword by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<ServerValidationError?>(null) }

    fun buildValidated(): SavedServer? {
        val resolvedPort = if (noPort || portText.isBlank()) {
            null
        } else {
            portText.toIntOrNull() ?: 0
        }
        val candidate = initialServer.copy(
            name = name.trim(),
            host = host.trim(),
            port = resolvedPort,
            nickname = nickname.trim(),
            password = password,
        )
        val err = candidate.validate()
        validationError = err
        return if (err == null) candidate else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = starColors.panel,
        title = {
            Text(
                text = stringResource(if (isNew) R.string.server_new_title else R.string.server_edit_title),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.field_server_name)) },
                    placeholder = { Text(stringResource(R.string.field_server_name_hint)) },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it; validationError = null },
                        singleLine = true,
                        modifier = Modifier.weight(2f),
                        label = { Text(stringResource(R.string.field_host)) },
                        isError = validationError == ServerValidationError.HOST_REQUIRED,
                    )
                    OutlinedTextField(
                        value = if (noPort) "" else portText,
                        onValueChange = {
                            val digits = it.filter(Char::isDigit)
                            portText = digits
                            if (digits.isNotEmpty()) noPort = false
                            validationError = null
                        },
                        enabled = !noPort,
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(R.string.field_port)) },
                        placeholder = { Text(stringResource(R.string.field_port_auto)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = validationError == ServerValidationError.INVALID_PORT,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val next = !noPort
                            noPort = next
                            if (!next && portText.isBlank()) portText = "9987"
                            validationError = null
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = noPort,
                        onCheckedChange = { checked ->
                            noPort = checked
                            if (!checked && portText.isBlank()) portText = "9987"
                            validationError = null
                        },
                    )
                    Text(
                        text = stringResource(R.string.field_no_port),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it; validationError = null },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.field_nickname)) },
                    isError = validationError == ServerValidationError.INVALID_NICKNAME,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.field_password)) },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = null,
                            )
                        }
                    },
                )
                validationError?.let { err ->
                    val errRes = when (err) {
                        ServerValidationError.HOST_REQUIRED -> R.string.err_host_required
                        ServerValidationError.INVALID_PORT -> R.string.err_invalid_port
                        ServerValidationError.INVALID_NICKNAME -> R.string.err_invalid_nickname
                    }
                    Text(
                        text = stringResource(errRes),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { buildValidated()?.let { onSave(it, false) } }) {
                    Text(stringResource(R.string.action_save))
                }
                Button(onClick = { buildValidated()?.let { onSave(it, true) } }) {
                    Text(stringResource(R.string.action_save_and_connect))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
