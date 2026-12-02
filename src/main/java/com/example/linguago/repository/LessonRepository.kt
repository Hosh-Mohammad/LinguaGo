package com.example.linguago.repository

import android.content.Context
import com.example.linguago.model.Lesson
import com.example.linguago.model.LessonCategory
import com.example.linguago.model.Level
import com.example.linguago.model.VocabItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Loads built-in lessons from assets/lessons_<code>.txt (parsed once, then cached). */
class LessonRepository(private val context: Context) {

    private val cache = mutableMapOf<String, List<Lesson>>()
    private val mutex = Mutex()

    suspend fun lessons(language: String): List<Lesson> = mutex.withLock {
        cache.getOrPut(language) { withContext(Dispatchers.IO) { parse(language) } }
    }

    suspend fun lesson(language: String, lessonId: String): Lesson? =
        lessons(language).firstOrNull { it.id == lessonId }

    suspend fun allWords(language: String): List<VocabItem> =
        lessons(language).flatMap { it.words }

    private fun parse(language: String): List<Lesson> {
        val lines = try {
            context.assets.open("lessons_$language.txt").bufferedReader().use { it.readLines() }
        } catch (e: Exception) {
            return emptyList()
        }
        val result = mutableListOf<Lesson>()
        var header: List<String>? = null
        var words = mutableListOf<VocabItem>()

        fun flush() {
            val h = header ?: return
            val category = LessonCategory.fromKey(h[1])
            val level = Level.fromKey(h[2])
            val id = "$language-${category.key}-${level.key}"
            val fixedWords = words.map { it.copy(lessonId = id, level = level) }
            result += Lesson(id, language, category, level, h[3], h.getOrElse(4) { "" }, fixedWords)
            words = mutableListOf()
        }

        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            if (line.startsWith("@lesson|")) {
                flush()
                val parts = line.split("|")
                header = if (parts.size >= 4) parts else null
            } else if (header != null) {
                val p = line.split("|")
                if (p.size >= 4) {
                    words.add(
                        VocabItem(
                        language = language,
                        word = p[0].trim(),
                        meaning = p[1].trim(),
                        example = p[2].trim(),
                        exampleMeaning = p[3].trim(),
                        lessonId = "",
                        level = Level.BEGINNER
                        )
                    )
                }
            }
        }
        flush()
        return result.sortedWith(
            compareBy<Lesson>({ it.level.ordinal }, { it.category.ordinal })
        )
    }
}
