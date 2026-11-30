package com.example.data.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TrainerSettingsRepositoryTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(TrainerSettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `default settings match Polyglot Axidep PRD defaults`() {
        val repo = TrainerSettingsRepository(context)
        val defaults = repo.settings.value

        assertTrue(defaults.autoCheckEnabled)
        assertTrue(defaults.autoAdvanceEnabled)
        assertEquals(InputDifficultyMode.TILES, defaults.inputDifficultyMode)
        assertTrue(defaults.speakSelectedWordsEnabled)
        assertTrue(defaults.speakFullSentenceEnabled)
        assertTrue(defaults.isDarkTheme)
        assertEquals(AccentPalette.SLATE_INDIGO, defaults.accentPalette)
    }

    @Test
    fun `updated settings persist across repository instances`() {
        val repo1 = TrainerSettingsRepository(context)
        repo1.setAutoCheckEnabled(false)
        repo1.setAutoAdvanceEnabled(false)
        repo1.setInputDifficultyMode(InputDifficultyMode.KEYBOARD)
        repo1.setSpeakSelectedWordsEnabled(false)
        repo1.setSpeakFullSentenceEnabled(false)
        repo1.setDarkTheme(false)
        repo1.setAccentPalette(AccentPalette.EMERALD)

        val current = repo1.settings.value
        assertFalse(current.autoCheckEnabled)
        assertFalse(current.autoAdvanceEnabled)
        assertEquals(InputDifficultyMode.KEYBOARD, current.inputDifficultyMode)
        assertFalse(current.speakSelectedWordsEnabled)
        assertFalse(current.speakFullSentenceEnabled)
        assertFalse(current.isDarkTheme)
        assertEquals(AccentPalette.EMERALD, current.accentPalette)

        // Simulate process restart by instantiating a fresh repository on same Context
        val repo2 = TrainerSettingsRepository(context)
        assertEquals(current, repo2.settings.value)
    }

    @Test
    fun `resetToDefaults restores initial settings and clears custom overrides`() {
        val repo = TrainerSettingsRepository(context)
        repo.setAutoCheckEnabled(false)
        repo.setInputDifficultyMode(InputDifficultyMode.SPEECH)
        repo.setAccentPalette(AccentPalette.AMBER)

        repo.resetToDefaults()

        val restored = repo.settings.value
        assertTrue(restored.autoCheckEnabled)
        assertEquals(InputDifficultyMode.TILES, restored.inputDifficultyMode)
        assertEquals(AccentPalette.SLATE_INDIGO, restored.accentPalette)
    }

    @Test
    fun `corrupt enum values in SharedPreferences fall back safely to defaults`() {
        context.getSharedPreferences(TrainerSettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("input_difficulty_mode", "UNKNOWN_MODE")
            .putString("accent_palette", "INVALID_PALETTE")
            .commit()

        val repo = TrainerSettingsRepository(context)
        assertEquals(InputDifficultyMode.TILES, repo.settings.value.inputDifficultyMode)
        assertEquals(AccentPalette.SLATE_INDIGO, repo.settings.value.accentPalette)
    }
}
