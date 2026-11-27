package com.example.as_sz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun QuizQuestionScreen(
    state: QuizUiState,
    onRetry: () -> Unit,
    onReturnToLobby: () -> Unit,
    modifier: Modifier = Modifier
) {
    val question = state.questions.firstOrNull()
    val error = state.questionsError

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Kvíz", style = MaterialTheme.typography.headlineMedium)

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                state.isLoadingQuestions -> {
                    item {
                        CircularProgressIndicator()
                        Text("Načítavam otázky…")
                    }
                }

                error != null -> {
                    item {
                        Text(error, color = MaterialTheme.colorScheme.error)
                        Button(onClick = onRetry) {
                            Text("Skúsiť znova")
                        }
                    }
                }

                question != null -> {
                    item {
                        Text(
                            "Otázka 1 z ${state.questions.size}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(question.category)
                        Text(question.text, style = MaterialTheme.typography.titleLarge)
                    }

                    itemsIndexed(question.options) { index, option ->
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "${index + 1}. $option",
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                else -> {
                    item { Text("Žiadne otázky nie sú dostupné.") }
                }
            }
        }

        Button(onClick = onReturnToLobby) {
            Text("Späť na nastavenia")
        }
    }
}
