package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ConjugationCell
import com.example.data.model.ConjugationMatrixData
import com.example.data.model.GrammarGuideEntity
import com.example.data.model.LessonEntity
import com.example.data.model.MatrixCellStat
import com.example.data.model.MatrixCellStatus
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.SuccessEmerald
import com.example.ui.viewmodel.LanguageLearnerViewModel
import com.squareup.moshi.Moshi

@Composable
fun GrammarMatrixScreen(
    lesson: LessonEntity,
    viewModel: LanguageLearnerViewModel,
    onBack: () -> Unit
) {
    val grammarGuide by viewModel.activeGrammar.collectAsStateWithLifecycle()
    val matrixStats = remember(lesson.matrixStatsJson) {
        viewModel.parseMatrixStats(lesson.matrixStatsJson)
    }

    val moshi = remember { Moshi.Builder().build() }
    val matrixAdapter = remember { moshi.adapter(ConjugationMatrixData::class.java) }

    val matrixData = remember(grammarGuide) {
        parseMatrixData(grammarGuide, matrixAdapter)
    }

    var selectedCell by remember { mutableStateOf<ConjugationCell?>(null) }
    val verticalScroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Top Navigation Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("back_from_grammar")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад к уроку",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            Column {
                Text(
                    text = "Помощь",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Lesson ${lesson.orderIndex}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(verticalScroll)
                .padding(16.dp)
        ) {
            Text(
                text = grammarGuide?.title ?: lesson.title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = lesson.subtitle,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            val explanation = grammarGuide?.explanationMarkdown ?: ""
            if (explanation.isNotBlank()) {
                GrammarRuleCard(explanation = explanation)
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Сводная матрица 3x3 (Полиглот)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Нажмите на любую ячейку матрицы для просмотра примеров и прослушивания.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (matrixData != null && matrixData.cells.isNotEmpty()) {
                Matrix3x3Table(
                    matrixData = matrixData,
                    selectedCell = selectedCell,
                    matrixStats = matrixStats,
                    onSelectCell = { selectedCell = it }
                )
            } else {
                FallbackMatrixTable()
            }

            selectedCell?.let { cell ->
                Spacer(modifier = Modifier.height(20.dp))
                SelectedMatrixCellCard(
                    cell = cell,
                    onPlayAudio = { text -> viewModel.playAudio(text, isTargetLanguage = true) }
                )
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

/**
 * Context-synchronized Quick Hint modal bottom sheet invoked from [SentencePracticeScreen]
 * (`?` icon or `"Правило"` error link), pre-selecting the cell matching ([highlightTense], [highlightForm]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrammarQuickHintSheet(
    grammarGuide: GrammarGuideEntity?,
    highlightTense: String?,
    highlightForm: String?,
    activeHint: String = "",
    matrixStats: Map<String, MatrixCellStat> = emptyMap(),
    onPlayAudio: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val moshi = remember { Moshi.Builder().build() }
    val matrixAdapter = remember { moshi.adapter(ConjugationMatrixData::class.java) }
    val matrixData = remember(grammarGuide) { parseMatrixData(grammarGuide, matrixAdapter) }

    val initialCell = remember(matrixData, highlightTense, highlightForm) {
        findMatchingCell(matrixData, highlightTense, highlightForm)
    }
    var selectedCell by remember(initialCell) { mutableStateOf(initialCell) }
    val scrollState = rememberScrollState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("grammar_quick_hint_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Подсказка по грамматике",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val guideTitle = grammarGuide?.title.orEmpty()
                    if (guideTitle.isNotBlank()) {
                        Text(
                            text = guideTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("dismiss_quick_hint_button")
                ) {
                    Text("Понятно", fontWeight = FontWeight.Bold)
                }
            }

            if (activeHint.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_hint_banner"),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = activeHint,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (matrixData != null && matrixData.cells.isNotEmpty()) {
                Matrix3x3Table(
                    matrixData = matrixData,
                    selectedCell = selectedCell,
                    highlightedCell = initialCell,
                    matrixStats = matrixStats,
                    onSelectCell = { selectedCell = it }
                )
            } else {
                FallbackMatrixTable()
            }

            selectedCell?.let { cell ->
                Spacer(modifier = Modifier.height(16.dp))
                SelectedMatrixCellCard(cell = cell, onPlayAudio = onPlayAudio)
            }

            val explanation = grammarGuide?.explanationMarkdown.orEmpty()
            if (explanation.isNotBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                GrammarRuleCard(explanation = explanation)
            }
        }
    }
}

private fun parseMatrixData(
    guide: GrammarGuideEntity?,
    adapter: com.squareup.moshi.JsonAdapter<ConjugationMatrixData>
): ConjugationMatrixData? {
    if (guide == null || guide.matrixJson.isBlank()) return null
    return try {
        adapter.fromJson(guide.matrixJson)
    } catch (_: Exception) {
        null
    }
}

private fun findMatchingCell(
    matrixData: ConjugationMatrixData?,
    tense: String?,
    form: String?
): ConjugationCell? {
    val cells = matrixData?.cells ?: return null
    if (cells.isEmpty()) return null
    val normTense = tense?.trim()?.lowercase().orEmpty()
    val normFormPrefix = form?.trim()?.lowercase()?.take(5).orEmpty()

    return cells.firstOrNull { cell ->
        val matchesTense = normTense.isBlank() || cell.tense.trim().lowercase() == normTense
        val matchesForm = normFormPrefix.isBlank() || cell.formType.trim().lowercase().startsWith(normFormPrefix)
        matchesTense && matchesForm
    } ?: cells.firstOrNull { cell ->
        normTense.isNotBlank() && cell.tense.trim().lowercase() == normTense
    } ?: cells.firstOrNull()
}

@Composable
private fun GrammarRuleCard(explanation: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Грамматическое правило",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 22.sp
            )
        }
    }
}

@Composable
private fun SelectedMatrixCellCard(
    cell: ConjugationCell,
    onPlayAudio: (String) -> Unit
) {
    val displayExampleSerbian = cell.exampleSerbianLatin.ifBlank { cell.exampleSerbian }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("selected_matrix_cell_card"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${cell.formType} • ${cell.tense}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )

                IconButton(
                    onClick = { onPlayAudio(displayExampleSerbian) },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Озвучить пример",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Формула: ${cell.formula}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = displayExampleSerbian,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = cell.exampleRussian,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
            )

            if (cell.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Примечание: ${cell.notes}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun Matrix3x3Table(
    matrixData: ConjugationMatrixData,
    selectedCell: ConjugationCell?,
    highlightedCell: ConjugationCell? = null,
    matrixStats: Map<String, MatrixCellStat> = emptyMap(),
    onSelectCell: (ConjugationCell) -> Unit
) {
    val horizontalScroll = rememberScrollState()

    val forms = listOf("Interrogative (?)", "Affirmative (+)", "Negative (-)")
    val tenses = listOf("Past", "Present", "Future")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(horizontalScroll)
        ) {
            // Header Row
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(vertical = 8.dp)
            ) {
                Box(modifier = Modifier.width(90.dp).padding(horizontal = 8.dp)) {
                    Text(
                        text = "Время",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                forms.forEach { form ->
                    Box(
                        modifier = Modifier
                            .width(150.dp)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = form,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Tense Rows
            tenses.forEach { tense ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.width(90.dp).padding(horizontal = 8.dp)) {
                        Text(
                            text = when (tense) {
                                "Past" -> "Прошедшее\n(Перфекат)"
                                "Present" -> "Настоящее\n(Презент)"
                                else -> "Будущее\n(Футур I)"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    forms.forEach { form ->
                        val cell = matrixData.cells.firstOrNull { it.formType.startsWith(form.take(5)) && it.tense == tense }
                            ?: matrixData.cells.firstOrNull { it.tense == tense }

                        val formKey = form.substringBefore(" ").uppercase()
                        val coordKey = "${tense.uppercase()}_$formKey"
                        val status = matrixStats[coordKey]?.cellStatus
                        val statusColor = when (status) {
                            MatrixCellStatus.WEAK -> ErrorCoral
                            MatrixCellStatus.PROFICIENT -> MaterialTheme.colorScheme.primary
                            MatrixCellStatus.MASTERED -> SuccessEmerald
                            else -> null
                        }

                        val isCurrentSelected = cell != null && selectedCell == cell
                        val isPreHighlighted = cell != null && highlightedCell == cell

                        Box(
                            modifier = Modifier
                                .width(150.dp)
                                .defaultMinSize(minHeight = 48.dp)
                                .padding(4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        isCurrentSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                        isPreHighlighted -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                )
                                .border(
                                    if (isCurrentSelected || isPreHighlighted) 1.5.dp else 1.dp,
                                    when {
                                        isCurrentSelected -> MaterialTheme.colorScheme.primary
                                        isPreHighlighted -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                    },
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    if (cell != null) onSelectCell(cell)
                                }
                                .padding(8.dp)
                                .testTag("matrix_cell_$coordKey"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (statusColor != null) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(statusColor)
                                )
                            }

                            Text(
                                text = cell?.formula ?: "—",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (isCurrentSelected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FallbackMatrixTable() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Матрица спряжения сербского глагола:",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "• Prezent: radim, radiš, radi, radimo, radite, rade\n" +
                        "• Perfekat: ja sam radio, ti si radio, on je radio...\n" +
                        "• Futur I: ja ću raditi / radiću, radićeš, radiće...\n" +
                        "• Отрицание: ne radim (наст.) / nisam radio (прош.) / neću raditi (буд.)\n" +
                        "• Вопрос: Da li radiš? / Jesi li radio? / Hoćeš li raditi?",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 20.sp
            )
        }
    }
}
