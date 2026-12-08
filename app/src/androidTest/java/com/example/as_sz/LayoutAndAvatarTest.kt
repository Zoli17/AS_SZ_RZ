package com.example.as_sz

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.example.as_sz.ui.theme.AS_SZTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LayoutAndAvatarTest {
    @get:Rule val rule = createComposeRule()

    private fun screenshot(name: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.getExternalFilesDir(null), name)
        FileOutputStream(file).use {
            rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun drawingSelectionKeepsOriginalAvatarIdsAndSavesOnlyAfterClick() {
        var saved: Pair<String, Int>? = null
        rule.setContent {
            AS_SZTheme { ProfileScreen(UserProfile("Peter", 2), false, null, { name, id -> saved = name to id }) }
        }
        rule.onNodeWithText("Avatar 3").assertIsSelected()
        rule.onNodeWithText("Avatar 2").performClick().assertIsSelected()
        assertEquals(null, saved)
        screenshot("ui_profile.png")
        rule.onNodeWithText("Uložiť profil").performScrollTo().performClick()
        assertEquals("Peter" to 1, saved)
    }

    @Test fun smallProfileCanScrollToSaveButton() {
        var savedId: Int? = null
        rule.setContent {
            AS_SZTheme {
                Box(Modifier.width(360.dp).height(320.dp)) {
                    ProfileScreen(UserProfile("Peter", 0), false, null, { _, id -> savedId = id })
                }
            }
        }
        rule.onNodeWithText("Avatar 3").performScrollTo().performClick()
        rule.onNodeWithText("Uložiť profil").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(2, savedId)
    }

    @Test fun savingDisablesAvatarSelectionAndSaveButton() {
        rule.setContent {
            AS_SZTheme { ProfileScreen(UserProfile("Peter", 0), true, null, { _, _ -> error("Nemá sa ukladať") }) }
        }
        rule.onNodeWithText("Avatar 2").assertIsNotEnabled()
        rule.onNodeWithText("Ukladám…").performScrollTo().assertIsNotEnabled()
    }

    @Test fun longQuestionAndLastAnswerRemainReachable() {
        var selected: Int? = null
        val question = QuizQuestion(
            "Všeobecné vedomosti", "easy", "multiple",
            "Ktoré tvrdenie najlepšie vysvetľuje, prečo používame v aplikácii lokálnu databázu?",
            listOf("Aby sme uložili výsledky aj po zatvorení aplikácie.",
                "Aby sme zrýchlili internet.", "Aby sme zmenili čas v telefóne.",
                "Aby sme mohli zobraziť dlhšiu odpoveď bez orezania textu na obrazovke."), 0
        )
        rule.setContent {
            AS_SZTheme {
                QuizQuestionScreen(
                    state = QuizUiState(config = QuizConfig(null, "easy", "multiple", "classic"), questions = listOf(question)),
                    onQuestionDisplayed = {}, onSelectAnswer = { selected = it }, onNextQuestion = {},
                    onRetry = {}, onRetryMoreQuestions = {}, onRetrySaveResult = {}, onReturnToLobby = {}
                )
            }
        }
        screenshot("ui_quiz.png")
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("4. ${question.options[3]}"))
        rule.onNodeWithText("4. ${question.options[3]}").assertIsDisplayed().performClick()
        assertEquals(3, selected)
        rule.onNodeWithText("Späť na nastavenia").assertIsDisplayed()
    }

    @Test fun shortLobbyKeepsStartVisibleAndSettingsScrollable() {
        val requests = mutableListOf<QuizConfig>()
        val model = QuizViewModel(object : QuizDataSource {
            override suspend fun getCategories() = listOf(TriviaCategory(9, "General Knowledge"))
            override suspend fun getQuestions(config: QuizConfig): List<QuizQuestion> {
                requests += config
                return listOf(QuizQuestion("General Knowledge", "easy", "boolean", "Question", listOf("True", "False"), 0))
            }
        })
        rule.setContent {
            AS_SZTheme {
                Box(Modifier.width(360.dp).height(320.dp)) { QuizScreen(model, onNavigateBack = {}) }
            }
        }
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Maratón"))
        rule.onNodeWithText("Maratón").performClick()
        rule.onNodeWithText("Začať kvíz").assertIsDisplayed().performClick()
        rule.runOnIdle { assertEquals("marathon", requests.single().gameMode) }
    }
}
