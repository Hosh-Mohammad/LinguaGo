package com.example.linguago.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.linguago.AppContainer
import com.example.linguago.data.local.QuizResultEntity
import com.example.linguago.data.local.SavedWordEntity
import com.example.linguago.data.local.TranslationEntity
import com.example.linguago.data.prefs.UserPrefs
import com.example.linguago.model.Lesson
import com.example.linguago.model.Level
import com.example.linguago.model.QuizQuestion
import com.example.linguago.model.VocabItem
import com.example.linguago.repository.QuizGenerator
import com.example.linguago.repository.TranslationOutcome
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

// ======================================================================= Home

data class HomeUiState(
    val loading: Boolean = true,
    val learningLang: String = "es",
    val dailyGoal: Int = 1,
    val todayCount: Int = 0,
    val streak: Int = 0,
    val wordOfTheDay: VocabItem? = null,
    val recentLessons: List<Lesson> = emptyList(),
    val nextLesson: Lesson? = null
)

class HomeViewModel(container: AppContainer) : ViewModel() {
    val state: StateFlow<HomeUiState> = combine(
        container.preferences.prefs,
        container.learningRepository.progress
    ) { prefs, progress ->
        val lessons = container.lessonRepository.lessons(prefs.learningLang)
        val doneIds = progress.map { it.lessonId }
        val byId = lessons.associateBy { it.id }
        val words = lessons.flatMap { it.words }
        HomeUiState(
            loading = false,
            learningLang = prefs.learningLang,
            dailyGoal = prefs.dailyGoal,
            todayCount = prefs.todayCount,
            streak = prefs.streak,
            wordOfTheDay = if (words.isEmpty()) null
            else words[(LocalDate.now().toEpochDay() % words.size).toInt()],
            recentLessons = doneIds.mapNotNull { byId[it] }.take(3),
            nextLesson = lessons.firstOrNull { it.id !in doneIds }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())
}

// ======================================================================= Learn (lessons, vocabulary, flashcards)

data class LearnUiState(
    val loading: Boolean = true,
    val language: String = "es",
    val lessons: List<Lesson> = emptyList(),
    val completedIds: Set<String> = emptySet(),
    val savedKeys: Set<String> = emptySet()
)

class LearnViewModel(private val container: AppContainer) : ViewModel() {
    private val learning = container.learningRepository

    val state: StateFlow<LearnUiState> = combine(
        container.preferences.prefs.map { it.learningLang }.distinctUntilChanged(),
        learning.progress,
        learning.savedWords
    ) { lang, progress, saved ->
        LearnUiState(
            loading = false,
            language = lang,
            lessons = container.lessonRepository.lessons(lang),
            completedIds = progress.map { it.lessonId }.toSet(),
            savedKeys = saved.map { it.key }.toSet()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LearnUiState())

    fun setLanguage(code: String) {
        viewModelScope.launch { container.preferences.setLearningLanguage(code) }
    }

    fun toggleSaved(item: VocabItem) {
        val saved = item.key in state.value.savedKeys
        viewModelScope.launch { learning.toggleSavedWord(item, saved) }
    }
}

// ======================================================================= Lesson detail

data class LessonDetailUiState(
    val loading: Boolean = true,
    val lesson: Lesson? = null,
    val completed: Boolean = false,
    val savedKeys: Set<String> = emptySet(),
    val explanationLang: String = "en",
    /** word -> meaning in the explanation language (only when it is not English). */
    val translatedMeanings: Map<String, String> = emptyMap(),
    val translatedExamples: Map<String, String> = emptyMap(),
    val translating: Boolean = false,
    val translateError: String? = null
)

class LessonDetailViewModel(private val container: AppContainer) : ViewModel() {
    private val learning = container.learningRepository
    private val _state = MutableStateFlow(LessonDetailUiState())
    val state: StateFlow<LessonDetailUiState> = _state.asStateFlow()

    private var loadedId: String? = null
    private var translateJob: Job? = null
    private var translatedFor: String? = null

    fun load(lessonId: String) {
        if (loadedId == lessonId) return
        loadedId = lessonId
        viewModelScope.launch {
            val lang = lessonId.substringBefore('-')
            val lesson = container.lessonRepository.lesson(lang, lessonId)
            _state.update { it.copy(lesson = lesson, loading = false) }
            combine(
                learning.progress,
                learning.savedWords,
                container.preferences.prefs.map { it.explanationLang }.distinctUntilChanged()
            ) { progress, saved, explanation ->
                Triple(progress.any { it.lessonId == lessonId }, saved.map { it.key }.toSet(), explanation)
            }.collect { (completed, savedKeys, explanation) ->
                _state.update {
                    it.copy(completed = completed, savedKeys = savedKeys, explanationLang = explanation)
                }
                if (lesson != null && translatedFor != explanation) {
                    translatedFor = explanation
                    startTranslating(lesson, explanation)
                }
            }
        }
    }

    private fun startTranslating(lesson: Lesson, target: String) {
        translateJob?.cancel()
        if (target == "en") {
            _state.update {
                it.copy(
                    translatedMeanings = emptyMap(), translatedExamples = emptyMap(),
                    translating = false, translateError = null
                )
            }
            return
        }
        translateJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    translatedMeanings = emptyMap(), translatedExamples = emptyMap(),
                    translating = true, translateError = null
                )
            }
            for (word in lesson.words) {
                val meaning = container.translationEngine.translate(word.meaning, "en", target)
                if (meaning is TranslationOutcome.Failure) {
                    _state.update { it.copy(translating = false, translateError = meaning.message) }
                    return@launch
                }
                val example = container.translationEngine.translate(word.exampleMeaning, "en", target)
                if (example is TranslationOutcome.Failure) {
                    _state.update { it.copy(translating = false, translateError = example.message) }
                    return@launch
                }
                _state.update {
                    it.copy(
                        translatedMeanings = it.translatedMeanings + (word.word to (meaning as TranslationOutcome.Success).text),
                        translatedExamples = it.translatedExamples + (word.word to (example as TranslationOutcome.Success).text)
                    )
                }
            }
            _state.update { it.copy(translating = false) }
        }
    }

    fun setCompleted(completed: Boolean) {
        val id = _state.value.lesson?.id ?: return
        viewModelScope.launch { learning.setLessonCompleted(id, completed) }
    }

    fun toggleSaved(item: VocabItem) {
        val saved = item.key in _state.value.savedKeys
        viewModelScope.launch { learning.toggleSavedWord(item, saved) }
    }
}

// ======================================================================= Quiz

enum class QuizPhase { SETUP, RUNNING, FINISHED }

data class QuizUiState(
    val phase: QuizPhase = QuizPhase.SETUP,
    val language: String = "es",
    val difficulty: Level = Level.BEGINNER,
    val completedWordCount: Int = 0,
    val levelWordCount: Int = 0,
    val usedFallbackPool: Boolean = false,
    val questions: List<QuizQuestion> = emptyList(),
    val index: Int = 0,
    val selectedOption: Int? = null,
    val typedAnswer: String = "",
    /** null = not answered yet, true/false = answered correctly/incorrectly. */
    val answeredCorrectly: Boolean? = null,
    val score: Int = 0,
    val error: String? = null
)

class QuizViewModel(private val container: AppContainer) : ViewModel() {
    private val learning = container.learningRepository
    private val _state = MutableStateFlow(QuizUiState())
    val state: StateFlow<QuizUiState> = _state.asStateFlow()

    private val difficulty = MutableStateFlow(Level.BEGINNER)

    val history: StateFlow<List<QuizResultEntity>> =
        learning.quizResults.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            combine(
                container.preferences.prefs.map { it.learningLang }.distinctUntilChanged(),
                learning.progress,
                difficulty
            ) { lang, progress, level -> Triple(lang, progress.map { it.lessonId }.toSet(), level) }
                .collect { (lang, done, level) ->
                    val levelLessons = container.lessonRepository.lessons(lang).filter { it.level == level }
                    _state.update {
                        it.copy(
                            language = lang,
                            difficulty = level,
                            completedWordCount = levelLessons.filter { l -> l.id in done }.sumOf { l -> l.words.size },
                            levelWordCount = levelLessons.sumOf { l -> l.words.size }
                        )
                    }
                }
        }
    }

    fun setDifficulty(level: Level) {
        difficulty.value = level
    }

    fun start() {
        viewModelScope.launch {
            val s = _state.value
            val lessons = container.lessonRepository.lessons(s.language)
            val done = learning.progress.first().map { it.lessonId }.toSet()
            val levelLessons = lessons.filter { it.level == s.difficulty }
            var pool = levelLessons.filter { it.id in done }.flatMap { it.words }
            var fallback = false
            if (pool.size < 4) {
                pool = levelLessons.flatMap { it.words }
                fallback = true
            }
            val questions = QuizGenerator.generate(pool, lessons.flatMap { it.words })
            if (questions.isEmpty()) {
                _state.update { it.copy(error = "No vocabulary is available for this level yet.") }
            } else {
                _state.update {
                    it.copy(
                        phase = QuizPhase.RUNNING, questions = questions, index = 0, score = 0,
                        selectedOption = null, typedAnswer = "", answeredCorrectly = null,
                        usedFallbackPool = fallback, error = null
                    )
                }
            }
        }
    }

    fun selectOption(index: Int) {
        val s = _state.value
        val q = s.questions.getOrNull(s.index) as? QuizQuestion.Choice ?: return
        if (s.answeredCorrectly != null) return
        val ok = index == q.correctIndex
        _state.update {
            it.copy(selectedOption = index, answeredCorrectly = ok, score = it.score + if (ok) 1 else 0)
        }
    }

    fun onTypedChange(text: String) {
        if (_state.value.answeredCorrectly == null) _state.update { it.copy(typedAnswer = text) }
    }

    fun checkTyped() {
        val s = _state.value
        val q = s.questions.getOrNull(s.index) as? QuizQuestion.Typed ?: return
        if (s.answeredCorrectly != null || s.typedAnswer.isBlank()) return
        val ok = QuizGenerator.isTypedAnswerCorrect(s.typedAnswer, q.answer)
        _state.update { it.copy(answeredCorrectly = ok, score = it.score + if (ok) 1 else 0) }
    }

    /** Called by the match UI when every pair has been matched. [perfect] = no wrong taps. */
    fun submitMatch(perfect: Boolean) {
        val s = _state.value
        if (s.questions.getOrNull(s.index) !is QuizQuestion.Match || s.answeredCorrectly != null) return
        _state.update { it.copy(answeredCorrectly = perfect, score = it.score + if (perfect) 1 else 0) }
    }

    fun next() {
        val s = _state.value
        if (s.answeredCorrectly == null) return
        if (s.index + 1 >= s.questions.size) {
            viewModelScope.launch {
                learning.saveQuizResult(s.language, s.difficulty.label, s.score, s.questions.size)
            }
            _state.update { it.copy(phase = QuizPhase.FINISHED) }
        } else {
            _state.update {
                it.copy(index = it.index + 1, selectedOption = null, typedAnswer = "", answeredCorrectly = null)
            }
        }
    }

    fun backToSetup() {
        _state.update { it.copy(phase = QuizPhase.SETUP, questions = emptyList(), error = null) }
    }
}

// ======================================================================= Profile

data class ProfileUiState(
    val prefs: UserPrefs = UserPrefs(),
    val completedLessons: Int = 0,
    val totalLessons: Int = 0,
    val quizResults: List<QuizResultEntity> = emptyList(),
    val savedWords: List<SavedWordEntity> = emptyList(),
    val favoriteTranslations: Int = 0,
    val recentHistory: List<TranslationEntity> = emptyList(),
    val historyCount: Int = 0
)

class ProfileViewModel(private val container: AppContainer) : ViewModel() {
    val state: StateFlow<ProfileUiState> = combine(
        container.preferences.prefs,
        container.learningRepository.progress,
        container.learningRepository.savedWords,
        container.learningRepository.quizResults,
        container.translationRepository.history
    ) { prefs, progress, saved, quizzes, history ->
        val lessons = container.lessonRepository.lessons(prefs.learningLang)
        val ids = lessons.map { it.id }.toSet()
        ProfileUiState(
            prefs = prefs,
            completedLessons = progress.count { it.lessonId in ids },
            totalLessons = lessons.size,
            quizResults = quizzes,
            savedWords = saved,
            favoriteTranslations = history.count { it.isFavorite },
            recentHistory = history.take(5),
            historyCount = history.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProfileUiState())

    fun setLearningLanguage(code: String) {
        viewModelScope.launch { container.preferences.setLearningLanguage(code) }
    }

    fun setExplanationLanguage(code: String) {
        viewModelScope.launch { container.preferences.setExplanationLanguage(code) }
    }

    fun setDailyGoal(goal: Int) {
        viewModelScope.launch { container.preferences.setDailyGoal(goal) }
    }

    fun removeSavedWord(key: String) {
        viewModelScope.launch { container.learningRepository.removeSavedWord(key) }
    }

    fun clearHistory() {
        viewModelScope.launch { container.translationRepository.clearHistoryKeepFavorites() }
    }
}
