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

private val LEADING_SPACER_TAG_REGEX = Regex("""^\[([cr*]?)spacer[^\]]*\]""", RegexOption.IGNORE_CASE)

/**
 * Parses standard TeamSpeak `[spacer...]`, `[cspacer...]`, `[rspacer...]`, and `[*spacer...]`
 * channel names (including stacked leading tags such as `[cspacerd][cspacer1]...`).
 * Returns null for regular channels.
 */
fun parseChannelSpacer(channelName: String): ChannelSpacer? {
    var rest = channelName
    var matchedPrefix: String? = null

    while (true) {
        val match = LEADING_SPACER_TAG_REGEX.find(rest) ?: break
        matchedPrefix = match.groupValues[1].lowercase()
        rest = rest.substring(match.range.last + 1)
    }

    val prefix = matchedPrefix ?: return null

    val style = when (prefix) {
        "c" -> if (rest.isBlank()) ChannelSpacerStyle.EMPTY else ChannelSpacerStyle.CENTER
        "r" -> if (rest.isBlank()) ChannelSpacerStyle.EMPTY else ChannelSpacerStyle.END
        "*" -> if (rest.isEmpty()) ChannelSpacerStyle.EMPTY else ChannelSpacerStyle.REPEAT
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
