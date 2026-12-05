package eu.junak.ttrpg.companion

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import eu.junak.ttrpg.companion.ui.icons.IconStylePreference
import eu.junak.ttrpg.companion.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Device-wide app preferences from Settings. */
@Singleton
class AppPreferences @Inject constructor(@ApplicationContext context: Context) {

    private val preferences = context.getSharedPreferences("app", Context.MODE_PRIVATE)
    private val _themeMode = MutableStateFlow(
        ThemeMode.entries.firstOrNull { it.name == preferences.getString(KEY_THEME_MODE, null) } ?: ThemeMode.SYSTEM,
    )

    private val _iconStyle = MutableStateFlow(
        IconStylePreference.entries.firstOrNull { it.name == preferences.getString(KEY_ICON_STYLE, null) } ?: IconStylePreference.SITE,
    )

    /** Light, dark, or the system's choice; the palette itself follows each site. */
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    /** Each site's own icon style/pack, or a device-wide style choice. */
    val iconStyle: StateFlow<IconStylePreference> = _iconStyle.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        preferences.edit { putString(KEY_THEME_MODE, mode.name) }
        _themeMode.value = mode
    }

    fun setIconStyle(style: IconStylePreference) {
        preferences.edit { putString(KEY_ICON_STYLE, style.name) }
        _iconStyle.value = style
    }

    private companion object {
        const val KEY_THEME_MODE = "themeMode"
        const val KEY_ICON_STYLE = "iconStyle"
    }
}
