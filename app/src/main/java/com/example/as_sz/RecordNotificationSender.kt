package com.example.as_sz

fun interface RecordNotificationSender {
    fun notifyNewRecord(quizId: String, score: Int)
}
