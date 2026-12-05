package io.github.mewshiam.starclient.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChannelSpacerTest {
    @Test
    fun parsesCenteredStackedSpacers() {
        val parsed = parseChannelSpacer("[cspacerd][cspacer1]┏◥◣━━━━━━━━━━━━━━◢◤┓")
        assertEquals(
            ChannelSpacer(
                style = ChannelSpacerStyle.CENTER,
                text = "┏◥◣━━━━━━━━━━━━━━◢◤┓",
            ),
            parsed,
        )
    }

    @Test
    fun parsesRightRepeatAndPresetSpacers() {
        assertEquals(
            ChannelSpacer(ChannelSpacerStyle.CENTER, "Welcome"),
            parseChannelSpacer("[cspacer0]Welcome"),
        )
        assertEquals(
            ChannelSpacer(ChannelSpacerStyle.END, "Rules"),
            parseChannelSpacer("[rspacer2]Rules"),
        )
        assertEquals(
            ChannelSpacer(ChannelSpacerStyle.REPEAT, "═"),
            parseChannelSpacer("[*spacer3]═"),
        )
        assertEquals(
            ChannelSpacer(ChannelSpacerStyle.SOLID_LINE, "___"),
            parseChannelSpacer("[*cspacer3h]___"),
        )
        assertEquals(
            ChannelSpacer(ChannelSpacerStyle.SOLID_LINE, "-"),
            parseChannelSpacer("[*rspacer1]-"),
        )
        assertEquals(
            ChannelSpacer(ChannelSpacerStyle.DOTTED_LINE, "."),
            parseChannelSpacer("[*cspacer2]."),
        )
        assertEquals(
            ChannelSpacer(ChannelSpacerStyle.REPEAT, "═━"),
            parseChannelSpacer("[*cspacer4]═━"),
        )
        assertEquals(
            ChannelSpacer(ChannelSpacerStyle.SOLID_LINE, "---"),
            parseChannelSpacer("[spacer1]---"),
        )
        assertEquals(
            ChannelSpacer(ChannelSpacerStyle.SOLID_LINE, "___"),
            parseChannelSpacer("[spacer1]___"),
        )
        assertEquals(
            ChannelSpacer(ChannelSpacerStyle.DOTTED_LINE, "..."),
            parseChannelSpacer("[spacer1]..."),
        )
        assertEquals(
            ChannelSpacer(ChannelSpacerStyle.DASH_DOT_LINE, "-.-"),
            parseChannelSpacer("[spacer1]-.-"),
        )
        assertEquals(
            ChannelSpacer(ChannelSpacerStyle.DASH_DOT_DOT_LINE, "-.."),
            parseChannelSpacer("[spacer1]-.."),
        )
        assertEquals(
            ChannelSpacer(ChannelSpacerStyle.EMPTY, ""),
            parseChannelSpacer("[spacer9]"),
        )
        assertEquals(
            ChannelSpacer(ChannelSpacerStyle.START, "Lobby Header"),
            parseChannelSpacer("[spacer0]Lobby Header"),
        )
    }

    @Test
    fun leavesRegularChannelsUntouched() {
        assertNull(parseChannelSpacer("Lobby"))
        assertNull(parseChannelSpacer("[VIP] Hangout"))
        assertNull(parseChannelSpacer("Room [cspacer1]"))
    }
}
