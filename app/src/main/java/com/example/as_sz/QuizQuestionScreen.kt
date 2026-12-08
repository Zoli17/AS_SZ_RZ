package com.example.as_sz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.as_sz.ui.theme.CorrectAnswerContainer
import com.example.as_sz.ui.theme.IncorrectAnswerContainer
import com.example.as_sz.ui.theme.OnCorrectAnswerContainer
import com.example.as_sz.ui.theme.OnIncorrectAnswerContainer

@Composable
fun QuizQuestionScreen(
    state: QuizUiState,
    onQuestionDisplayed: () -> Unit,
    onSelectAnswer: (Int) -> Unit,
    onNextQuestion: () -> Unit,
    onRetry: () -> Unit,
    onRetryMoreQuestions: () -> Unit,
    onRetrySaveResult: () -> Unit,
    onReturnToLobby: () -> Unit,
    modifier: Modifier = Modifier
) {
    val question = state.questions.getOrNull(state.currentQuestionIndex)
    val error = state.questionsError
    val hasAnswered = state.hasAnswered
    val listState = rememberLazyListState()

    LaunchedEffect(state.currentQuestionIndex, state.isQuizFinished) {
        listState.scrollToItem(0)
    }

    LaunchedEffect(question, state.currentQuestionIndex, state.isQuizFinished) {
        if (question != null && !state.isLoadingQuestions && error == null && !state.isQuizFinished) {
            onQuestionDisplayed()
        }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Kvíz", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)

        LazyColumn(
            modifier = Modifier.weight(1f).widthIn(max = 600.dp).fillMaxWidth(),
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                state.isLoadingQuestions -> {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text("Načítavam otázky…")
                        }
                    }
                }

                error != null -> {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(error, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                            Button(onClick = onRetry) { Text("Skúsiť znova") }
                        }
                    }
                }

                state.isQuizFinished -> {
                    item {
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("Kvíz dokončený", style = MaterialTheme.typography.titleLarge)
                                if (state.config?.gameMode == "marathon") {
                                    Text(if (state.isTimeExpired) "Maratón ukončil vypršaný čas."
                                        else "Maratón ukončila nesprávna odpoveď.")
                                }
                                Text("Správne: ${state.correctAnswers}")
                                Text("Nesprávne: ${state.incorrectAnswers}")
                                Text("Trvanie hry: ${state.elapsedGameMillis / 1_000} s")
                                state.shareSummary()?.let { summary ->
                                    QuizShareButton(summary)
                                }
                                when {
                                    state.isSavingResult -> Text("Ukladám výsledok…")
                                    state.savedResultId != null -> {
                                        Text("Výsledok je uložený.")
                                        if (state.isNewMarathonRecord) {
                                            Text("Nový osobný rekord maratónu: ${state.correctAnswers}!",
                                                color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    state.resultSaveError != null -> {
                                        Text(state.resultSaveError, color = MaterialTheme.colorScheme.error)
                                        Button(onClick = onRetrySaveResult) { Text("Uložiť výsledok znova") }
                                    }
                                }
                            }
                        }
                    }
                }

                question == null && state.config?.gameMode == "marathon" -> {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val moreError = state.moreQuestionsError
                            if (moreError != null) {
                                Text(moreError, color = MaterialTheme.colorScheme.error)
                                Button(onClick = onRetryMoreQuestions) { Text("Načítať ďalšie otázky znova") }
                            } else {
                                CircularProgressIndicator()
                                Text("Načítavam ďalšie otázky…")
                            }
                            Text("Skóre zostáva zachované: ${state.correctAnswers} správnych odpovedí.")
                        }
                    }
                }

                question != null -> {
                    item {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.outlinedCardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    if (state.config?.gameMode == "marathon")
                                        "Otázka ${state.currentQuestionIndex + 1} · Maratón"
                                    else "Otázka ${state.currentQuestionIndex + 1} z ${state.questions.size}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(question.category, textAlign = TextAlign.Center)
                                Text("Správne: ${state.correctAnswers}, nesprávne: ${state.incorrectAnswers}")
                                Text(
                                    text = "Zostávajúci čas: ${state.timeRemainingSeconds} s",
                                    color = if (state.timeRemainingSeconds <= 5 && !hasAnswered)
                                        MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                )
                                LinearProgressIndicator(
                                    progress = { state.timeRemainingSeconds / 15f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    question.text,
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    if (state.isLoadingMoreQuestions || state.moreQuestionsError != null) {
                        item {
                            val moreError = state.moreQuestionsError
                            if (moreError != null) {
                                Text(moreError, color = MaterialTheme.colorScheme.error)
                                Button(onClick = onRetryMoreQuestions) { Text("Načítať ďalšie otázky znova") }
                            } else {
                                Text("Ďalšie otázky sa pripravujú na pozadí…")
                            }
                        }
                    }

                    itemsIndexed(question.options) { index, option ->
                        val isCorrectOption = hasAnswered && index == question.correctOptionIndex
                        val isSelectedOption = index == state.selectedOptionIndex
                        val (containerColor, contentColor) = when {
                            isCorrectOption -> CorrectAnswerContainer to OnCorrectAnswerContainer
                            isSelectedOption -> IncorrectAnswerContainer to OnIncorrectAnswerContainer
                            else -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.onSurface
                        }

                        OutlinedCard(
                            onClick = { onSelectAnswer(index) },
                            enabled = !hasAnswered,
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.outlinedCardColors(
                                containerColor = containerColor,
                                contentColor = contentColor,
                                disabledContainerColor = containerColor,
                                disabledContentColor = contentColor
                            )
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("${index + 1}. $option", textAlign = TextAlign.Center)
                                if (isCorrectOption) {
                                    Text("Správna odpoveď")
                                }
                                if (isSelectedOption) {
                                    Text("Tvoja odpoveď")
                                }
                            }
                        }
                    }

                    if (hasAnswered) {
                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = when {
                                        state.isTimeExpired -> "Čas vypršal. Otázka sa počíta ako nesprávna."
                                        state.selectedOptionIndex == question.correctOptionIndex -> "Správne!"
                                        else -> "Nesprávne."
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center
                                )
                                state.answerDurationsMillis.lastOrNull()?.let { duration ->
                                    Text("Čas odpovede: ${duration / 1_000} s")
                                }
                            }
                        }
                    }
                }

                else -> {
                    item { Text("Žiadne otázky nie sú dostupné.") }
                }
            }
        }

        if (question != null && hasAnswered && !state.isQuizFinished &&
            !state.isLoadingQuestions && error == null
        ) {
            Button(onClick = onNextQuestion, modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth()) {
                Text(
                    if (state.config?.gameMode != "marathon" &&
                        state.currentQuestionIndex == state.questions.lastIndex)
                        "Dokončiť kvíz" else "Ďalšia otázka"
                )
            }
        }

        OutlinedButton(onClick = onReturnToLobby, modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth()) {
            Text("Späť na nastavenia")
        }
    }
}
