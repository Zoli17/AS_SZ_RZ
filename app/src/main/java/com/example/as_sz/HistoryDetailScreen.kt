package com.example.as_sz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.as_sz.ui.theme.CorrectAnswerContainer
import com.example.as_sz.ui.theme.IncorrectAnswerContainer
import com.example.as_sz.ui.theme.OnCorrectAnswerContainer
import com.example.as_sz.ui.theme.OnIncorrectAnswerContainer
import java.util.Locale

@Composable
fun HistoryDetailScreen(
    state: HistoryUiState,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val detail = state.detail
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Detail hry", style = MaterialTheme.typography.headlineMedium)
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("history_detail_list"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                state.isLoadingDetail -> item {
                    CircularProgressIndicator()
                    Text("Načítavam detail hry…")
                }
                state.detailError != null -> item {
                    Text(state.detailError, color = MaterialTheme.colorScheme.error)
                    Button(onClick = onRetry) { Text("Načítať detail znova") }
                }
                detail != null -> {
                    item {
                        Text(detail.result.categoryName, style = MaterialTheme.typography.titleLarge)
                        Text(formatHistoryDate(detail.result.finishedAtMillis))
                        Text(if (detail.result.gameMode == "marathon") "Maratón" else "Klasický kvíz")
                        Text("Správne: ${detail.result.correctAnswers} z ${detail.result.totalQuestions}")
                        Text("Nesprávne: ${detail.result.incorrectAnswers}")
                        Text("Trvanie hry: ${formatHistoryDuration(detail.result.durationMillis)}")
                        Text("Rozbor otázok", style = MaterialTheme.typography.titleMedium)
                    }
                    if (detail.answers.isEmpty()) {
                        item { Text("K tejto hre nie sú uložené otázky.") }
                    }
                    items(detail.answers, key = { it.position }) { answer ->
                        HistoryAnswerCard(answer)
                    }
                }
                else -> item { Text("Detail hry nie je dostupný.") }
            }
        }
        Button(onClick = onClose) { Text("Späť na históriu") }
    }
}

@Composable
private fun HistoryAnswerCard(answer: QuizAnswerEntity) {
    val correct = !answer.timedOut && answer.selectedOptionIndex == answer.correctOptionIndex
    val duration = String.format(Locale.forLanguageTag("sk-SK"), "%.2f s", answer.durationMillis / 1_000.0)
    OutlinedCard(modifier = Modifier.fillMaxWidth().testTag("history_answer_${answer.position}")) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Otázka ${answer.position + 1}", style = MaterialTheme.typography.titleMedium)
            Text(answer.category)
            Text(answer.questionText)
            Text("Čas odpovede: $duration")
            Text(
                when {
                    answer.timedOut -> "Čas vypršal – bez odpovede."
                    correct -> "Správne zodpovedaná."
                    else -> "Nesprávne zodpovedaná."
                }
            )
            answer.options.forEachIndexed { index, option ->
                val isCorrect = index == answer.correctOptionIndex
                val isSelected = !answer.timedOut && index == answer.selectedOptionIndex
                val (background, foreground) = when {
                    isCorrect -> CorrectAnswerContainer to OnCorrectAnswerContainer
                    isSelected -> IncorrectAnswerContainer to OnIncorrectAnswerContainer
                    else -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.onSurface
                }
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.outlinedCardColors(containerColor = background, contentColor = foreground)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${index + 1}. $option")
                        if (isCorrect) Text("Správna odpoveď")
                        if (isSelected) Text("Tvoja odpoveď")
                    }
                }
            }
        }
    }
}
