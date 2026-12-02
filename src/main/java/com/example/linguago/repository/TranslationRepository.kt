package com.example.linguago.repository

import com.example.linguago.data.local.TranslationDao
import com.example.linguago.data.local.TranslationEntity
import kotlinx.coroutines.flow.Flow

/** Translation history/favorites (Room) plus the ML Kit [engine]. */
class TranslationRepository(
    private val dao: TranslationDao,
    val engine: TranslationEngine
) {
    val history: Flow<List<TranslationEntity>> = dao.observeAll()
    val favorites: Flow<List<TranslationEntity>> = dao.observeFavorites()

    /** Saves a successful translation. Re-uses the row if the same text was translated before. */
    suspend fun saveToHistory(source: String, target: String, text: String, translated: String): TranslationEntity {
        val existing = dao.find(source, target, text)
        return if (existing != null) {
            dao.updateResult(existing.id, translated, System.currentTimeMillis())
            existing.copy(translatedText = translated)
        } else {
            val entity = TranslationEntity(
                sourceLang = source,
                targetLang = target,
                sourceText = text,
                translatedText = translated
            )
            val id = dao.insert(entity)
            entity.copy(id = id)
        }
    }

    suspend fun getById(id: Long): TranslationEntity? = dao.getById(id)

    suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun clearHistoryKeepFavorites() = dao.clearNonFavorites()
}
