package com.example.as_sz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

@Composable
fun ChallengeSection(viewModel: ChallengeViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.refreshIfNeeded()
            while (true) {
                delay(30_000L)
                viewModel.refreshIfNeeded()
            }
        }
    }
    ChallengeCard(state, onRetry = viewModel::refresh)
}

@Composable
fun ChallengeCard(state: ChallengeUiState, onRetry: () -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("7 dní po sebe", style = MaterialTheme.typography.titleLarge)
            Text("Každý deň dokonči aspoň jednu hru s úspešnosťou minimálne 80 %.", textAlign = TextAlign.Center)
            when {
                state.isLoading -> {
                    CircularProgressIndicator()
                    Text("Načítavam výzvu…")
                }
                state.error != null -> {
                    Text(state.error, color = MaterialTheme.colorScheme.error)
                    Button(onClick = onRetry) { Text("Obnoviť výzvu") }
                }
                else -> {
                    val progress = state.progress
                    Text("Postup: ${progress.completedDays} / 7 dní")
                    LinearProgressIndicator(
                        progress = { progress.completedDays / 7f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (progress.isCompleted) Text("Výzva splnená!")
                    Text(when {
                        progress.qualifiedToday -> "Dnešný deň máš splnený."
                        progress.hasPlayedToday -> "Dnes si už hral. Na splnenie dňa potrebuješ aspoň 80 %."
                        else -> "Dnešný deň ešte čaká na splnenie."
                    })
                    Text("Vynechaný deň preruší sériu.")
                }
            }
        }
    }
}
