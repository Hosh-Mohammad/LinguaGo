package com.example.linguago.ui.profile

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.linguago.model.Languages
import com.example.linguago.ui.components.LanguagePickerDialog
import com.example.linguago.ui.components.findActivity
import com.example.linguago.ui.components.rememberContainer
import com.example.linguago.viewmodel.AppViewModelProvider
import com.example.linguago.viewmodel.ProfileViewModel

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val container = rememberContainer()
    val context = LocalContext.current
    var showExplanationPicker by remember { mutableStateOf(false) }
    val prefs = state.prefs

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Profile", style = MaterialTheme.typography.headlineMedium)

        SectionCard("Languages") {
            Text("I'm learning", style = MaterialTheme.typography.labelLarge)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Languages.learnable.forEach { lang ->
                    FilterChip(
                        selected = prefs.learningLang == lang.code,
                        onClick = { viewModel.setLearningLanguage(lang.code) },
                        label = { Text(lang.name) }
                    )
                }
            }
            Text("Explain meanings in", style = MaterialTheme.typography.labelLarge)
            OutlinedButton(onClick = { showExplanationPicker = true }) {
                Text(Languages.nameOf(prefs.explanationLang))
            }
            Text(
                "Lessons show English meanings. For other languages the meanings are also translated " +
                    "on your device (the language model is downloaded once).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard("Daily goal") {
            Text(
                "Today: ${prefs.todayCount.coerceAtMost(prefs.dailyGoal)} / ${prefs.dailyGoal} lessons",
                style = MaterialTheme.typography.bodyLarge
            )
            LinearProgressIndicator(
                progress = { (prefs.todayCount.toFloat() / prefs.dailyGoal.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.setDailyGoal(prefs.dailyGoal - 1) }, enabled = prefs.dailyGoal > 1) {
                    Icon(Icons.Filled.Remove, contentDescription = "Decrease daily goal")
                }
                Text(
                    "${prefs.dailyGoal} per day",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                IconButton(onClick = { viewModel.setDailyGoal(prefs.dailyGoal + 1) }, enabled = prefs.dailyGoal < 20) {
                    Icon(Icons.Filled.Add, contentDescription = "Increase daily goal")
                }
            }
            Text(
                "Current streak: ${prefs.streak} ${if (prefs.streak == 1) "day" else "days"}",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        SectionCard("Learning progress") {
            Text(
                "${state.completedLessons} of ${state.totalLessons} ${Languages.nameOf(prefs.learningLang)} lessons completed",
                style = MaterialTheme.typography.bodyLarge
            )
            LinearProgressIndicator(
                progress = {
                    if (state.totalLessons == 0) 0f else state.completedLessons.toFloat() / state.totalLessons
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        SectionCard("Quiz scores") {
            val results = state.quizResults
            if (results.isEmpty()) {
                Text("No quizzes taken yet.", style = MaterialTheme.typography.bodyMedium)
            } else {
                val percents = results.map { it.score * 100 / it.total.coerceAtLeast(1) }
                Text(
                    "Quizzes taken: ${results.size} · Best: ${percents.max()}% · Average: ${percents.average().toInt()}%",
                    style = MaterialTheme.typography.bodyMedium
                )
                results.take(5).forEach { r ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${Languages.nameOf(r.language)} · ${r.difficulty}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text("${r.score} / ${r.total}", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        SectionCard("Saved vocabulary (${state.savedWords.size})") {
            if (state.savedWords.isEmpty()) {
                Text(
                    "Tap the star on a word in Learn to save it here.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                state.savedWords.take(10).forEach { w ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(w.word, style = MaterialTheme.typography.titleSmall)
                            Text(
                                w.meaning,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { viewModel.removeSavedWord(w.key) }) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove ${w.word}")
                        }
                    }
                }
                if (state.savedWords.size > 10) {
                    Text(
                        "…and ${state.savedWords.size - 10} more (see Learn → Words → Favorites only).",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        SectionCard("Translations") {
            Text(
                "History: ${state.historyCount} · Favorites: ${state.favoriteTranslations}",
                style = MaterialTheme.typography.bodyMedium
            )
            state.recentHistory.forEach { item ->
                Column {
                    Text(
                        "${Languages.nameOf(item.sourceLang)} → ${Languages.nameOf(item.targetLang)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(item.sourceText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        item.translatedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (state.historyCount > 0) {
                TextButton(onClick = viewModel::clearHistory) { Text("Clear history (keeps favorites)") }
            }
        }

        SectionCard("Privacy & ads") {
            Text(
                "LinguaGo shows ads through Google AdMob. Translations happen on your device with Google ML Kit, " +
                    "so the text you translate is not sent to a translation server.",
                style = MaterialTheme.typography.bodySmall
            )
            if (container.ads.privacyOptionsRequired()) {
                Button(onClick = { context.findActivity()?.let { container.ads.showPrivacyOptions(it) } }) {
                    Text("Ad privacy settings")
                }
            }
        }
    }

    if (showExplanationPicker) {
        LanguagePickerDialog(
            title = "Explain meanings in",
            languages = Languages.all,
            selected = prefs.explanationLang,
            onSelect = {
                viewModel.setExplanationLanguage(it)
                showExplanationPicker = false
            },
            onDismiss = { showExplanationPicker = false }
        )
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
