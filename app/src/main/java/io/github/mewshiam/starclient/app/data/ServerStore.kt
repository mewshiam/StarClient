package io.github.mewshiam.starclient.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.serverDataStore by preferencesDataStore(name = "starclient_servers")
private val savedServersKey = stringPreferencesKey("saved_servers_json")
private val lastSelectedServerIdKey = stringPreferencesKey("last_selected_server_id")

class ServerStore(private val context: Context) {

    val servers: Flow<List<SavedServer>> = context.serverDataStore.data
        .catch { error ->
            if (error is IOException) {
                System.err.println("STAR_STORE: failed to read saved servers: ${error.message}")
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { preferences ->
            val json = preferences[savedServersKey]
            SavedServerSerializer.deserialize(json)
                .sortedWith(
                    compareByDescending<SavedServer> { it.isFavorite }
                        .thenByDescending { it.lastConnectedAt },
                )
        }

    val lastSelectedServerId: Flow<String?> = context.serverDataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { preferences -> preferences[lastSelectedServerIdKey] }

    suspend fun saveServer(server: SavedServer) {
        context.serverDataStore.edit { preferences ->
            val currentList = SavedServerSerializer.deserialize(preferences[savedServersKey]).toMutableList()
            val existingIndex = currentList.indexOfFirst { it.id == server.id }
            if (existingIndex >= 0) {
                currentList[existingIndex] = server
            } else {
                currentList.add(server)
            }
            preferences[savedServersKey] = SavedServerSerializer.serialize(currentList)
            preferences[lastSelectedServerIdKey] = server.id
        }
    }

    suspend fun toggleFavorite(serverId: String) {
        context.serverDataStore.edit { preferences ->
            val currentList = SavedServerSerializer.deserialize(preferences[savedServersKey]).toMutableList()
            val index = currentList.indexOfFirst { it.id == serverId }
            if (index >= 0) {
                currentList[index] = currentList[index].copy(isFavorite = !currentList[index].isFavorite)
                preferences[savedServersKey] = SavedServerSerializer.serialize(currentList)
            }
        }
    }

    suspend fun deleteServer(serverId: String) {
        context.serverDataStore.edit { preferences ->
            val currentList = SavedServerSerializer.deserialize(preferences[savedServersKey]).toMutableList()
            currentList.removeAll { it.id == serverId }
            preferences[savedServersKey] = SavedServerSerializer.serialize(currentList)
            if (preferences[lastSelectedServerIdKey] == serverId) {
                preferences[lastSelectedServerIdKey] = currentList.firstOrNull()?.id ?: ""
            }
        }
    }

    suspend fun setLastSelectedServerId(serverId: String) {
        context.serverDataStore.edit { preferences ->
            preferences[lastSelectedServerIdKey] = serverId
        }
    }

    suspend fun recordConnected(serverId: String) {
        context.serverDataStore.edit { preferences ->
            val currentList = SavedServerSerializer.deserialize(preferences[savedServersKey]).toMutableList()
            val existingIndex = currentList.indexOfFirst { it.id == serverId }
            if (existingIndex >= 0) {
                currentList[existingIndex] = currentList[existingIndex].copy(
                    lastConnectedAt = System.currentTimeMillis(),
                )
                preferences[savedServersKey] = SavedServerSerializer.serialize(currentList)
            }
            preferences[lastSelectedServerIdKey] = serverId
        }
    }

    suspend fun exportJson(): String {
        val raw = context.serverDataStore.data.first()[savedServersKey]
        return SavedServerSerializer.serialize(SavedServerSerializer.deserialize(raw))
    }

    suspend fun importJson(json: String): Int {
        val imported = SavedServerSerializer.deserialize(json)
        if (imported.isEmpty()) return 0
        context.serverDataStore.edit { preferences ->
            val current = SavedServerSerializer.deserialize(preferences[savedServersKey]).toMutableList()
            var added = 0
            for (srv in imported) {
                val duplicate = current.any {
                    it.host.equals(srv.host, ignoreCase = true) && it.port == srv.port
                }
                if (!duplicate) {
                    current.add(srv.copy(id = java.util.UUID.randomUUID().toString()))
                    added++
                }
            }
            preferences[savedServersKey] = SavedServerSerializer.serialize(current)
        }
        return imported.size
    }
}
