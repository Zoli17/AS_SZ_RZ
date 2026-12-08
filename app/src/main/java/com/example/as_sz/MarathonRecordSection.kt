package com.example.as_sz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun MarathonRecordSection(viewModel: MarathonRecordViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MarathonRecordCard(state, onRetry = viewModel::loadRecord)
}

@Composable
fun MarathonRecordCard(state: MarathonRecordUiState, onRetry: () -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Osobný rekord maratónu", style = MaterialTheme.typography.titleLarge)
            when {
                state.isLoading -> {
                    CircularProgressIndicator()
                    Text("Načítavam rekord…")
                }
                state.error != null -> {
                    Text(state.error, color = MaterialTheme.colorScheme.error)
                    Button(onClick = onRetry) { Text("Obnoviť rekord") }
                }
                state.bestScore == 0 -> Text("Zahraj maratón a získaj svoj prvý rekord.")
                else -> Text("Rekord: ${state.bestScore} správnych odpovedí")
            }
        }
    }
}
