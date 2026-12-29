package org.sonorahq.sonora.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.sonorahq.sonora.ui.layout.ScreenForm

data class UiSettings(
    val themeId: String = "dark",
    val adaptiveTint: Boolean = true,
    val autoScaleHandheld: Boolean = true,
    val scale4x3: Float = 1.0f,
    val scale16x9: Float = 1.0f,
    val scalePortrait: Float = 1.0f,
    val gamepadShortcuts: Boolean = true,
    val activeAccountSlug: String? = null,
    val showLocalTab: Boolean = true,
) {
    fun manualScaleFor(form: ScreenForm): Float = when (form) {
        ScreenForm.CompactLandscape4x3 -> scale4x3
        ScreenForm.WideLandscape16x9 -> scale16x9
        ScreenForm.PortraitPhone -> scalePortrait
    }
}

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("sonora_android_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<UiSettings> = _settings.asStateFlow()

    private fun load(): UiSettings = UiSettings(
        themeId = prefs.getString("theme_id", "dark") ?: "dark",
        adaptiveTint = prefs.getBoolean("adaptive_tint", true),
        autoScaleHandheld = prefs.getBoolean("auto_scale_handheld", true),
        scale4x3 = prefs.getFloat("scale_4x3", 1.0f).coerceIn(0.75f, 1.35f),
        scale16x9 = prefs.getFloat("scale_16x9", 1.0f).coerceIn(0.75f, 1.35f),
        scalePortrait = prefs.getFloat("scale_portrait", 1.0f).coerceIn(0.75f, 1.35f),
        gamepadShortcuts = prefs.getBoolean("gamepad_shortcuts", true),
        activeAccountSlug = prefs.getString("active_account_slug", null),
        showLocalTab = prefs.getBoolean("show_local_tab", true),
    )

    fun setTheme(id: String) {
        prefs.edit().putString("theme_id", id).apply()
        _settings.update { it.copy(themeId = id) }
    }

    fun setAdaptiveTint(enabled: Boolean) {
        prefs.edit().putBoolean("adaptive_tint", enabled).apply()
        _settings.update { it.copy(adaptiveTint = enabled) }
    }

    fun setAutoScaleHandheld(enabled: Boolean) {
        prefs.edit().putBoolean("auto_scale_handheld", enabled).apply()
        _settings.update { it.copy(autoScaleHandheld = enabled) }
    }

    fun setScaleFor(form: ScreenForm, value: Float) {
        val clamped = value.coerceIn(0.75f, 1.35f)
        val key = when (form) {
            ScreenForm.CompactLandscape4x3 -> "scale_4x3"
            ScreenForm.WideLandscape16x9 -> "scale_16x9"
            ScreenForm.PortraitPhone -> "scale_portrait"
        }
        prefs.edit().putFloat(key, clamped).apply()
        _settings.update {
            when (form) {
                ScreenForm.CompactLandscape4x3 -> it.copy(scale4x3 = clamped)
                ScreenForm.WideLandscape16x9 -> it.copy(scale16x9 = clamped)
                ScreenForm.PortraitPhone -> it.copy(scalePortrait = clamped)
            }
        }
    }

    fun setGamepadShortcuts(enabled: Boolean) {
        prefs.edit().putBoolean("gamepad_shortcuts", enabled).apply()
        _settings.update { it.copy(gamepadShortcuts = enabled) }
    }

    fun setActiveAccountSlug(slug: String?) {
        prefs.edit().putString("active_account_slug", slug).apply()
        _settings.update { it.copy(activeAccountSlug = slug) }
    }
}
