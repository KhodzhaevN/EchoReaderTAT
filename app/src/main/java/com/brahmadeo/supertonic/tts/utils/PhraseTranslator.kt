package com.brahmadeo.supertonic.tts.utils

import com.google.android.gms.tasks.Task
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-device translation of a phrase or a word (Google ML Kit).
 * The source language is detected from [translate]'s langOf (a word alone is told by the phrase it is in);
 * the target is the phone's language (or English, when the text is already in the phone's language).
 * Each language model (~30 MB) is downloaded once, then everything works offline.
 */
object PhraseTranslator {
    private val translators = mutableMapOf<String, Translator>()
    private val languageId by lazy { LanguageIdentification.getClient() }

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
        addOnCanceledListener { cont.cancel() }
    }

    /** [text] translated. Its language is detected from [langOf]: pass the whole phrase when [text] is one word. */
    suspend fun translate(text: String, langOf: String = text): String {
        val probe = langOf.ifBlank { text }
        val detected = runCatching { languageId.identifyLanguage(probe).awaitTask() }.getOrNull()
        val from = detected?.takeIf { it != "und" }?.let { TranslateLanguage.fromLanguageTag(it) }
            ?: TranslateLanguage.ENGLISH
        val phone = TranslateLanguage.fromLanguageTag(Locale.getDefault().language) ?: TranslateLanguage.RUSSIAN
        val to = if (phone == from) {
            if (from == TranslateLanguage.ENGLISH) TranslateLanguage.RUSSIAN else TranslateLanguage.ENGLISH
        } else phone
        val key = "$from>$to"
        val t = synchronized(translators) {
            translators.getOrPut(key) {
                Translation.getClient(
                    TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build()
                )
            }
        }
        t.downloadModelIfNeeded().awaitTask()
        return t.translate(text).awaitTask()
    }
}
