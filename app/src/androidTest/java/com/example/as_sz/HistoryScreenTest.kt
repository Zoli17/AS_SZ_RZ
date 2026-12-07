package com.example.as_sz

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.as_sz.ui.theme.AS_SZTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HistoryScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loadingEmptyAndErrorStatesAreDistinctAndRetryWorks() {
        val state = mutableStateOf(HistoryUiState())
        var retries = 0
        composeRule.setContent {
            AS_SZTheme {
                HistoryContent(state.value, {}, {}, { retries++ })
            }
        }
        composeRule.onNodeWithText("Načítavam históriu…").assertIsDisplayed()
        composeRule.runOnIdle { state.value = HistoryUiState(isLoading = false) }
        composeRule.onNodeWithText("Zatiaľ nemáš uložené žiadne hry.").assertIsDisplayed()
        composeRule.onNodeWithText("Načítavam históriu…").assertDoesNotExist()
        composeRule.runOnIdle { state.value = HistoryUiState(isLoading = false, error = "Chyba čítania.") }
        composeRule.onNodeWithText("Chyba čítania.").assertIsDisplayed()
        composeRule.onNodeWithText("Skúsiť znova").performClick()
        composeRule.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun categoryAndSortChipsForwardSelectedValues() {
        var selectedCategory: String? = "initial"
        var selectedSort = HistorySort.NEWEST
        composeRule.setContent {
            AS_SZTheme {
                HistoryContent(
                    state = HistoryUiState(categories = listOf("Science"), isLoading = false),
                    onSelectCategory = { selectedCategory = it },
                    onSelectSort = { selectedSort = it },
                    onRetry = {}
                )
            }
        }
        composeRule.onNodeWithText("Science").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals("Science", selectedCategory) }
        composeRule.onNodeWithText("Najkratší čas").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals(HistorySort.FASTEST, selectedSort) }
        composeRule.onNodeWithText("Všetky hry").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals(null, selectedCategory) }
    }

    @Test
    fun roomUpdatesAppearAndCategoryFilterKeepsOnlyMatchingGame() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, QuizHistoryDatabase::class.java).build()
        try {
            val repository = QuizHistoryRepository(database.quizHistoryDao())
            val model = HistoryViewModel(repository)
            composeRule.setContent { AS_SZTheme { HistoryScreen(model) } }
            composeRule.waitUntil(timeoutMillis = 5_000) { !model.uiState.value.isLoading }
            composeRule.onNodeWithText("Zatiaľ nemáš uložené žiadne hry.").assertIsDisplayed()
            runBlocking {
                repository.saveQuiz(sampleQuiz("science", "Science", correctCount = 1))
            }
            composeRule.waitUntil(timeoutMillis = 5_000) { model.uiState.value.results.size == 1 }
            composeRule.onNodeWithText("Správne: 1 z 2 · 50 %").assertIsDisplayed()
            runBlocking {
                repository.saveQuiz(sampleQuiz("history", "History", correctCount = 2))
            }
            composeRule.waitUntil(timeoutMillis = 5_000) { model.uiState.value.results.size == 2 }
            composeRule.onAllNodes(hasText("Science") and hasClickAction())[0]
                .performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                !model.uiState.value.isLoading && model.uiState.value.results.map { it.id } == listOf("science")
            }
            composeRule.onNodeWithText("Správne: 1 z 2 · 50 %").assertIsDisplayed()
            composeRule.onNodeWithText("Správne: 2 z 2 · 100 %").assertDoesNotExist()
        } finally {
            database.close()
        }
    }

    @Test
    fun bottomNavigationOpensHistoryTab() {
        val profile = UserProfile(name = "Peter", avatarId = 0)
        val recordModel = recordViewModel()
        val reader = object : QuizHistoryReader {
            override suspend fun getQuiz(id: String): QuizWithAnswers? = null
            override fun observeCategories() = MutableStateFlow<List<String>>(emptyList())
            override fun observeResults(filters: HistoryFilters) =
                MutableStateFlow<List<QuizResultEntity>>(emptyList())
        }
        val source = object : QuizDataSource {
            override suspend fun getCategories() = emptyList<TriviaCategory>()
            override suspend fun getQuestions(config: QuizConfig) = emptyList<QuizQuestion>()
        }
        val historyModel = HistoryViewModel(reader)
        val quizModel = QuizViewModel(source)
        val challengeModel = ChallengeViewModel(object : ChallengeDataSource {
            override fun observeChallengeGames(sinceMillis: Long) = MutableStateFlow<List<ChallengeGame>>(emptyList())
        })
        composeRule.setContent {
            AS_SZTheme {
                BottomNavigation(
                    state = ProfileUiState(profile = profile, isLoading = false),
                    profile = profile,
                    onSaveProfile = { _, _ -> },
                    quizViewModel = quizModel,
                    historyViewModel = historyModel,
                    challengeViewModel = challengeModel,
                    marathonRecordViewModel = recordModel
                )
            }
        }
        composeRule.onNode(hasText("História") and hasClickAction()).performClick()
        composeRule.onNodeWithText("Zatiaľ nemáš uložené žiadne hry.").assertIsDisplayed()
    }

    @Test
    fun homeTabWorksFromLobbyAndActiveQuiz() {
        val profile = UserProfile("Peter", 0)
        val recordModel = recordViewModel()
        val reader = object : QuizHistoryReader {
            override suspend fun getQuiz(id: String): QuizWithAnswers? = null
            override fun observeCategories() = MutableStateFlow<List<String>>(emptyList())
            override fun observeResults(filters: HistoryFilters) = MutableStateFlow<List<QuizResultEntity>>(emptyList())
        }
        val source = object : QuizDataSource {
            override suspend fun getCategories() = emptyList<TriviaCategory>()
            override suspend fun getQuestions(config: QuizConfig) = listOf(
                QuizQuestion("Science", "easy", "boolean", "Navigation question", listOf("True", "False"), 0)
            )
        }
        val history = HistoryViewModel(reader)
        val quiz = QuizViewModel(source)
        val challenge = ChallengeViewModel(object : ChallengeDataSource {
            override fun observeChallengeGames(sinceMillis: Long) = MutableStateFlow<List<ChallengeGame>>(emptyList())
        })
        composeRule.setContent {
            AS_SZTheme {
                BottomNavigation(ProfileUiState(profile, false), profile, { _, _ -> }, quiz, history, challenge, recordModel)
            }
        }
        composeRule.onNodeWithText("Spustiť kvíz").performClick()
        composeRule.onNodeWithText("Kategórie kvízu").assertIsDisplayed()
        composeRule.onNode(hasText("Domov") and hasClickAction()).performClick()
        composeRule.onNodeWithText("Spustiť kvíz").assertIsDisplayed()
        composeRule.onNodeWithText("Spustiť kvíz").performClick()
        composeRule.onNodeWithText("Začať kvíz").performClick()
        composeRule.onNodeWithText("Navigation question").assertIsDisplayed()
        composeRule.onNode(hasText("Domov") and hasClickAction()).performClick()
        composeRule.onNodeWithText("Spustiť kvíz").assertIsDisplayed()
        composeRule.onNodeWithText("Navigation question").assertDoesNotExist()
        composeRule.runOnIdle { quiz.returnToLobby() }
    }

    private fun recordViewModel() = MarathonRecordViewModel(object : MarathonRecordDataSource {
        override fun observeMarathonBest() = MutableStateFlow(0)
    })

    private fun sampleQuiz(id: String, categoryName: String, correctCount: Int): CompletedQuiz {
        val question = QuizQuestion(categoryName, "easy", "multiple", "Question", listOf("A", "B"), 0)
        return CompletedQuiz(
            id, 100L, QuizConfig(17, "easy", "multiple", "classic"), categoryName, 10_000L,
            List(2) { index -> QuizAnswerRecord(question, if (index < correctCount) 0 else 1, false, 1_000L) }
        )
    }
}
