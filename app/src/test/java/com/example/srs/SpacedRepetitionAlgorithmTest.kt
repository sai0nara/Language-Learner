package com.example.srs

import com.example.data.model.SrsReviewEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpacedRepetitionAlgorithmTest {

    private fun word(
        id: String = "v1",
        lessonId: String = "lesson_1",
        points: Int = 0,
        exposures: Int = 0,
        verificationStage: Int = 0,
        state: String = SpacedRepetitionAlgorithm.STATE_UNSEEN,
        dueAt: Long = 1_000_000L
    ) = SrsReviewEntity(
        id = id,
        itemType = "VOCAB",
        lessonId = lessonId,
        prompt = "радити",
        answer = "работать",
        secondaryText = "raditi",
        state = state,
        points = points,
        exposures = exposures,
        verificationStage = verificationStage,
        dueAt = dueAt,
        nextReviewTimestamp = dueAt
    )

    @Test
    fun `markWordIntroduced transitions UNSEEN to LEARNING with exposures=1 and 0 points`() {
        val now = 5_000_000L
        val unseen = word()
        val introduced = SpacedRepetitionAlgorithm.markWordIntroduced(unseen, nowMs = now)

        assertEquals(SpacedRepetitionAlgorithm.STATE_LEARNING, introduced.state)
        assertEquals(0, introduced.points)
        assertEquals(1, introduced.exposures)
        assertEquals(0, introduced.verificationStage)
        assertEquals(now, introduced.dueAt)
    }

    @Test
    fun `applyWordAnswer advances primary ladder 0 to 4 and schedules 1d verification`() {
        val t0 = 10_000_000L
        var item = SpacedRepetitionAlgorithm.markWordIntroduced(word(), nowMs = t0)

        item = SpacedRepetitionAlgorithm.applyWordAnswer(item, isCorrect = true, nowMs = t0 + 1_000L)
        assertEquals(1, item.points)
        assertEquals(SpacedRepetitionAlgorithm.STATE_LEARNING, item.state)

        item = SpacedRepetitionAlgorithm.applyWordAnswer(item, isCorrect = true, nowMs = t0 + 2_000L)
        assertEquals(2, item.points)
        assertEquals(SpacedRepetitionAlgorithm.STATE_LEARNING, item.state)

        item = SpacedRepetitionAlgorithm.applyWordAnswer(item, isCorrect = true, nowMs = t0 + 3_000L)
        assertEquals(3, item.points)
        assertEquals(SpacedRepetitionAlgorithm.STATE_LEARNING, item.state)

        val tGrad = t0 + 4_000L
        item = SpacedRepetitionAlgorithm.applyWordAnswer(item, isCorrect = true, nowMs = tGrad)
        assertEquals(4, item.points)
        assertEquals(SpacedRepetitionAlgorithm.STATE_VERIFYING_1D, item.state)
        assertEquals(1, item.verificationStage)
        assertEquals(tGrad + SpacedRepetitionAlgorithm.ONE_DAY_MS, item.dueAt)
    }

    @Test
    fun `delayed verification happy path progresses 1d to 2d to 7d to LEARNED 5 points`() {
        val t0 = 100_000_000L
        val v1d = word(
            points = 4,
            exposures = 4,
            verificationStage = 1,
            state = SpacedRepetitionAlgorithm.STATE_VERIFYING_1D,
            dueAt = t0 + SpacedRepetitionAlgorithm.ONE_DAY_MS
        )

        val t1 = t0 + SpacedRepetitionAlgorithm.ONE_DAY_MS
        val v2d = SpacedRepetitionAlgorithm.applyWordAnswer(v1d, isCorrect = true, nowMs = t1)
        assertEquals(4, v2d.points)
        assertEquals(SpacedRepetitionAlgorithm.STATE_VERIFYING_2D, v2d.state)
        assertEquals(2, v2d.verificationStage)
        assertEquals(t1 + SpacedRepetitionAlgorithm.TWO_DAYS_MS, v2d.dueAt)

        val t2 = t1 + SpacedRepetitionAlgorithm.TWO_DAYS_MS
        val v7d = SpacedRepetitionAlgorithm.applyWordAnswer(v2d, isCorrect = true, nowMs = t2)
        assertEquals(4, v7d.points)
        assertEquals(SpacedRepetitionAlgorithm.STATE_VERIFYING_7D, v7d.state)
        assertEquals(3, v7d.verificationStage)
        assertEquals(t2 + SpacedRepetitionAlgorithm.SEVEN_DAYS_MS, v7d.dueAt)

        val t3 = t2 + SpacedRepetitionAlgorithm.SEVEN_DAYS_MS
        val learned = SpacedRepetitionAlgorithm.applyWordAnswer(v7d, isCorrect = true, nowMs = t3)
        assertEquals(5, learned.points)
        assertEquals(SpacedRepetitionAlgorithm.STATE_LEARNED, learned.state)
        assertEquals(4, learned.verificationStage)
        assertEquals(Long.MAX_VALUE, learned.dueAt)
    }

    @Test
    fun `mistake or Word Card peek deducts 2 points clamped at 0 and rolls back verification`() {
        val now = 20_000_000L

        val fromThree = SpacedRepetitionAlgorithm.applyWordAnswer(
            word(points = 3, exposures = 3, state = SpacedRepetitionAlgorithm.STATE_LEARNING),
            isCorrect = false,
            nowMs = now
        )
        assertEquals(1, fromThree.points)
        assertEquals(SpacedRepetitionAlgorithm.STATE_LEARNING, fromThree.state)

        val fromOnePeek = SpacedRepetitionAlgorithm.applyWordAnswer(
            word(points = 1, exposures = 2, state = SpacedRepetitionAlgorithm.STATE_LEARNING),
            isCorrect = true,
            wordCardOpened = true,
            nowMs = now
        )
        assertEquals(0, fromOnePeek.points)
        assertEquals(SpacedRepetitionAlgorithm.STATE_LEARNING, fromOnePeek.state)

        val fromVerifying7d = SpacedRepetitionAlgorithm.applyWordAnswer(
            word(
                points = 4,
                exposures = 6,
                verificationStage = 3,
                state = SpacedRepetitionAlgorithm.STATE_VERIFYING_7D,
                dueAt = now
            ),
            isCorrect = false,
            nowMs = now
        )
        assertEquals(2, fromVerifying7d.points)
        assertEquals(SpacedRepetitionAlgorithm.STATE_LEARNING, fromVerifying7d.state)
        assertEquals(0, fromVerifying7d.verificationStage)
        assertEquals(now, fromVerifying7d.dueAt)
    }

    @Test
    fun `selectActiveVocabBatch caps at 15, prioritizes due verifying then learning then unseen, and replenishes`() {
        val now = 50_000_000L
        val items = mutableListOf<SrsReviewEntity>()
        items += word("learned_1", points = 5, state = SpacedRepetitionAlgorithm.STATE_LEARNED, dueAt = Long.MAX_VALUE)
        items += word("future_ver_1", points = 4, verificationStage = 1, state = SpacedRepetitionAlgorithm.STATE_VERIFYING_1D, dueAt = now + 10_000L)
        items += word("due_ver_1", points = 4, verificationStage = 1, state = SpacedRepetitionAlgorithm.STATE_VERIFYING_1D, dueAt = now - 2_000L)
        items += word("due_ver_2", points = 4, verificationStage = 2, state = SpacedRepetitionAlgorithm.STATE_VERIFYING_2D, dueAt = now - 5_000L)
        items += word("learn_1", points = 2, exposures = 2, state = SpacedRepetitionAlgorithm.STATE_LEARNING, dueAt = now)
        (1..20).forEach { idx ->
            items += word("unseen_$idx", points = 0, exposures = 0, state = SpacedRepetitionAlgorithm.STATE_UNSEEN, dueAt = now)
        }

        val batch = SpacedRepetitionAlgorithm.selectActiveVocabBatch(items, nowMs = now, maxBatchSize = 15)
        assertEquals(15, batch.size)
        assertFalse(batch.any { it.id == "learned_1" || it.id == "future_ver_1" })
        // Oldest due verifying first, then remaining due verifying, then learning, then unseen
        assertEquals(listOf("due_ver_2", "due_ver_1", "learn_1"), batch.take(3).map { it.id })
        assertTrue(batch.last().id.startsWith("unseen_"))

        // When one item graduates to future VERIFYING_1D, the next unseen replenishes the 15-item batch
        val graduated = SpacedRepetitionAlgorithm.applyWordAnswer(
            batch.first(),
            isCorrect = true,
            nowMs = now
        )
        val updatedList = items.map { if (it.id == graduated.id) graduated else it }
        val nextBatch = SpacedRepetitionAlgorithm.selectActiveVocabBatch(updatedList, nowMs = now, maxBatchSize = 15)
        assertEquals(15, nextBatch.size)
        assertFalse(nextBatch.any { it.id == graduated.id })
        assertTrue(nextBatch.any { it.id == "unseen_13" })
    }

    @Test
    fun `buildVerificationQueue returns only due VERIFYING items sorted ascending by dueAt`() {
        val now = 80_000_000L
        val pool = listOf(
            word("u1", state = SpacedRepetitionAlgorithm.STATE_UNSEEN, dueAt = now - 10_000L),
            word("l1", points = 2, state = SpacedRepetitionAlgorithm.STATE_LEARNING, dueAt = now - 10_000L),
            word("done", points = 5, state = SpacedRepetitionAlgorithm.STATE_LEARNED, dueAt = Long.MAX_VALUE),
            word("v_future", points = 4, state = SpacedRepetitionAlgorithm.STATE_VERIFYING_1D, dueAt = now + 1L),
            word("v_new", points = 4, state = SpacedRepetitionAlgorithm.STATE_VERIFYING_2D, dueAt = now),
            word("v_old", points = 4, state = SpacedRepetitionAlgorithm.STATE_VERIFYING_1D, dueAt = now - 5_000L)
        )

        val queue = SpacedRepetitionAlgorithm.buildVerificationQueue(pool, nowMs = now)
        assertEquals(listOf("v_old", "v_new"), queue.map { it.id })
    }
}
