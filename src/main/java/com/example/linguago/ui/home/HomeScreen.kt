package com.example.linguago.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.linguago.model.Languages
import com.example.linguago.ui.components.BannerAd
import com.example.linguago.ui.components.rememberContainer
import com.example.linguago.viewmodel.AppViewModelProvider
import com.example.linguago.viewmodel.HomeViewModel

@Composable
fun HomeScreen(
    onOpenTranslator: () -> Unit,
    onOpenQuiz: () -> Unit,
    onOpenLesson: (String) -> Unit,
    viewModel: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val container = rememberContainer()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text("Welcome back!", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Learning ${Languages.nameOf(state.learningLang)}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Daily goal + streak
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.weight(1f)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Daily goal", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "${state.todayCount.coerceAtMost(state.dailyGoal)} / ${state.dailyGoal} lessons",
                        style = MaterialTheme.typography.titleMedium
                    )
                    LinearProgressIndicator(
                        progress = {
                            (state.todayCount.toFloat() / state.dailyGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (state.todayCount >= state.dailyGoal) {
                        Text("Goal reached!", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Card(Modifier.weight(1f)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Streak", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.LocalFireDepartment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            "  ${state.streak} ${if (state.streak == 1) "day" else "days"}",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        if (state.streak == 0) "Finish a lesson or quiz to start" else "Keep it going!",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // Word of the day
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Word of the day", style = MaterialTheme.typography.labelLarge)
                val word = state.wordOfTheDay
                if (word == null) {
                    Text("No vocabulary available yet.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(word.word, style = MaterialTheme.typography.headlineSmall)
                            Text(word.meaning, style = MaterialTheme.typography.titleMedium)
                        }
                        IconButton(onClick = { container.tts.speak(word.word, word.language) }) {
                            Icon(Icons.Filled.VolumeUp, contentDescription = "Listen to ${word.word}")
                        }
                    }
                    Text(word.example, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        word.exampleMeaning,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Recent lessons
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Recent lessons", style = MaterialTheme.typography.labelLarge)
                if (state.recentLessons.isEmpty()) {
                    Text("You haven't completed any lessons yet.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    state.recentLessons.forEach { lesson ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onOpenLesson(lesson.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = "Completed",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(lesson.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${lesson.level.label} · ${lesson.category.title}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
                state.nextLesson?.let { next ->
                    Button(
                        onClick = { onOpenLesson(next.id) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Text(
                            if (state.recentLessons.isEmpty()) "  Start: ${next.title}" else "  Next: ${next.title}"
                        )
                    }
                }
            }
        }

        // Shortcuts
        Button(onClick = onOpenTranslator, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Translate, contentDescription = null)
            Text("  Open Translator")
        }
        OutlinedButton(onClick = onOpenQuiz, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Quiz, contentDescription = null)
            Text("  Practice Quiz")
        }

        // Banner sits at the very bottom, well away from the buttons above.
        Column(Modifier.padding(top = 24.dp)) {
            BannerAd()
        }
    }
}
