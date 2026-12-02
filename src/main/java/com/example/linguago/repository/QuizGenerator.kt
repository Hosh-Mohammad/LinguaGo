package com.example.linguago.repository

import com.example.linguago.model.QuizQuestion
import com.example.linguago.model.VocabItem
import java.text.Normalizer

/** Builds quiz questions from lesson vocabulary. Pure Kotlin, no Android dependencies. */
object QuizGenerator {

    const val QUESTION_COUNT = 8

    /**
     * @param pool words the user should practice (e.g. from completed lessons)
     * @param distractorPool every word of the language, used for wrong answers
     */
    fun generate(pool: List<VocabItem>, distractorPool: List<VocabItem>): List<QuizQuestion> {
        if (pool.isEmpty()) return emptyList()
        val shuffled = pool.shuffled()
        val questions = mutableListOf<QuizQuestion>()

        // Plan of question types; falls back to multiple choice when a type isn't possible.
        val plan = listOf("mc", "fill", "sentence", "mc", "match", "sentence", "fill", "mc")
        var cursor = 0
        fun nextWord(): VocabItem = shuffled[cursor++ % shuffled.size]

        for (type in plan) {
            val q: QuizQuestion? = when (type) {
                "fill" -> fillBlank(nextWord())
                "sentence" -> sentenceCompletion(nextWord(), distractorPool)
                "match" -> match(shuffled, distractorPool)
                else -> multipleChoice(nextWord(), distractorPool)
            }
            questions += q ?: multipleChoice(nextWord(), distractorPool)
        }
        return questions.take(QUESTION_COUNT)
    }

    private fun explain(item: VocabItem) =
        "\"${item.word}\" means \"${item.meaning}\". Example: ${item.example} (${item.exampleMeaning})"

    private fun multipleChoice(item: VocabItem, all: List<VocabItem>): QuizQuestion {
        val wrong = all.filter { it.meaning != item.meaning }
            .map { it.meaning }.distinct().shuffled().take(3)
        val options = (wrong + item.meaning).shuffled()
        return QuizQuestion.Choice(
            prompt = "What does \"${item.word}\" mean?",
            sentence = null,
            options = options,
            correctIndex = options.indexOf(item.meaning),
            explanation = explain(item)
        )
    }

    private fun sentenceCompletion(item: VocabItem, all: List<VocabItem>): QuizQuestion? {
        val blanked = blankOut(item.example, item.word) ?: return null
        val wrong = all.filter { it.word != item.word }
            .map { it.word }.distinct().shuffled().take(3)
        val options = (wrong + item.word).shuffled()
        return QuizQuestion.Choice(
            prompt = "Choose the word that completes the sentence.",
            sentence = "$blanked\n(${item.exampleMeaning})",
            options = options,
            correctIndex = options.indexOf(item.word),
            explanation = explain(item)
        )
    }

    private fun fillBlank(item: VocabItem): QuizQuestion? {
        val blanked = blankOut(item.example, item.word) ?: return null
        return QuizQuestion.Typed(
            prompt = "Type the missing word or phrase.",
            sentence = blanked,
            hint = "Meaning: ${item.meaning}",
            answer = item.word,
            explanation = explain(item)
        )
    }

    private fun match(pool: List<VocabItem>, all: List<VocabItem>): QuizQuestion? {
        // Prefer words the learner is practising; top up from the full vocabulary if needed.
        val picked = (pool.shuffled() + all.shuffled())
            .distinctBy { it.word }
            .distinctBy { it.meaning }
            .take(4)
        if (picked.size < 4) return null
        return QuizQuestion.Match(
            prompt = "Match each word with its meaning.",
            pairs = picked.map { it.word to it.meaning },
            explanation = picked.joinToString("\n") { "\"${it.word}\" = ${it.meaning}" }
        )
    }

    /** Replaces the first (case-insensitive) occurrence of [word] in [sentence] with a blank. */
    private fun blankOut(sentence: String, word: String): String? {
        val index = sentence.indexOf(word, ignoreCase = true)
        if (index < 0) return null
        return sentence.replaceRange(index, index + word.length, "_____")
    }

    /** Lenient comparison: ignores case, accents and punctuation. */
    fun isTypedAnswerCorrect(input: String, answer: String): Boolean =
        normalize(input) == normalize(answer)

    private fun normalize(s: String): String =
        Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
}
