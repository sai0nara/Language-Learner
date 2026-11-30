package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.SpeechRecognitionHelper
import com.example.audio.SpeechRecognizerController
import com.example.audio.SpeechUiState
import com.example.data.generator.ExamTaskGenerator
import com.example.data.generator.LessonParadigmGenerator
import com.example.data.model.LessonEntity
import com.example.data.settings.InputDifficultyMode
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.SuccessEmerald
import com.example.ui.viewmodel.LanguageLearnerViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun ExamSetupTab(
    viewModel: LanguageLearnerViewModel,
    onStartExam: () -> Unit
) {
    val allLessons by viewModel.allLessons.collectAsStateWithLifecycle()
    val recentExams by viewModel.recentExams.collectAsStateWithLifecycle()
    val settings by viewModel.trainerSettings.collectAsStateWithLifecycle()
    val examState by viewModel.examState.collectAsStateWithLifecycle()

    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var initializedDefault by remember { mutableStateOf(false) }

    LaunchedEffect(allLessons) {
        if (allLessons.isEmpty()) return@LaunchedEffect
        val unlockedIds = allLessons.filter { it.isUnlocked }.map { it.id }.toSet()
        if (!initializedDefault) {
            val completedUnlocked = allLessons
                .filter { it.isUnlocked && it.isCompleted }
                .map { it.id }
                .toSet()
            val fallbackFirst = allLessons
                .filter { it.isUnlocked }
                .minByOrNull { it.orderIndex }
                ?.id
            selectedIds = completedUnlocked.ifEmpty { setOfNotNull(fallbackFirst) }
            initializedDefault = true
        } else {
            // Ensure locked lessons never remain selected
            selectedIds = selectedIds.intersect(unlockedIds)
        }
    }

    val sortedLessons = remember(allLessons) { allLessons.sortedBy { it.orderIndex } }
    val selectedUnlockedCount = remember(sortedLessons, selectedIds) {
        sortedLessons.count { it.isUnlocked && it.id in selectedIds }
    }
    val lastExam = recentExams.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        if (lastExam != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Последний экзамен",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Верно: ${lastExam.totalCorrect} из ${lastExam.totalQuestions}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "%.1f / 5.0", lastExam.overallGrade),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (lastExam.overallGrade >= 4.5f) SuccessEmerald else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (examState.excludedEmptyLessonTitles.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = ErrorCoral.copy(alpha = 0.12f))
            ) {
                Text(
                    text = "Пропущены уроки без фраз: ${examState.excludedEmptyLessonTitles.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorCoral,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    selectedIds = sortedLessons.filter { it.isUnlocked }.map { it.id }.toSet()
                },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("exam_select_all_unlocked")
            ) {
                Text("Все открытые", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = { selectedIds = emptySet() },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("exam_clear_selection")
            ) {
                Text("Сбросить выбор", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                InputDifficultyMode.TILES to "Плитки",
                InputDifficultyMode.KEYBOARD to "Клавиатура",
                InputDifficultyMode.SPEECH to "Речь"
            ).forEach { (mode, label) ->
                val isSelected = settings.inputDifficultyMode == mode
                OutlinedButton(
                    onClick = { viewModel.setInputDifficultyMode(mode) },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else {
                            Color.Transparent
                        }
                    )
                ) {
                    Text(
                        text = label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("exam_lessons_list"),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(sortedLessons, key = { it.id }) { lesson ->
                val isChecked = lesson.isUnlocked && lesson.id in selectedIds
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = lesson.isUnlocked) {
                            selectedIds = if (lesson.id in selectedIds) {
                                selectedIds - lesson.id
                            } else {
                                selectedIds + lesson.id
                            }
                        },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (lesson.isUnlocked) {
                            MaterialTheme.colorScheme.surface
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                if (lesson.isUnlocked) {
                                    selectedIds = if (checked) {
                                        selectedIds + lesson.id
                                    } else {
                                        selectedIds - lesson.id
                                    }
                                }
                            },
                            enabled = lesson.isUnlocked,
                            modifier = Modifier.testTag("exam_lesson_checkbox_${lesson.id}")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Урок ${lesson.orderIndex}: ${lesson.title}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (lesson.isUnlocked) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = when {
                                    !lesson.isUnlocked -> "Заблокирован"
                                    lesson.isCompleted -> "Пройден (${String.format(Locale.US, "%.1f / 5.0", lesson.masteryScore)})"
                                    else -> "Открыт (${String.format(Locale.US, "%.1f / 5.0", lesson.masteryScore)})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!lesson.isUnlocked) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Урок заблокирован",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = {
                viewModel.startExam(selectedIds, onStarted = onStartExam)
            },
            enabled = selectedUnlockedCount >= 1,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .testTag("start_exam_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(
                text = if (selectedUnlockedCount >= 1) {
                    "Начать экзамен (${selectedUnlockedCount * 10} заданий)"
                } else {
                    "Выберите хотя бы 1 урок"
                },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExamScreen(
    viewModel: LanguageLearnerViewModel,
    onBack: () -> Unit,
    onRemediateLesson: (LessonEntity) -> Unit
) {
    val context = LocalContext.current
    val examState by viewModel.examState.collectAsStateWithLifecycle()
    val settings by viewModel.trainerSettings.collectAsStateWithLifecycle()
    val allLessons by viewModel.allLessons.collectAsStateWithLifecycle()

    var showAbortDialog by remember { mutableStateOf(false) }

    val inProgress = examState.isActive && !examState.isFinished
    BackHandler(enabled = inProgress) {
        showAbortDialog = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (inProgress) {
                        showAbortDialog = true
                    } else {
                        viewModel.abortExam()
                        onBack()
                    }
                },
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("exam_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            Text(
                text = when {
                    examState.isFinished -> "Результаты экзамена"
                    examState.tasks.isNotEmpty() ->
                        "Экзамен • Вопрос ${examState.currentIndex + 1} из ${examState.totalQuestions}"
                    else -> "Экзамен"
                },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .testTag("exam_progress_header")
            )
        }

        if (examState.isFinished) {
            ExamResultsContent(
                overallGrade = examState.overallGrade,
                totalCorrect = examState.totalCorrect,
                totalQuestions = examState.totalQuestions,
                results = examState.results,
                onRemediate = { lessonId ->
                    val target = allLessons.firstOrNull { it.id == lessonId }
                    if (target != null) {
                        viewModel.abortExam()
                        onRemediateLesson(target)
                    }
                },
                onFinish = {
                    viewModel.abortExam()
                    onBack()
                }
            )
        } else if (examState.tasks.isNotEmpty() && examState.currentIndex in examState.tasks.indices) {
            val currentTask = examState.tasks[examState.currentIndex]
            val scope = rememberCoroutineScope()
            val placedTokens = remember { mutableStateListOf<String>() }
            val poolTokens = remember { mutableStateListOf<String>() }
            var typedAnswer by remember { mutableStateOf("") }
            var speechTranscript by remember { mutableStateOf("") }
            var speechUiState by remember { mutableStateOf(SpeechUiState.IDLE) }
            var speechStatusMessage by remember { mutableStateOf("Нажмите микрофон и произнесите перевод") }
            var validationResult by remember { mutableStateOf<Boolean?>(null) }
            var feedbackMessage by remember { mutableStateOf("") }
            var autoAdvanceJob by remember { mutableStateOf<Job?>(null) }

            val sentence = currentTask.sentence
            val expectedTokens = remember(sentence.id, sentence.tokensJson, sentence.targetSentence) {
                ExamTaskGenerator.expectedTokens(sentence)
            }
            val displayTarget = sentence.targetSentenceLatin.ifBlank { sentence.targetSentence }

            fun submitEvaluation(isCorrect: Boolean) {
                if (validationResult != null) return
                validationResult = isCorrect
                feedbackMessage = if (isCorrect) "Верно!" else "Правильный ответ: $displayTarget"
                viewModel.recordExamAnswer(currentTask.lessonId, isCorrect)
                if (settings.speakFullSentenceEnabled) {
                    viewModel.playAudio(displayTarget, sentence.audioUri, isTargetLanguage = true)
                }
                if (settings.autoAdvanceEnabled) {
                    autoAdvanceJob?.cancel()
                    autoAdvanceJob = scope.launch {
                        delay(if (isCorrect) 900L else 1800L)
                        viewModel.advanceExamQuestion()
                    }
                }
            }

            fun evaluateCurrentInput() {
                if (validationResult != null) return
                val isCorrect = when (settings.inputDifficultyMode) {
                    InputDifficultyMode.TILES -> {
                        placedTokens.map { LessonParadigmGenerator.cleanToken(it) } == expectedTokens
                    }
                    InputDifficultyMode.KEYBOARD -> {
                        SpeechRecognitionHelper.normalizeTokens(typedAnswer) == expectedTokens
                    }
                    InputDifficultyMode.SPEECH -> {
                        SpeechRecognitionHelper.normalizeTokens(speechTranscript) == expectedTokens
                    }
                }
                submitEvaluation(isCorrect)
            }

            LaunchedEffect(examState.currentIndex, sentence.id) {
                autoAdvanceJob?.cancel()
                autoAdvanceJob = null
                validationResult = null
                feedbackMessage = ""
                typedAnswer = ""
                speechTranscript = ""
                speechUiState = SpeechUiState.IDLE
                speechStatusMessage = "Нажмите микрофон и произнесите перевод"
                placedTokens.clear()
                poolTokens.clear()
                poolTokens.addAll(ExamTaskGenerator.buildShuffledWordBank(sentence))
            }

            val speechController = remember(context) {
                SpeechRecognizerController(
                    context = context,
                    onStopAudio = { viewModel.audioController.stop() },
                    onStateChange = { speechUiState = it },
                    onTranscript = { text, _ ->
                        speechTranscript = text
                        if (text.isNotBlank() && validationResult == null && settings.autoCheckEnabled) {
                            val match = SpeechRecognitionHelper.normalizeTokens(text) == expectedTokens
                            submitEvaluation(match)
                        }
                    },
                    onStatusMessage = { speechStatusMessage = it }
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
                    autoAdvanceJob?.cancel()
                }
            }

            val micPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) {
                    speechController.startListening("sr-RS", displayTarget)
                } else {
                    speechUiState = SpeechUiState.PERMISSION_REQUIRED
                    speechStatusMessage = "Нужен доступ к микрофону в настройках устройства"
                }
            }

            val progressFraction = (examState.currentIndex + 1).toFloat() /
                examState.totalQuestions.coerceAtLeast(1).toFloat()
            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Text(
                    text = sentence.sourceSentence,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("exam_source_sentence")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Переведите на сербский",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(
                        onClick = { viewModel.playAudio(displayTarget, sentence.audioUri, isTargetLanguage = true) },
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Прослушать фразу",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val mode = settings.inputDifficultyMode
            when (mode) {
                InputDifficultyMode.KEYBOARD -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        OutlinedTextField(
                            value = typedAnswer,
                            onValueChange = { if (validationResult == null) typedAnswer = it },
                            enabled = validationResult == null,
                            label = { Text("Введите перевод по-сербски") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { evaluateCurrentInput() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("exam_keyboard_input")
                        )
                    }
                }

                InputDifficultyMode.SPEECH -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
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
                                        speechController.startListening("sr-RS", displayTarget)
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
                                contentDescription = "Запись речи"
                            )
                        }
                        Text(
                            text = speechStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = speechTranscript,
                            onValueChange = { if (validationResult == null) speechTranscript = it },
                            enabled = validationResult == null,
                            label = { Text("Распознанный ответ") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("speech_transcript_input")
                        )
                        if (speechUiState == SpeechUiState.PERMISSION_REQUIRED || speechUiState == SpeechUiState.UNAVAILABLE) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (speechUiState == SpeechUiState.PERMISSION_REQUIRED) {
                                    OutlinedButton(
                                        onClick = {
                                            val intent = Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.fromParts("package", context.packageName, null)
                                            )
                                            context.startActivity(intent)
                                        },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text("Открыть настройки")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { viewModel.setInputDifficultyMode(InputDifficultyMode.TILES) },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("fallback_to_tiles_button")
                                ) {
                                    Text("Переключиться на плитки")
                                }
                            }
                        }
                    }
                }

                InputDifficultyMode.TILES -> {
                    val borderColor = when (validationResult) {
                        true -> SuccessEmerald
                        false -> ErrorCoral
                        null -> MaterialTheme.colorScheme.outlineVariant
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 112.dp)
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(2.dp, borderColor, RoundedCornerShape(16.dp))
                            .padding(14.dp)
                            .testTag("exam_answer_bay")
                    ) {
                        if (placedTokens.isEmpty()) {
                            Text(
                                text = "Соберите перевод из слов...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterStart)
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                placedTokens.forEachIndexed { idx, token ->
                                    Box(
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primary)
                                            .clickable(enabled = validationResult == null) {
                                                placedTokens.removeAt(idx)
                                                poolTokens.add(token)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = token,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("exam_tile_pool")
                    ) {
                        poolTokens.forEachIndexed { idx, token ->
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                    .clickable(enabled = validationResult == null) {
                                        poolTokens.removeAt(idx)
                                        placedTokens.add(token)
                                        if (settings.speakSelectedWordsEnabled) {
                                            viewModel.playAudio(token, isTargetLanguage = true)
                                        }
                                        if (settings.autoCheckEnabled && expectedTokens.isNotEmpty() && placedTokens.size >= expectedTokens.size) {
                                            evaluateCurrentInput()
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("pool_chip_$token"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = token,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = feedbackMessage.isNotBlank()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (validationResult == true) {
                            SuccessEmerald.copy(alpha = 0.14f)
                        } else {
                            ErrorCoral.copy(alpha = 0.14f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (validationResult == true) Icons.Default.Check else Icons.Default.Close,
                            contentDescription = null,
                            tint = if (validationResult == true) SuccessEmerald else ErrorCoral
                        )
                        Text(
                            text = feedbackMessage,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (validationResult == true) SuccessEmerald else ErrorCoral,
                            modifier = Modifier.testTag("exam_feedback_text")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (mode == InputDifficultyMode.TILES) {
                    OutlinedButton(
                        onClick = {
                            if (placedTokens.isNotEmpty() && validationResult == null) {
                                val popped = placedTokens.removeAt(placedTokens.lastIndex)
                                poolTokens.add(popped)
                            }
                        },
                        enabled = placedTokens.isNotEmpty() && validationResult == null,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("undo_last_word_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ой, ошибся")
                    }
                }

                val canCheck = when (mode) {
                    InputDifficultyMode.TILES -> placedTokens.isNotEmpty()
                    InputDifficultyMode.KEYBOARD -> typedAnswer.isNotBlank()
                    InputDifficultyMode.SPEECH -> speechTranscript.isNotBlank()
                }

                if (validationResult == null) {
                    if (mode != InputDifficultyMode.TILES || !settings.autoCheckEnabled) {
                        Button(
                            onClick = { evaluateCurrentInput() },
                            enabled = canCheck,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("exam_check_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = "Проверить ответ",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                } else if (!settings.autoAdvanceEnabled) {
                    Button(
                        onClick = { viewModel.advanceExamQuestion() },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 52.dp)
                            .testTag("exam_next_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = "Дальше",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Подготовка экзамена...",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showAbortDialog) {
        AlertDialog(
            onDismissRequest = { showAbortDialog = false },
            title = { Text("Прервать экзамен?") },
            text = { Text("Текущий результат не будет сохранен.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAbortDialog = false
                        viewModel.abortExam()
                        onBack()
                    },
                    modifier = Modifier.testTag("confirm_abort_exam_button")
                ) {
                    Text("Прервать", color = ErrorCoral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAbortDialog = false }) {
                    Text("Продолжить")
                }
            }
        )
    }
}

@Composable
private fun ExamResultsContent(
    overallGrade: Float,
    totalCorrect: Int,
    totalQuestions: Int,
    results: List<com.example.ui.viewmodel.LessonExamResult>,
    onRemediate: (String) -> Unit,
    onFinish: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Итоговый результат",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = String.format(Locale.US, "%.1f / 5.0", overallGrade),
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (overallGrade >= 4.5f) SuccessEmerald else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("exam_overall_grade")
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$totalCorrect из $totalQuestions верно",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Оценка по урокам",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(results, key = { it.lessonId }) { res ->
                val passed = res.grade >= 4.5f
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Урок ${res.orderIndex}: ${res.lessonTitle}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${String.format(Locale.US, "%.1f / 5.0", res.grade)} (${res.correct}/${res.total})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background((if (passed) SuccessEmerald else ErrorCoral).copy(alpha = 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (passed) "Зачет" else "Требует повторения",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (passed) SuccessEmerald else ErrorCoral
                                )
                            }
                        }

                        if (!passed) {
                            HorizontalDivider()
                            OutlinedButton(
                                onClick = { onRemediate(res.lessonId) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("exam_remediate_lesson_${res.orderIndex}")
                            ) {
                                Text("Повторить урок ${res.orderIndex}")
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = onFinish,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .testTag("exam_finish_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Вернуться к урокам", fontWeight = FontWeight.Bold)
        }
    }
}
