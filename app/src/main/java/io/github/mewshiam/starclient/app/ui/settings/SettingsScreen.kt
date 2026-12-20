package io.github.mewshiam.starclient.app.ui.settings

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.mewshiam.starclient.app.BuildConfig
import io.github.mewshiam.starclient.app.R
import io.github.mewshiam.starclient.app.data.UserPreferences
import io.github.mewshiam.starclient.app.i18n.AppLanguage
import io.github.mewshiam.starclient.app.i18n.LocaleManager
import io.github.mewshiam.starclient.app.service.MicrophoneMode
import io.github.mewshiam.starclient.app.ui.components.LtrText
import io.github.mewshiam.starclient.app.ui.components.descriptionRes
import io.github.mewshiam.starclient.app.ui.components.labelRes
import io.github.mewshiam.starclient.app.ui.theme.AccentPreset
import io.github.mewshiam.starclient.app.ui.theme.AppThemeMode
import io.github.mewshiam.starclient.app.ui.theme.LocalStarColors
import io.github.mewshiam.starclient.audio.opus.SuppressionMode
import io.github.mewshiam.starclient.protocol.StreamPreset
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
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
    onShowFeedback: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val starColors = LocalStarColors.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showMicModeDialog by remember { mutableStateOf(false) }
    var showSuppressionDialog by remember { mutableStateOf(false) }
    var showStreamPresetDialog by remember { mutableStateOf(false) }
    var showNicknameDialog by remember { mutableStateOf(false) }
    var showImportIdentityDialog by remember { mutableStateOf(false) }
    var showRegenerateConfirm by remember { mutableStateOf(false) }
    var showImportBookmarksDialog by remember { mutableStateOf(false) }
    var showAboutLicensesDialog by remember { mutableStateOf(false) }
    var importedFeedbackId by remember { mutableIntStateOf(0) }
    var importedBookmarksCount by remember { mutableStateOf<Int?>(null) }

    importedBookmarksCount?.let { count ->
        val feedbackMessage = stringResource(R.string.settings_bookmarks_imported, count)
        LaunchedEffect(importedFeedbackId) {
            onShowFeedback(feedbackMessage)
            importedBookmarksCount = null
        }
    }

    val currentLanguage = remember { LocaleManager.currentLanguage() }
    val copiedText = stringResource(R.string.action_copied)

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Appearance
        item {
            SettingsGroupCard(
                title = stringResource(R.string.settings_section_appearance),
                icon = Icons.Filled.Palette,
            ) {
                SettingsRowItem(
                    title = stringResource(R.string.settings_theme_mode),
                    subtitle = stringResource(preferences.themeMode.labelRes()),
                    onClick = { showThemeDialog = true },
                )
                HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_accent_color),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AccentPreset.entries.forEach { preset ->
                            val selected = preset == preferences.accentPreset && !preferences.dynamicColor
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(preset.swatch)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else starColors.borderSubtle,
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        if (preferences.dynamicColor) onDynamicColorChanged(false)
                                        onAccentPresetChanged(preset)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                    SettingsSwitchItem(
                        title = stringResource(R.string.settings_dynamic_color),
                        subtitle = stringResource(R.string.settings_dynamic_color_desc),
                        checked = preferences.dynamicColor,
                        onCheckedChange = onDynamicColorChanged,
                    )
                }
                HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_compact_channels),
                    subtitle = stringResource(R.string.settings_compact_channels_desc),
                    checked = preferences.compactChannelList,
                    onCheckedChange = onCompactChannelListChanged,
                )
            }
        }

        // Language & Region
        item {
            SettingsGroupCard(
                title = stringResource(R.string.settings_section_language),
                icon = Icons.Filled.Language,
            ) {
                SettingsRowItem(
                    title = stringResource(R.string.settings_language),
                    subtitle = "${currentLanguage.nativeLabel} · ${stringResource(R.string.settings_language_desc)}",
                    onClick = { showLanguageDialog = true },
                )
            }
        }

        // Audio & Voice
        item {
            SettingsGroupCard(
                title = stringResource(R.string.settings_section_audio),
                icon = Icons.Filled.Tune,
            ) {
                SettingsRowItem(
                    title = stringResource(R.string.settings_default_nickname),
                    subtitle = preferences.defaultNickname,
                    onClick = { showNicknameDialog = true },
                )
                HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                SettingsRowItem(
                    title = stringResource(R.string.settings_default_mic_mode),
                    subtitle = stringResource(preferences.defaultMicMode.labelRes()),
                    onClick = { showMicModeDialog = true },
                )
                HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                SettingsRowItem(
                    title = stringResource(R.string.suppression_label),
                    subtitle = stringResource(suppressionMode.labelRes()),
                    onClick = { showSuppressionDialog = true },
                )
                HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                var sliderVad by remember(preferences.vadThreshold) { mutableFloatStateOf(preferences.vadThreshold) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.vad_threshold_label),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        LtrText(
                            text = "${(sliderVad * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = sliderVad,
                        onValueChange = { sliderVad = it },
                        onValueChangeFinished = { onVadThresholdChanged(sliderVad) },
                        valueRange = 0.05f..0.90f,
                    )
                }
                HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_ptt_haptics),
                    subtitle = stringResource(R.string.settings_ptt_haptics_desc),
                    checked = preferences.pttHapticFeedback,
                    onCheckedChange = onPttHapticChanged,
                )
            }
        }

        // Behavior & Streaming
        item {
            SettingsGroupCard(
                title = stringResource(R.string.settings_section_behavior),
                icon = Icons.Filled.Videocam,
            ) {
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_single_tap_join),
                    subtitle = stringResource(R.string.settings_single_tap_join_desc),
                    checked = preferences.singleTapJoinChannel,
                    onCheckedChange = onSingleTapJoinChanged,
                )
                HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_confirm_channel_switch),
                    subtitle = stringResource(R.string.settings_confirm_channel_switch_desc),
                    checked = preferences.confirmChannelSwitchWhenOccupied,
                    onCheckedChange = onConfirmChannelSwitchChanged,
                )
                HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_confirm_disconnect),
                    subtitle = null,
                    checked = preferences.confirmDisconnect,
                    onCheckedChange = onConfirmDisconnectChanged,
                )
                HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_keep_screen_on),
                    subtitle = null,
                    checked = preferences.keepScreenOnWhenStreaming,
                    onCheckedChange = onKeepScreenOnChanged,
                )
                HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                SettingsRowItem(
                    title = stringResource(R.string.settings_default_stream_preset),
                    subtitle = "${preferences.defaultStreamPreset.title} · ${stringResource(preferences.defaultStreamPreset.descriptionRes())}",
                    onClick = { showStreamPresetDialog = true },
                )
                HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_auto_accept_viewers),
                    subtitle = null,
                    checked = preferences.autoAcceptViewersDefault,
                    onCheckedChange = onAutoAcceptViewersDefaultChanged,
                )
            }
        }

        // Discord-style Voice Overlay
        item {
            val hasOverlayPermission = Settings.canDrawOverlays(context)
            SettingsGroupCard(
                title = stringResource(R.string.settings_section_overlay),
                icon = Icons.Filled.RecordVoiceOver,
            ) {
                SettingsSwitchItem(
                    title = stringResource(R.string.settings_voice_overlay_enable),
                    subtitle = stringResource(
                        if (hasOverlayPermission) {
                            R.string.settings_voice_overlay_desc
                        } else {
                            R.string.settings_voice_overlay_permission_hint
                        },
                    ),
                    checked = preferences.voiceOverlayEnabled && hasOverlayPermission,
                    onCheckedChange = onVoiceOverlayEnabledChanged,
                )
                if (preferences.voiceOverlayEnabled && hasOverlayPermission) {
                    HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                    SettingsSwitchItem(
                        title = stringResource(R.string.settings_overlay_only_background),
                        subtitle = stringResource(R.string.settings_overlay_only_background_desc),
                        checked = preferences.overlayOnlyInBackground,
                        onCheckedChange = onOverlayOnlyInBackgroundChanged,
                    )
                    HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                    SettingsSwitchItem(
                        title = stringResource(R.string.settings_overlay_ptt_button),
                        subtitle = stringResource(R.string.settings_overlay_ptt_button_desc),
                        checked = preferences.overlayShowPttButton,
                        onCheckedChange = onOverlayShowPttButtonChanged,
                    )
                    HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                    var sliderOpacity by remember(preferences.overlayOpacity) {
                        mutableFloatStateOf(preferences.overlayOpacity)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.settings_overlay_opacity),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            LtrText(
                                text = "${(sliderOpacity * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = sliderOpacity,
                            onValueChange = { sliderOpacity = it },
                            onValueChangeFinished = { onOverlayOpacityChanged(sliderOpacity) },
                            valueRange = 0.45f..1.0f,
                        )
                    }
                }
            }
        }

        // Identity & Backups
        item {
            SettingsGroupCard(
                title = stringResource(R.string.settings_section_identity),
                icon = Icons.Filled.Key,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (identityUid.isNotBlank()) {
                                clipboard.setText(AnnotatedString(identityUid))
                                onShowFeedback(copiedText)
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_identity_uid),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        LtrText(
                            text = identityUid.ifBlank { "…" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val exported = onExportIdentity()
                                clipboard.setText(AnnotatedString(exported))
                                onShowFeedback(copiedText)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_identity_export), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showImportIdentityDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_identity_import), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val json = onExportBookmarks()
                                clipboard.setText(AnnotatedString(json))
                                onShowFeedback(copiedText)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.settings_bookmarks_export), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showImportBookmarksDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.settings_bookmarks_import), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                HorizontalDivider(color = starColors.borderSubtle.copy(alpha = 0.6f))
                SettingsRowItem(
                    title = stringResource(R.string.settings_identity_regenerate),
                    subtitle = null,
                    titleColor = MaterialTheme.colorScheme.error,
                    onClick = { showRegenerateConfirm = true },
                )
            }
        }

        // About
        item {
            SettingsGroupCard(
                title = stringResource(R.string.settings_section_about),
                icon = Icons.Outlined.Info,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_starclient_mark),
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        LtrText(
                            text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(onClick = { showAboutLicensesDialog = true }) {
                        Text(stringResource(R.string.about_credits_title), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    // Dialogs
    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = starColors.panel,
            title = { Text(stringResource(R.string.settings_language), fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AppLanguage.entries.forEach { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showLanguageDialog = false
                                    LocaleManager.setLanguage(lang)
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = lang == currentLanguage,
                                onClick = {
                                    showLanguageDialog = false
                                    LocaleManager.setLanguage(lang)
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = lang.nativeLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            if (lang.isRtl) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    LtrText(
                                        text = "RTL",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = starColors.panel,
            title = { Text(stringResource(R.string.settings_theme_mode), fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    AppThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onThemeModeChanged(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = mode == preferences.themeMode,
                                onClick = {
                                    onThemeModeChanged(mode)
                                    showThemeDialog = false
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(mode.labelRes()), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }

    if (showMicModeDialog) {
        AlertDialog(
            onDismissRequest = { showMicModeDialog = false },
            containerColor = starColors.panel,
            title = { Text(stringResource(R.string.settings_default_mic_mode), fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    MicrophoneMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDefaultMicModeChanged(mode)
                                    showMicModeDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = mode == preferences.defaultMicMode,
                                onClick = {
                                    onDefaultMicModeChanged(mode)
                                    showMicModeDialog = false
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(mode.labelRes()), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMicModeDialog = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }

    if (showSuppressionDialog) {
        AlertDialog(
            onDismissRequest = { showSuppressionDialog = false },
            containerColor = starColors.panel,
            title = { Text(stringResource(R.string.suppression_label), fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    SuppressionMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSuppressionModeChanged(mode)
                                    showSuppressionDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = mode == suppressionMode,
                                onClick = {
                                    onSuppressionModeChanged(mode)
                                    showSuppressionDialog = false
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(mode.labelRes()), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSuppressionDialog = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }

    if (showStreamPresetDialog) {
        AlertDialog(
            onDismissRequest = { showStreamPresetDialog = false },
            containerColor = starColors.panel,
            title = { Text(stringResource(R.string.settings_default_stream_preset), fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    StreamPreset.entries.forEach { preset ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDefaultStreamPresetChanged(preset)
                                    showStreamPresetDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = preset == preferences.defaultStreamPreset,
                                onClick = {
                                    onDefaultStreamPresetChanged(preset)
                                    showStreamPresetDialog = false
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                LtrText(preset.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    stringResource(preset.descriptionRes()),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showStreamPresetDialog = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }

    if (showNicknameDialog) {
        var nick by remember { mutableStateOf(preferences.defaultNickname) }
        AlertDialog(
            onDismissRequest = { showNicknameDialog = false },
            containerColor = starColors.panel,
            title = { Text(stringResource(R.string.settings_default_nickname), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = nick,
                    onValueChange = { nick = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.field_nickname)) },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nick.trim().length in 3..30) {
                            onDefaultNicknameChanged(nick.trim())
                            showNicknameDialog = false
                        }
                    },
                    enabled = nick.trim().length in 3..30,
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNicknameDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (showImportIdentityDialog) {
        var input by remember { mutableStateOf("") }
        val okMsg = stringResource(R.string.settings_identity_import_success)
        val badMsg = stringResource(R.string.settings_identity_import_invalid)
        AlertDialog(
            onDismissRequest = { showImportIdentityDialog = false },
            containerColor = starColors.panel,
            title = { Text(stringResource(R.string.settings_identity_import), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 5,
                    placeholder = { Text(stringResource(R.string.settings_identity_import_hint)) },
                )
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        val ok = onImportIdentity(input)
                        showImportIdentityDialog = false
                        onShowFeedback(if (ok) okMsg else badMsg)
                    }
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showImportIdentityDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (showRegenerateConfirm) {
        AlertDialog(
            onDismissRequest = { showRegenerateConfirm = false },
            containerColor = starColors.panel,
            title = { Text(stringResource(R.string.settings_identity_regenerate), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.settings_identity_regenerate_warn)) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showRegenerateConfirm = false
                        scope.launch { onRegenerateIdentity() }
                    },
                ) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showRegenerateConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (showImportBookmarksDialog) {
        var json by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportBookmarksDialog = false },
            containerColor = starColors.panel,
            title = { Text(stringResource(R.string.settings_bookmarks_import), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = json,
                    onValueChange = { json = it },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 6,
                    placeholder = { Text(stringResource(R.string.settings_bookmarks_import_hint)) },
                )
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        val count = onImportBookmarks(json)
                        showImportBookmarksDialog = false
                        importedFeedbackId += 1
                        importedBookmarksCount = count
                    }
                }) { Text(stringResource(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showImportBookmarksDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (showAboutLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showAboutLicensesDialog = false },
            containerColor = starColors.panel,
            title = { Text(stringResource(R.string.about_credits_title), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = stringResource(R.string.about_credits_body),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutLicensesDialog = false }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit,
) {
    val starColors = LocalStarColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = starColors.card),
            border = BorderStroke(1.dp, starColors.borderSubtle),
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
private fun SettingsRowItem(
    title: String,
    subtitle: String?,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = titleColor,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsSwitchItem(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun AppThemeMode.labelRes(): Int = when (this) {
    AppThemeMode.TS6_DARK -> R.string.theme_ts6_dark
    AppThemeMode.AMOLED_BLACK -> R.string.theme_amoled
    AppThemeMode.LIGHT -> R.string.theme_light
    AppThemeMode.SYSTEM -> R.string.theme_system
}

fun MicrophoneMode.labelRes(): Int = when (this) {
    MicrophoneMode.OFF -> R.string.mic_mode_off
    MicrophoneMode.PUSH_TO_TALK -> R.string.mic_mode_ptt
    MicrophoneMode.VOICE_ACTIVITY -> R.string.mic_mode_vad
    MicrophoneMode.CONTINUOUS -> R.string.mic_mode_continuous
}
