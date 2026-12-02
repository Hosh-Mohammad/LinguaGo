package com.example.linguago.ui.learn

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.linguago.data.local.QuizResultEntity
import com.example.linguago.model.Languages
import com.example.linguago.model.Level
import com.example.linguago.model.QuizQuestion
import com.example.linguago.ui.components.findActivity
import com.example.linguago.ui.components.rememberContainer
import com.example.linguago.viewmodel.AppViewModelProvider
import com.example.linguago.viewmodel.QuizPhase
import com.example.linguago.viewmodel.QuizUiState
import com.example.linguago.viewmodel.QuizViewModel
import java.text.DateFormat
import java.util.Date

@Composable
fun QuizTab(viewModel: QuizViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()

    when (state.phase) {
        QuizPhase.SETUP -> QuizSetup(
            state = state,
            history = history,
            onDifficulty = viewModel::setDifficulty,
            onStart = viewModel::start
        )
        QuizPhase.RUNNING -> QuizRunning(state, viewModel)
        QuizPhase.FINISHED -> QuizFinished(state, onRetry = viewModel::start, onSetup = viewModel::backToSetup)
    }
}

// ============================================================================ Setup

@Composable
private fun QuizSetup(
    state: QuizUiState,
    history: List<QuizResultEntity>,
    onDifficulty: (Level) -> Unit,
    onStart: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Practice quiz", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Language: ${Languages.nameOf(state.language)}",
            style = MaterialTheme.typography.bodyLarge
        )
        Text("Difficulty", style = MaterialTheme.typography.labelLarge)
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Level.entries.forEach { level ->
                FilterChip(
                    selected = state.difficulty == level,
                    onClick = { onDifficulty(level) },
                    label = { Text(level.label) }
                )
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (state.completedWordCount >= 4) {
                    Text(
                        "Questions come from the ${state.completedWordCount} words in your completed " +
                            "${state.difficulty.label.lowercase()} lessons.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Text(
                        "Complete more ${state.difficulty.label.lowercase()} lessons to be quizzed only on " +
                            "what you've learned. Until then, questions use all " +
                            "${state.levelWordCount} ${state.difficulty.label.lowercase()} words.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Text(
                    "Mix of multiple choice, fill-in-the-blank, sentence completion and matching.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
            Text("Start quiz")
        }

        if (history.isNotEmpty()) {
            Text("Quiz history", style = MaterialTheme.typography.titleMedium)
            history.take(10).forEach { r ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            "${Languages.nameOf(r.language)} · ${r.difficulty}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                .format(Date(r.createdAt)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "${r.score} / ${r.total}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// ============================================================================ Running

@Composable
private fun QuizRunning(state: QuizUiState, viewModel: QuizViewModel) {
    val q = state.questions.getOrNull(state.index) ?: return
    val answered = state.answeredCorrectly != null
    val isLast = state.index + 1 >= state.questions.size

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "Question ${state.index + 1} of ${state.questions.size}",
                style = MaterialTheme.typography.labelLarge
            )
            Text("Score: ${state.score}", style = MaterialTheme.typography.labelLarge)
        }
        LinearProgressIndicator(
            progress = { (state.index + if (answered) 1 else 0).toFloat() / state.questions.size },
            modifier = Modifier.fillMaxWidth()
        )

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(q.prompt, style = MaterialTheme.typography.titleMedium)
                when (q) {
                    is QuizQuestion.Choice -> {
                        q.sentence?.let { Text(it, style = MaterialTheme.typography.titleLarge) }
                        q.options.forEachIndexed { i, option ->
                            val isCorrect = i == q.correctIndex
                            val isSelected = state.selectedOption == i
                            val background = when {
                                answered && isCorrect -> MaterialTheme.colorScheme.primaryContainer
                                answered && isSelected -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surface
                            }
                            OutlinedButton(
                                onClick = { viewModel.selectOption(i) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = background)
                            ) {
                                Text(option, textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                    is QuizQuestion.Typed -> {
                        Text(q.sentence, style = MaterialTheme.typography.titleLarge)
                        Text(q.hint, style = MaterialTheme.typography.bodyMedium)
                        OutlinedTextField(
                            value = state.typedAnswer,
                            onValueChange = viewModel::onTypedChange,
                            enabled = !answered,
                            singleLine = true,
                            label = { Text("Your answer") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { viewModel.checkTyped() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (!answered) {
                            Button(
                                onClick = viewModel::checkTyped,
                                enabled = state.typedAnswer.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Check answer") }
                        }
                    }
                    is QuizQuestion.Match -> {
                        key(state.index) {
                            MatchQuestion(q, onFinished = viewModel::submitMatch)
                        }
                    }
                }
            }
        }

        // Feedback + explanation
        state.answeredCorrectly?.let { correct ->
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (correct) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (correct) Icons.Filled.CheckCircle else Icons.Filled.Error,
                            contentDescription = null
                        )
                        Text(
                            when {
                                q is QuizQuestion.Match && correct -> "  Perfect match!"
                                q is QuizQuestion.Match -> "  Matched, but with some mistakes."
                                correct -> "  Correct!"
                                else -> "  Not quite."
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    if (!correct && q is QuizQuestion.Choice) {
                        Text("Correct answer: ${q.options[q.correctIndex]}", fontWeight = FontWeight.SemiBold)
                    }
                    if (!correct && q is QuizQuestion.Typed) {
                        Text("Correct answer: ${q.answer}", fontWeight = FontWeight.SemiBold)
                    }
                    Text(q.explanation, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Button(onClick = viewModel::next, modifier = Modifier.fillMaxWidth()) {
                Text(if (isLast) "See results" else "Next question")
            }
        }
    }
}

@Composable
private fun MatchQuestion(q: QuizQuestion.Match, onFinished: (Boolean) -> Unit) {
    val meanings = remember(q) { q.pairs.map { it.second }.shuffled() }
    var matched by remember(q) { mutableStateOf(setOf<String>()) }
    var selectedWord by remember(q) { mutableStateOf<String?>(null) }
    var mistakes by remember(q) { mutableStateOf(0) }
    var message by remember(q) { mutableStateOf<String?>(null) }
    val done = matched.size == q.pairs.size

    LaunchedEffect(done) {
        if (done) onFinished(mistakes == 0)
    }

    Text("Tap a word, then tap its meaning.", style = MaterialTheme.typography.bodySmall)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            q.pairs.forEach { (word, _) ->
                val isMatched = word in matched
                FilterChip(
                    selected = isMatched || selectedWord == word,
                    enabled = !isMatched && !done,
                    onClick = {
                        selectedWord = word
                        message = null
                    },
                    label = { Text(word) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            meanings.forEach { meaning ->
                val isMatched = q.pairs.any { it.second == meaning && it.first in matched }
                FilterChip(
                    selected = isMatched,
                    enabled = !isMatched && !done,
                    onClick = {
                        val word = selectedWord
                        if (word == null) {
                            message = "Tap a word on the left first."
                        } else if (q.pairs.first { it.first == word }.second == meaning) {
                            matched = matched + word
                            selectedWord = null
                            message = null
                        } else {
                            mistakes += 1
                            selectedWord = null
                            message = "That's not a match. Try again."
                        }
                    },
                    label = { Text(meaning) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
    message?.let {
        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}

// ============================================================================ Finished

@Composable
private fun QuizFinished(state: QuizUiState, onRetry: () -> Unit, onSetup: () -> Unit) {
    val container = rememberContainer()
    val context = LocalContext.current
    val total = state.questions.size.coerceAtLeast(1)
    val percent = state.score * 100 / total

    // The session is complete, so this is a good moment for a (frequency-capped) interstitial.
    LaunchedEffect(Unit) {
        context.findActivity()?.let { container.ads.maybeShowInterstitialAfterSession(it) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
    ) {
        Text("Quiz complete!", style = MaterialTheme.typography.headlineMedium)
        Text(
            "${state.score} / ${state.questions.size}",
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            when {
                percent >= 90 -> "Excellent work!"
                percent >= 70 -> "Great job, keep practicing!"
                percent >= 50 -> "Good effort. Review the lessons and try again."
                else -> "Keep going. Review the flashcards and try again."
            },
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
        OutlinedButton(onClick = onSetup, modifier = Modifier.fillMaxWidth()) { Text("Change level") }
    }
}
