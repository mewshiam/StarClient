package io.github.mewshiam.starclient.app.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguageTest {
    @Test
    fun mapsTagsAndRtlFlagsCorrectly() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en-US"))
        assertEquals(AppLanguage.PERSIAN, AppLanguage.fromTag("fa-IR"))
        assertEquals(AppLanguage.ARABIC, AppLanguage.fromTag("ar"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(""))

        assertTrue(AppLanguage.PERSIAN.isRtl)
        assertTrue(AppLanguage.ARABIC.isRtl)
        assertFalse(AppLanguage.ENGLISH.isRtl)
        assertFalse(AppLanguage.GERMAN.isRtl)
    }
}
