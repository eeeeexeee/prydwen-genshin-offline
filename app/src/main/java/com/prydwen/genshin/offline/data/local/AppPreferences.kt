package com.prydwen.genshin.offline.data.local

import android.content.Context
import com.prydwen.genshin.offline.data.model.TierListMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val cardWidthDp: Float = DEFAULT_CARD_WIDTH_DP,
    val showConstellationBadge: Boolean = true,
    val showElementIcon: Boolean = true,
    val showNameplate: Boolean = true,
    val showNewBadge: Boolean = true,
    val compactRoleHeaders: Boolean = false,
    val defaultTab: TierListMode = TierListMode.OVERALL
) {
    companion object {
        const val MIN_CARD_WIDTH_DP = 52f
        const val MAX_CARD_WIDTH_DP = 112f
        const val DEFAULT_CARD_WIDTH_DP = 70f
    }
}

class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun load(): AppSettings {
        val tabId = prefs.getString(KEY_DEFAULT_TAB, TierListMode.OVERALL.id)
        val defaultTab = TierListMode.entries.firstOrNull { it.id == tabId } ?: TierListMode.OVERALL
        return AppSettings(
            cardWidthDp = prefs.getFloat(KEY_CARD_WIDTH, AppSettings.DEFAULT_CARD_WIDTH_DP)
                .coerceIn(AppSettings.MIN_CARD_WIDTH_DP, AppSettings.MAX_CARD_WIDTH_DP),
            showConstellationBadge = prefs.getBoolean(KEY_SHOW_CON, true),
            showElementIcon = prefs.getBoolean(KEY_SHOW_ELEM, true),
            showNameplate = prefs.getBoolean(KEY_SHOW_NAME, true),
            showNewBadge = prefs.getBoolean(KEY_SHOW_NEW, true),
            compactRoleHeaders = prefs.getBoolean(KEY_COMPACT_ROLES, false),
            defaultTab = defaultTab
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value).copy(
            cardWidthDp = transform(_settings.value).cardWidthDp
                .coerceIn(AppSettings.MIN_CARD_WIDTH_DP, AppSettings.MAX_CARD_WIDTH_DP)
        )
        prefs.edit()
            .putFloat(KEY_CARD_WIDTH, next.cardWidthDp)
            .putBoolean(KEY_SHOW_CON, next.showConstellationBadge)
            .putBoolean(KEY_SHOW_ELEM, next.showElementIcon)
            .putBoolean(KEY_SHOW_NAME, next.showNameplate)
            .putBoolean(KEY_SHOW_NEW, next.showNewBadge)
            .putBoolean(KEY_COMPACT_ROLES, next.compactRoleHeaders)
            .putString(KEY_DEFAULT_TAB, next.defaultTab.id)
            .apply()
        _settings.value = next
    }

    fun resetDefaults() {
        prefs.edit().clear().apply()
        _settings.value = AppSettings()
    }

    companion object {
        private const val PREFS_NAME = "prydwen_genshin_settings"
        private const val KEY_CARD_WIDTH = "card_width_dp"
        private const val KEY_SHOW_CON = "show_constellation"
        private const val KEY_SHOW_ELEM = "show_element_icon"
        private const val KEY_SHOW_NAME = "show_nameplate"
        private const val KEY_SHOW_NEW = "show_new_badge"
        private const val KEY_COMPACT_ROLES = "compact_role_headers"
        private const val KEY_DEFAULT_TAB = "default_tab"
    }
}
