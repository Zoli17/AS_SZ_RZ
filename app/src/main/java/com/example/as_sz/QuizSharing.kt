package com.example.as_sz

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

fun createQuizShareIntent(summary: QuizShareSummary): Intent = Intent(Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(Intent.EXTRA_SUBJECT, "Môj výsledok v AS Quiz")
    putExtra(Intent.EXTRA_TEXT, formatQuizShareText(summary))
}

fun createQuizShareChooser(summary: QuizShareSummary): Intent =
    Intent.createChooser(createQuizShareIntent(summary), "Zdieľať výsledok")

@Composable
fun QuizShareButton(summary: QuizShareSummary) {
    val context = LocalContext.current
    var shareFailed by remember(summary) { mutableStateOf(false) }

    Button(onClick = {
        shareFailed = false
        try {
            context.startActivity(createQuizShareChooser(summary))
        } catch (_: ActivityNotFoundException) {
            shareFailed = true
        }
    }) {
        Text("Zdieľať výsledok")
    }
    if (shareFailed) {
        Text(
            "Zdieľanie sa nepodarilo otvoriť. Skús to znova.",
            color = MaterialTheme.colorScheme.error
        )
    }
}
