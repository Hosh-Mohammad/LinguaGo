package com.example.linguago.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.linguago.model.VocabItem

/**
 * A vocabulary entry: word, meaning, example sentence, with listen and favorite buttons.
 * [extraMeaning] / [extraExample] hold translations into the user's explanation language.
 */
@Composable
fun WordCard(
    word: VocabItem,
    saved: Boolean,
    onSpeakWord: () -> Unit,
    onSpeakExample: () -> Unit,
    onToggleSaved: () -> Unit,
    modifier: Modifier = Modifier,
    extraMeaning: String? = null,
    extraExample: String? = null
) {
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(word.word, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        word.meaning,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (extraMeaning != null) {
                        Text(extraMeaning, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                IconButton(onClick = onSpeakWord) {
                    Icon(Icons.Filled.VolumeUp, contentDescription = "Listen to ${word.word}")
                }
                IconButton(onClick = onToggleSaved) {
                    Icon(
                        if (saved) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = if (saved) "Remove from favorites" else "Save to favorites",
                        tint = if (saved) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(word.example, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onSpeakExample) {
                    Icon(Icons.Filled.VolumeUp, contentDescription = "Listen to the example sentence")
                }
            }
            Text(
                word.exampleMeaning,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (extraExample != null) {
                Text(
                    extraExample,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
