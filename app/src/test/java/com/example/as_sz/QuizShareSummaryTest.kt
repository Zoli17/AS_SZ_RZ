package com.example.as_sz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizShareSummaryTest {
    private val question = QuizQuestion("Science & Nature", "easy", "multiple", "Question", listOf("A", "B"), 0)
    private fun finished() = QuizUiState(
        config = QuizConfig(9, "easy", "multiple", "classic"),
        categories = listOf(TriviaCategory(9, "General Knowledge")),
        correctAnswers = 8,
        incorrectAnswers = 2,
        isQuizFinished = true,
        elapsedGameMillis = 65_999
    )

    @Test fun classicTextContainsScoreCategoryModeAndDuration() {
        assertEquals(
            """
                MOBV Quiz – môj výsledok
                Režim: Klasický kvíz
                Kategória: General Knowledge
                Skóre: 8/10
                Nesprávne odpovede: 2
                Čas: 1:05
            """.trimIndent(),
            formatQuizShareText(finished().shareSummary()!!)
        )
    }

    @Test fun marathonCountsOnlyAnsweredQuestionsRatherThanPrefetchedBatch() {
        val state = finished().copy(
            config = QuizConfig(null, "", "multiple", "marathon"),
            questions = List(50) { question }, correctAnswers = 3, incorrectAnswers = 1
        )
        val summary = state.shareSummary()!!
        assertEquals(4, summary.totalQuestions)
        assertTrue(formatQuizShareText(summary).contains("Režim: Maratón"))
        assertTrue(formatQuizShareText(summary).contains("Skóre: 3/4"))
    }

    @Test fun mixedCategoriesAreNotMislabelledAsFirstQuestionCategory() {
        val state = finished().copy(config = QuizConfig(null, "", "multiple", "classic"), questions = listOf(question))
        assertEquals("Všetky kategórie", state.shareSummary()!!.categoryName)
    }

    @Test fun selectedCategoryNameComesFromMatchingCategoryId() {
        val state = finished().copy(categories = listOf(TriviaCategory(8, "Other"), TriviaCategory(9, "General Knowledge")))
        assertEquals("General Knowledge", state.shareSummary()!!.categoryName)
    }

    @Test fun missingCategoryListFallsBackToRecordedQuestion() {
        val state = finished().copy(
            categories = emptyList(),
            recordedAnswers = listOf(QuizAnswerRecord(question, 0, false, 1_000))
        )
        assertEquals("Science & Nature", state.shareSummary()!!.categoryName)
    }

    @Test fun noQuestionOrCategoryNameStillHasReadableCategory() {
        assertEquals("Kategória 9", finished().copy(categories = emptyList()).shareSummary()!!.categoryName)
    }

    @Test fun activeGameCannotBeSharedAsFinishedResult() {
        assertNull(finished().copy(isQuizFinished = false).shareSummary())
        assertNull(finished().copy(config = null).shareSummary())
    }

    @Test fun firstMarathonFailureHasZeroOutOfOneAndLongDurationKeepsAllMinutes() {
        val summary = QuizShareSummary(0, 1, "Všetky kategórie", "marathon", 3_661_000)
        val text = formatQuizShareText(summary)
        assertTrue(text.contains("Skóre: 0/1"))
        assertTrue(text.contains("Čas: 61:01"))
    }
}
