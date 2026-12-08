package com.example.as_sz

class QuizHistoryRepository(private val dao: QuizHistoryDao) : QuizHistoryDataSource, QuizHistoryReader, ChallengeDataSource, MarathonRecordDataSource {
    val results = dao.observeResults()

    override fun observeMarathonBest() = dao.observeMarathonBest()

    override fun observeChallengeGames(sinceMillis: Long) = dao.observeChallengeGames(sinceMillis)

    override fun observeResults(filters: HistoryFilters) =
        dao.observeResults(filters.categoryName, filters.sort.queryValue)

    override fun observeCategories() = dao.observeCategories()

    override suspend fun getQuiz(id: String): QuizWithAnswers? =
        dao.getQuizWithAnswers(id)?.let { quiz ->
            quiz.copy(answers = quiz.answers.sortedBy { it.position })
        }

    override suspend fun saveQuiz(quiz: CompletedQuiz): QuizSaveResult {
        val correctCount = quiz.answers.count { it.isCorrect }
        val result = QuizResultEntity(
            id = quiz.id,
            finishedAtMillis = quiz.finishedAtMillis,
            categoryId = quiz.config.categoryId,
            categoryName = quiz.categoryName,
            difficulty = quiz.config.difficulty,
            questionType = quiz.config.questionType,
            gameMode = quiz.config.gameMode,
            durationMillis = quiz.durationMillis,
            totalQuestions = quiz.answers.size,
            correctAnswers = correctCount,
            incorrectAnswers = quiz.answers.size - correctCount
        )
        val answers = quiz.answers.mapIndexed { index, answer ->
            QuizAnswerEntity(
                quizId = quiz.id,
                position = index,
                category = answer.question.category,
                difficulty = answer.question.difficulty,
                questionType = answer.question.type,
                questionText = answer.question.text,
                options = answer.question.options,
                selectedOptionIndex = answer.selectedOptionIndex,
                correctOptionIndex = answer.question.correctOptionIndex,
                durationMillis = answer.durationMillis,
                timedOut = answer.timedOut
            )
        }
        return dao.saveQuiz(result, answers)
    }
}
