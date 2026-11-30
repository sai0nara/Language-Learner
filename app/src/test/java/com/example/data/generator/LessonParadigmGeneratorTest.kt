package com.example.data.generator

import com.example.data.initial.InitialCurriculumData
import com.example.data.model.LessonEntity
import com.example.data.model.SentenceEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LessonParadigmGeneratorTest {

    private val moshi = Moshi.Builder().build()
    private val strListType = Types.newParameterizedType(List::class.java, String::class.java)
    private val strListAdapter = moshi.adapter<List<String>>(strListType)

    @Test
    fun `all 16 initial lessons produce at least 50 distinct permutations across forms`() {
        val lessons = InitialCurriculumData.getInitialLessons()
        val storedByLesson = InitialCurriculumData.getInitialSentences().groupBy { it.lessonId }
        assertEquals(16, lessons.size)

        lessons.forEach { lesson ->
            assertTrue("${lesson.id} should have paradigmJson", lesson.paradigmJson.isNotBlank())
            val generated = LessonParadigmGenerator.generateDistinctSentences(
                lesson = lesson,
                storedSentences = storedByLesson[lesson.id].orEmpty()
            )
            val distinctPrompts = generated.map { it.sourceSentence }.toSet()
            assertTrue(
                "${lesson.id} generated only ${distinctPrompts.size} distinct prompts",
                distinctPrompts.size >= 50
            )
            val forms = generated.map { it.matrixForm }.toSet()
            assertTrue("${lesson.id} missing AFFIRMATIVE", "AFFIRMATIVE" in forms)
            assertTrue("${lesson.id} missing NEGATIVE", "NEGATIVE" in forms)
            assertTrue("${lesson.id} missing INTERROGATIVE", "INTERROGATIVE" in forms)
        }
    }

    @Test
    fun `generated sentences have valid Latin tokens and strictly disjoint morphological distractors`() {
        val lessons = InitialCurriculumData.getInitialLessons()
        val storedByLesson = InitialCurriculumData.getInitialSentences().groupBy { it.lessonId }

        lessons.forEach { lesson ->
            val generated = LessonParadigmGenerator.generateDistinctSentences(
                lesson = lesson,
                storedSentences = storedByLesson[lesson.id].orEmpty(),
                maxCount = 80
            )
            generated.forEach { sentence ->
                assertTrue("Blank latin in ${sentence.id}", sentence.targetSentenceLatin.isNotBlank())
                assertTrue("Blank hint in ${sentence.id}", sentence.grammarHint.isNotBlank())
                assertTrue(
                    "Invalid tense ${sentence.matrixTense}",
                    sentence.matrixTense in setOf("PAST", "PRESENT", "FUTURE")
                )
                assertTrue(
                    "Invalid form ${sentence.matrixForm}",
                    sentence.matrixForm in setOf("AFFIRMATIVE", "NEGATIVE", "INTERROGATIVE")
                )

                val tokens = strListAdapter.fromJson(sentence.tokensJson)!!
                val distractors = strListAdapter.fromJson(sentence.distractorTokensJson)!!
                assertTrue("Tokens empty for ${sentence.id}", tokens.isNotEmpty())
                assertTrue(
                    "Expected 2..4 distractors for ${sentence.id}, got ${distractors.size}",
                    distractors.size in 2..4
                )

                val cleanTargets = tokens.map { LessonParadigmGenerator.cleanToken(it) }.toSet()
                val cleanDistractors = distractors.map { LessonParadigmGenerator.cleanToken(it) }.toSet()
                assertTrue(
                    "Overlapping distractors in ${sentence.id}: ${cleanTargets intersect cleanDistractors}",
                    (cleanTargets intersect cleanDistractors).isEmpty()
                )
            }
        }
    }

    @Test
    fun `custom lesson paradigmJson parses and produces 50+ distinct prompts`() {
        val customJson = """
            {
              "lessonId": "custom_1",
              "defaultHint": "Пользовательский шаблон 3x3",
              "verbs": [
                {
                  "srPresent": ["čitam", "čitaš", "čita", "čitamo", "čitate", "čitaju"],
                  "srLParticipleSg": "čitao",
                  "srLParticiplePl": "čitali",
                  "infinitive": "čitati",
                  "isReflexive": false,
                  "ruPresent": ["читаю", "читаешь", "читает", "читаем", "читаете", "читают"],
                  "ruPast": ["читал", "читал", "читал", "читали", "читали", "читали"],
                  "ruFuture": ["буду читать", "будешь читать", "будет читать", "будем читать", "будете читать", "будут читать"],
                  "complementSr": "knjigu",
                  "complementRu": "книгу"
                },
                {
                  "srPresent": ["pišem", "pišeš", "piše", "pišemo", "pišete", "pišu"],
                  "srLParticipleSg": "pisao",
                  "srLParticiplePl": "pisali",
                  "infinitive": "pisati",
                  "isReflexive": false,
                  "ruPresent": ["пишу", "пишешь", "пишет", "пишем", "пишете", "пишут"],
                  "ruPast": ["писал", "писал", "писал", "писали", "писали", "писали"],
                  "ruFuture": ["буду писать", "будешь писать", "будет писать", "будем писать", "будете писать", "будут писать"],
                  "complementSr": "pismo",
                  "complementRu": "письмо"
                },
                {
                  "srPresent": ["učim", "učiš", "uči", "učimo", "učite", "uče"],
                  "srLParticipleSg": "učio",
                  "srLParticiplePl": "učili",
                  "infinitive": "učiti",
                  "isReflexive": false,
                  "ruPresent": ["учу", "учишь", "учит", "учим", "учите", "учат"],
                  "ruPast": ["учил", "учил", "учил", "учили", "учили", "учили"],
                  "ruFuture": ["буду учить", "будешь учить", "будет учить", "будем учить", "будете учить", "будут учить"],
                  "complementSr": "reči",
                  "complementRu": "слова"
                }
              ],
              "modifiers": [
                { "sr": "danas", "ru": "сегодня" },
                { "sr": "stalno", "ru": "постоянно" }
              ]
            }
        """.trimIndent()
        val lesson = LessonEntity(
            id = "custom_1",
            orderIndex = 99,
            title = "Custom",
            subtitle = "Sub",
            grammarFocus = "Focus",
            isUnlocked = true,
            paradigmJson = customJson
        )

        val generated = LessonParadigmGenerator.generateDistinctSentences(lesson, emptyList())
        assertTrue("Expected >= 50 permutations, got ${generated.size}", generated.size >= 50)
    }

    @Test
    fun `empty lesson without paradigmJson or stored sentences returns emptyList`() {
        val emptyLesson = LessonEntity(
            id = "empty_custom",
            orderIndex = 50,
            title = "Empty",
            subtitle = "Sub",
            grammarFocus = "Focus",
            isUnlocked = true,
            paradigmJson = ""
        )
        assertTrue(
            LessonParadigmGenerator.generateDistinctSentences(emptyLesson, emptyList()).isEmpty()
        )
    }

    @Test
    fun `nextPrompt never repeats consecutive sourceSentence and respects filters and bias`() {
        val lesson = InitialCurriculumData.getInitialLessons().first()
        val pool = LessonParadigmGenerator.generateDistinctSentences(lesson, emptyList())
        val random = Random(42)
        var lastSource: String? = null

        repeat(100) {
            val next = LessonParadigmGenerator.nextPrompt(
                pool = pool,
                lastSourceSentence = lastSource,
                biasedCoords = emptyList(),
                random = random
            )!!
            assertNotEquals(lastSource, next.sourceSentence)
            lastSource = next.sourceSentence
        }

        val weakOnly = LessonParadigmGenerator.generateDistinctSentences(
            lesson = lesson,
            storedSentences = emptyList(),
            allowedCoords = setOf("PAST_NEGATIVE")
        )
        assertTrue(weakOnly.isNotEmpty())
        assertTrue(weakOnly.all { it.matrixCoordinateKey() == "PAST_NEGATIVE" })

        val biasedPick = LessonParadigmGenerator.nextPrompt(
            pool = pool,
            lastSourceSentence = "none",
            biasedCoords = listOf("FUTURE_INTERROGATIVE"),
            random = Random(7)
        )!!
        assertEquals("FUTURE_INTERROGATIVE", biasedPick.matrixCoordinateKey())
    }
}
