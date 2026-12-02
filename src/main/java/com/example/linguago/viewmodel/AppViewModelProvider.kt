package com.example.linguago.viewmodel

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.linguago.LinguaGoApp

/** One factory that knows how to build every ViewModel from the app's [com.example.linguago.AppContainer]. */
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { HomeViewModel(linguaGoApp().container) }
        initializer { LearnViewModel(linguaGoApp().container) }
        initializer { LessonDetailViewModel(linguaGoApp().container) }
        initializer { QuizViewModel(linguaGoApp().container) }
        initializer { TranslateViewModel(linguaGoApp().container) }
        initializer { ProfileViewModel(linguaGoApp().container) }
    }
}

private fun CreationExtras.linguaGoApp(): LinguaGoApp =
    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as LinguaGoApp
