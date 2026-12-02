package com.example.linguago.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.linguago.AppContainer
import com.example.linguago.BuildConfig
import com.example.linguago.LinguaGoApp
import com.example.linguago.model.AppLanguage
import com.example.linguago.viewmodel.AUTO_LANGUAGE
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

@Composable
fun rememberContainer(): AppContainer {
    val context = LocalContext.current
    return remember { (context.applicationContext as LinguaGoApp).container }
}

fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** Searchable language list in a dialog. Set [includeAuto] to add a "Detect language" entry. */
@Composable
fun LanguagePickerDialog(
    title: String,
    languages: List<AppLanguage>,
    selected: String,
    includeAuto: Boolean = false,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, languages) {
        val q = query.trim()
        if (q.isEmpty()) languages
        else languages.filter { it.name.contains(q, ignoreCase = true) || it.code.equals(q, ignoreCase = true) }
    }
    val showAuto = includeAuto && (query.isBlank() || "detect".contains(query.trim().lowercase()))

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), tonalElevation = 6.dp) {
            Column(Modifier.padding(16.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search languages") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                )
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    if (showAuto) {
                        item(key = AUTO_LANGUAGE) {
                            PickerRow("Detect language", selected == AUTO_LANGUAGE) { onSelect(AUTO_LANGUAGE) }
                        }
                    }
                    items(filtered, key = { it.code }) { lang ->
                        PickerRow(lang.name, lang.code == selected) { onSelect(lang.code) }
                    }
                    if (filtered.isEmpty() && !showAuto) {
                        item {
                            Text(
                                "No languages match \"$query\".",
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) Icon(Icons.Filled.Check, contentDescription = "Selected")
    }
}

/**
 * Adaptive AdMob banner. Draws nothing until the SDK is ready (consent given) and
 * hides itself if the ad fails to load, so a failed ad never leaves an empty gap.
 */
@Composable
fun BannerAd(modifier: Modifier = Modifier) {
    val container = rememberContainer()
    val ready by container.ads.adsReady.collectAsStateWithLifecycle()
    var failed by remember { mutableStateOf(false) }

    if (ready && !failed) {
        val context = LocalContext.current
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "Advertisement",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val widthDp = maxWidth.value.toInt()
                val adView = remember(widthDp) {
                    AdView(context).apply {
                        setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp))
                        adUnitId = BuildConfig.ADMOB_BANNER_ID
                        adListener = object : AdListener() {
                            override fun onAdFailedToLoad(error: LoadAdError) {
                                failed = true
                            }
                        }
                        loadAd(AdRequest.Builder().build())
                    }
                }
                DisposableEffect(adView) { onDispose { adView.destroy() } }
                AndroidView(factory = { adView }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
