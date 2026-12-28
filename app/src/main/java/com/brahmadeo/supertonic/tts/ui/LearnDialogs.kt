package com.brahmadeo.supertonic.tts.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.R as AppR
import com.brahmadeo.supertonic.tts.utils.PhraseTranslator
import com.brahmadeo.supertonic.tts.utils.Quotes

/**
 * A double tap on a foreign word: its translation (the phrase it is in tells the language),
 * "Listen" says it, "To my words" keeps it with the phrase as its example.
 */
@Composable
fun WordDialog(
    word: String,
    phrase: String?,
    onListen: () -> Unit,
    onSave: (translation: String) -> Unit,
    onDismiss: () -> Unit
) {
    var translation by remember(word) { mutableStateOf<String?>(null) }
    var failed by remember(word) { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val dicts = remember(word) { com.brahmadeo.supertonic.tts.utils.DictStore.any(context) }
    var meaning by remember(word) { mutableStateOf(false) }
    LaunchedEffect(word) {
        try {
            translation = PhraseTranslator.translate(word, phrase ?: word)
        } catch (_: Exception) {
            failed = true
        }
    }
    val tr = translation
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(word) },
        text = {
            // (the articles scroll by themselves: no scroll around them)
            Column(modifier = if (meaning) Modifier else Modifier.verticalScroll(rememberScrollState())) {
                when {
                    tr != null -> Text(tr, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    failed -> Text(stringResource(AppR.string.player_translate_error), style = MaterialTheme.typography.bodyMedium)
                    else -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                }
                if (!phrase.isNullOrBlank()) {
                    Text(phrase.take(400), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp))
                }
                TextButton(onClick = onListen, modifier = Modifier.padding(top = 4.dp)) {
                    Text(stringResource(AppR.string.word_listen))
                }
                // 3.16: what the reader's own dictionaries (StarDict, DSL, MDX) say of it
                if (dicts) {
                    if (meaning) WordMeaning(word)
                    else TextButton(onClick = { meaning = true }) { Text(stringResource(AppR.string.dict_meaning)) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = tr != null || failed, onClick = { onSave(tr ?: "") }) {
                Text(stringResource(AppR.string.word_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(AppR.string.quotes_close)) }
        }
    )
}

/**
 * The book's phrases and words with their translations: a tap — to the place (if it is in this chapter),
 * share, delete; "Export" gives them all as a table (TSV) for the word lists.
 */
@Composable
fun WordsDialog(
    quotes: List<Quotes.Quote>,
    exporting: Boolean,
    onGo: (Quotes.Quote) -> Unit,
    onShare: (Quotes.Quote) -> Unit,
    onDelete: (Quotes.Quote) -> Unit,
    onExport: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(AppR.string.quotes_title)) },
        text = {
            if (quotes.isEmpty()) Text(stringResource(AppR.string.quotes_empty), style = MaterialTheme.typography.bodyMedium)
            else Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                if (exporting) LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
                for (q in quotes) {
                    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(modifier = Modifier.weight(1f).clickable { onGo(q) }.padding(end = 4.dp)) {
                            if (q.isWord) Text(q.text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            else Text("«" + q.text + "»", style = MaterialTheme.typography.bodyMedium, maxLines = 6, overflow = TextOverflow.Ellipsis)
                            if (q.tr.isNotEmpty()) Text(q.tr, style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary, maxLines = 6, overflow = TextOverflow.Ellipsis)
                            if (q.chapter.isNotEmpty()) Text(q.chapter, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onShare(q) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Share, contentDescription = stringResource(AppR.string.quotes_share), modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { onDelete(q) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(AppR.string.quotes_delete), modifier = Modifier.size(20.dp))
                        }
                    }
                    HorizontalDivider()
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(AppR.string.quotes_close)) } },
        dismissButton = {
            if (quotes.isNotEmpty()) TextButton(enabled = !exporting, onClick = onExport) {
                Text(stringResource(if (exporting) AppR.string.words_exporting else AppR.string.words_export))
            }
        }
    )
}
