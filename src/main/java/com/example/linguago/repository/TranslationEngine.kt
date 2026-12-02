package com.example.linguago.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.linguago.model.Languages
import com.google.mlkit.common.MlKitException
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

sealed interface TranslationOutcome {
    data class Success(val text: String) : TranslationOutcome
    data class Failure(val message: String) : TranslationOutcome
}

sealed interface DetectOutcome {
    data class Detected(val code: String) : DetectOutcome
    data class Failure(val message: String) : DetectOutcome
}

/**
 * Wraps Google ML Kit on-device translation, language identification and model management.
 * Nothing here fakes a result: every failure is returned as a [Failure] with a readable message.
 */
class TranslationEngine(private val context: Context) {

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    // ------------------------------------------------------------ language detection

    suspend fun detectLanguage(text: String): DetectOutcome {
        return try {
            val client = LanguageIdentification.getClient()
            val tag = try {
                client.identifyLanguage(text).await()
            } finally {
                client.close()
            }
            if (tag == "und") {
                return DetectOutcome.Failure(
                    "Couldn't detect the language. Try a longer text or choose the language yourself."
                )
            }
            val code = normalizeDetected(tag)
            if (!Languages.isSupported(code)) {
                DetectOutcome.Failure(
                    "The detected language ($tag) isn't supported for translation. Choose the language yourself."
                )
            } else {
                DetectOutcome.Detected(code)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DetectOutcome.Failure("Language detection failed: ${e.message ?: "unknown error"}")
        }
    }

    private fun normalizeDetected(tag: String): String {
        val base = tag.substringBefore('-').lowercase()
        return when (base) {
            "iw" -> "he"
            "fil" -> "tl"
            "nb", "nn" -> "no"
            else -> base
        }
    }

    // ------------------------------------------------------------ translation

    /**
     * Translates [text]. [onDownloadStart] is called when a language model has to be
     * downloaded first (about 30 MB per language, one time only).
     */
    suspend fun translate(
        text: String,
        source: String,
        target: String,
        onDownloadStart: () -> Unit = {}
    ): TranslationOutcome {
        if (!Languages.isSupported(source) || !Languages.isSupported(target)) {
            return TranslationOutcome.Failure("That language pair isn't supported.")
        }
        if (source == target) {
            return TranslationOutcome.Failure("Source and target language are the same. Pick a different target language.")
        }
        val sourceTag = TranslateLanguage.fromLanguageTag(source)
        val targetTag = TranslateLanguage.fromLanguageTag(target)
        if (sourceTag == null || targetTag == null) {
            return TranslationOutcome.Failure("That language isn't supported by the translation engine.")
        }

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(sourceTag)
            .setTargetLanguage(targetTag)
            .build()
        val translator = Translation.getClient(options)
        return try {
            val missing = (setOf(source, target) - "en") - downloadedLanguages()
            if (missing.isNotEmpty()) {
                if (!isOnline()) {
                    return TranslationOutcome.Failure(
                        "You're offline and the language model for " +
                            missing.joinToString { Languages.nameOf(it) } +
                            " isn't downloaded yet. Connect to the internet once to download it (about 30 MB per language)."
                    )
                }
                onDownloadStart()
            }
            translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            val result = translator.translate(text).await()
            if (result.isBlank()) {
                TranslationOutcome.Failure("The translation service returned an empty result. Please try again.")
            } else {
                TranslationOutcome.Success(result)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            TranslationOutcome.Failure(describe(e))
        } finally {
            translator.close()
        }
    }

    private fun describe(e: Exception): String {
        if (!isOnline()) {
            return "No internet connection. Offline translation only works for languages whose models are already downloaded."
        }
        return if (e is MlKitException) {
            when (e.errorCode) {
                MlKitException.NETWORK_ISSUE ->
                    "Network problem while downloading the language model. Check your connection and try again."
                MlKitException.NOT_ENOUGH_SPACE ->
                    "Not enough storage space to download the language model."
                else -> "Translation error (code ${e.errorCode}): ${e.message ?: "unknown"}"
            }
        } else {
            "Translation failed: ${e.message ?: "unknown error"}"
        }
    }

    // ------------------------------------------------------------ model management

    suspend fun downloadedLanguages(): Set<String> = try {
        RemoteModelManager.getInstance()
            .getDownloadedModels(TranslateRemoteModel::class.java)
            .await()
            .map { it.language }
            .toSet()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        emptySet()
    }

    suspend fun downloadModel(code: String): Result<Unit> = runCatchingSuspend {
        val model = TranslateRemoteModel.Builder(code).build()
        RemoteModelManager.getInstance().download(model, DownloadConditions.Builder().build()).await()
        Unit
    }

    suspend fun deleteModel(code: String): Result<Unit> = runCatchingSuspend {
        val model = TranslateRemoteModel.Builder(code).build()
        RemoteModelManager.getInstance().deleteDownloadedModel(model).await()
        Unit
    }

    private suspend fun <T> runCatchingSuspend(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
