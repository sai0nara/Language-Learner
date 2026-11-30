package com.example.data.generator

import com.example.data.model.LessonEntity
import com.example.data.model.SentenceEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlin.random.Random

data class ExamTask(
    val lessonId: String,
    val lessonOrderIndex: Int,
    val lessonTitle: String,
    val sentence: SentenceEntity
)

data class ExamGenerationResult(
    val tasks: List<ExamTask>,
    val excludedEmptyLessons: List<LessonEntity>
)

/**
 * Generates interleaved multi-lesson Exam queues (`tasksPerLesson = 10` per selected lesson)
 * covering all 9 Matrix (Tense × Form) coordinates where available while remaining well under 50ms
 * for a full 16-lesson (160-question) exam.
 */
object ExamTaskGenerator {
    private val nineCoordinates = listOf("PAST", "PRESENT", "FUTURE").flatMap { tense ->
        listOf("AFFIRMATIVE", "NEGATIVE", "INTERROGATIVE").map { form -> "${tense}_${form}" }
    }

    private val moshi = Moshi.Builder().build()
    private val strListType = Types.newParameterizedType(List::class.java, String::class.java)
    private val strListAdapter = moshi.adapter<List<String>>(strListType)

    fun expectedTokens(sentence: SentenceEntity): List<String> {
        val target = sentence.targetSentenceLatin.ifBlank { sentence.targetSentence }
        if (target.isNotBlank()) {
            return target.split(Regex("\\s+"))
                .map { LessonParadigmGenerator.cleanToken(it) }
                .filter { it.isNotBlank() }
        }
        val raw = try {
            strListAdapter.fromJson(sentence.tokensJson) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        return raw.map { LessonParadigmGenerator.cleanToken(it) }.filter { it.isNotBlank() }
    }

    fun buildShuffledWordBank(sentence: SentenceEntity, random: Random = Random.Default): List<String> {
        val correct = expectedTokens(sentence)
        val distractorsRaw = try {
            strListAdapter.fromJson(sentence.distractorTokensJson) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        val distractors = distractorsRaw.map { LessonParadigmGenerator.cleanToken(it) }.filter { it.isNotBlank() }
        return (correct + distractors).shuffled(random)
    }

    fun generateExamTasks(
        selectedLessons: List<LessonEntity>,
        sentencesByLesson: Map<String, List<SentenceEntity>>,
        tasksPerLesson: Int = 10,
        random: Random = Random.Default
    ): ExamGenerationResult {
        val allTasks = mutableListOf<ExamTask>()
        val excluded = mutableListOf<LessonEntity>()

        for (lesson in selectedLessons.sortedBy { it.orderIndex }) {
            val pool = LessonParadigmGenerator.generateDistinctSentences(
                lesson = lesson,
                storedSentences = sentencesByLesson[lesson.id].orEmpty(),
                allowedCoords = emptySet(),
                maxCount = 36
            )
            if (pool.isEmpty()) {
                excluded += lesson
                continue
            }

            val picked = mutableListOf<SentenceEntity>()
            val usedKeys = HashSet<String>()
            val byCoord = pool.groupBy { it.matrixCoordinateKey() }

            // 1 item per coordinate across all 9 (Tense x Form) coordinates
            for (coord in nineCoordinates) {
                if (picked.size >= tasksPerLesson) break
                val candidates = byCoord[coord].orEmpty()
                if (candidates.isNotEmpty()) {
                    val chosen = candidates[random.nextInt(candidates.size)]
                    picked += chosen
                    usedKeys += chosen.id
                }
            }

            // Fill remaining slots with unused shuffled sentences from the lesson pool
            if (picked.size < tasksPerLesson) {
                val remaining = pool.filter { it.id !in usedKeys }.shuffled(random)
                for (item in remaining) {
                    if (picked.size >= tasksPerLesson) break
                    picked += item
                    usedKeys += item.id
                }
            }

            // If custom lesson has 1 <= M < 10 distinct sentences and no paradigm, cycle shuffled pool
            if (picked.size < tasksPerLesson) {
                val cycledPool = pool.shuffled(random)
                var idx = 0
                while (picked.size < tasksPerLesson) {
                    picked += cycledPool[idx % cycledPool.size]
                    idx++
                }
            }

            for (sentence in picked) {
                allTasks += ExamTask(
                    lessonId = lesson.id,
                    lessonOrderIndex = lesson.orderIndex,
                    lessonTitle = lesson.title,
                    sentence = sentence
                )
            }
        }

        return ExamGenerationResult(
            tasks = allTasks.shuffled(random),
            excludedEmptyLessons = excluded
        )
    }
}
