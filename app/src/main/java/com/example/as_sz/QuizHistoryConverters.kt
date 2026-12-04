package com.example.as_sz

import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class QuizHistoryConverters {
    private val gson = Gson()
    private val stringListType = object : TypeToken<List<String>>() {}.type

    @TypeConverter
    fun optionsToJson(options: List<String>): String = gson.toJson(options)

    @TypeConverter
    fun jsonToOptions(json: String): List<String> = gson.fromJson(json, stringListType)
}
