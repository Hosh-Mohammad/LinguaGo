package com.example.linguago.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TranslationDao {
    @Query("SELECT * FROM translations ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TranslationEntity>>

    @Query("SELECT * FROM translations WHERE isFavorite = 1 ORDER BY createdAt DESC")
    fun observeFavorites(): Flow<List<TranslationEntity>>

    @Query(
        "SELECT * FROM translations WHERE sourceLang = :source AND targetLang = :target " +
            "AND sourceText = :text LIMIT 1"
    )
    suspend fun find(source: String, target: String, text: String): TranslationEntity?

    @Query("SELECT * FROM translations WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TranslationEntity?

    @Insert
    suspend fun insert(entity: TranslationEntity): Long

    @Query("UPDATE translations SET translatedText = :translated, createdAt = :time WHERE id = :id")
    suspend fun updateResult(id: Long, translated: String, time: Long)

    @Query("UPDATE translations SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM translations WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM translations WHERE isFavorite = 0")
    suspend fun clearNonFavorites()
}

@Dao
interface LearningDao {
    // Lesson progress
    @Query("SELECT * FROM lesson_progress ORDER BY completedAt DESC")
    fun observeProgress(): Flow<List<LessonProgressEntity>>

    @Query("SELECT COUNT(*) FROM lesson_progress WHERE lessonId = :lessonId")
    suspend fun isCompleted(lessonId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgress(entity: LessonProgressEntity)

    @Query("DELETE FROM lesson_progress WHERE lessonId = :lessonId")
    suspend fun deleteProgress(lessonId: String)

    // Saved (favorite) words
    @Query("SELECT * FROM saved_words ORDER BY savedAt DESC")
    fun observeSavedWords(): Flow<List<SavedWordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedWord(entity: SavedWordEntity)

    @Query("DELETE FROM saved_words WHERE `key` = :key")
    suspend fun deleteSavedWord(key: String)

    // Quiz history
    @Query("SELECT * FROM quiz_results ORDER BY createdAt DESC")
    fun observeQuizResults(): Flow<List<QuizResultEntity>>

    @Insert
    suspend fun insertQuizResult(entity: QuizResultEntity)
}
