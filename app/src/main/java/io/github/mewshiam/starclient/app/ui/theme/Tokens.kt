package io.github.mewshiam.starclient.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class AppThemeMode {
    TS6_DARK,
    AMOLED_BLACK,
    LIGHT,
    SYSTEM,
}

enum class AccentPreset(
    val primaryDark: Color,
    val primaryLight: Color,
    val secondaryDark: Color,
    val containerDark: Color,
    val onContainerDark: Color,
    val containerLight: Color,
    val onContainerLight: Color,
    val swatch: Color,
) {
    TS_BLUE(
        primaryDark = Color(0xFF4D8AFF),
        primaryLight = Color(0xFF2580C3),
        secondaryDark = Color(0xFF38BDF8),
        containerDark = Color(0xFF1A2F5A),
        onContainerDark = Color(0xFFDCE8FF),
        containerLight = Color(0xFFD6E4FF),
        onContainerLight = Color(0xFF0A2454),
        swatch = Color(0xFF4D8AFF),
    ),
    STARLIGHT_CYAN(
        primaryDark = Color(0xFF38BDF8),
        primaryLight = Color(0xFF0284C7),
        secondaryDark = Color(0xFF7DD3FC),
        containerDark = Color(0xFF0E344D),
        onContainerDark = Color(0xFFE0F2FE),
        containerLight = Color(0xFFD4EEFC),
        onContainerLight = Color(0xFF07314A),
        swatch = Color(0xFF38BDF8),
    ),
    EMERALD_VOICE(
        primaryDark = Color(0xFF25DD85),
        primaryLight = Color(0xFF059669),
        secondaryDark = Color(0xFF6EE7B7),
        containerDark = Color(0xFF0F3D2A),
        onContainerDark = Color(0xFFD1FAE5),
        containerLight = Color(0xFFCFF7E5),
        onContainerLight = Color(0xFF06402B),
        swatch = Color(0xFF25DD85),
    ),
    NEBULA_VIOLET(
        primaryDark = Color(0xFFA78BFA),
        primaryLight = Color(0xFF7C3AED),
        secondaryDark = Color(0xFFC4B5FD),
        containerDark = Color(0xFF2E1F5E),
        onContainerDark = Color(0xFFEDE9FE),
        containerLight = Color(0xFFE7DEFF),
        onContainerLight = Color(0xFF2C1366),
        swatch = Color(0xFFA78BFA),
    ),
    AMBER_GOLD(
        primaryDark = Color(0xFFFBBF24),
        primaryLight = Color(0xFFD97706),
        secondaryDark = Color(0xFFFDE68A),
        containerDark = Color(0xFF4A2E07),
        onContainerDark = Color(0xFFFEF3C7),
        containerLight = Color(0xFFFEEDC4),
        onContainerLight = Color(0xFF452803),
        swatch = Color(0xFFFBBF24),
    ),
}

@Immutable
data class StarExtendedColors(
    val canvas: Color,
    val panel: Color,
    val card: Color,
    val cardElevated: Color,
    val borderSubtle: Color,
    val voiceActive: Color,
    val voiceActiveContainer: Color,
    val mutedWarning: Color,
    val awayStatus: Color,
    val liveBadge: Color,
    val pingGood: Color,
    val pingFair: Color,
    val pingPoor: Color,
    val isDark: Boolean,
)

val Ts6DarkExtendedColors = StarExtendedColors(
    canvas = Color(0xFF0E1218),
    panel = Color(0xFF151B24),
    card = Color(0xFF1C2430),
    cardElevated = Color(0xFF242E3D),
    borderSubtle = Color(0xFF2B3648),
    voiceActive = Color(0xFF25DD85),
    voiceActiveContainer = Color(0xFF123626),
    mutedWarning = Color(0xFFEF4444),
    awayStatus = Color(0xFFF59E0B),
    liveBadge = Color(0xFFE11D48),
    pingGood = Color(0xFF25DD85),
    pingFair = Color(0xFFF59E0B),
    pingPoor = Color(0xFFEF4444),
    isDark = true,
)

val AmoledExtendedColors = Ts6DarkExtendedColors.copy(
    canvas = Color(0xFF000000),
    panel = Color(0xFF0A0D12),
    card = Color(0xFF121720),
    cardElevated = Color(0xFF1A2230),
    borderSubtle = Color(0xFF222B3A),
)

val LightExtendedColors = StarExtendedColors(
    canvas = Color(0xFFF3F6FA),
    panel = Color(0xFFFFFFFF),
    card = Color(0xFFFFFFFF),
    cardElevated = Color(0xFFEAEFF6),
    borderSubtle = Color(0xFFD5DEE9),
    voiceActive = Color(0xFF10B981),
    voiceActiveContainer = Color(0xFFD1FAE5),
    mutedWarning = Color(0xFFDC2626),
    awayStatus = Color(0xFFD97706),
    liveBadge = Color(0xFFE11D48),
    pingGood = Color(0xFF10B981),
    pingFair = Color(0xFFD97706),
    pingPoor = Color(0xFFDC2626),
    isDark = false,
)

val LocalStarColors = staticCompositionLocalOf { Ts6DarkExtendedColors }
