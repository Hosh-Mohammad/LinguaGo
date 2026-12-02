package com.example.linguago.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.linguago.AppContainer
import com.example.linguago.data.local.TranslationEntity
import com.example.linguago.model.Languages
import com.example.linguago.repository.DetectOutcome
import com.example.linguago.repository.TranslationOutcome
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val AUTO_LANGUAGE = "auto"
const val MAX_INPUT_CHARS = 5000

data class TranslateUiState(
    val sourceLang: String = AUTO_LANGUAGE,
    val targetLang: String = "es",
    val sourceText: String = "",
    val translatedText: String = "",
    /** Languages actually used for the shown result (needed for text-to-speech). */
    val resultSource: String? = null,
    val resultTarget: String? = null,
    val detectedLang: String? = null,
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val error: String? = null,
    val currentId: Long? = null,
    val isFavorite: Boolean = false,
    val downloadedModels: Set<String> = emptySet(),
    val busyModels: Set<String> = emptySet()
)

class TranslateViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.translationRepository
    private val engine = container.translationEngine

    private val _state = MutableStateFlow(TranslateUiState())
    val state: StateFlow<TranslateUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val history: StateFlow<List<TranslationEntity>> =
        repo.history.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val favorites: StateFlow<List<TranslationEntity>> =
        repo.favorites.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var translateJob: Job? = null

    init {
        refreshModels()
    }

    // ------------------------------------------------------------ input

    fun onSourceTextChange(text: String) {
        _state.update { it.copy(sourceText = text.take(MAX_INPUT_CHARS), error = null) }
    }

    fun setSourceLang(code: String) {
        _state.update { it.copy(sourceLang = code, detectedLang = null, error = null) }
    }

    fun setTargetLang(code: String) {
        _state.update { it.copy(targetLang = code, error = null) }
    }

    fun swapLanguages() {
        val s = _state.value
        val newTarget = if (s.sourceLang == AUTO_LANGUAGE) s.detectedLang else s.sourceLang
        if (newTarget == null) {
            _events.tryEmit("Translate something first so the language can be detected, or choose the source language.")
            return
        }
        translateJob?.cancel()
        _state.update {
            it.copy(
                sourceLang = it.targetLang,
                targetLang = newTarget,
                sourceText = if (it.translatedText.isNotEmpty()) it.translatedText else it.sourceText,
                translatedText = "",
                detectedLang = null,
                currentId = null,
                isFavorite = false,
                isLoading = false,
                statusMessage = null,
                error = null
            )
        }
    }

    fun clearAll() {
        translateJob?.cancel()
        _state.update {
            it.copy(
                sourceText = "",
                translatedText = "",
                detectedLang = null,
                currentId = null,
                isFavorite = false,
                isLoading = false,
                statusMessage = null,
                error = null
            )
        }
    }

    // ------------------------------------------------------------ translate

    fun translate() {
        val s = _state.value
        val text = s.sourceText.trim()
        if (s.isLoading) return
        if (text.isEmpty()) {
            _state.update { it.copy(error = "Please enter some text to translate.") }
            return
        }
        translateJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoading = true, error = null, statusMessage = null, translatedText = "",
                    currentId = null, isFavorite = false
                )
            }
            var source = s.sourceLang
            var detected: String? = null
            if (source == AUTO_LANGUAGE) {
                when (val d = engine.detectLanguage(text)) {
                    is DetectOutcome.Detected -> {
                        source = d.code
                        detected = d.code
                    }
                    is DetectOutcome.Failure -> {
                        fail(d.message)
                        return@launch
                    }
                }
            }
            val target = s.targetLang
            if (detected != null && detected == target) {
                fail("The text looks like ${Languages.nameOf(detected)}, which is already the target language. Choose a different target language.")
                return@launch
            }
            val outcome = engine.translate(text, source, target) {
                _state.update { it.copy(statusMessage = "Downloading language model (one time, about 30 MB)…") }
            }
            when (outcome) {
                is TranslationOutcome.Success -> {
                    val saved = repo.saveToHistory(source, target, text, outcome.text)
                    _state.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = null,
                            translatedText = outcome.text,
                            detectedLang = detected,
                            currentId = saved.id,
                            isFavorite = saved.isFavorite,
                            resultSource = source,
                            resultTarget = target
                        )
                    }
                    refreshModels()
                }
                is TranslationOutcome.Failure -> fail(outcome.message)
            }
        }
    }

    private fun fail(message: String) {
        _state.update { it.copy(isLoading = false, statusMessage = null, error = message) }
    }

    // ------------------------------------------------------------ favorites / history

    fun toggleCurrentFavorite() {
        val s = _state.value
        val id = s.currentId
        if (id == null) {
            _events.tryEmit("Translate something first.")
            return
        }
        viewModelScope.launch {
            val newValue = !s.isFavorite
            repo.setFavorite(id, newValue)
            _state.update { it.copy(isFavorite = newValue) }
        }
    }

    fun toggleFavorite(item: TranslationEntity) {
        viewModelScope.launch {
            repo.setFavorite(item.id, !item.isFavorite)
            if (_state.value.currentId == item.id) {
                _state.update { it.copy(isFavorite = !item.isFavorite) }
            }
        }
    }

    fun deleteItem(item: TranslationEntity) {
        viewModelScope.launch {
            repo.delete(item.id)
            if (_state.value.currentId == item.id) {
                _state.update { it.copy(currentId = null, isFavorite = false) }
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repo.clearHistoryKeepFavorites()
            _events.tryEmit("History cleared. Favorites were kept.")
        }
    }

    /** Loads a saved translation back into the editor. */
    fun reuse(item: TranslationEntity) {
        translateJob?.cancel()
        _state.update {
            it.copy(
                sourceLang = item.sourceLang,
                targetLang = item.targetLang,
                sourceText = item.sourceText,
                translatedText = item.translatedText,
                resultSource = item.sourceLang,
                resultTarget = item.targetLang,
                detectedLang = null,
                currentId = item.id,
                isFavorite = item.isFavorite,
                isLoading = false,
                statusMessage = null,
                error = null
            )
        }
    }

    // ------------------------------------------------------------ offline models

    fun refreshModels() {
        viewModelScope.launch {
            val downloaded = engine.downloadedLanguages()
            _state.update { it.copy(downloadedModels = downloaded) }
        }
    }

    fun downloadModel(code: String) {
        if (!engine.isOnline()) {
            _events.tryEmit("You're offline. Connect to the internet to download a language model.")
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(busyModels = it.busyModels + code) }
            val result = engine.downloadModel(code)
            _state.update { it.copy(busyModels = it.busyModels - code) }
            result.onFailure {
                _events.tryEmit("Couldn't download ${Languages.nameOf(code)}: ${it.message ?: "unknown error"}")
            }
            refreshModels()
        }
    }

    fun deleteModel(code: String) {
        viewModelScope.launch {
            _state.update { it.copy(busyModels = it.busyModels + code) }
            val result = engine.deleteModel(code)
            _state.update { it.copy(busyModels = it.busyModels - code) }
            result.onFailure {
                _events.tryEmit("Couldn't delete ${Languages.nameOf(code)}: ${it.message ?: "unknown error"}")
            }
            refreshModels()
        }
    }
}
