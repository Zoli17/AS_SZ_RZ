package com.example.as_sz

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt

@Composable
fun HistoryScreen(viewModel: HistoryViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    LaunchedEffect(state.filters) { listState.scrollToItem(0) }
    if (state.selectedQuizId != null) {
        BackHandler(onBack = viewModel::closeQuiz)
        HistoryDetailScreen(
            state = state,
            onRetry = viewModel::retryDetail,
            onClose = viewModel::closeQuiz,
            modifier = modifier
        )
        return
    }
    HistoryContent(
        state = state,
        onSelectCategory = viewModel::selectCategory,
        onSelectSort = viewModel::selectSort,
        onRetry = viewModel::retry,
        onOpenQuiz = viewModel::openQuiz,
        modifier = modifier,
        listState = listState
    )
}

@Composable
fun HistoryContent(
    state: HistoryUiState,
    onSelectCategory: (String?) -> Unit,
    onSelectSort: (HistorySort) -> Unit,
    onRetry: () -> Unit,
    onOpenQuiz: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState()
) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("História", style = MaterialTheme.typography.headlineMedium)
        Text("Kategória", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = state.filters.categoryName == null,
                onClick = { onSelectCategory(null) },
                label = { Text("Všetky hry") }
            )
            state.categories.forEach { category ->
                FilterChip(
                    selected = state.filters.categoryName == category,
                    onClick = { onSelectCategory(category) },
                    label = { Text(category) }
                )
            }
        }
        state.categoriesError?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error)
            Button(onClick = onRetry) { Text("Obnoviť kategórie") }
        }
        Text("Zoradiť podľa", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HistorySort.entries.forEach { sort ->
                FilterChip(
                    selected = state.filters.sort == sort,
                    onClick = { onSelectSort(sort) },
                    label = { Text(sort.label) }
                )
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("history_list"),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                state.isLoading -> item {
                    CircularProgressIndicator()
                    Text("Načítavam históriu…")
                }
                state.error != null -> item {
                    Text(state.error, color = MaterialTheme.colorScheme.error)
                    Button(onClick = onRetry) { Text("Skúsiť znova") }
                }
                state.results.isEmpty() -> item {
                    Text(if (state.filters.categoryName == null) "Zatiaľ nemáš uložené žiadne hry."
                        else "Pre vybranú kategóriu nie sú uložené žiadne hry.")
                }
                else -> items(state.results, key = { it.id }) { result ->
                    HistoryResultCard(result, onClick = { onOpenQuiz(result.id) })
                }
            }
        }
    }
}

@Composable
private fun HistoryResultCard(result: QuizResultEntity, onClick: () -> Unit) {
    val date = formatHistoryDate(result.finishedAtMillis)
    val duration = formatHistoryDuration(result.durationMillis)
    val success = if (result.totalQuestions == 0) 0
        else (result.correctAnswers * 100.0 / result.totalQuestions).roundToInt()
    val difficulty = when (result.difficulty) {
        "easy" -> "Ľahká"
        "medium" -> "Stredná"
        "hard" -> "Ťažká"
        else -> "Ľubovoľná"
    }
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth().testTag("history_result_${result.id}")) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(result.categoryName, style = MaterialTheme.typography.titleMedium)
            Text(date)
            Text(if (result.gameMode == "marathon") "Maratón" else "Klasický kvíz")
            Text("Správne: ${result.correctAnswers} z ${result.totalQuestions} · $success %")
            Text("Nesprávne: ${result.incorrectAnswers}")
            Text("Čas: $duration")
            Text("Náročnosť: $difficulty")
            Text(if (result.questionType == "boolean") "Pravda / nepravda" else "Výber zo 4 možností")
            Text("Zobraziť otázky", color = MaterialTheme.colorScheme.primary)
        }
    }
}
