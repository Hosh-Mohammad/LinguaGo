package com.example.linguago

import android.app.Application
import com.example.linguago.data.ads.AdManager
import com.example.linguago.data.local.AppDatabase
import com.example.linguago.data.prefs.UserPreferencesRepository
import com.example.linguago.data.tts.TtsManager
import com.example.linguago.repository.LearningRepository
import com.example.linguago.repository.LessonRepository
import com.example.linguago.repository.TranslationEngine
import com.example.linguago.repository.TranslationRepository

/** Simple manual dependency container (no DI framework needed). */
class AppContainer(app: Application) {
    private val database = AppDatabase.create(app)
    val preferences = UserPreferencesRepository(app)
    val translationEngine = TranslationEngine(app)
    val translationRepository = TranslationRepository(database.translationDao(), translationEngine)
    val learningRepository = LearningRepository(database.learningDao(), preferences)
    val lessonRepository = LessonRepository(app)
    val tts = TtsManager(app)
    val ads = AdManager(app)
}

class LinguaGoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
