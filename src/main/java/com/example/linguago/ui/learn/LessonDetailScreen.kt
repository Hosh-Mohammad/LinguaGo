package com.example.linguago.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.linguago.model.Languages
import com.example.linguago.ui.components.findActivity
import com.example.linguago.ui.components.rememberContainer
import com.example.linguago.viewmodel.AppViewModelProvider
import com.example.linguago.viewmodel.LessonDetailViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonDetailScreen(
    lessonId: String,
    onBack: () -> Unit,
    viewModel: LessonDetailViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val container = rememberContainer()
    val context = LocalContext.current

    LaunchedEffect(lessonId) { viewModel.load(lessonId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(state.lesson?.title ?: "Lesson", maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        val lesson = state.lesson
        when {
            state.loading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            lesson == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("This lesson could not be found.")
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        "${lesson.level.label} · ${lesson.category.title}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (lesson.note.isNotBlank()) {
                    item {
                        Card(
                            Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            )
                        ) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Filled.Info, contentDescription = null)
                                Text(
                                    lesson.note,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(start = 12.dp)
                                )
                            }
                        }
                    }
                }
                if (state.explanationLang != "en") {
                    item {
                        when {
                            state.translateError != null -> Text(
                                "Showing English meanings only. ${state.translateError}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            state.translating -> Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(
                                    "  Translating meanings into ${Languages.nameOf(state.explanationLang)}…",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            else -> Text(
                                "Meanings also shown in ${Languages.nameOf(state.explanationLang)} (machine translated).",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                items(lesson.words, key = { it.word }) { word ->
                    WordCard(
                        word = word,
                        saved = word.key in state.savedKeys,
                        onSpeakWord = { container.tts.speak(word.word, word.language) },
                        onSpeakExample = { container.tts.speak(word.example, word.language) },
                        onToggleSaved = { viewModel.toggleSaved(word) },
                        extraMeaning = state.translatedMeanings[word.word],
                        extraExample = state.translatedExamples[word.word]
                    )
                }
                item {
                    if (state.completed) {
                        OutlinedButton(
                            onClick = { viewModel.setCompleted(false) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null)
                            Text("  Completed — tap to undo")
                        }
                    } else {
                        Button(
                            onClick = {
                                viewModel.setCompleted(true)
                                // Lesson finished: an interstitial may show (frequency capped).
                                context.findActivity()?.let { container.ads.maybeShowInterstitialAfterSession(it) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors()
                        ) {
                            Text("Mark lesson as completed")
                        }
                    }
                }
            }
        }
    }
}
