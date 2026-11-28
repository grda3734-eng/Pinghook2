package com.example.data.model

enum class ThemeMode(val storageKey: String) {
    DARK("DARK"),
    LIGHT("LIGHT"),
    SYSTEM("SYSTEM");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: DARK
    }
}

enum class AccentOption(val storageKey: String) {
    TEAL_CYAN("TEAL_CYAN"),
    NEON_GREEN("NEON_GREEN"),
    ELECTRIC_PURPLE("ELECTRIC_PURPLE");

    companion object {
        fun fromKey(key: String?): AccentOption =
            entries.firstOrNull { it.storageKey == key } ?: NEON_GREEN
    }
}

enum class DnsProtocol(val storageKey: String, val label: String) {
    DOH("DOH", "DoH"),
    DOT("DOT", "DoT");

    companion object {
        fun fromKey(key: String?): DnsProtocol =
            entries.firstOrNull { it.storageKey == key } ?: DOH
    }
}

enum class LanguageOption(
    val code: String,
    val nativeLabel: String,
    val isRtl: Boolean = false
) {
    AUTO("auto", "Auto / System"),
    ENGLISH("en", "English"),
    PERSIAN("fa", "فارسی (Persian)", isRtl = true),
    ARABIC("ar", "العربية (Arabic)", isRtl = true),
    TURKISH("tr", "Türkçe"),
    SPANISH("es", "Español"),
    RUSSIAN("ru", "Русский"),
    CHINESE("zh", "中文");

    companion object {
        fun fromCode(code: String?): LanguageOption =
            entries.firstOrNull { it.code == code } ?: AUTO
    }
}
