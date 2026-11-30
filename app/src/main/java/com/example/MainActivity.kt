package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LessonEntity
import com.example.data.settings.InputDifficultyMode
import com.example.ui.screens.CurriculumScreen
import com.example.ui.screens.ExamScreen
import com.example.ui.screens.GrammarMatrixScreen
import com.example.ui.screens.ImportExportScreen
import com.example.ui.screens.LessonDetailScreen
import com.example.ui.screens.SentencePracticeScreen
import com.example.ui.screens.SpacedRepetitionScreen
import com.example.ui.screens.VocabDrillScreen
import com.example.ui.theme.LanguageLearnerTheme
import com.example.ui.viewmodel.LanguageLearnerViewModel

sealed interface Screen {
    data object Curriculum : Screen
    data class LessonDetail(val lesson: LessonEntity) : Screen
    data class VocabDrill(val lesson: LessonEntity) : Screen
    data class GrammarMatrix(val lesson: LessonEntity) : Screen
    data class SentencePractice(val lesson: LessonEntity) : Screen
    data object SpacedRepetition : Screen
    data object Exam : Screen
    data object ImportExport : Screen
}

class MainActivity : ComponentActivity() {
    private val viewModel: LanguageLearnerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val isDark by viewModel.isDarkTheme.collectAsStateWithLifecycle()
            val settings by viewModel.trainerSettings.collectAsStateWithLifecycle()

            LanguageLearnerTheme(
                darkTheme = isDark,
                accentPalette = settings.accentPalette
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavigation(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
fun AppNavigation(viewModel: LanguageLearnerViewModel) {
    val backStack = remember { mutableStateListOf<Screen>(Screen.Curriculum) }
    val allLessons by viewModel.allLessons.collectAsStateWithLifecycle()
    val currentScreen = backStack.lastOrNull() ?: Screen.Curriculum

    fun liveLesson(fallback: LessonEntity): LessonEntity =
        allLessons.firstOrNull { it.id == fallback.id } ?: fallback

    fun navigateTo(screen: Screen) {
        backStack.add(screen)
    }

    fun navigateBack() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.size - 1)
        }
    }

    when (val screen = currentScreen) {
        is Screen.Curriculum -> {
            CurriculumScreen(
                viewModel = viewModel,
                onOpenLesson = { lesson ->
                    navigateTo(Screen.LessonDetail(lesson))
                },
                onOpenSrsReview = {
                    navigateTo(Screen.SpacedRepetition)
                },
                onOpenImportExport = {
                    navigateTo(Screen.ImportExport)
                },
                onOpenExam = {
                    navigateTo(Screen.Exam)
                }
            )
        }

        is Screen.LessonDetail -> {
            BackHandler { navigateBack() }
            val currentLesson = liveLesson(screen.lesson)
            LessonDetailScreen(
                lesson = currentLesson,
                onBack = { navigateBack() },
                onOpenSentencePractice = {
                    viewModel.clearWeakCellFilter()
                    navigateTo(Screen.SentencePractice(currentLesson))
                },
                onDrillWeakCells = { weakCoords ->
                    viewModel.setWeakCellFilter(weakCoords)
                    navigateTo(Screen.SentencePractice(currentLesson))
                },
                onOpenVocabDrill = {
                    navigateTo(Screen.VocabDrill(currentLesson))
                },
                onOpenGrammarMatrix = {
                    navigateTo(Screen.GrammarMatrix(currentLesson))
                },
                onOpenPronunciation = {
                    viewModel.setInputDifficultyMode(InputDifficultyMode.SPEECH)
                    viewModel.clearWeakCellFilter()
                    navigateTo(Screen.SentencePractice(currentLesson))
                },
                onResetLessonProgress = {
                    viewModel.resetLessonProgress(currentLesson.id)
                }
            )
        }

        is Screen.VocabDrill -> {
            BackHandler { navigateBack() }
            VocabDrillScreen(
                lesson = screen.lesson,
                viewModel = viewModel,
                onBack = { navigateBack() }
            )
        }

        is Screen.GrammarMatrix -> {
            BackHandler { navigateBack() }
            GrammarMatrixScreen(
                lesson = screen.lesson,
                viewModel = viewModel,
                onBack = { navigateBack() }
            )
        }

        is Screen.SentencePractice -> {
            BackHandler {
                viewModel.clearWeakCellFilter()
                navigateBack()
            }
            SentencePracticeScreen(
                lesson = screen.lesson,
                viewModel = viewModel,
                onBack = {
                    viewModel.clearWeakCellFilter()
                    navigateBack()
                }
            )
        }

        is Screen.SpacedRepetition -> {
            BackHandler { navigateBack() }
            SpacedRepetitionScreen(
                viewModel = viewModel,
                onBack = { navigateBack() }
            )
        }

        is Screen.Exam -> {
            ExamScreen(
                viewModel = viewModel,
                onBack = { navigateBack() },
                onRemediateLesson = { lesson ->
                    viewModel.selectLesson(lesson)
                    viewModel.clearWeakCellFilter()
                    navigateBack()
                    navigateTo(Screen.SentencePractice(lesson))
                }
            )
        }

        is Screen.ImportExport -> {
            BackHandler { navigateBack() }
            ImportExportScreen(
                viewModel = viewModel,
                onBack = { navigateBack() }
            )
        }
    }
}
