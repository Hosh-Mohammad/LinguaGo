package com.example.linguago.ui.learn

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.linguago.model.Languages
import com.example.linguago.model.Lesson
import com.example.linguago.model.Level
import com.example.linguago.model.VocabItem
import com.example.linguago.ui.components.BannerAd
import com.example.linguago.ui.components.rememberContainer
import com.example.linguago.viewmodel.AppViewModelProvider
import com.example.linguago.viewmodel.LearnUiState
import com.example.linguago.viewmodel.LearnViewModel
import kotlin.random.Random

private val tabTitles = listOf("Lessons", "Words", "Cards", "Quiz")

@Composable
fun LearnScreen(
    selectedTab: Int,
    onTabChange: (Int) -> Unit,
    onOpenLesson: (String) -> Unit,
    viewModel: LearnViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("I'm learning", style = MaterialTheme.typography.labelLarge)
            Languages.learnable.forEach { lang ->
                FilterChip(
                    selected = state.language == lang.code,
                    onClick = { viewModel.setLanguage(lang.code) },
                    label = { Text(lang.name) }
                )
            }
        }
        TabRow(selectedTabIndex = selectedTab) {
            tabTitles.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { onTabChange(index) },
                    text = { Text(title) }
                )
            }
        }
        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            when (selectedTab) {
                0 -> LessonsTab(state, onOpenLesson)
                1 -> VocabTab(state, viewModel::toggleSaved)
                2 -> FlashcardsTab(state, viewModel::toggleSaved)
                else -> QuizTab()
            }
        }
    }
}

// ============================================================================ Lessons

@Composable
private fun LessonsTab(state: LearnUiState, onOpenLesson: (String) -> Unit) {
    var levelKey by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = state.lessons.filter { levelKey == null || it.level.key == levelKey }
    val completed = state.lessons.count { it.id in state.completedIds }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "$completed of ${state.lessons.size} lessons completed",
                    style = MaterialTheme.typography.titleSmall
                )
                LinearProgressIndicator(
                    progress = { if (state.lessons.isEmpty()) 0f else completed.toFloat() / state.lessons.size },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = levelKey == null, onClick = { levelKey = null }, label = { Text("All") })
                Level.entries.forEach { level ->
                    FilterChip(
                        selected = levelKey == level.key,
                        onClick = { levelKey = level.key },
                        label = { Text(level.label) }
                    )
                }
            }
        }
        if (state.lessons.isEmpty()) {
            item { Text("No lessons are available for this language yet.") }
        }
        shown.groupBy { it.level }.forEach { (level, lessons) ->
            item(key = "header-${level.key}") {
                Text(
                    level.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            items(lessons, key = { it.id }) { lesson ->
                LessonCard(lesson, lesson.id in state.completedIds) { onOpenLesson(lesson.id) }
            }
        }
        item(key = "banner") { BannerAd(Modifier.padding(top = 16.dp)) }
    }
}

@Composable
private fun LessonCard(lesson: Lesson, completed: Boolean, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(lesson.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${lesson.category.title} · ${lesson.words.size} words",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (completed) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = "Completed",
                    tint = MaterialTheme.colorScheme.primary
                )
            } else {
                Icon(Icons.Filled.ChevronRight, contentDescription = null)
            }
        }
    }
}

// ============================================================================ Vocabulary

@Composable
private fun VocabTab(state: LearnUiState, onToggleSaved: (VocabItem) -> Unit) {
    val container = rememberContainer()
    var query by rememberSaveable { mutableStateOf("") }
    var onlyFavorites by rememberSaveable { mutableStateOf(false) }
    val allWords = remember(state.lessons) { state.lessons.flatMap { it.words } }
    val filtered = remember(allWords, query, onlyFavorites, state.savedKeys) {
        val q = query.trim()
        allWords.filter { w ->
            (!onlyFavorites || w.key in state.savedKeys) &&
                (q.isEmpty() ||
                    w.word.contains(q, ignoreCase = true) ||
                    w.meaning.contains(q, ignoreCase = true) ||
                    w.example.contains(q, ignoreCase = true))
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search words or meanings") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                Modifier.padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FilterChip(
                    selected = onlyFavorites,
                    onClick = { onlyFavorites = !onlyFavorites },
                    label = { Text("Favorites only") },
                    leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null) }
                )
                Text("${filtered.size} words", style = MaterialTheme.typography.bodySmall)
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { "${it.lessonId}|${it.word}" }) { word ->
                WordCard(
                    word = word,
                    saved = word.key in state.savedKeys,
                    onSpeakWord = { container.tts.speak(word.word, word.language) },
                    onSpeakExample = { container.tts.speak(word.example, word.language) },
                    onToggleSaved = { onToggleSaved(word) }
                )
            }
            if (filtered.isEmpty()) {
                item {
                    Text(
                        if (onlyFavorites && query.isBlank()) "You haven't saved any favorite words yet. Tap the star on a word to save it."
                        else "No words match your search.",
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            }
        }
    }
}

// ============================================================================ Flashcards

private enum class Deck(val label: String) {
    LEARNED("Learned"),
    FAVORITES("Favorites"),
    ALL("All words")
}

@Composable
private fun FlashcardsTab(state: LearnUiState, onToggleSaved: (VocabItem) -> Unit) {
    val container = rememberContainer()
    var deckName by rememberSaveable { mutableStateOf(Deck.LEARNED.name) }
    var seed by rememberSaveable { mutableStateOf(0) }
    var index by rememberSaveable { mutableStateOf(0) }
    var revealed by rememberSaveable { mutableStateOf(false) }
    val deck = Deck.valueOf(deckName)

    val cards = remember(state.lessons, state.completedIds, state.savedKeys, deck, seed) {
        val base = when (deck) {
            Deck.LEARNED -> state.lessons.filter { it.id in state.completedIds }.flatMap { it.words }
            Deck.FAVORITES -> state.lessons.flatMap { it.words }.filter { it.key in state.savedKeys }
            Deck.ALL -> state.lessons.flatMap { it.words }
        }
        if (seed == 0) base else base.shuffled(Random(seed))
    }
    val safeIndex = index.coerceIn(0, (cards.size - 1).coerceAtLeast(0))

    Column(
        Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Deck.entries.forEach { d ->
                FilterChip(
                    selected = d == deck,
                    onClick = {
                        deckName = d.name
                        index = 0
                        revealed = false
                    },
                    label = { Text(d.label) }
                )
            }
            IconButton(onClick = {
                seed = Random.nextInt(1, Int.MAX_VALUE)
                index = 0
                revealed = false
            }) {
                Icon(Icons.Filled.Shuffle, contentDescription = "Shuffle cards")
            }
        }

        if (cards.isEmpty()) {
            Text(
                when (deck) {
                    Deck.LEARNED -> "Complete a lesson and its words will appear here for review."
                    Deck.FAVORITES -> "Tap the star on any word to add it to your favorites deck."
                    Deck.ALL -> "No vocabulary available."
                },
                style = MaterialTheme.typography.bodyLarge
            )
            return@Column
        }

        val card = cards[safeIndex]
        Text(
            "Card ${safeIndex + 1} of ${cards.size}",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Card(Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        card.word,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    IconButton(onClick = { container.tts.speak(card.word, card.language) }) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = "Listen to ${card.word}")
                    }
                    IconButton(onClick = { onToggleSaved(card) }) {
                        val saved = card.key in state.savedKeys
                        Icon(
                            if (saved) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = if (saved) "Remove from favorites" else "Save to favorites"
                        )
                    }
                }
                if (revealed) {
                    Text(
                        card.meaning,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                    Text(card.example, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                    Text(
                        card.exampleMeaning,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        "What does this mean?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Button(onClick = { revealed = !revealed }, modifier = Modifier.fillMaxWidth()) {
            Text(if (revealed) "Hide answer" else "Reveal answer")
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    index = (safeIndex - 1 + cards.size) % cards.size
                    revealed = false
                },
                enabled = cards.size > 1
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Text("  Previous")
            }
            Button(
                onClick = {
                    index = (safeIndex + 1) % cards.size
                    revealed = false
                },
                enabled = cards.size > 1
            ) {
                Text("Next  ")
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
            }
        }
    }
}
