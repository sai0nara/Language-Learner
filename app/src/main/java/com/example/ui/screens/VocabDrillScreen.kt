package com.example.ui.screens

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LessonEntity
import com.example.data.model.SrsReviewEntity
import com.example.data.model.VocabItemEntity
import com.example.srs.SpacedRepetitionAlgorithm
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.SuccessEmerald
import com.example.ui.viewmodel.LanguageLearnerViewModel
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun VocabDrillScreen(
    lesson: LessonEntity,
    viewModel: LanguageLearnerViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val vibrator = remember { context.getSystemService(Vibrator::class.java) }
    val rawVocabList by viewModel.activeVocab.collectAsStateWithLifecycle()
    val activeLessonSrs by viewModel.activeLessonSrs.collectAsStateWithLifecycle()
    val settings by viewModel.trainerSettings.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val moshi = remember { Moshi.Builder().build() }
    val stringListType = remember { Types.newParameterizedType(List::class.java, String::class.java) }
    val stringListAdapter = remember { moshi.adapter<List<String>>(stringListType) }

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    // Ordered IDs in the current <=15-word batch
    val batchOrderIds = remember { mutableStateListOf<String>() }
    var freePracticeMode by remember { mutableStateOf(false) }
    var selectedOption by remember { mutableStateOf<String?>(null) }
    var isCorrectState by remember { mutableStateOf<Boolean?>(null) }
    var awaitingNextStep by remember { mutableStateOf(false) }
    var showingWordCard by remember { mutableStateOf(false) }
    var isErrorWordCard by remember { mutableStateOf(false) }
    var wordCardReasonWasPeek by remember { mutableStateOf(false) }
    var promptEpoch by remember { mutableIntStateOf(0) }

    val vocabById = remember(rawVocabList) { rawVocabList.associateBy { it.id } }
    val srsById = remember(activeLessonSrs) { activeLessonSrs.associateBy { it.id } }

    val mergedSrs = remember(rawVocabList, srsById) {
        rawVocabList.map { v ->
            srsById[v.id] ?: SrsReviewEntity(
                id = v.id,
                itemType = "VOCAB",
                lessonId = lesson.id,
                prompt = v.targetWord,
                answer = v.sourceTranslation,
                secondaryText = v.targetWordLatin,
                state = SpacedRepetitionAlgorithm.STATE_UNSEEN,
                points = 0,
                exposures = 0,
                verificationStage = 0,
                dueAt = 0L
            )
        }
    }

    val activeBatchIds = remember(mergedSrs, freePracticeMode) {
        if (freePracticeMode) {
            mergedSrs.map { it.id }
        } else {
            SpacedRepetitionAlgorithm.selectActiveVocabBatch(
                items = mergedSrs,
                nowMs = System.currentTimeMillis()
            ).map { it.id }
        }
    }

    // Keep batchOrderIds synchronized whenever idle (never interrupt mid-feedback or mid-WordCard)
    LaunchedEffect(activeBatchIds, selectedOption, showingWordCard, awaitingNextStep) {
        if (selectedOption == null && !showingWordCard && !awaitingNextStep) {
            val activeSet = activeBatchIds.toSet()
            batchOrderIds.removeAll { it !in activeSet }
            val existingSet = batchOrderIds.toSet()
            activeBatchIds.filter { it !in existingSet }.forEach { batchOrderIds.add(it) }
        }
    }

    val currentWordId = batchOrderIds.firstOrNull()
    val currentVocab = currentWordId?.let { vocabById[it] }
    val currentSrs = currentWordId?.let { id ->
        srsById[id] ?: mergedSrs.firstOrNull { it.id == id }
    }

    // Auto-show introductory Word Card on first exposure (exposures == 0)
    LaunchedEffect(currentWordId, currentSrs?.exposures, selectedTabIndex) {
        if (selectedTabIndex == 0 &&
            currentVocab != null &&
            currentSrs != null &&
            currentSrs.exposures == 0 &&
            selectedOption == null &&
            !awaitingNextStep
        ) {
            showingWordCard = true
            isErrorWordCard = false
            wordCardReasonWasPeek = false
        }
    }

    // Automatic pronunciation on word / Word Card appearance when enabled
    LaunchedEffect(currentWordId, promptEpoch, showingWordCard, selectedTabIndex, settings.speakFullSentenceEnabled) {
        if (selectedTabIndex == 0 && currentVocab != null && settings.speakFullSentenceEnabled && selectedOption == null) {
            val wordToSpeak = currentVocab.targetWordLatin.ifBlank { currentVocab.targetWord }
            viewModel.playAudio(wordToSpeak, currentVocab.audioUri, isTargetLanguage = true)
        }
    }

    fun advanceBatchItem(requeueLater: Boolean) {
        selectedOption = null
        isCorrectState = null
        awaitingNextStep = false
        showingWordCard = false
        isErrorWordCard = false
        wordCardReasonWasPeek = false

        val id = batchOrderIds.firstOrNull()
        if (id != null) {
            batchOrderIds.removeAt(0)
            if (requeueLater) {
                val insertPos = minOf(4, batchOrderIds.size)
                batchOrderIds.add(insertPos, id)
            } else if (id in activeBatchIds) {
                batchOrderIds.add(id)
            }
        }
        promptEpoch++
    }

    val totalWords = rawVocabList.size
    val totalPoints = mergedSrs.sumOf { it.points.coerceIn(0, 5) }
    val vocabLearnedPercent = if (totalWords == 0) {
        0
    } else {
        ((totalPoints.toDouble() / (totalWords * 5.0)) * 100.0).roundToInt().coerceIn(0, 100)
    }
    val learnedOrVerifyingCount = mergedSrs.count { it.points >= 4 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("back_from_vocab_drill")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Column {
                    Text(
                        text = "Lesson ${lesson.orderIndex}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Новые слова",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (selectedTabIndex == 0 && currentVocab != null && currentSrs != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${currentSrs.points} / 5",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("word_points_badge")
                        )
                    }

                    if (!showingWordCard && selectedOption == null) {
                        IconButton(
                            onClick = {
                                viewModel.recordWordAttempt(
                                    vocab = currentVocab,
                                    isCorrect = false,
                                    wordCardOpened = true
                                )
                                showingWordCard = true
                                isErrorWordCard = true
                                wordCardReasonWasPeek = true
                            },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("vocab_peek_card_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Style,
                                contentDescription = "Карточка слова",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            val word = currentVocab.targetWordLatin.ifBlank { currentVocab.targetWord }
                            viewModel.playAudio(word, currentVocab.audioUri, isTargetLanguage = true)
                        },
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("vocab_pronounce_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Прослушать произношение",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Segmented Tabs: Тренировка / Словарь
        TabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = selectedTabIndex == 0,
                onClick = { selectedTabIndex = 0 },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("tab_vocab_train"),
                text = { Text("Тренировка", fontWeight = FontWeight.SemiBold) }
            )
            Tab(
                selected = selectedTabIndex == 1,
                onClick = { selectedTabIndex = 1 },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("tab_vocab_dictionary"),
                text = { Text("Словарь", fontWeight = FontWeight.SemiBold) }
            )
        }

        if (selectedTabIndex == 1) {
            // Browsable Lesson Dictionary ("Словарь") - non-penalized
            if (rawVocabList.isEmpty()) {
                EmptyVocabView(onBack = onBack)
            } else {
                val filteredList = remember(rawVocabList, searchQuery) {
                    val q = searchQuery.trim().lowercase()
                    if (q.isBlank()) {
                        rawVocabList
                    } else {
                        rawVocabList.filter { item ->
                            item.targetWordLatin.lowercase().contains(q) ||
                                item.targetWord.lowercase().contains(q) ||
                                item.sourceTranslation.lowercase().contains(q) ||
                                item.partOfSpeech.lowercase().contains(q)
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    if (rawVocabList.size > 20) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Поиск по словарю...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("dict_search_input")
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("dictionary_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredList, key = { it.id }) { item ->
                            val itemSrs = srsById[item.id]
                            val pts = itemSrs?.points ?: 0
                            val displayWord = item.targetWordLatin.ifBlank { item.targetWord }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = displayWord,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (item.partOfSpeech.isNotBlank()) {
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = item.partOfSpeech,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = item.sourceTranslation,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (item.exampleSentence.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "„${item.exampleSentence}“",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (pts >= 4) SuccessEmerald.copy(alpha = 0.2f)
                                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                            )
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "$pts / 5",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (pts >= 4) SuccessEmerald else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.testTag("dict_points_${item.id}")
                                        )
                                    }

                                    IconButton(
                                        onClick = { viewModel.playAudio(displayWord, item.audioUri, isTargetLanguage = true) },
                                        modifier = Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .testTag("dict_audio_${item.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "Озвучить слово",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (rawVocabList.isEmpty()) {
            EmptyVocabView(onBack = onBack)
        } else if (currentVocab == null || currentSrs == null) {
            // All words in lesson are at >= 4 points (awaiting multi-day verification or LEARNED)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp)
                    .testTag("vocab_batch_complete_view"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = SuccessEmerald,
                    modifier = Modifier.size(72.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Отличная работа!",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Все $totalWords слов урока набрали 4+ балла и отправлены на проверку (1д • 2д • 7д).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = { selectedTabIndex = 1 },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_dictionary_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Открыть словарь", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        freePracticeMode = true
                        batchOrderIds.clear()
                        batchOrderIds.addAll(rawVocabList.map { it.id }.shuffled())
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("restart_drill_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Свободное повторение", fontWeight = FontWeight.Bold)
                }
            }
        } else if (showingWordCard) {
            val displayWord = currentVocab.targetWordLatin.ifBlank { currentVocab.targetWord }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                VocabWordCard(
                    word = displayWord,
                    partOfSpeech = currentVocab.partOfSpeech,
                    translation = currentVocab.sourceTranslation,
                    exampleSentence = currentVocab.exampleSentence,
                    points = currentSrs.points,
                    isErrorReview = isErrorWordCard,
                    onPlayAudio = {
                        viewModel.playAudio(displayWord, currentVocab.audioUri, isTargetLanguage = true)
                    },
                    onContinue = {
                        if (currentSrs.exposures == 0 && !isErrorWordCard && !wordCardReasonWasPeek) {
                            viewModel.markWordIntroduced(currentVocab)
                            showingWordCard = false
                            promptEpoch++
                        } else {
                            advanceBatchItem(requeueLater = true)
                        }
                    }
                )
            }
        } else {
            // Active 2x2 Quiz View
            val options = remember(currentVocab.id, rawVocabList) {
                val parsedDistractors = try {
                    stringListAdapter.fromJson(currentVocab.distractorsJson) ?: emptyList()
                } catch (_: Exception) {
                    emptyList()
                }.filter { it.isNotBlank() && it != currentVocab.sourceTranslation }.distinct()

                val needed = (3 - parsedDistractors.size).coerceAtLeast(0)
                val fallback = if (needed > 0) {
                    rawVocabList.map { it.sourceTranslation }
                        .filter { it.isNotBlank() && it != currentVocab.sourceTranslation && it !in parsedDistractors }
                        .distinct()
                        .take(needed)
                } else {
                    emptyList()
                }
                (listOf(currentVocab.sourceTranslation) + parsedDistractors.take(3) + fallback).distinct().shuffled()
            }

            Spacer(modifier = Modifier.weight(0.4f))

            val targetDisplay = currentVocab.targetWordLatin.ifBlank { currentVocab.targetWord }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = targetDisplay,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("target_word_prompt")
                )

                if (currentVocab.partOfSpeech.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = currentVocab.partOfSpeech,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (currentVocab.exampleSentence.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "„${currentVocab.exampleSentence}“",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.5f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                options.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        pair.forEach { optionText ->
                            val isSelected = selectedOption == optionText
                            val isTarget = optionText == currentVocab.sourceTranslation

                            val targetBgColor = when {
                                isSelected && isCorrectState == true -> SuccessEmerald
                                isSelected && isCorrectState == false -> ErrorCoral
                                selectedOption != null && isTarget -> SuccessEmerald.copy(alpha = 0.8f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }

                            val animatedBg by animateColorAsState(targetValue = targetBgColor, label = "card_color")
                            val shakeOffset = remember(currentWordId, promptEpoch, optionText) { Animatable(0f) }
                            LaunchedEffect(isSelected, isCorrectState) {
                                if (isSelected && isCorrectState == false) {
                                    listOf(-14f, 14f, -10f, 10f, 0f).forEach { target ->
                                        shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 45))
                                    }
                                }
                            }

                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(64.dp)
                                    .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = selectedOption == null) {
                                        selectedOption = optionText
                                        viewModel.recordWordAttempt(
                                            vocab = currentVocab,
                                            isCorrect = isTarget,
                                            wordCardOpened = false
                                        )
                                        if (isTarget) {
                                            isCorrectState = true
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                vibrator?.vibrate(
                                                    VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE)
                                                )
                                            }
                                            if (settings.autoAdvanceEnabled) {
                                                scope.launch {
                                                    delay(500)
                                                    advanceBatchItem(requeueLater = false)
                                                }
                                            } else {
                                                awaitingNextStep = true
                                            }
                                        } else {
                                            isCorrectState = false
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                vibrator?.vibrate(
                                                    VibrationEffect.createOneShot(120, VibrationEffect.DEFAULT_AMPLITUDE)
                                                )
                                            }
                                            scope.launch {
                                                delay(800)
                                                selectedOption = null
                                                isCorrectState = null
                                                showingWordCard = true
                                                isErrorWordCard = true
                                                wordCardReasonWasPeek = false
                                            }
                                        }
                                    }
                                    .testTag("option_card_$optionText"),
                                colors = CardDefaults.cardColors(containerColor = animatedBg)
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = optionText,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                        color = if (isSelected || (selectedOption != null && isTarget)) Color.White else MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )
                                }
                            }
                        }

                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            if (awaitingNextStep) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = { advanceBatchItem(requeueLater = false) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .height(48.dp)
                        .testTag("vocab_next_button")
                ) {
                    Text("Дальше", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.weight(0.4f))

            VocabDrillProgressBar(
                vocabLearnedPercent = vocabLearnedPercent,
                learnedOrVerifyingCount = learnedOrVerifyingCount,
                totalWords = totalWords
            )
        }
    }
}

@Composable
fun VocabWordCard(
    word: String,
    partOfSpeech: String,
    translation: String,
    exampleSentence: String,
    points: Int,
    isErrorReview: Boolean,
    onPlayAudio: () -> Unit,
    onContinue: () -> Unit,
    continueLabel: String = "Понятно"
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("word_card_view"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isErrorReview) "Карточка слова (-2 балла)" else "Новое слово",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (isErrorReview) ErrorCoral else MaterialTheme.colorScheme.primary
                )
                IconButton(
                    onClick = onPlayAudio,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("word_card_audio_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Озвучить слово",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = word,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            if (partOfSpeech.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = partOfSpeech,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = translation,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = SuccessEmerald,
                textAlign = TextAlign.Center
            )

            if (exampleSentence.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "„$exampleSentence“",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Баллы слова: $points / 5",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("word_card_continue_button"),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(continueLabel, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun EmptyVocabView(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp)
            .testTag("vocab_empty_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.MenuBook,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Словарь пуст",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "В этом уроке пока нет добавленных слов.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onBack,
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(48.dp)
        ) {
            Text("Вернуться к уроку", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun VocabDrillProgressBar(
    vocabLearnedPercent: Int,
    learnedOrVerifyingCount: Int,
    totalWords: Int
) {
    val clampedPercent = vocabLearnedPercent.coerceIn(0, 100)
    val progress = clampedPercent / 100f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "$clampedPercent% ($learnedOrVerifyingCount / $totalWords слов 4+)",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}
