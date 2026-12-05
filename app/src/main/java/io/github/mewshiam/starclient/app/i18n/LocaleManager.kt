package io.github.mewshiam.starclient.app.i18n

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

enum class AppLanguage(
    val tag: String,
    val nativeLabel: String,
    val isRtl: Boolean = false,
) {
    SYSTEM("", "System Default"),
    ENGLISH("en", "English"),
    PERSIAN("fa", "فارسی (Persian)", isRtl = true),
    ARABIC("ar", "العربية (Arabic)", isRtl = true),
    GERMAN("de", "Deutsch"),
    SPANISH("es", "Español"),
    FRENCH("fr", "Français"),
    TURKISH("tr", "Türkçe"),
    RUSSIAN("ru", "Русский"),
    ;

    companion object {
        fun fromTag(tag: String): AppLanguage {
            val normalized = tag.trim().lowercase()
            if (normalized.isEmpty()) return SYSTEM
            return entries.firstOrNull {
                it.tag.isNotEmpty() && (normalized == it.tag || normalized.startsWith("${it.tag}-") || normalized.startsWith("${it.tag}_"))
            } ?: SYSTEM
        }
    }
}

object LocaleManager {
    fun currentLanguage(): AppLanguage {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (locales.isEmpty) return AppLanguage.SYSTEM
        val firstTag = locales[0]?.toLanguageTag().orEmpty()
        return AppLanguage.fromTag(firstTag)
    }

    fun setLanguage(language: AppLanguage) {
        val list = if (language == AppLanguage.SYSTEM) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(language.tag)
        }
        AppCompatDelegate.setApplicationLocales(list)
    }
}
