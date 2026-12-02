package com.example.linguago.repository

import com.example.linguago.data.local.LearningDao
import com.example.linguago.data.local.LessonProgressEntity
import com.example.linguago.data.local.QuizResultEntity
import com.example.linguago.data.local.SavedWordEntity
import com.example.linguago.data.prefs.UserPreferencesRepository
import com.example.linguago.model.VocabItem
import kotlinx.coroutines.flow.Flow

/** Lesson progress, favorite words and quiz history (all stored in Room). */
class LearningRepository(
    private val dao: LearningDao,
    private val prefs: UserPreferencesRepository
) {
    val progress: Flow<List<LessonProgressEntity>> = dao.observeProgress()
    val savedWords: Flow<List<SavedWordEntity>> = dao.observeSavedWords()
    val quizResults: Flow<List<QuizResultEntity>> = dao.observeQuizResults()

    suspend fun setLessonCompleted(lessonId: String, completed: Boolean) {
        val already = dao.isCompleted(lessonId) > 0
        if (completed && !already) {
            dao.insertProgress(LessonProgressEntity(lessonId))
            prefs.recordLessonCompleted()
        } else if (!completed && already) {
            dao.deleteProgress(lessonId)
        }
    }

    suspend fun toggleSavedWord(item: VocabItem, currentlySaved: Boolean) {
        if (currentlySaved) {
            dao.deleteSavedWord(item.key)
        } else {
            dao.insertSavedWord(
                SavedWordEntity(
                    key = item.key,
                    language = item.language,
                    word = item.word,
                    meaning = item.meaning,
                    example = item.example
                )
            )
        }
    }

    suspend fun removeSavedWord(key: String) = dao.deleteSavedWord(key)

    suspend fun saveQuizResult(language: String, difficulty: String, score: Int, total: Int) {
        dao.insertQuizResult(QuizResultEntity(language = language, difficulty = difficulty, score = score, total = total))
        prefs.recordActivity()
    }
}
