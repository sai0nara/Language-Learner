package com.example.srs

import com.example.data.model.SrsReviewEntity
import kotlin.math.max

object SpacedRepetitionAlgorithm {
    const val STATE_UNSEEN = "UNSEEN"
    const val STATE_LEARNING = "LEARNING"
    const val STATE_VERIFYING_1D = "VERIFYING_1D"
    const val STATE_VERIFYING_2D = "VERIFYING_2D"
    const val STATE_VERIFYING_7D = "VERIFYING_7D"
    const val STATE_LEARNED = "LEARNED"

    val VERIFYING_STATES = setOf(
        STATE_VERIFYING_1D,
        STATE_VERIFYING_2D,
        STATE_VERIFYING_7D
    )

    const val ONE_DAY_MS = 86_400_000L
    const val TWO_DAYS_MS = 172_800_000L
    const val SEVEN_DAYS_MS = 604_800_000L
    const val ACTIVE_BATCH_LIMIT = 15

    private const val MIN_EASE_FACTOR = 1.3f

    fun isVerifyingState(state: String): Boolean = state in VERIFYING_STATES

    /**
     * Marks an UNSEEN word as introduced after its initial Word Card presentation.
     */
    fun markWordIntroduced(
        current: SrsReviewEntity,
        nowMs: Long = System.currentTimeMillis()
    ): SrsReviewEntity {
        val nextExposures = max(1, current.exposures)
        val nextState = if (current.state == STATE_UNSEEN) STATE_LEARNING else current.state
        val nextDue = if (current.state == STATE_UNSEEN) nowMs else current.dueAt
        return current.copy(
            state = nextState,
            exposures = nextExposures,
            dueAt = nextDue,
            nextReviewTimestamp = nextDue
        )
    }

    /**
     * Deterministic Polyglot Words 0-5 point ladder + 1d -> 2d -> 7d verification state machine.
     * - Unassisted correct answer during UNSEEN/LEARNING: +1 point (up to 4 -> VERIFYING_1D +24h).
     * - Unassisted correct answer during due verification: VERIFYING_1D (+48h) -> VERIFYING_2D (+168h) -> LEARNED (5 pts).
     * - Mistake or Word Card peek (wordCardOpened): -2 points clamped at 0 and resets to LEARNING.
     */
    fun applyWordAnswer(
        current: SrsReviewEntity,
        isCorrect: Boolean,
        wordCardOpened: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): SrsReviewEntity {
        val nextExposures = max(1, current.exposures + 1)

        if (!isCorrect || wordCardOpened) {
            val penalizedPoints = (current.points - 2).coerceIn(0, 4)
            return current.copy(
                points = penalizedPoints,
                exposures = nextExposures,
                verificationStage = 0,
                state = STATE_LEARNING,
                dueAt = nowMs,
                nextReviewTimestamp = nowMs,
                lastReviewedAt = nowMs
            )
        }

        return when (current.state) {
            STATE_VERIFYING_1D -> current.copy(
                points = 4,
                exposures = nextExposures,
                verificationStage = 2,
                state = STATE_VERIFYING_2D,
                dueAt = nowMs + TWO_DAYS_MS,
                nextReviewTimestamp = nowMs + TWO_DAYS_MS,
                lastReviewedAt = nowMs
            )
            STATE_VERIFYING_2D -> current.copy(
                points = 4,
                exposures = nextExposures,
                verificationStage = 3,
                state = STATE_VERIFYING_7D,
                dueAt = nowMs + SEVEN_DAYS_MS,
                nextReviewTimestamp = nowMs + SEVEN_DAYS_MS,
                lastReviewedAt = nowMs
            )
            STATE_VERIFYING_7D -> current.copy(
                points = 5,
                exposures = nextExposures,
                verificationStage = 4,
                state = STATE_LEARNED,
                dueAt = Long.MAX_VALUE,
                nextReviewTimestamp = Long.MAX_VALUE,
                lastReviewedAt = nowMs
            )
            STATE_LEARNED -> current.copy(
                points = 5,
                exposures = nextExposures,
                verificationStage = 4,
                state = STATE_LEARNED,
                dueAt = Long.MAX_VALUE,
                nextReviewTimestamp = Long.MAX_VALUE,
                lastReviewedAt = nowMs
            )
            else -> {
                val nextPoints = (current.points + 1).coerceAtMost(4)
                if (nextPoints >= 4) {
                    val due = nowMs + ONE_DAY_MS
                    current.copy(
                        points = 4,
                        exposures = nextExposures,
                        verificationStage = 1,
                        state = STATE_VERIFYING_1D,
                        dueAt = due,
                        nextReviewTimestamp = due,
                        lastReviewedAt = nowMs
                    )
                } else {
                    current.copy(
                        points = nextPoints,
                        exposures = nextExposures,
                        verificationStage = 0,
                        state = STATE_LEARNING,
                        dueAt = nowMs,
                        nextReviewTimestamp = nowMs,
                        lastReviewedAt = nowMs
                    )
                }
            }
        }
    }

    /**
     * Selects up to [maxBatchSize] (default 15) active words for a lesson's trainer:
     * due VERIFYING_* (oldest first) -> LEARNING (points 0..3) -> UNSEEN.
     */
    fun selectActiveVocabBatch(
        items: List<SrsReviewEntity>,
        nowMs: Long = System.currentTimeMillis(),
        maxBatchSize: Int = ACTIVE_BATCH_LIMIT
    ): List<SrsReviewEntity> {
        if (maxBatchSize <= 0 || items.isEmpty()) return emptyList()
        val dueVerifying = items
            .filter { isVerifyingState(it.state) && it.dueAt <= nowMs }
            .sortedBy { it.dueAt }
        val learning = items.filter { it.state == STATE_LEARNING }
        val unseen = items.filter { it.state == STATE_UNSEEN }
        return (dueVerifying + learning + unseen).take(maxBatchSize)
    }

    /**
     * Builds the delayed verification queue of due VERIFYING_* items from unlocked lessons.
     */
    fun buildVerificationQueue(
        unlockedItems: List<SrsReviewEntity>,
        nowMs: Long = System.currentTimeMillis(),
        maxBatchSize: Int = ACTIVE_BATCH_LIMIT
    ): List<SrsReviewEntity> {
        if (maxBatchSize <= 0 || unlockedItems.isEmpty()) return emptyList()
        return unlockedItems
            .filter { isVerifyingState(it.state) && it.dueAt <= nowMs }
            .sortedBy { it.dueAt }
            .take(maxBatchSize)
    }
}
