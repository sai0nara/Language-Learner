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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.example.data.model.SrsReviewEntity
import com.example.srs.SpacedRepetitionAlgorithm
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.SuccessEmerald
import com.example.ui.viewmodel.LanguageLearnerViewModel
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Polyglot Words delayed verification session (`VERIFYING_1D -> VERIFYING_2D -> VERIFYING_7D -> LEARNED`)
 * using contextual 2x2 translation quiz cards and [VocabWordCard] penalty reveals (`-2` points -> `LEARNING`).
 */
@Composable
fun SpacedRepetitionScreen(
    viewModel: LanguageLearnerViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val vibrator = remember { context.getSystemService(Vibrator::class.java) }
    val dueItems by viewModel.dueVerifyingItems.collectAsStateWithLifecycle()
    val allVocab by viewModel.allVocab.collectAsStateWithLifecycle()
    val settings by viewModel.trainerSettings.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val moshi = remember { Moshi.Builder().build() }
    val stringListType = remember { Types.newParameterizedType(List::class.java, String::class.java) }
    val stringListAdapter = remember { moshi.adapter<List<String>>(stringListType) }

    val vocabById = remember(allVocab) { allVocab.associateBy { it.id } }

    // Frozen snapshot queue for the current verification session so DB updates never jump the active card
    val sessionQueue = remember { mutableStateListOf<SrsReviewEntity>() }
    val completedInSession = remember { mutableStateListOf<String>() }

    var selectedOption by remember { mutableStateOf<String?>(null) }
    var isCorrectState by remember { mutableStateOf<Boolean?>(null) }
    var awaitingNextStep by remember { mutableStateOf(false) }
    var showingWordCard by remember { mutableStateOf(false) }
    var promptEpoch by remember { mutableIntStateOf(0) }
    var promotedCount by remember { mutableIntStateOf(0) }
    var demotedCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(dueItems, selectedOption, showingWordCard, awaitingNextStep) {
        if (selectedOption == null && !showingWordCard && !awaitingNextStep) {
            val freshDue = dueItems
                .filter { it.id !in completedInSession }
                .sortedBy { it.dueAt }
            val existingIds = sessionQueue.map { it.id }.toSet()
            freshDue.filter { it.id !in existingIds }.forEach { sessionQueue.add(it) }
            val freshById = freshDue.associateBy { it.id }
            for (i in sessionQueue.indices.reversed()) {
                val id = sessionQueue[i].id
                if (id in completedInSession) {
                    sessionQueue.removeAt(i)
                } else {
                    freshById[id]?.let { sessionQueue[i] = it }
                }
            }
        }
    }

    val currentItem = sessionQueue.firstOrNull()
    val matchedVocab = currentItem?.let { vocabById[it.id] }
    val totalSessionSize = completedInSession.size + sessionQueue.size

    // Optional automatic pronunciation when each verification word appears
    LaunchedEffect(currentItem?.id, promptEpoch, showingWordCard, settings.speakFullSentenceEnabled) {
        if (currentItem != null && settings.speakFullSentenceEnabled && selectedOption == null && !showingWordCard) {
            val wordToSpeak = currentItem.secondaryText.ifBlank { currentItem.prompt }
            viewModel.playAudio(wordToSpeak, matchedVocab?.audioUri, isTargetLanguage = true)
        }
    }

    fun advanceToNextItem() {
        val current = sessionQueue.firstOrNull()
        if (current != null) {
            if (current.id !in completedInSession) {
                completedInSession.add(current.id)
            }
            sessionQueue.removeAt(0)
        }
        selectedOption = null
        isCorrectState = null
        awaitingNextStep = false
        showingWordCard = false
        promptEpoch++
    }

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
                        .testTag("back_from_srs")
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
                        text = "Повторение слов",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Проверка 1д • 2д • 7д",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (currentItem != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val stageLabel = when (currentItem.state) {
                        SpacedRepetitionAlgorithm.STATE_VERIFYING_1D -> "1д"
                        SpacedRepetitionAlgorithm.STATE_VERIFYING_2D -> "2д"
                        SpacedRepetitionAlgorithm.STATE_VERIFYING_7D -> "7д"
                        else -> "1д"
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stageLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.testTag("srs_stage_badge")
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${currentItem.points} / 5",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("srs_points_badge")
                        )
                    }

                    if (!showingWordCard && selectedOption == null) {
                        IconButton(
                            onClick = {
                                viewModel.recordVerificationAttempt(
                                    item = currentItem,
                                    isCorrect = false,
                                    wordCardOpened = true
                                )
                                demotedCount++
                                showingWordCard = true
                            },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("srs_peek_card_button")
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
                            val word = currentItem.secondaryText.ifBlank { currentItem.prompt }
                            viewModel.playAudio(word, matchedVocab?.audioUri, isTargetLanguage = true)
                        },
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("srs_pronounce_button")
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

        if (currentItem == null) {
            val totalReviewed = completedInSession.size
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp)
                    .testTag("srs_empty_state"),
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
                    text = "Очередь чиста!",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (totalReviewed > 0) {
                        "Проверено слов: $totalReviewed • Повышено: $promotedCount • На доработку (-2): $demotedCount"
                    } else {
                        "Все слова на проверке (1д • 2д • 7д) ждут своего интервала."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onBack,
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(48.dp)
                        .testTag("srs_done_back_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Вернуться к урокам", fontWeight = FontWeight.Bold)
                }
            }
        } else if (showingWordCard) {
            val displayWord = currentItem.secondaryText.ifBlank { currentItem.prompt }
            val updatedPoints = (currentItem.points - 2).coerceAtLeast(0)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                VocabWordCard(
                    word = displayWord,
                    partOfSpeech = matchedVocab?.partOfSpeech.orEmpty(),
                    translation = currentItem.answer,
                    exampleSentence = matchedVocab?.exampleSentence.orEmpty(),
                    points = updatedPoints,
                    isErrorReview = true,
                    onPlayAudio = {
                        viewModel.playAudio(displayWord, matchedVocab?.audioUri, isTargetLanguage = true)
                    },
                    onContinue = { advanceToNextItem() },
                    continueLabel = "Продолжить"
                )
            }
        } else {
            val options = remember(currentItem.id, matchedVocab, allVocab) {
                val parsedDistractors = try {
                    matchedVocab?.distractorsJson?.let { stringListAdapter.fromJson(it) } ?: emptyList()
                } catch (_: Exception) {
                    emptyList()
                }.filter { it.isNotBlank() && it != currentItem.answer }.distinct()

                val needed = (3 - parsedDistractors.size).coerceAtLeast(0)
                val fallback = if (needed > 0) {
                    allVocab.map { it.sourceTranslation }
                        .filter { it.isNotBlank() && it != currentItem.answer && it !in parsedDistractors }
                        .distinct()
                        .take(needed)
                } else {
                    emptyList()
                }
                (listOf(currentItem.answer) + parsedDistractors.take(3) + fallback).distinct().shuffled()
            }

            Spacer(modifier = Modifier.weight(0.4f))

            val displayWord = currentItem.secondaryText.ifBlank { currentItem.prompt }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = displayWord,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("srs_word_prompt")
                )

                val pos = matchedVocab?.partOfSpeech.orEmpty()
                if (pos.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = pos,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                val example = matchedVocab?.exampleSentence.orEmpty()
                if (example.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "„$example“",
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
                            val isTarget = optionText == currentItem.answer

                            val targetBgColor = when {
                                isSelected && isCorrectState == true -> SuccessEmerald
                                isSelected && isCorrectState == false -> ErrorCoral
                                selectedOption != null && isTarget -> SuccessEmerald.copy(alpha = 0.8f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }

                            val animatedBg by animateColorAsState(targetValue = targetBgColor, label = "srs_card_color")
                            val shakeOffset = remember(currentItem.id, promptEpoch, optionText) { Animatable(0f) }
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
                                        viewModel.recordVerificationAttempt(
                                            item = currentItem,
                                            isCorrect = isTarget,
                                            wordCardOpened = false
                                        )
                                        if (isTarget) {
                                            isCorrectState = true
                                            promotedCount++
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                vibrator?.vibrate(
                                                    VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE)
                                                )
                                            }
                                            if (settings.autoAdvanceEnabled) {
                                                scope.launch {
                                                    delay(500)
                                                    advanceToNextItem()
                                                }
                                            } else {
                                                awaitingNextStep = true
                                            }
                                        } else {
                                            isCorrectState = false
                                            demotedCount++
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
                    onClick = { advanceToNextItem() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .height(48.dp)
                        .testTag("srs_next_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessEmerald)
                ) {
                    Text("Дальше", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.weight(0.5f))

            val doneCount = completedInSession.size
            val denom = totalSessionSize.coerceAtLeast(1)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Осталось на проверке: ${sessionQueue.size} (проверено $doneCount / $denom)",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (doneCount.toFloat() / denom.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}
