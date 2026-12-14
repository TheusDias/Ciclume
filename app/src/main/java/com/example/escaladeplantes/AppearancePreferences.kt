package com.example.escaladeplantes

import com.example.escaladeplantes.ui.theme.BrandIdentity

internal enum class ThemePreference(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Escuro");

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }
}

internal data class AppearancePreferences(
    val mode: ThemePreference = ThemePreference.SYSTEM,
    val identity: BrandIdentity = BrandIdentity.EMERALD,
    val syncIcon: Boolean = false,
    val launcherIdentity: BrandIdentity = BrandIdentity.EMERALD
) {
    companion object {
        fun fromStored(mode: Any?, identity: Any?, syncIcon: Any?, launcherIdentity: Any?) =
            AppearancePreferences(
                mode = enumOrDefault(mode, ThemePreference.SYSTEM),
                identity = enumOrDefault(identity, BrandIdentity.EMERALD),
                syncIcon = syncIcon as? Boolean ?: false,
                launcherIdentity = enumOrDefault(launcherIdentity, BrandIdentity.EMERALD)
            )

        private inline fun <reified T : Enum<T>> enumOrDefault(value: Any?, default: T): T =
            enumValues<T>().firstOrNull { it.name == value } ?: default
    }
}
