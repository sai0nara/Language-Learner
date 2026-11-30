package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LessonEntity
import com.example.data.settings.AccentPalette
import com.example.data.settings.InputDifficultyMode
import com.example.data.settings.TrainerSettings
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.SuccessEmerald
import com.example.ui.viewmodel.LanguageLearnerViewModel
import java.util.Locale

@Composable
fun CurriculumScreen(
    viewModel: LanguageLearnerViewModel,
    onOpenLesson: (LessonEntity) -> Unit,
    onOpenSrsReview: () -> Unit,
    onOpenImportExport: () -> Unit,
    onOpenExam: () -> Unit = {},
    examTabContent: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val lessons by viewModel.allLessons.collectAsStateWithLifecycle()
    val dueCount by viewModel.dueVerifyingCount.collectAsStateWithLifecycle()
    val isDark by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val settings by viewModel.trainerSettings.collectAsStateWithLifecycle()

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // App Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Полиглот",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Srpski jezik (B1)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { showSettingsSheet = true },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Настройки тренажера",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Dark / Light Theme toggle
                IconButton(
                    onClick = { viewModel.toggleDarkTheme() },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("toggle_theme_button")
                ) {
                    Icon(
                        imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = "Переключить тему оформления",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Navigation Tabs (Lessons, Spaced Repetition, Exam, Importer)
        TabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth()
        ) {
            Tab(
                selected = selectedTabIndex == 0,
                onClick = { selectedTabIndex = 0 },
                modifier = Modifier.testTag("tab_lessons"),
                text = { Text("Уроки", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, fontSize = 12.sp) },
                icon = {
                    Icon(Icons.Default.School, contentDescription = "Список уроков")
                }
            )

            Tab(
                selected = selectedTabIndex == 1,
                onClick = { selectedTabIndex = 1 },
                modifier = Modifier.testTag("tab_srs"),
                text = { Text("Повторение", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, fontSize = 12.sp) },
                icon = {
                    BadgedBox(
                        badge = {
                            if (dueCount > 0) {
                                Badge(containerColor = MaterialTheme.colorScheme.error) {
                                    Text("$dueCount", color = Color.White)
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Default.Psychology, contentDescription = "Интервальное повторение")
                    }
                }
            )

            Tab(
                selected = selectedTabIndex == 2,
                onClick = { selectedTabIndex = 2 },
                modifier = Modifier.testTag("tab_exam"),
                text = { Text("Экзамен", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, fontSize = 12.sp) },
                icon = {
                    Icon(Icons.Default.AssignmentTurnedIn, contentDescription = "Экзамен")
                }
            )

            Tab(
                selected = selectedTabIndex == 3,
                onClick = { selectedTabIndex = 3 },
                modifier = Modifier.testTag("tab_import"),
                text = { Text("Импорт", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, fontSize = 12.sp) },
                icon = {
                    Icon(Icons.Default.FileDownload, contentDescription = "Импорт уроков и словарей")
                }
            )
        }

        when (selectedTabIndex) {
            0 -> {
                // Lessons Stream
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("lesson_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(lessons, key = { it.id }) { lesson ->
                            LessonStreamCard(
                                lesson = lesson,
                                onClick = {
                                    if (lesson.isUnlocked) {
                                        viewModel.selectLesson(lesson)
                                        onOpenLesson(lesson)
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Урок заблокирован. Наберите оценку 4.5 (90/100) в Уроке ${lesson.orderIndex - 1}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            )
                        }

                        item {
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }

                    // Floating Bottom "Продолжить урок" bar
                    if (lessons.isNotEmpty()) {
                        val active = lessons.firstOrNull { it.isUnlocked && !it.isCompleted }
                            ?: lessons.firstOrNull { it.isUnlocked }
                            ?: lessons.first()

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f))
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.selectLesson(active)
                                    onOpenLesson(active)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("resume_active_lesson_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Продолжить: ${active.title}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            1 -> {
                SpacedRepetitionLauncherTab(
                    dueCount = dueCount,
                    onStartReview = onOpenSrsReview
                )
            }

            2 -> {
                if (examTabContent != null) {
                    examTabContent()
                } else {
                    ExamLauncherPlaceholder(onOpenExam = onOpenExam)
                }
            }

            3 -> {
                QuickImporterTab(onOpenFullImporter = onOpenImportExport)
            }
        }
    }

    if (showSettingsSheet) {
        TrainerSettingsSheet(
            settings = settings,
            isDarkTheme = isDark,
            onAutoCheckChange = { viewModel.setAutoCheckEnabled(it) },
            onAutoAdvanceChange = { viewModel.setAutoAdvanceEnabled(it) },
            onSpeakWordsChange = { viewModel.setSpeakSelectedWordsEnabled(it) },
            onSpeakSentenceChange = { viewModel.setSpeakFullSentenceEnabled(it) },
            onInputModeChange = { viewModel.setInputDifficultyMode(it) },
            onPaletteChange = { viewModel.setAccentPalette(it) },
            onDarkThemeChange = { viewModel.setDarkTheme(it) },
            onResetAllProgress = {
                viewModel.resetAllLearningProgress()
                showSettingsSheet = false
            },
            onDismiss = { showSettingsSheet = false }
        )
    }
}

@Composable
private fun ExamLauncherPlaceholder(onOpenExam: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.AssignmentTurnedIn,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Многоурочный экзамен",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Проверьте знания по всем открытым урокам (10 вопросов на каждый выбранный урок).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onOpenExam,
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .height(48.dp)
        ) {
            Text("Открыть экзамен", fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrainerSettingsSheet(
    settings: TrainerSettings,
    isDarkTheme: Boolean,
    onAutoCheckChange: (Boolean) -> Unit,
    onAutoAdvanceChange: (Boolean) -> Unit,
    onSpeakWordsChange: (Boolean) -> Unit,
    onSpeakSentenceChange: (Boolean) -> Unit,
    onInputModeChange: (InputDifficultyMode) -> Unit,
    onPaletteChange: (AccentPalette) -> Unit,
    onDarkThemeChange: (Boolean) -> Unit,
    onResetAllProgress: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showResetDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("trainer_settings_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Настройки тренажера",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_settings_sheet_button")
                ) {
                    Text("Готово", fontWeight = FontWeight.Bold)
                }
            }

            SettingsSwitchRow(
                title = "Автоматическая проверка",
                subtitle = "Проверять сразу после выбора последнего слова",
                checked = settings.autoCheckEnabled,
                onCheckedChange = onAutoCheckChange,
                testTag = "setting_auto_check_switch"
            )

            SettingsSwitchRow(
                title = "Автоматический переход",
                subtitle = "Переходить к следующему заданию без кнопки «Дальше»",
                checked = settings.autoAdvanceEnabled,
                onCheckedChange = onAutoAdvanceChange,
                testTag = "setting_auto_advance_switch"
            )

            SettingsSwitchRow(
                title = "Озвучивать нажатые слова",
                subtitle = "Произносить каждое выбранное слово при сборке",
                checked = settings.speakSelectedWordsEnabled,
                onCheckedChange = onSpeakWordsChange,
                testTag = "setting_speak_words_switch"
            )

            SettingsSwitchRow(
                title = "Озвучивать целую фразу",
                subtitle = "Произносить полную целевую фразу при проверке",
                checked = settings.speakFullSentenceEnabled,
                onCheckedChange = onSpeakSentenceChange,
                testTag = "setting_speak_sentence_switch"
            )

            SettingsSwitchRow(
                title = "Тёмная тема",
                subtitle = "Переключить светлое / тёмное оформление",
                checked = isDarkTheme,
                onCheckedChange = onDarkThemeChange,
                testTag = "setting_dark_theme_switch"
            )

            HorizontalDivider()

            Text(
                text = "Режим ввода в предложениях",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InputDifficultyMode.entries.forEach { mode ->
                    val label = when (mode) {
                        InputDifficultyMode.TILES -> "Плитки"
                        InputDifficultyMode.KEYBOARD -> "Клавиатура"
                        InputDifficultyMode.SPEECH -> "Голос"
                    }
                    FilterChip(
                        selected = settings.inputDifficultyMode == mode,
                        onClick = { onInputModeChange(mode) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("setting_mode_${mode.name}")
                    )
                }
            }

            Text(
                text = "Цветовая палитра",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AccentPalette.entries.forEach { palette ->
                    FilterChip(
                        selected = settings.accentPalette == palette,
                        onClick = { onPaletteChange(palette) },
                        label = { Text(palette.displayName, fontSize = 11.sp) },
                        modifier = Modifier.testTag("setting_palette_${palette.name}")
                    )
                }
            }

            HorizontalDivider()

            OutlinedButton(
                onClick = { showResetDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("setting_reset_all_progress_button"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorCoral)
            ) {
                Text("Сбросить весь прогресс обучения", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Сбросить весь прогресс?") },
            text = {
                Text("Все оценки уроков, баллы слов (0–5) и статистика матрицы 3x3 будут сброшены, но программа останется загруженной.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetAllProgress()
                    },
                    modifier = Modifier.testTag("confirm_reset_all_progress_button")
                ) {
                    Text("Сбросить", color = ErrorCoral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
fun LessonStreamCard(
    lesson: LessonEntity,
    onClick: () -> Unit
) {
    val isLocked = !lesson.isUnlocked

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("lesson_card_${lesson.id}"),
        colors = CardDefaults.cardColors(
            containerColor = if (isLocked)
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            else
                MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isLocked) 0.dp else 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Circular badge indicator: Lock icon if locked, Checkmark if completed, Grade otherwise
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isLocked -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            lesson.isCompleted -> SuccessEmerald
                            else -> MaterialTheme.colorScheme.primary
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isLocked) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Урок заблокирован",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                } else if (lesson.isCompleted) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Урок освоен",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    // Display actual grade (starts at 0.0)
                    val gradeText = String.format(Locale.US, "%.1f", lesson.masteryScore)
                    Text(
                        text = gradeText,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = lesson.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = if (isLocked) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                if (isLocked) {
                    Text(
                        text = "Заблокировано (требуется оценка 4.5 в предыдущем уроке)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                    )
                } else {
                    Text(
                        text = lesson.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (isLocked) MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = lesson.grammarFocus,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLocked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    if (!isLocked) {
                        Text(
                            text = "Верно: ${lesson.correctAnswersInLast100}/100 • Оценка: ${String.format(Locale.US, "%.1f", lesson.masteryScore)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SpacedRepetitionLauncherTab(
    dueCount: Int,
    onStartReview: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(90.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Psychology,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Повторение слов (1д • 2д • 7д)",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = if (dueCount > 0)
                "Слов готово к проверке сегодня: $dueCount"
            else
                "Отличная работа! Все слова на интервальной проверке (1д • 2д • 7д) ждут своего срока.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onStartReview,
            enabled = dueCount > 0,
            modifier = Modifier
                .fillMaxWidth(0.8f)
                .height(48.dp)
                .testTag("start_srs_review_button"),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Text("Начать повторение ($dueCount)", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun QuickImporterTab(onOpenFullImporter: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.FileDownload,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Пользовательские программы и словари",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Импортируйте собственные уроки, словари и упражнения из файлов XML, CSV или JSON с поддержкой аудиозаписей.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onOpenFullImporter,
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .height(48.dp)
                .testTag("open_importer_button")
        ) {
            Text("Открыть менеджер импорта", fontWeight = FontWeight.Bold)
        }
    }
}
