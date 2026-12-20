package io.github.mewshiam.starclient.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.mewshiam.starclient.app.service.MicrophoneMode
import io.github.mewshiam.starclient.app.ui.theme.AccentPreset
import io.github.mewshiam.starclient.app.ui.theme.AppThemeMode
import io.github.mewshiam.starclient.protocol.StreamPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.appPreferencesDataStore by preferencesDataStore(name = "starclient_settings")

data class UserPreferences(
    val themeMode: AppThemeMode = AppThemeMode.TS6_DARK,
    val accentPreset: AccentPreset = AccentPreset.TS_BLUE,
    val dynamicColor: Boolean = false,
    val compactChannelList: Boolean = false,
    val defaultNickname: String = DEFAULT_NICKNAME,
    val defaultMicMode: MicrophoneMode = MicrophoneMode.PUSH_TO_TALK,
    val vadThreshold: Float = DEFAULT_VAD_THRESHOLD,
    val pttHapticFeedback: Boolean = true,
    val singleTapJoinChannel: Boolean = false,
    val confirmChannelSwitchWhenOccupied: Boolean = true,
    val confirmDisconnect: Boolean = true,
    val keepScreenOnWhenStreaming: Boolean = true,
    val defaultStreamPreset: StreamPreset = StreamPreset.BALANCED_720P_30,
    val autoAcceptViewersDefault: Boolean = true,
    val voiceOverlayEnabled: Boolean = false,
    val overlayOnlyInBackground: Boolean = true,
    val overlayShowPttButton: Boolean = true,
    val overlayOpacity: Float = DEFAULT_OVERLAY_OPACITY,
) {
    companion object {
        const val DEFAULT_NICKNAME = "StarClient"
        const val DEFAULT_VAD_THRESHOLD = 0.35f
        const val DEFAULT_OVERLAY_OPACITY = 0.92f
    }
}

class AppPreferences(private val context: Context) {
    val preferences: Flow<UserPreferences> = context.appPreferencesDataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { prefs ->
            UserPreferences(
                themeMode = prefs[KEY_THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                    ?: AppThemeMode.TS6_DARK,
                accentPreset = prefs[KEY_ACCENT_PRESET]?.let { runCatching { AccentPreset.valueOf(it) }.getOrNull() }
                    ?: AccentPreset.TS_BLUE,
                dynamicColor = prefs[KEY_DYNAMIC_COLOR] ?: false,
                compactChannelList = prefs[KEY_COMPACT_CHANNELS] ?: false,
                defaultNickname = prefs[KEY_DEFAULT_NICKNAME]?.takeIf { it.isNotBlank() }
                    ?: UserPreferences.DEFAULT_NICKNAME,
                defaultMicMode = prefs[KEY_DEFAULT_MIC_MODE]?.let { runCatching { MicrophoneMode.valueOf(it) }.getOrNull() }
                    ?: MicrophoneMode.PUSH_TO_TALK,
                vadThreshold = (prefs[KEY_VAD_THRESHOLD] ?: UserPreferences.DEFAULT_VAD_THRESHOLD)
                    .coerceIn(0.05f, 0.90f),
                pttHapticFeedback = prefs[KEY_PTT_HAPTICS] ?: true,
                singleTapJoinChannel = prefs[KEY_SINGLE_TAP_JOIN] ?: false,
                confirmChannelSwitchWhenOccupied = prefs[KEY_CONFIRM_CHANNEL_SWITCH] ?: true,
                confirmDisconnect = prefs[KEY_CONFIRM_DISCONNECT] ?: true,
                keepScreenOnWhenStreaming = prefs[KEY_KEEP_SCREEN_ON] ?: true,
                defaultStreamPreset = prefs[KEY_DEFAULT_STREAM_PRESET]?.let {
                    runCatching { StreamPreset.valueOf(it) }.getOrNull()
                } ?: StreamPreset.BALANCED_720P_30,
                autoAcceptViewersDefault = prefs[KEY_AUTO_ACCEPT_VIEWERS] ?: true,
                voiceOverlayEnabled = prefs[KEY_VOICE_OVERLAY_ENABLED] ?: false,
                overlayOnlyInBackground = prefs[KEY_OVERLAY_ONLY_BACKGROUND] ?: true,
                overlayShowPttButton = prefs[KEY_OVERLAY_PTT_BUTTON] ?: true,
                overlayOpacity = (prefs[KEY_OVERLAY_OPACITY] ?: UserPreferences.DEFAULT_OVERLAY_OPACITY)
                    .coerceIn(0.45f, 1.0f),
            )
        }

    suspend fun setThemeMode(mode: AppThemeMode) = edit { it[KEY_THEME_MODE] = mode.name }
    suspend fun setAccentPreset(preset: AccentPreset) = edit { it[KEY_ACCENT_PRESET] = preset.name }
    suspend fun setDynamicColor(enabled: Boolean) = edit { it[KEY_DYNAMIC_COLOR] = enabled }
    suspend fun setCompactChannelList(enabled: Boolean) = edit { it[KEY_COMPACT_CHANNELS] = enabled }
    suspend fun setDefaultNickname(nickname: String) = edit {
        it[KEY_DEFAULT_NICKNAME] = nickname.trim().ifBlank { UserPreferences.DEFAULT_NICKNAME }
    }
    suspend fun setDefaultMicMode(mode: MicrophoneMode) = edit { it[KEY_DEFAULT_MIC_MODE] = mode.name }
    suspend fun setVadThreshold(threshold: Float) = edit {
        it[KEY_VAD_THRESHOLD] = threshold.coerceIn(0.05f, 0.90f)
    }
    suspend fun setPttHapticFeedback(enabled: Boolean) = edit { it[KEY_PTT_HAPTICS] = enabled }
    suspend fun setSingleTapJoinChannel(enabled: Boolean) = edit { it[KEY_SINGLE_TAP_JOIN] = enabled }
    suspend fun setConfirmChannelSwitchWhenOccupied(enabled: Boolean) = edit {
        it[KEY_CONFIRM_CHANNEL_SWITCH] = enabled
    }
    suspend fun setConfirmDisconnect(enabled: Boolean) = edit { it[KEY_CONFIRM_DISCONNECT] = enabled }
    suspend fun setKeepScreenOnWhenStreaming(enabled: Boolean) = edit { it[KEY_KEEP_SCREEN_ON] = enabled }
    suspend fun setDefaultStreamPreset(preset: StreamPreset) = edit { it[KEY_DEFAULT_STREAM_PRESET] = preset.name }
    suspend fun setAutoAcceptViewersDefault(enabled: Boolean) = edit { it[KEY_AUTO_ACCEPT_VIEWERS] = enabled }
    suspend fun setVoiceOverlayEnabled(enabled: Boolean) = edit { it[KEY_VOICE_OVERLAY_ENABLED] = enabled }
    suspend fun setOverlayOnlyInBackground(enabled: Boolean) = edit { it[KEY_OVERLAY_ONLY_BACKGROUND] = enabled }
    suspend fun setOverlayShowPttButton(enabled: Boolean) = edit { it[KEY_OVERLAY_PTT_BUTTON] = enabled }
    suspend fun setOverlayOpacity(opacity: Float) = edit {
        it[KEY_OVERLAY_OPACITY] = opacity.coerceIn(0.45f, 1.0f)
    }

    private suspend inline fun edit(
        crossinline block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit,
    ) {
        context.appPreferencesDataStore.edit { block(it) }
    }

    private companion object {
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val KEY_COMPACT_CHANNELS = booleanPreferencesKey("compact_channels")
        val KEY_DEFAULT_NICKNAME = stringPreferencesKey("default_nickname")
        val KEY_DEFAULT_MIC_MODE = stringPreferencesKey("default_mic_mode")
        val KEY_VAD_THRESHOLD = floatPreferencesKey("vad_threshold")
        val KEY_PTT_HAPTICS = booleanPreferencesKey("ptt_haptics")
        val KEY_SINGLE_TAP_JOIN = booleanPreferencesKey("single_tap_join")
        val KEY_CONFIRM_CHANNEL_SWITCH = booleanPreferencesKey("confirm_channel_switch")
        val KEY_CONFIRM_DISCONNECT = booleanPreferencesKey("confirm_disconnect")
        val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val KEY_DEFAULT_STREAM_PRESET = stringPreferencesKey("default_stream_preset")
        val KEY_AUTO_ACCEPT_VIEWERS = booleanPreferencesKey("auto_accept_viewers")
        val KEY_VOICE_OVERLAY_ENABLED = booleanPreferencesKey("voice_overlay_enabled")
        val KEY_OVERLAY_ONLY_BACKGROUND = booleanPreferencesKey("overlay_only_background")
        val KEY_OVERLAY_PTT_BUTTON = booleanPreferencesKey("overlay_ptt_button")
        val KEY_OVERLAY_OPACITY = floatPreferencesKey("overlay_opacity")
    }
}
