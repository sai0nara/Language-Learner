package com.example.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.data.generator.LessonParadigmGenerator

enum class SpeechUiState {
    IDLE,
    LISTENING,
    PROCESSING,
    PERMISSION_REQUIRED,
    UNAVAILABLE
}

enum class SpeechErrorAction {
    RETRY_NON_PENALTY,
    FALLBACK_CROATIAN,
    PERMISSION_REQUIRED,
    UNAVAILABLE
}

object SpeechRecognitionHelper {
    private val cyrillicToLatinMap = mapOf(
        'Љ' to "Lj", 'љ' to "lj",
        'Њ' to "Nj", 'њ' to "nj",
        'Џ' to "Dž", 'џ' to "dž",
        'А' to "A", 'а' to "a",
        'Б' to "B", 'б' to "b",
        'В' to "V", 'в' to "v",
        'Г' to "G", 'г' to "g",
        'Д' to "D", 'д' to "d",
        'Ђ' to "Đ", 'ђ' to "đ",
        'Е' to "E", 'е' to "e",
        'Ж' to "Ž", 'ж' to "ž",
        'З' to "Z", 'з' to "z",
        'И' to "I", 'и' to "i",
        'Ј' to "J", 'ј' to "j",
        'К' to "K", 'к' to "k",
        'Л' to "L", 'л' to "l",
        'М' to "M", 'м' to "m",
        'Н' to "N", 'н' to "n",
        'О' to "O", 'о' to "o",
        'П' to "P", 'п' to "p",
        'Р' to "R", 'р' to "r",
        'С' to "S", 'с' to "s",
        'Т' to "T", 'т' to "t",
        'Ћ' to "Ć", 'ћ' to "ć",
        'У' to "U", 'у' to "u",
        'Ф' to "F", 'ф' to "f",
        'Х' to "H", 'х' to "h",
        'Ц' to "C", 'ц' to "c",
        'Ч' to "Č", 'ч' to "č",
        'Ш' to "Š", 'ш' to "š"
    )

    fun transliterateSerbianCyrillicToLatin(text: String): String {
        if (text.isEmpty()) return text
        val sb = StringBuilder(text.length)
        for (ch in text) {
            sb.append(cyrillicToLatinMap[ch] ?: ch)
        }
        return sb.toString()
    }

    fun normalizeTokens(text: String): List<String> =
        transliterateSerbianCyrillicToLatin(text)
            .trim()
            .split(Regex("\\s+"))
            .map { LessonParadigmGenerator.cleanToken(it) }
            .filter { it.isNotBlank() }

    /**
     * Inspects up to [maxCandidates] (default 5) recognition hypotheses, transliterates Cyrillic
     * Serbian to Latin, and returns the exact matching candidate if present, else the top candidate.
     */
    fun selectBestHypothesis(
        hypotheses: List<String>,
        expectedTargetLatin: String,
        maxCandidates: Int = 5
    ): String {
        val bounded = hypotheses.take(maxCandidates)
        if (bounded.isEmpty()) return ""
        val expectedTokens = normalizeTokens(expectedTargetLatin)
        for (candidate in bounded) {
            val transliterated = transliterateSerbianCyrillicToLatin(candidate)
            if (normalizeTokens(transliterated) == expectedTokens) {
                return transliterated
            }
        }
        return transliterateSerbianCyrillicToLatin(bounded.first())
    }

    fun buildOfflineSpeechIntent(languageTag: String = "sr-RS"): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        }

    fun mapSpeechError(errorCode: Int, currentLanguageTag: String): SpeechErrorAction =
        when (errorCode) {
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> {
                if (currentLanguageTag == "sr-RS") {
                    SpeechErrorAction.FALLBACK_CROATIAN
                } else {
                    SpeechErrorAction.UNAVAILABLE
                }
            }
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> SpeechErrorAction.RETRY_NON_PENALTY
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> SpeechErrorAction.PERMISSION_REQUIRED
            else -> SpeechErrorAction.UNAVAILABLE
        }
}

/**
 * Lifecycle-aware wrapper around Android's on-device [SpeechRecognizer] enforcing pre-listen
 * [onStopAudio] handoff, `"sr-RS" -> "hr-HR"` locale fallback, and immediate release on destroy.
 */
class SpeechRecognizerController(
    private val context: Context,
    private val onStopAudio: () -> Unit,
    private val onStateChange: (SpeechUiState) -> Unit = {},
    private val onTranscript: (text: String, isFinal: Boolean) -> Unit = { _, _ -> },
    private val onStatusMessage: (String) -> Unit = {},
    private val recognizerFactory: (Context) -> SpeechRecognizer? = { ctx ->
        try {
            SpeechRecognizer.createSpeechRecognizer(ctx)
        } catch (_: Exception) {
            null
        }
    },
    private val availabilityCheck: (Context) -> Boolean = { ctx ->
        try {
            SpeechRecognizer.isRecognitionAvailable(ctx)
        } catch (_: Exception) {
            false
        }
    }
) {
    private var recognizer: SpeechRecognizer? = null
    private var currentLanguageTag: String = "sr-RS"
    private var currentExpectedTarget: String = ""

    fun startListening(languageTag: String = "sr-RS", expectedTargetLatin: String = ""): Boolean {
        onStopAudio()
        currentLanguageTag = languageTag
        currentExpectedTarget = expectedTargetLatin

        if (!availabilityCheck(context)) {
            onStateChange(SpeechUiState.UNAVAILABLE)
            onStatusMessage("Оффлайн распознавание речи недоступно на устройстве. Переключитесь на плитки или клавиатуру.")
            return false
        }

        val activeRecognizer = recognizer ?: recognizerFactory(context)?.also { created ->
            recognizer = created
            created.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onStateChange(SpeechUiState.LISTENING)
                    onStatusMessage("Говорите по-сербски...")
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    onStateChange(SpeechUiState.PROCESSING)
                }

                override fun onError(error: Int) {
                    when (SpeechRecognitionHelper.mapSpeechError(error, currentLanguageTag)) {
                        SpeechErrorAction.FALLBACK_CROATIAN -> {
                            startListening("hr-HR", currentExpectedTarget)
                        }
                        SpeechErrorAction.RETRY_NON_PENALTY -> {
                            onStateChange(SpeechUiState.IDLE)
                            onStatusMessage("Речь не распознана. Нажмите микрофон и повторите")
                        }
                        SpeechErrorAction.PERMISSION_REQUIRED -> {
                            onStateChange(SpeechUiState.PERMISSION_REQUIRED)
                            onStatusMessage("Требуется разрешение на использование микрофона.")
                        }
                        SpeechErrorAction.UNAVAILABLE -> {
                            onStateChange(SpeechUiState.UNAVAILABLE)
                            onStatusMessage("Установите оффлайн-пакет сербского/хорватского языка в настройках Android или перейдите на плитки.")
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    val best = SpeechRecognitionHelper.selectBestHypothesis(list, currentExpectedTarget)
                    onTranscript(best, true)
                    onStateChange(SpeechUiState.IDLE)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    val partial = SpeechRecognitionHelper.transliterateSerbianCyrillicToLatin(list.firstOrNull().orEmpty())
                    if (partial.isNotBlank()) {
                        onTranscript(partial, false)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        if (activeRecognizer == null) {
            onStateChange(SpeechUiState.UNAVAILABLE)
            onStatusMessage("Распознавание речи недоступно. Переключитесь на плитки.")
            return false
        }

        return try {
            onStateChange(SpeechUiState.LISTENING)
            activeRecognizer.startListening(SpeechRecognitionHelper.buildOfflineSpeechIntent(languageTag))
            true
        } catch (_: Exception) {
            onStateChange(SpeechUiState.UNAVAILABLE)
            false
        }
    }

    fun stopListening() {
        try {
            recognizer?.stopListening()
        } catch (_: Exception) {}
        onStateChange(SpeechUiState.IDLE)
    }

    fun destroy() {
        try {
            recognizer?.destroy()
        } catch (_: Exception) {}
        recognizer = null
        onStateChange(SpeechUiState.IDLE)
    }
}
