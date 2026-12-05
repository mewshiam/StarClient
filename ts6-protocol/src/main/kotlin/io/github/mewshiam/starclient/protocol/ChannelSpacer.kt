package io.github.mewshiam.starclient.protocol

enum class ChannelSpacerStyle {
    START,
    CENTER,
    END,
    REPEAT,
    SOLID_LINE,
    DOTTED_LINE,
    DASH_DOT_LINE,
    DASH_DOT_DOT_LINE,
    EMPTY,
}

data class ChannelSpacer(
    val style: ChannelSpacerStyle,
    val text: String,
)

private val LEADING_SPACER_TAG_REGEX = Regex("""^\[([cr*]*)spacer([^\]]*)\]""", RegexOption.IGNORE_CASE)

/**
 * Parses standard TeamSpeak `[spacer...]`, `[cspacer...]`, `[rspacer...]`, `[*spacer...]`, and
 * combined-modifier tags such as `[*cspacer3h]...` or stacked tags like `[cspacerd][cspacer1]...`.
 * Returns null for regular channels.
 */
fun parseChannelSpacer(channelName: String): ChannelSpacer? {
    var rest = channelName
    var matchedModifiers: String? = null

    while (true) {
        val match = LEADING_SPACER_TAG_REGEX.find(rest) ?: break
        matchedModifiers = match.groupValues[1].lowercase()
        rest = rest.substring(match.range.last + 1)
    }

    val modifiers = matchedModifiers ?: return null

    val style = when {
        '*' in modifiers -> when {
            rest.isEmpty() -> ChannelSpacerStyle.EMPTY
            rest.isNotBlank() && rest.all { it == '_' || it == '-' } -> ChannelSpacerStyle.SOLID_LINE
            rest.isNotBlank() && rest.all { it == '.' } -> ChannelSpacerStyle.DOTTED_LINE
            else -> ChannelSpacerStyle.REPEAT
        }

        'c' in modifiers -> if (rest.isBlank()) ChannelSpacerStyle.EMPTY else ChannelSpacerStyle.CENTER
        'r' in modifiers -> if (rest.isBlank()) ChannelSpacerStyle.EMPTY else ChannelSpacerStyle.END
        else -> when (rest.trim()) {
            "---", "___" -> ChannelSpacerStyle.SOLID_LINE
            "..." -> ChannelSpacerStyle.DOTTED_LINE
            "-.-" -> ChannelSpacerStyle.DASH_DOT_LINE
            "-.." -> ChannelSpacerStyle.DASH_DOT_DOT_LINE
            "" -> ChannelSpacerStyle.EMPTY
            else -> ChannelSpacerStyle.START
        }
    }

    return ChannelSpacer(style = style, text = rest)
}
