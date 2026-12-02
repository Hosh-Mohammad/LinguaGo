package com.example.linguago.model

/** A language supported by ML Kit translation. [code] is the BCP-47 style tag ML Kit uses. */
data class AppLanguage(val code: String, val name: String)

object Languages {
    /** All 59 languages supported by ML Kit on-device translation. */
    val all: List<AppLanguage> = listOf(
        "af" to "Afrikaans", "sq" to "Albanian", "ar" to "Arabic", "be" to "Belarusian",
        "bn" to "Bengali", "bg" to "Bulgarian", "ca" to "Catalan", "zh" to "Chinese",
        "hr" to "Croatian", "cs" to "Czech", "da" to "Danish", "nl" to "Dutch",
        "en" to "English", "eo" to "Esperanto", "et" to "Estonian", "fi" to "Finnish",
        "fr" to "French", "gl" to "Galician", "ka" to "Georgian", "de" to "German",
        "el" to "Greek", "gu" to "Gujarati", "ht" to "Haitian Creole", "he" to "Hebrew",
        "hi" to "Hindi", "hu" to "Hungarian", "is" to "Icelandic", "id" to "Indonesian",
        "ga" to "Irish", "it" to "Italian", "ja" to "Japanese", "kn" to "Kannada",
        "ko" to "Korean", "lv" to "Latvian", "lt" to "Lithuanian", "mk" to "Macedonian",
        "ms" to "Malay", "mt" to "Maltese", "mr" to "Marathi", "no" to "Norwegian",
        "fa" to "Persian", "pl" to "Polish", "pt" to "Portuguese", "ro" to "Romanian",
        "ru" to "Russian", "sk" to "Slovak", "sl" to "Slovenian", "es" to "Spanish",
        "sw" to "Swahili", "sv" to "Swedish", "tl" to "Tagalog", "ta" to "Tamil",
        "te" to "Telugu", "th" to "Thai", "tr" to "Turkish", "uk" to "Ukrainian",
        "ur" to "Urdu", "vi" to "Vietnamese", "cy" to "Welsh"
    ).map { AppLanguage(it.first, it.second) }

    private val byCode = all.associateBy { it.code }

    fun isSupported(code: String) = byCode.containsKey(code)

    fun nameOf(code: String): String = byCode[code]?.name ?: code

    /** Languages that have built-in lesson content. */
    val learnable: List<AppLanguage> = listOf(
        AppLanguage("es", "Spanish"),
        AppLanguage("fr", "French"),
        AppLanguage("de", "German")
    )
}

enum class Level(val label: String, val key: String) {
    BEGINNER("Beginner", "b"),
    INTERMEDIATE("Intermediate", "i"),
    ADVANCED("Advanced", "a");

    companion object {
        fun fromKey(key: String): Level = entries.firstOrNull { it.key == key } ?: BEGINNER
    }
}

enum class LessonCategory(val key: String, val title: String) {
    GREETINGS("greetings", "Greetings & introductions"),
    CONVERSATION("conversation", "Everyday conversations"),
    GRAMMAR("grammar", "Grammar"),
    TRAVEL("travel", "Travel & directions"),
    FOOD("food", "Food & shopping"),
    WORK("work", "Education & work");

    companion object {
        fun fromKey(key: String): LessonCategory =
            entries.firstOrNull { it.key == key } ?: GREETINGS
    }
}

data class VocabItem(
    val language: String,
    val word: String,
    val meaning: String,
    val example: String,
    val exampleMeaning: String,
    val lessonId: String,
    val level: Level
) {
    /** Unique key used to save a word as a favorite. */
    val key: String get() = "$language|$word"
}

data class Lesson(
    val id: String,
    val language: String,
    val category: LessonCategory,
    val level: Level,
    val title: String,
    val note: String,
    val words: List<VocabItem>
)

// ---------------------------------------------------------------- Quiz models

sealed interface QuizQuestion {
    val prompt: String
    val explanation: String

    /** Multiple choice and sentence completion. */
    data class Choice(
        override val prompt: String,
        val sentence: String?,
        val options: List<String>,
        val correctIndex: Int,
        override val explanation: String
    ) : QuizQuestion

    /** Fill in the blank by typing. */
    data class Typed(
        override val prompt: String,
        val sentence: String,
        val hint: String,
        val answer: String,
        override val explanation: String
    ) : QuizQuestion

    /** Match words with meanings. */
    data class Match(
        override val prompt: String,
        val pairs: List<Pair<String, String>>,
        override val explanation: String
    ) : QuizQuestion
}
