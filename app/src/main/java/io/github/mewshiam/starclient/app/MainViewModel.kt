package io.github.mewshiam.starclient.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.mewshiam.starclient.app.data.AppPreferences
import io.github.mewshiam.starclient.app.data.DeepLinkParser
import io.github.mewshiam.starclient.app.data.SavedServer
import io.github.mewshiam.starclient.app.data.ServerStore
import io.github.mewshiam.starclient.app.data.UserPreferences
import io.github.mewshiam.starclient.app.identity.IdentityVault
import io.github.mewshiam.starclient.app.service.MicrophoneMode
import io.github.mewshiam.starclient.app.ui.theme.AccentPreset
import io.github.mewshiam.starclient.app.ui.theme.AppThemeMode
import io.github.mewshiam.starclient.protocol.ServerConfig
import io.github.mewshiam.starclient.protocol.StreamPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class MainTab {
    SAVED_SERVERS,
    QUICK_CONNECT,
    SETTINGS,
}

data class ConnectionFormState(
    val host: String = "",
    val port: String = "9987",
    val noPort: Boolean = false,
    val nickname: String = UserPreferences.DEFAULT_NICKNAME,
    val password: String = "",
    val saveToList: Boolean = true,
    val serverName: String = "",
    val submitted: Boolean = false,
) {
    fun toServerConfigOrNull(): ServerConfig? {
        val resolvedPort = if (noPort || port.isBlank()) {
            null
        } else {
            port.toIntOrNull() ?: return null
        }
        val config = ServerConfig(
            host = host,
            port = resolvedPort,
            nickname = nickname,
            password = password,
            displayName = serverName.trim(),
        ).normalized()
        return config.takeIf { it.validationError() == null }
    }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val serverStore = ServerStore(application)
    private val appPreferences = AppPreferences(application)
    private val identityVault = IdentityVault(application)

    val savedServers: StateFlow<List<SavedServer>> = serverStore.servers
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    val lastSelectedServerId: StateFlow<String?> = serverStore.lastSelectedServerId
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null,
        )

    val userPreferences: StateFlow<UserPreferences> = appPreferences.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences(),
        )

    private val mutableActiveTab = MutableStateFlow(MainTab.SAVED_SERVERS)
    val activeTab: StateFlow<MainTab> = mutableActiveTab.asStateFlow()

    private val mutableQuickForm = MutableStateFlow(ConnectionFormState())
    val quickForm: StateFlow<ConnectionFormState> = mutableQuickForm.asStateFlow()

    private val mutableEditingServer = MutableStateFlow<SavedServer?>(null)
    val editingServer: StateFlow<SavedServer?> = mutableEditingServer.asStateFlow()

    private val mutableIsCreatingNew = MutableStateFlow(false)
    val isCreatingNew: StateFlow<Boolean> = mutableIsCreatingNew.asStateFlow()

    private val mutableIdentityUid = MutableStateFlow("")
    val identityUid: StateFlow<String> = mutableIdentityUid.asStateFlow()

    init {
        viewModelScope.launch {
            val prefs = appPreferences.preferences.first()
            mutableQuickForm.update { current ->
                if (current.host.isBlank() && current.nickname == UserPreferences.DEFAULT_NICKNAME) {
                    current.copy(nickname = prefs.defaultNickname)
                } else {
                    current
                }
            }
            mutableIdentityUid.value = identityVault.getUniqueId()
        }
    }

    fun setActiveTab(tab: MainTab) {
        mutableActiveTab.value = tab
    }

    fun openAddServerDialog() {
        val defaultNickname = quickForm.value.nickname.ifBlank { userPreferences.value.defaultNickname }
        mutableEditingServer.value = SavedServer(
            id = UUID.randomUUID().toString(),
            name = "",
            host = "",
            port = 9987,
            nickname = defaultNickname,
            password = "",
        )
        mutableIsCreatingNew.value = true
    }

    fun openEditServerDialog(server: SavedServer) {
        mutableEditingServer.value = server
        mutableIsCreatingNew.value = false
    }

    fun dismissEditorDialog() {
        mutableEditingServer.value = null
        mutableIsCreatingNew.value = false
    }

    fun saveEditingServer(server: SavedServer, connectImmediately: Boolean = false): ServerConfig? {
        if (server.validate() != null) return null

        viewModelScope.launch {
            serverStore.saveServer(server)
            if (connectImmediately) {
                serverStore.recordConnected(server.id)
            }
        }
        mutableEditingServer.value = null
        mutableIsCreatingNew.value = false

        return if (connectImmediately) server.toServerConfig() else null
    }

    fun toggleFavoriteServer(serverId: String) {
        viewModelScope.launch { serverStore.toggleFavorite(serverId) }
    }

    fun duplicateServer(server: SavedServer) {
        viewModelScope.launch {
            serverStore.saveServer(
                server.copy(
                    id = UUID.randomUUID().toString(),
                    name = if (server.name.isNotBlank()) "${server.name} (Copy)" else server.host,
                    isFavorite = false,
                    lastConnectedAt = 0L,
                ),
            )
        }
    }

    fun deleteServer(serverId: String) {
        viewModelScope.launch { serverStore.deleteServer(serverId) }
    }

    fun connectToSavedServer(server: SavedServer): ServerConfig {
        viewModelScope.launch { serverStore.recordConnected(server.id) }
        return server.toServerConfig()
    }

    fun applyDeepLink(uriString: String?) {
        val parsed = DeepLinkParser.parse(uriString, userPreferences.value.defaultNickname) ?: return
        mutableQuickForm.update {
            it.copy(
                host = parsed.config.host,
                port = parsed.config.port?.toString().orEmpty(),
                noPort = parsed.config.port == null,
                nickname = parsed.config.nickname,
                password = parsed.config.password,
                submitted = false,
            )
        }
        mutableActiveTab.value = MainTab.QUICK_CONNECT
    }

    fun setQuickHost(value: String) = updateQuick { copy(host = value, submitted = false) }
    fun setQuickPort(value: String) = updateQuick {
        val digits = value.filter(Char::isDigit)
        copy(
            port = digits,
            noPort = if (digits.isNotEmpty()) false else noPort,
            submitted = false,
        )
    }

    fun setQuickNoPort(enabled: Boolean) = updateQuick {
        copy(
            noPort = enabled,
            port = if (!enabled && port.isBlank()) "9987" else port,
            submitted = false,
        )
    }
    fun setQuickNickname(value: String) = updateQuick { copy(nickname = value, submitted = false) }
    fun setQuickPassword(value: String) = updateQuick { copy(password = value, submitted = false) }
    fun setQuickSaveToList(value: Boolean) = updateQuick { copy(saveToList = value) }
    fun setQuickServerName(value: String) = updateQuick { copy(serverName = value) }

    fun submitQuickConnect(): ServerConfig? {
        mutableQuickForm.update { it.copy(submitted = true) }
        val current = mutableQuickForm.value
        val config = current.toServerConfigOrNull() ?: return null

        if (current.saveToList) {
            val newServer = SavedServer(
                name = current.serverName.trim(),
                host = config.host,
                port = config.port,
                nickname = config.nickname,
                password = config.password,
                lastConnectedAt = System.currentTimeMillis(),
            )
            viewModelScope.launch { serverStore.saveServer(newServer) }
        }
        return config
    }

    private inline fun updateQuick(transform: ConnectionFormState.() -> ConnectionFormState) {
        mutableQuickForm.update { it.transform() }
    }

    fun setThemeMode(mode: AppThemeMode) = viewModelScope.launch { appPreferences.setThemeMode(mode) }
    fun setAccentPreset(preset: AccentPreset) = viewModelScope.launch { appPreferences.setAccentPreset(preset) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { appPreferences.setDynamicColor(enabled) }
    fun setCompactChannelList(enabled: Boolean) = viewModelScope.launch { appPreferences.setCompactChannelList(enabled) }
    fun setDefaultNickname(nickname: String) = viewModelScope.launch { appPreferences.setDefaultNickname(nickname) }
    fun setDefaultMicMode(mode: MicrophoneMode) = viewModelScope.launch { appPreferences.setDefaultMicMode(mode) }
    fun setVadThreshold(threshold: Float) = viewModelScope.launch { appPreferences.setVadThreshold(threshold) }
    fun setPttHapticFeedback(enabled: Boolean) = viewModelScope.launch { appPreferences.setPttHapticFeedback(enabled) }
    fun setSingleTapJoinChannel(enabled: Boolean) = viewModelScope.launch { appPreferences.setSingleTapJoinChannel(enabled) }
    fun setConfirmChannelSwitchWhenOccupied(enabled: Boolean) = viewModelScope.launch {
        appPreferences.setConfirmChannelSwitchWhenOccupied(enabled)
    }
    fun setConfirmDisconnect(enabled: Boolean) = viewModelScope.launch { appPreferences.setConfirmDisconnect(enabled) }
    fun setKeepScreenOnWhenStreaming(enabled: Boolean) = viewModelScope.launch {
        appPreferences.setKeepScreenOnWhenStreaming(enabled)
    }
    fun setDefaultStreamPreset(preset: StreamPreset) = viewModelScope.launch { appPreferences.setDefaultStreamPreset(preset) }
    fun setAutoAcceptViewersDefault(enabled: Boolean) = viewModelScope.launch {
        appPreferences.setAutoAcceptViewersDefault(enabled)
    }
    fun setVoiceOverlayEnabled(enabled: Boolean) = viewModelScope.launch {
        appPreferences.setVoiceOverlayEnabled(enabled)
    }
    fun setOverlayOnlyInBackground(enabled: Boolean) = viewModelScope.launch {
        appPreferences.setOverlayOnlyInBackground(enabled)
    }
    fun setOverlayShowPttButton(enabled: Boolean) = viewModelScope.launch {
        appPreferences.setOverlayShowPttButton(enabled)
    }
    fun setOverlayOpacity(opacity: Float) = viewModelScope.launch {
        appPreferences.setOverlayOpacity(opacity)
    }

    suspend fun exportIdentity(): String = identityVault.exportMaterial()

    suspend fun importIdentity(material: String): Boolean {
        val ok = identityVault.importMaterial(material)
        if (ok) mutableIdentityUid.value = identityVault.getUniqueId()
        return ok
    }

    suspend fun regenerateIdentity(): String {
        val mat = identityVault.regenerate()
        mutableIdentityUid.value = identityVault.getUniqueId()
        return mat
    }

    suspend fun exportBookmarksJson(): String = serverStore.exportJson()

    suspend fun importBookmarksJson(json: String): Int = serverStore.importJson(json)
}
