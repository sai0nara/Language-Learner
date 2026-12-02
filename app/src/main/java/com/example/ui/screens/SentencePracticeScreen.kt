package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.SpeechRecognitionHelper
import com.example.audio.SpeechRecognizerController
import com.example.audio.SpeechUiState
import com.example.data.generator.LessonParadigmGenerator
import com.example.data.model.LessonEntity
import com.example.data.model.SentenceEntity
import com.example.data.settings.InputDifficultyMode
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.SuccessEmerald
import com.example.ui.viewmodel.LanguageLearnerViewModel
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SentencePracticeScreen(
    lesson: LessonEntity,
    viewModel: LanguageLearnerViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val vibrator = remember { context.getSystemService(Vibrator::class.java) }
    val rawSentences by viewModel.activeSentences.collectAsStateWithLifecycle()
    val weakCoords by viewModel.weakFilterCoords.collectAsStateWithLifecycle()
    val activeLessonState by viewModel.activeLesson.collectAsStateWithLifecycle()
    val grammarGuide by viewModel.activeGrammar.collectAsStateWithLifecycle()
    val settings by viewModel.trainerSettings.collectAsStateWithLifecycle()

    val currentLessonData = activeLessonState?.takeIf { it.id == lesson.id } ?: lesson

    val scope = rememberCoroutineScope()
    val moshi = remember { Moshi.Builder().build() }
    val strListType = remember { Types.newParameterizedType(List::class.java, String::class.java) }
    val strListAdapter = remember { moshi.adapter<List<String>>(strListType) }

    val promptPool = remember { mutableStateListOf<SentenceEntity>() }
    var currentSentence by remember { mutableStateOf<SentenceEntity?>(null) }
    var lastSourceSentence by remember { mutableStateOf<String?>(null) }
    var promptEpoch by remember { mutableIntStateOf(0) }
    val biasedCoords = remember { mutableStateListOf<String>() }
    var autoAdvanceJob by remember { mutableStateOf<Job?>(null) }

    var correctCount by remember { mutableIntStateOf(0) }
    var wrongCount by remember { mutableIntStateOf(0) }
    var showHelpDialog by remember { mutableStateOf(false) }

    // Selected tokens in assembly bay & available pool tokens (strictly lowercase)
    val placedTokens = remember { mutableStateListOf<String>() }
    val poolTokens = remember { mutableStateListOf<String>() }
    var typedAnswer by remember { mutableStateOf("") }
    var speechTranscript by remember { mutableStateOf("") }
    var speechUiState by remember { mutableStateOf(SpeechUiState.IDLE) }
    var speechStatusMessage by remember { mutableStateOf("Нажмите микрофон и произнесите перевод") }

    val speechController = remember(context) {
        SpeechRecognizerController(
            context = context,
            onStopAudio = { viewModel.audioController.stop() },
            onStateChange = { speechUiState = it },
            onTranscript = { text, _ -> speechTranscript = text },
            onStatusMessage = { msg -> speechStatusMessage = msg }
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, speechController) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                speechController.destroy()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            speechController.destroy()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val expectedTarget = currentSentence?.let { it.targetSentenceLatin.ifBlank { it.targetSentence } }.orEmpty()
            speechController.startListening("sr-RS", expectedTarget)
        } else {
            speechUiState = SpeechUiState.PERMISSION_REQUIRED
            speechStatusMessage = "Требуется разрешение на использование микрофона."
        }
    }

    var validationResult by remember { mutableStateOf<Boolean?>(null) }
    var feedbackMessage by remember { mutableStateOf("") }
    var attemptStartMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var tileReturns by remember { mutableIntStateOf(0) }
    var grammarOpenedMidAttempt by remember { mutableStateOf(false) }

    fun cleanToken(raw: String): String = LessonParadigmGenerator.cleanToken(raw)

    fun expectedTokensFor(sentence: SentenceEntity): List<String> {
        val target = sentence.targetSentenceLatin.ifBlank { sentence.targetSentence }
        return target.split(" ").map { cleanToken(it) }.filter { it.isNotBlank() }
    }

    fun setupCurrentSentence(sentence: SentenceEntity) {
        autoAdvanceJob?.cancel()
        autoAdvanceJob = null
        currentSentence = sentence
        placedTokens.clear()
        poolTokens.clear()
        typedAnswer = ""
        speechTranscript = ""
        speechUiState = SpeechUiState.IDLE
        speechStatusMessage = "Нажмите микрофон и произнесите перевод"
        validationResult = null
        feedbackMessage = ""
        attemptStartMs = System.currentTimeMillis()
        tileReturns = 0
        grammarOpenedMidAttempt = false

        val correctTokensRaw = try {
            strListAdapter.fromJson(sentence.tokensJson) ?: emptyList()
        } catch (_: Exception) {
            sentence.targetSentence.split(" ")
        }

        val distractorsRaw = try {
            strListAdapter.fromJson(sentence.distractorTokensJson) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }

        val correctTokens = correctTokensRaw.map { cleanToken(it) }.filter { it.isNotBlank() }
        val distractors = distractorsRaw.map { cleanToken(it) }.filter { it.isNotBlank() }
        poolTokens.addAll((correctTokens + distractors).shuffled())
    }

    fun advanceToNextPrompt() {
        autoAdvanceJob?.cancel()
        autoAdvanceJob = null
        lastSourceSentence = currentSentence?.sourceSentence ?: lastSourceSentence
        val next = LessonParadigmGenerator.nextPrompt(
            pool = promptPool,
            lastSourceSentence = lastSourceSentence,
            biasedCoords = biasedCoords
        )
        if (next != null) {
            promptEpoch++
            setupCurrentSentence(next)
        }
    }

    LaunchedEffect(rawSentences, currentLessonData.id, currentLessonData.paradigmJson, weakCoords) {
        val merged = LessonParadigmGenerator.generateDistinctSentences(
            lesson = currentLessonData,
            storedSentences = rawSentences,
            allowedCoords = weakCoords
        )
        val mergedIds = merged.map { it.id }.toSet()
        promptPool.clear()
        promptPool.addAll(merged)

        val current = currentSentence
        val currentStillValid = current != null && current.id in mergedIds
        if (!currentStillValid) {
            if (promptPool.isNotEmpty()) {
                val first = LessonParadigmGenerator.nextPrompt(
                    pool = promptPool,
                    lastSourceSentence = null,
                    biasedCoords = biasedCoords
                )
                if (first != null) {
                    setupCurrentSentence(first)
                }
            } else {
                currentSentence = null
            }
        }
    }

    fun evaluateCurrentAttempt() {
        val active = currentSentence ?: return
        if (validationResult != null) return

        val currentTarget = active.targetSentenceLatin.ifBlank { active.targetSentence }
        val expectedTokens = expectedTokensFor(active)
        val userTokens = when (settings.inputDifficultyMode) {
            InputDifficultyMode.KEYBOARD ->
                typedAnswer.trim().split(Regex("\\s+")).map { cleanToken(it) }.filter { it.isNotBlank() }
            InputDifficultyMode.SPEECH ->
                SpeechRecognitionHelper.normalizeTokens(speechTranscript)
            InputDifficultyMode.TILES ->
                placedTokens.map { cleanToken(it) }.filter { it.isNotBlank() }
        }

        val isCorrect = userTokens == expectedTokens
        val latencyMs = (System.currentTimeMillis() - attemptStartMs).coerceAtLeast(0L)
        viewModel.recordImplicitSentenceAttempt(
            sentence = active,
            isCorrect = isCorrect,
            latencyMs = latencyMs,
            tileReturns = tileReturns,
            grammarOpenedMidAttempt = grammarOpenedMidAttempt,
            isFirstAttemptInSession = true
        )

        if (settings.speakFullSentenceEnabled) {
            viewModel.playAudio(currentTarget, active.audioUri, isTargetLanguage = true)
        }

        if (isCorrect) {
            validationResult = true
            correctCount++
            feedbackMessage = if (grammarOpenedMidAttempt) {
                "Верно (с подсказкой — 0 баллов)"
            } else {
                "Правильно!"
            }
            biasedCoords.remove(active.matrixCoordinateKey())

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
            }

            if (settings.autoAdvanceEnabled) {
                autoAdvanceJob?.cancel()
                autoAdvanceJob = scope.launch {
                    delay(1200)
                    advanceToNextPrompt()
                }
            }
        } else {
            validationResult = false
            wrongCount++
            feedbackMessage = "Правильный ответ: $currentTarget"
            val coord = active.matrixCoordinateKey()
            if (coord !in biasedCoords) {
                biasedCoords.add(0, coord)
                if (biasedCoords.size > 3) biasedCoords.removeAt(biasedCoords.lastIndex)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(120, VibrationEffect.DEFAULT_AMPLITUDE))
            }

            if (settings.autoAdvanceEnabled) {
                autoAdvanceJob?.cancel()
                autoAdvanceJob = scope.launch {
                    delay(2000)
                    while (showHelpDialog) {
                        delay(100)
                    }
                    advanceToNextPrompt()
                }
            }
        }
    }

    val activeSentence = currentSentence

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Bar: Back | Lesson X | Grade | Correct | Wrong | ? Quick Hint
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("back_from_sentence_practice")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Text(
                    text = "Lesson ${currentLessonData.orderIndex}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = Color(0xFFFBBF24),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    val gradeDisplay = String.format(Locale.US, "%.1f", currentLessonData.masteryScore)
                    Text(
                        text = gradeDisplay,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = SuccessEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "$correctCount",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        tint = ErrorCoral,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "$wrongCount",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = {
                        if (validationResult == null) {
                            grammarOpenedMidAttempt = true
                        }
                        showHelpDialog = true
                    },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("sentence_hint_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = "Подсказка по грамматике",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (activeSentence == null) {
            // Empty Lesson Summary Screen (0 stored sentences & blank paradigmJson)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Упражнение завершено!",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Текущая оценка урока: ${String.format(Locale.US, "%.1f", currentLessonData.masteryScore)} / 5.0",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "Верных ответов в окне 100: ${currentLessonData.correctAnswersInLast100}/100",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )

                if (currentLessonData.masteryScore >= 4.5f) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Поздравляем! Следующий урок разблокирован!",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = SuccessEmerald
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                Button(
                    onClick = onBack,
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(48.dp)
                        .testTag("finish_practice_button")
                ) {
                    Text("Вернуться к уроку", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            // Non-blocking celebration banner once rolling score crosses 4.5 / 5.0
            if (currentLessonData.masteryScore >= 4.5f) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("lesson_unlocked_banner"),
                    colors = CardDefaults.cardColors(
                        containerColor = SuccessEmerald.copy(alpha = 0.14f)
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Поздравляем! Следующий урок разблокирован!",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = SuccessEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onBack) {
                            Text("К урокам")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Source sentence prompt
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Text(
                    text = activeSentence.sourceSentence,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("source_sentence_text")
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Prevedite na srpski",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    IconButton(
                        onClick = {
                            val text = activeSentence.targetSentenceLatin.ifBlank { activeSentence.targetSentence }
                            viewModel.playAudio(text, activeSentence.audioUri, isTargetLanguage = true)
                        },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Прослушать целевую фразу",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val isKeyboardMode = settings.inputDifficultyMode == InputDifficultyMode.KEYBOARD
            val isSpeechMode = settings.inputDifficultyMode == InputDifficultyMode.SPEECH

            if (isSpeechMode) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val currentTarget = activeSentence.targetSentenceLatin.ifBlank { activeSentence.targetSentence }
                    FloatingActionButton(
                        onClick = {
                            if (speechUiState == SpeechUiState.LISTENING) {
                                speechController.stopListening()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    speechController.startListening("sr-RS", currentTarget)
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        shape = CircleShape,
                        containerColor = if (speechUiState == SpeechUiState.LISTENING) ErrorCoral else MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(64.dp)
                            .testTag("mic_record_button")
                    ) {
                        Icon(
                            imageVector = if (speechUiState == SpeechUiState.LISTENING) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = "Запись речи",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Text(
                        text = speechStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (speechUiState == SpeechUiState.PERMISSION_REQUIRED || speechUiState == SpeechUiState.UNAVAILABLE) {
                            ErrorCoral
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center
                    )

                    OutlinedTextField(
                        value = speechTranscript,
                        onValueChange = {
                            speechTranscript = it
                            if (validationResult != null) {
                                autoAdvanceJob?.cancel()
                                validationResult = null
                                feedbackMessage = ""
                            }
                        },
                        placeholder = { Text("Распознанная или введённая речь...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("speech_transcript_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        if (speechUiState == SpeechUiState.PERMISSION_REQUIRED || speechUiState == SpeechUiState.UNAVAILABLE) {
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null)
                                    )
                                    runCatching { context.startActivity(intent) }
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Открыть настройки")
                            }
                        }

                        TextButton(
                            onClick = { viewModel.setInputDifficultyMode(InputDifficultyMode.TILES) },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("fallback_to_tiles_button")
                        ) {
                            Text("Режим плиток")
                        }
                    }
                }
            } else if (isKeyboardMode) {
                OutlinedTextField(
                    value = typedAnswer,
                    onValueChange = {
                        typedAnswer = it
                        if (validationResult != null) {
                            autoAdvanceJob?.cancel()
                            validationResult = null
                            feedbackMessage = ""
                        }
                    },
                    placeholder = { Text("Введите перевод по-сербски (латиница)...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (typedAnswer.isNotBlank() && validationResult == null) {
                                evaluateCurrentAttempt()
                            }
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("keyboard_answer_input")
                )
            } else {
                // Assembly Bay
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .border(
                            1.5.dp,
                            when (validationResult) {
                                true -> SuccessEmerald
                                false -> ErrorCoral
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            },
                            RoundedCornerShape(14.dp)
                        )
                        .padding(14.dp)
                        .testTag("assembly_bay")
                ) {
                    if (placedTokens.isEmpty()) {
                        Text(
                            text = "Нажимайте на слова ниже для составления фразы...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val expectedForHighlight = remember(activeSentence, promptEpoch) {
                                expectedTokensFor(activeSentence)
                            }
                            placedTokens.forEachIndexed { index, token ->
                                val isMisplaced = validationResult == false && token != expectedForHighlight.getOrNull(index)
                                WordChip(
                                    text = token,
                                    isPlaced = true,
                                    isMisplaced = isMisplaced,
                                    onClick = {
                                        if (validationResult != true) {
                                            autoAdvanceJob?.cancel()
                                            placedTokens.removeAt(index)
                                            poolTokens.add(token)
                                            tileReturns++
                                            validationResult = null
                                            feedbackMessage = ""
                                        }
                                    },
                                    testTag = "placed_chip_$token"
                                )
                            }
                        }
                    }
                }
            }

            // Feedback Message
            AnimatedVisibility(visible = feedbackMessage.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = feedbackMessage,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (validationResult == true) SuccessEmerald else ErrorCoral,
                        modifier = Modifier.weight(1f)
                    )
                    if (validationResult == false) {
                        TextButton(
                            onClick = { showHelpDialog = true },
                            modifier = Modifier.testTag("error_grammar_link")
                        ) {
                            Text("Правило")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            if (!isKeyboardMode && !isSpeechMode) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tile_pool")
                    ) {
                        poolTokens.forEachIndexed { index, token ->
                            WordChip(
                                text = token,
                                isPlaced = false,
                                onClick = {
                                    if (validationResult != true) {
                                        autoAdvanceJob?.cancel()
                                        validationResult = null
                                        feedbackMessage = ""
                                        poolTokens.removeAt(index)
                                        placedTokens.add(token)
                                        if (settings.speakSelectedWordsEnabled) {
                                            viewModel.playAudio(token, isTargetLanguage = true)
                                        }
                                        val expected = expectedTokensFor(activeSentence)
                                        if (settings.autoCheckEnabled && expected.isNotEmpty() && placedTokens.size >= expected.size) {
                                            evaluateCurrentAttempt()
                                        }
                                    }
                                },
                                testTag = "pool_chip_$token"
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Action Row ("Ой, ошибся" + Primary Check / Next button)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isKeyboardMode && !isSpeechMode) {
                    OutlinedButton(
                        onClick = {
                            if (placedTokens.isNotEmpty() && validationResult == null) {
                                val popped = placedTokens.removeAt(placedTokens.lastIndex)
                                poolTokens.add(popped)
                                tileReturns++
                            }
                        },
                        enabled = placedTokens.isNotEmpty() && validationResult == null,
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("undo_last_word_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ой, ошибся", fontWeight = FontWeight.SemiBold)
                    }
                }

                if (validationResult != null && !settings.autoAdvanceEnabled) {
                    Button(
                        onClick = { advanceToNextPrompt() },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("next_sentence_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessEmerald),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Дальше", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                } else {
                    val hasInput = when {
                        isSpeechMode -> speechTranscript.isNotBlank()
                        isKeyboardMode -> typedAnswer.isNotBlank()
                        else -> placedTokens.isNotEmpty()
                    }
                    Button(
                        onClick = { evaluateCurrentAttempt() },
                        enabled = hasInput && validationResult == null,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("check_answer_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (validationResult == true) SuccessEmerald else MaterialTheme.colorScheme.primary
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = if (validationResult == true) "Верно!" else "Проверить ответ",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                }
            }

            // Segmented bottom progress strip (tracks rolling-100 progress toward 4.5 / 5.0)
            SegmentedProgressBar(
                total = 100,
                current = currentLessonData.correctAnswersInLast100,
                correctCount = correctCount,
                wrongCount = wrongCount
            )
        }
    }

    if (showHelpDialog && activeSentence != null) {
        val activeHint = activeSentence.grammarHint.ifBlank {
            "Обратите внимание на порядок слов и позицию кратких форм вспомогательных глаголов."
        }
        GrammarQuickHintSheet(
            grammarGuide = grammarGuide,
            highlightTense = activeSentence.matrixTense,
            highlightForm = activeSentence.matrixForm,
            activeHint = activeHint,
            matrixStats = viewModel.parseMatrixStats(currentLessonData.matrixStatsJson),
            onPlayAudio = { text -> viewModel.playAudio(text, isTargetLanguage = true) },
            onDismiss = { showHelpDialog = false }
        )
    }
}

@Composable
private fun WordChip(
    text: String,
    isPlaced: Boolean,
    onClick: () -> Unit,
    testTag: String,
    isMisplaced: Boolean = false
) {
    Card(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (isMisplaced) Modifier.border(2.dp, ErrorCoral, RoundedCornerShape(10.dp))
                else Modifier
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isMisplaced -> ErrorCoral.copy(alpha = 0.2f)
                isPlaced -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (isPlaced) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SegmentedProgressBar(
    total: Int,
    current: Int,
    correctCount: Int,
    wrongCount: Int
) {
    val barCount = 36
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val completedRatio = if (total > 0) (current.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
        val filledBars = (completedRatio * barCount).toInt()

        for (i in 0 until barCount) {
            val color = when {
                i < filledBars && wrongCount > 0 && i % 5 == 0 -> Color(0xFFEF4444)
                i < filledBars -> Color(0xFF0284C7)
                else -> Color(0xFF1E293B)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(color)
            )
        }
    }
}
