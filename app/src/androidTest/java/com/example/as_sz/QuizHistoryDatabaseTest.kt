package com.example.as_sz

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class QuizHistoryDatabaseTest {
    private lateinit var context: Context
    private lateinit var database: QuizHistoryDatabase
    private val temporaryFiles = mutableListOf<String>()

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, QuizHistoryDatabase::class.java).build()
    }

    @After
    fun tearDown() {
        database.close()
        temporaryFiles.forEach { context.deleteDatabase(it) }
    }

    @Test
    fun resultAndAnswersRoundTripWithOrderTimesAndSpecialCharacters() = runTest {
        val repository = QuizHistoryRepository(database.quizHistoryDao())
        val quiz = sampleQuiz()
        repository.saveQuiz(quiz)
        val loaded = repository.getQuiz(quiz.id)!!
        assertEquals(2, loaded.result.totalQuestions)
        assertEquals(1, loaded.result.correctAnswers)
        assertEquals(1, loaded.result.incorrectAnswers)
        assertEquals(20_000L, loaded.result.durationMillis)
        assertEquals(quiz.finishedAtMillis, loaded.result.finishedAtMillis)
        assertEquals(quiz.config.categoryId, loaded.result.categoryId)
        val answers = loaded.answers.sortedBy { it.position }
        assertEquals(listOf(0, 1), answers.map { it.position })
        assertEquals(quiz.answers[0].question.options, answers[0].options)
        assertEquals(quiz.answers[0].question.text, answers[0].questionText)
        assertEquals(2_500L, answers[0].durationMillis)
        assertFalse(answers[0].timedOut)
        assertEquals(1, answers[0].selectedOptionIndex)
        assertNull(answers[1].selectedOptionIndex)
        assertTrue(answers[1].timedOut)
        assertTrue(answers.all { it.quizId == quiz.id })
        assertEquals(1, repository.results.first().size)
    }

    @Test
    fun repeatingSaveWithSameIdDoesNotDuplicateResultOrAnswers() = runTest {
        val repository = QuizHistoryRepository(database.quizHistoryDao())
        val quiz = sampleQuiz()
        repository.saveQuiz(quiz)
        repository.saveQuiz(quiz)
        assertEquals(1, repository.results.first().size)
        assertEquals(2, repository.getQuiz(quiz.id)!!.answers.size)
    }

    @Test
    fun failedAnswerInsertRollsBackParentResult() = runTest {
        val dao = database.quizHistoryDao()
        val result = QuizResultEntity("rollback", 1L, null, "Any", "", "boolean", "classic", 1L, 1, 0, 1)
        val orphan = QuizAnswerEntity(
            quizId = "missing-parent", position = 0, category = "Any", difficulty = "easy",
            questionType = "boolean", questionText = "Question", options = listOf("True", "False"),
            selectedOptionIndex = null, correctOptionIndex = 0, durationMillis = 15_000L, timedOut = true
        )
        var failed = false
        try {
            dao.saveQuiz(result, listOf(orphan))
        } catch (exception: SQLiteConstraintException) {
            failed = true
        }
        assertTrue(failed)
        assertNull(dao.getQuizWithAnswers("rollback"))
        assertTrue(dao.observeResults().first().isEmpty())
    }

    @Test
    fun savedQuizRemainsAfterDatabaseIsClosedAndReopened() = runTest {
        database.close()
        val fileName = "history-test-${UUID.randomUUID()}.db"
        temporaryFiles += fileName
        database = Room.databaseBuilder(context, QuizHistoryDatabase::class.java, fileName).build()
        val quiz = sampleQuiz()
        QuizHistoryRepository(database.quizHistoryDao()).saveQuiz(quiz)
        database.close()
        database = Room.databaseBuilder(context, QuizHistoryDatabase::class.java, fileName).build()
        val loaded = QuizHistoryRepository(database.quizHistoryDao()).getQuiz(quiz.id)!!
        assertEquals(quiz.id, loaded.result.id)
        assertEquals(2, loaded.answers.size)
    }

    @Test
    fun historyQueryFiltersAndSortsByScoreTimeAndDate() = runTest {
        val repository = QuizHistoryRepository(database.quizHistoryDao())
        val sample = sampleQuiz()
        repository.saveQuiz(sample.copy(id = "older-high", finishedAtMillis = 100L,
            categoryName = "Science", durationMillis = 9_000L,
            answers = List(3) { sample.answers[0] }))
        repository.saveQuiz(sample.copy(id = "new-fast", finishedAtMillis = 300L,
            categoryName = "Science", durationMillis = 2_000L,
            answers = listOf(sample.answers[0])))
        repository.saveQuiz(sample.copy(id = "middle", finishedAtMillis = 200L,
            categoryName = "History", durationMillis = 1_000L))

        assertEquals(listOf("new-fast", "middle", "older-high"),
            repository.observeResults(HistoryFilters()).first().map { it.id })
        assertEquals(listOf("older-high", "new-fast", "middle"),
            repository.observeResults(HistoryFilters(sort = HistorySort.BEST_SCORE)).first().map { it.id })
        assertEquals(listOf("middle", "new-fast", "older-high"),
            repository.observeResults(HistoryFilters(sort = HistorySort.FASTEST)).first().map { it.id })
        assertEquals(listOf("older-high", "new-fast"),
            repository.observeResults(HistoryFilters("Science", HistorySort.BEST_SCORE)).first().map { it.id })
        assertTrue(repository.observeResults(HistoryFilters("Missing")).first().isEmpty())
        assertEquals(listOf("History", "Science"), repository.observeCategories().first())
    }

    @Test
    fun gamesWithAnyCategoryCanBeFilteredSeparatelyFromAllGames() = runTest {
        val repository = QuizHistoryRepository(database.quizHistoryDao())
        val quiz = sampleQuiz()
        repository.saveQuiz(quiz.copy(id = "any", config = quiz.config.copy(categoryId = null),
            categoryName = "Všetky kategórie"))
        repository.saveQuiz(quiz.copy(id = "specific"))
        assertEquals(2, repository.observeResults(HistoryFilters()).first().size)
        assertEquals(listOf("any"), repository.observeResults(HistoryFilters("Všetky kategórie"))
            .first().map { it.id })
    }

    @Test
    fun detailReturnsAnswersInTheirOriginalQuestionOrder() = runTest {
        val dao = database.quizHistoryDao()
        val result = QuizResultEntity("ordered", 100L, null, "Any", "", "boolean", "classic", 3_000L, 3, 3, 0)
        val answers = listOf(2, 0, 1).map { position ->
            QuizAnswerEntity(
                quizId = "ordered", position = position, category = "Any", difficulty = "easy",
                questionType = "boolean", questionText = "Question $position", options = listOf("True", "False"),
                selectedOptionIndex = 0, correctOptionIndex = 0, durationMillis = 1_000L, timedOut = false
            )
        }
        dao.saveQuiz(result, answers)
        val detail = QuizHistoryRepository(dao).getQuiz("ordered")!!
        assertEquals(listOf(0, 1, 2), detail.answers.map { it.position })
        assertEquals(listOf("Question 0", "Question 1", "Question 2"), detail.answers.map { it.questionText })
    }

    @Test
    fun challengeQueryIncludesBoundaryAndOnlyReturnsRecentGames() = runTest {
        val repository = QuizHistoryRepository(database.quizHistoryDao())
        val sample = sampleQuiz()
        repository.saveQuiz(sample.copy(id = "old", finishedAtMillis = 100L))
        repository.saveQuiz(sample.copy(id = "boundary", finishedAtMillis = 200L))
        repository.saveQuiz(sample.copy(id = "recent", finishedAtMillis = 300L))
        val games = repository.observeChallengeGames(200L).first()
        assertEquals(listOf(300L, 200L), games.map { it.finishedAtMillis })
        assertTrue(games.all { it.totalQuestions == 2 && it.correctAnswers == 1 })
    }

    private fun sampleQuiz(): CompletedQuiz {
        val question = QuizQuestion(
            "General Knowledge", "easy", "multiple", "Kto povedal \"A & B\"?",
            listOf("Čaj, káva", "A \"quote\"", "🙂", "Nový\nriadok"), 1
        )
        return CompletedQuiz(
            "test-result", 1_791_000_000_000L, QuizConfig(9, "easy", "multiple", "classic"),
            "General Knowledge", 20_000L,
            listOf(QuizAnswerRecord(question, 1, false, 2_500L), QuizAnswerRecord(question, null, true, 15_000L))
        )
    }
}
