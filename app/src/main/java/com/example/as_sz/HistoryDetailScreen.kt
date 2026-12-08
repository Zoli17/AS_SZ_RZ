package com.example.as_sz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Detail hry", style = MaterialTheme.typography.headlineMedium)
        LazyColumn(
            modifier = Modifier.widthIn(max = 600.dp).weight(1f).fillMaxWidth().testTag("history_detail_list"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when {
                state.isLoadingDetail -> item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator()
                        Text("Načítavam detail hry…")
                    }
                }
                state.detailError != null -> item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(state.detailError, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                        Button(onClick = onRetry) { Text("Načítať detail znova") }
                    }
                }
                detail != null -> {
                    item {
                        OutlinedCard(modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                            Column(modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(detail.result.categoryName, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                                Text(formatHistoryDate(detail.result.finishedAtMillis))
                                Text(if (detail.result.gameMode == "marathon") "Maratón" else "Klasický kvíz")
                                HorizontalDivider()
                                Text("Správne: ${detail.result.correctAnswers} z ${detail.result.totalQuestions}", style = MaterialTheme.typography.titleMedium)
                                Text("Nesprávne: ${detail.result.incorrectAnswers}")
                                Text("Trvanie hry: ${formatHistoryDuration(detail.result.durationMillis)}")
                            }
                        }
                    }
                    item { Text("Rozbor otázok", style = MaterialTheme.typography.titleMedium) }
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
        Button(onClick = onClose, modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth()) { Text("Späť na históriu") }
    }
}

@Composable
private fun HistoryAnswerCard(answer: QuizAnswerEntity) {
    val correct = !answer.timedOut && answer.selectedOptionIndex == answer.correctOptionIndex
    val duration = String.format(Locale.forLanguageTag("sk-SK"), "%.2f s", answer.durationMillis / 1_000.0)
    OutlinedCard(modifier = Modifier.fillMaxWidth().testTag("history_answer_${answer.position}")) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Otázka ${answer.position + 1}", style = MaterialTheme.typography.titleMedium)
            Text(answer.category, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Text(answer.questionText, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text("Čas odpovede: $duration", style = MaterialTheme.typography.bodySmall)
            Text(
                when {
                    answer.timedOut -> "Čas vypršal – bez odpovede."
                    correct -> "Správne zodpovedaná."
                    else -> "Nesprávne zodpovedaná."
                },
                textAlign = TextAlign.Center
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
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${index + 1}. $option", textAlign = TextAlign.Center)
                        if (isCorrect) Text("Správna odpoveď", style = MaterialTheme.typography.labelMedium)
                        if (isSelected) Text("Tvoja odpoveď", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
