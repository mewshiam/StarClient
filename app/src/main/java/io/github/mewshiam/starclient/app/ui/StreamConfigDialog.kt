package io.github.mewshiam.starclient.app.ui

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ScreenShare
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.mewshiam.starclient.app.R
import io.github.mewshiam.starclient.app.ui.components.LtrText
import io.github.mewshiam.starclient.app.ui.components.descriptionRes
import io.github.mewshiam.starclient.app.ui.theme.LocalStarColors
import io.github.mewshiam.starclient.protocol.StreamPreset

enum class StreamDialogType {
    CAMERA,
    SCREEN,
}

@Composable
fun StreamConfigDialog(
    type: StreamDialogType,
    initialPreset: StreamPreset = StreamPreset.BALANCED_720P_30,
    onDismiss: () -> Unit,
    onConfirm: (preset: StreamPreset, shareAudio: Boolean) -> Unit,
) {
    var selectedPreset by remember { mutableStateOf(initialPreset) }
    var shareAudio by remember { mutableStateOf(false) }
    val isScreen = type == StreamDialogType.SCREEN
    val supportsInternalAudio = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    val starColors = LocalStarColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = starColors.panel,
        icon = {
            Icon(
                imageVector = if (isScreen) Icons.AutoMirrored.Outlined.ScreenShare else Icons.Filled.Videocam,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = stringResource(
                    if (isScreen) R.string.stream_dialog_screen_title else R.string.stream_dialog_camera_title,
                ),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.stream_dialog_quality),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )

                StreamPreset.entries.forEach { preset ->
                    val isSelected = preset == selectedPreset
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedPreset = preset },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else starColors.borderSubtle,
                        ),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            } else {
                                starColors.card
                            },
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { selectedPreset = preset },
                            )
                            Spacer(Modifier.width(6.dp))
                            Column {
                                LtrText(
                                    text = preset.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(preset.descriptionRes()),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (isScreen) {
                    Spacer(Modifier.height(4.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, starColors.borderSubtle),
                        colors = CardDefaults.cardColors(containerColor = starColors.card),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.stream_system_audio_title),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = stringResource(
                                            if (supportsInternalAudio) {
                                                R.string.stream_system_audio_desc
                                            } else {
                                                R.string.stream_system_audio_requires_q
                                            },
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = shareAudio,
                                onCheckedChange = { shareAudio = it },
                                enabled = supportsInternalAudio,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(selectedPreset, if (isScreen && supportsInternalAudio) shareAudio else false)
                },
            ) {
                Text(stringResource(R.string.action_start), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
