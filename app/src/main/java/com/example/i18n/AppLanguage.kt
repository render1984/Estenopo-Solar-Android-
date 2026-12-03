package com.example.i18n

import java.util.Locale

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val bcp47Tag: String,
    val mapsRegion: String
) {
    SYSTEM("system", "Auto", "", "US"),
    ES("es", "Español", "es-ES", "ES"),
    EN("en", "English", "en-US", "US"),
    FR("fr", "Français", "fr-FR", "FR"),
    DE("de", "Deutsch", "de-DE", "DE"),
    PT("pt", "Português", "pt-PT", "PT");

    fun toJavaLocale(): Locale = when (this) {
        SYSTEM -> Locale.getDefault()
        ES -> Locale("es", "ES")
        EN -> Locale.US
        FR -> Locale.FRANCE
        DE -> Locale.GERMANY
        PT -> Locale("pt", "PT")
    }

    companion object {
        val selectableEntries: List<AppLanguage> = listOf(SYSTEM, ES, EN, FR, DE, PT)

        fun fromCode(code: String?): AppLanguage {
            if (code.isNullOrBlank()) return SYSTEM
            return entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: SYSTEM
        }

        fun resolve(selected: AppLanguage, systemLocale: Locale = Locale.getDefault()): AppLanguage {
            if (selected != SYSTEM) return selected
            return when (systemLocale.language.lowercase(Locale.ROOT)) {
                "es" -> ES
                "fr" -> FR
                "de" -> DE
                "pt" -> PT
                "en" -> EN
                else -> EN
            }
        }
    }
}
