package com.example.as_sz

import androidx.core.text.HtmlCompat

class QuizRepository(
    private val api: TriviaApi
) : QuizDataSource {
    override suspend fun getCategories(): List<TriviaCategory> {
        val response = api.getCategories()

        return response.categories.map { category ->
            category.copy(
                name = HtmlCompat.fromHtml(
                    category.name,
                    HtmlCompat.FROM_HTML_MODE_LEGACY
                ).toString()
            )
        }
    }

    override suspend fun getQuestions(config: QuizConfig): List<QuizQuestion> {
        val amount = if (config.gameMode == "marathon") 50 else 10

        val response = api.getQuestions(
            amount = amount,
            categoryId = config.categoryId,
            difficulty = config.difficulty.takeIf { it.isNotBlank() },
            questionType = config.questionType
        )

        when (response.responseCode) {
            0 -> Unit
            1 -> throw QuizApiException(
                "Pre túto kombináciu nie je dosť otázok. Zmeň nastavenia."
            )
            2 -> throw QuizApiException(
                "Server odmietol parametre požiadavky."
            )
            5 -> throw QuizApiException(
                "Príliš veľa požiadaviek. Počkaj aspoň 5 sekúnd a skús znova."
            )
            else -> throw QuizApiException(
                "API vrátilo chybu ${response.responseCode}."
            )
        }

        if (response.results.isEmpty()) {
            throw QuizApiException("Server nevrátil žiadne otázky.")
        }

        return response.results.map { dto ->
            val answers = (
                    dto.incorrectAnswers.map { answer ->
                        decodeHtml(answer) to false
                    } + (decodeHtml(dto.correctAnswer) to true)
                    ).shuffled()

            QuizQuestion(
                category = decodeHtml(dto.category),
                difficulty = dto.difficulty,
                type = dto.type,
                text = decodeHtml(dto.question),
                options = answers.map { it.first },
                correctOptionIndex = answers.indexOfFirst { it.second }
            )
        }
    }

    private fun decodeHtml(text: String): String {
        return HtmlCompat.fromHtml(
            text,
            HtmlCompat.FROM_HTML_MODE_LEGACY
        ).toString()
    }
}


class QuizApiException(message: String) : Exception(message)
