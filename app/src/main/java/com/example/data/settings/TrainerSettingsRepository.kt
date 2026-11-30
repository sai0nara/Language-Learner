package com.example.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class InputDifficultyMode {
    TILES,
    KEYBOARD,
    SPEECH
}

enum class AccentPalette(val displayName: String) {
    SLATE_INDIGO("Slate Indigo"),
    OCEAN_BLUE("Ocean Blue"),
    EMERALD("Emerald"),
    AMBER("Amber")
}

data class TrainerSettings(
    val autoCheckEnabled: Boolean = true,
    val autoAdvanceEnabled: Boolean = true,
    val inputDifficultyMode: InputDifficultyMode = InputDifficultyMode.TILES,
    val speakSelectedWordsEnabled: Boolean = true,
    val speakFullSentenceEnabled: Boolean = true,
    val isDarkTheme: Boolean = true,
    val accentPalette: AccentPalette = AccentPalette.SLATE_INDIGO
)

/**
 * SharedPreferences-backed reactive store for Axidep / Polyglot trainer preferences.
 */
class TrainerSettingsRepository(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<TrainerSettings> = _settings.asStateFlow()

    private fun loadSettings(): TrainerSettings {
        val defaults = TrainerSettings()
        val mode = parseEnum(
            prefs.getString(KEY_INPUT_MODE, defaults.inputDifficultyMode.name),
            defaults.inputDifficultyMode
        )
        val palette = parseEnum(
            prefs.getString(KEY_ACCENT_PALETTE, defaults.accentPalette.name),
            defaults.accentPalette
        )
        return TrainerSettings(
            autoCheckEnabled = prefs.getBoolean(KEY_AUTO_CHECK, defaults.autoCheckEnabled),
            autoAdvanceEnabled = prefs.getBoolean(KEY_AUTO_ADVANCE, defaults.autoAdvanceEnabled),
            inputDifficultyMode = mode,
            speakSelectedWordsEnabled = prefs.getBoolean(KEY_SPEAK_WORDS, defaults.speakSelectedWordsEnabled),
            speakFullSentenceEnabled = prefs.getBoolean(KEY_SPEAK_SENTENCE, defaults.speakFullSentenceEnabled),
            isDarkTheme = prefs.getBoolean(KEY_DARK_THEME, defaults.isDarkTheme),
            accentPalette = palette
        )
    }

    fun setAutoCheckEnabled(enabled: Boolean) {
        update(_settings.value.copy(autoCheckEnabled = enabled)) {
            putBoolean(KEY_AUTO_CHECK, enabled)
        }
    }

    fun setAutoAdvanceEnabled(enabled: Boolean) {
        update(_settings.value.copy(autoAdvanceEnabled = enabled)) {
            putBoolean(KEY_AUTO_ADVANCE, enabled)
        }
    }

    fun setInputDifficultyMode(mode: InputDifficultyMode) {
        update(_settings.value.copy(inputDifficultyMode = mode)) {
            putString(KEY_INPUT_MODE, mode.name)
        }
    }

    fun setSpeakSelectedWordsEnabled(enabled: Boolean) {
        update(_settings.value.copy(speakSelectedWordsEnabled = enabled)) {
            putBoolean(KEY_SPEAK_WORDS, enabled)
        }
    }

    fun setSpeakFullSentenceEnabled(enabled: Boolean) {
        update(_settings.value.copy(speakFullSentenceEnabled = enabled)) {
            putBoolean(KEY_SPEAK_SENTENCE, enabled)
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        update(_settings.value.copy(isDarkTheme = enabled)) {
            putBoolean(KEY_DARK_THEME, enabled)
        }
    }

    fun setAccentPalette(palette: AccentPalette) {
        update(_settings.value.copy(accentPalette = palette)) {
            putString(KEY_ACCENT_PALETTE, palette.name)
        }
    }

    fun resetToDefaults() {
        val defaults = TrainerSettings()
        prefs.edit().clear().apply()
        _settings.value = defaults
    }

    private inline fun update(
        newValue: TrainerSettings,
        crossinline persist: android.content.SharedPreferences.Editor.() -> Unit
    ) {
        _settings.value = newValue
        prefs.edit().apply { persist() }.apply()
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return try {
            enumValueOf<T>(raw)
        } catch (_: IllegalArgumentException) {
            fallback
        }
    }

    companion object {
        const val PREFS_NAME = "polyglot_trainer_settings"
        private const val KEY_AUTO_CHECK = "auto_check_enabled"
        private const val KEY_AUTO_ADVANCE = "auto_advance_enabled"
        private const val KEY_INPUT_MODE = "input_difficulty_mode"
        private const val KEY_SPEAK_WORDS = "speak_selected_words_enabled"
        private const val KEY_SPEAK_SENTENCE = "speak_full_sentence_enabled"
        private const val KEY_DARK_THEME = "is_dark_theme"
        private const val KEY_ACCENT_PALETTE = "accent_palette"
    }
}
