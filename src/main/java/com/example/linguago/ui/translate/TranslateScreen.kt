package com.example.linguago.ui.translate

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.linguago.data.local.TranslationEntity
import com.example.linguago.model.Languages
import com.example.linguago.ui.components.LanguagePickerDialog
import com.example.linguago.ui.components.rememberContainer
import com.example.linguago.viewmodel.AUTO_LANGUAGE
import com.example.linguago.viewmodel.AppViewModelProvider
import com.example.linguago.viewmodel.MAX_INPUT_CHARS
import com.example.linguago.viewmodel.TranslateViewModel
import kotlinx.coroutines.launch

@Composable
fun TranslateScreen(
    viewModel: TranslateViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val container = rememberContainer()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var showSourcePicker by remember { mutableStateOf(false) }
    var showTargetPicker by remember { mutableStateOf(false) }
    var showModels by remember { mutableStateOf(false) }
    var listTab by rememberSaveable { mutableStateOf(0) }

    LaunchedEffect(Unit) { viewModel.events.collect { snackbar.showSnackbar(it) } }

    fun toast(message: String) {
        scope.launch { snackbar.showSnackbar(message) }
    }

    fun copy(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Translation", text))
        toast("Copied to clipboard")
    }

    fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, "Share translation"))
    }

    fun paste() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip
        val text = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(context).toString() else ""
        if (text.isBlank()) toast("The clipboard is empty.") else viewModel.onSourceTextChange(text)
    }

    fun speakOriginal() {
        if (state.sourceText.isBlank()) {
            toast("Enter some text first.")
            return
        }
        val code = (if (state.translatedText.isNotEmpty()) state.resultSource else null)
            ?: if (state.sourceLang != AUTO_LANGUAGE) state.sourceLang else state.detectedLang
        if (code == null) {
            toast("Translate first so the language can be detected, or choose the source language.")
        } else {
            container.tts.speak(state.sourceText, code)
        }
    }

    fun speakTranslation() {
        container.tts.speak(state.translatedText, state.resultTarget ?: state.targetLang)
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ---- language selection
            item {
                val sourceLabel = when {
                    state.sourceLang != AUTO_LANGUAGE -> Languages.nameOf(state.sourceLang)
                    state.detectedLang != null -> "Detected: ${Languages.nameOf(state.detectedLang!!)}"
                    else -> "Detect language"
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { showSourcePicker = true }, modifier = Modifier.weight(1f)) {
                        Text(sourceLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = viewModel::swapLanguages) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = "Swap languages")
                    }
                    OutlinedButton(onClick = { showTargetPicker = true }, modifier = Modifier.weight(1f)) {
                        Text(Languages.nameOf(state.targetLang), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // ---- input
            item {
                Column {
                    OutlinedTextField(
                        value = state.sourceText,
                        onValueChange = viewModel::onSourceTextChange,
                        label = { Text("Enter text") },
                        minLines = 4,
                        maxLines = 10,
                        supportingText = {
                            Text(
                                "${state.sourceText.length} / $MAX_INPUT_CHARS",
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        TextButton(onClick = { paste() }) {
                            Icon(Icons.Filled.ContentPaste, contentDescription = null)
                            Text("  Paste")
                        }
                        TextButton(onClick = { speakOriginal() }) {
                            Icon(Icons.Filled.VolumeUp, contentDescription = null)
                            Text("  Listen")
                        }
                        TextButton(onClick = viewModel::clearAll) {
                            Icon(Icons.Filled.Clear, contentDescription = null)
                            Text("  Clear")
                        }
                    }
                }
            }

            // ---- translate button, status and errors
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = viewModel::translate,
                        enabled = !state.isLoading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = LocalContentColor.current
                            )
                            Text("  Translating…")
                        } else {
                            Icon(Icons.Filled.Translate, contentDescription = null)
                            Text("  Translate")
                        }
                    }
                    state.statusMessage?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall)
                    }
                    state.error?.let { message ->
                        Card(
                            Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Filled.Error, contentDescription = "Error")
                                Text(
                                    message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(start = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // ---- result
            if (state.translatedText.isNotEmpty()) {
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                Languages.nameOf(state.resultTarget ?: state.targetLang),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            SelectionContainer {
                                Text(state.translatedText, style = MaterialTheme.typography.titleLarge)
                            }
                            Row {
                                IconButton(onClick = { copy(state.translatedText) }) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy translation")
                                }
                                IconButton(onClick = { share(state.translatedText) }) {
                                    Icon(Icons.Filled.Share, contentDescription = "Share translation")
                                }
                                IconButton(onClick = { speakTranslation() }) {
                                    Icon(Icons.Filled.VolumeUp, contentDescription = "Listen to translation")
                                }
                                IconButton(onClick = viewModel::toggleCurrentFavorite) {
                                    Icon(
                                        if (state.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                        contentDescription = if (state.isFavorite) "Remove from favorites" else "Save to favorites",
                                        tint = if (state.isFavorite) MaterialTheme.colorScheme.tertiary
                                        else LocalContentColor.current
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ---- offline models
            item {
                TextButton(onClick = { showModels = true }) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Text("  Offline language models (${state.downloadedModels.size} downloaded)")
                }
            }

            // ---- history & favorites
            item {
                Column {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Saved translations", style = MaterialTheme.typography.titleMedium)
                        if (listTab == 0 && history.isNotEmpty()) {
                            TextButton(onClick = viewModel::clearHistory) { Text("Clear history") }
                        }
                    }
                    TabRow(selectedTabIndex = listTab) {
                        Tab(selected = listTab == 0, onClick = { listTab = 0 }, text = { Text("History (${history.size})") })
                        Tab(selected = listTab == 1, onClick = { listTab = 1 }, text = { Text("Favorites (${favorites.size})") })
                    }
                }
            }
            val list = if (listTab == 0) history else favorites
            if (list.isEmpty()) {
                item {
                    Text(
                        if (listTab == 0) "Your translations are saved here and stay available offline."
                        else "Tap the star on a translation to keep it here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(list, key = { "$listTab-${it.id}" }) { item ->
                HistoryItem(
                    item = item,
                    onReuse = { viewModel.reuse(item) },
                    onToggleFavorite = { viewModel.toggleFavorite(item) },
                    onDelete = { viewModel.deleteItem(item) }
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    if (showSourcePicker) {
        LanguagePickerDialog(
            title = "Translate from",
            languages = Languages.all,
            selected = state.sourceLang,
            includeAuto = true,
            onSelect = {
                viewModel.setSourceLang(it)
                showSourcePicker = false
            },
            onDismiss = { showSourcePicker = false }
        )
    }
    if (showTargetPicker) {
        LanguagePickerDialog(
            title = "Translate to",
            languages = Languages.all,
            selected = state.targetLang,
            onSelect = {
                viewModel.setTargetLang(it)
                showTargetPicker = false
            },
            onDismiss = { showTargetPicker = false }
        )
    }
    if (showModels) {
        ModelsDialog(
            downloaded = state.downloadedModels,
            busy = state.busyModels,
            onDownload = viewModel::downloadModel,
            onDelete = viewModel::deleteModel,
            onDismiss = { showModels = false }
        )
    }
}

@Composable
private fun HistoryItem(
    item: TranslationEntity,
    onReuse: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onReuse)) {
        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "${Languages.nameOf(item.sourceLang)} → ${Languages.nameOf(item.targetLang)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(item.sourceText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    item.translatedText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Column {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        if (item.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = if (item.isFavorite) "Remove from favorites" else "Save to favorites",
                        tint = if (item.isFavorite) MaterialTheme.colorScheme.tertiary else LocalContentColor.current
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete translation")
                }
            }
        }
    }
}

@Composable
private fun ModelsDialog(
    downloaded: Set<String>,
    busy: Set<String>,
    onDownload: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), tonalElevation = 6.dp) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Offline language models", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Each model is about 30 MB. Downloaded languages can be translated without an internet " +
                        "connection. Models are also downloaded automatically the first time you translate.",
                    style = MaterialTheme.typography.bodySmall
                )
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(Languages.all, key = { it.code }) { lang ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(lang.name, modifier = Modifier.weight(1f))
                            when {
                                lang.code in busy -> CircularProgressIndicator(
                                    Modifier.padding(horizontal = 16.dp).size(20.dp),
                                    strokeWidth = 2.dp
                                )
                                lang.code in downloaded -> TextButton(onClick = { onDelete(lang.code) }) {
                                    Text("Delete")
                                }
                                else -> TextButton(onClick = { onDownload(lang.code) }) { Text("Download") }
                            }
                        }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Close") }
            }
        }
    }
}
