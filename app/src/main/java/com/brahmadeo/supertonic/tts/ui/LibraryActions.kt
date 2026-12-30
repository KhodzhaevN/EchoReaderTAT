package com.brahmadeo.supertonic.tts.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.R

/** The home library's top: the last book, where new ones come from, and a voice if there is none yet. */
@Composable
internal fun LibraryActions(
    empty: Boolean, title: String?,
    onResume: () -> Unit, onCatalog: () -> Unit, onOpen: () -> Unit, onPaste: () -> Unit, voiced: Boolean, onVoice: () -> Unit
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val full = Modifier.widthIn(max = 560.dp).fillMaxWidth()
        if (empty) {
            Text("Добавить книгу", style = MaterialTheme.typography.titleLarge, modifier = full.padding(start = 20.dp, top = 20.dp, bottom = 4.dp).semantics { heading() })
            AddWays(onCatalog, onOpen, onPaste, full)
        } else Column(full.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) {
                Button(onClick = onResume, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.home_continue), style = MaterialTheme.typography.titleMedium)
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onCatalog, modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 10.dp)) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(20.dp)); Text("Каталог", maxLines = 1, modifier = Modifier.padding(start = 8.dp))
                }
                FilledTonalButton(onClick = onOpen, modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 10.dp)) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp)); Text("Свой файл", maxLines = 1, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        if (!voiced) VoiceCard(onVoice, full.padding(horizontal = 16.dp, vertical = 8.dp))
        else if (!empty) TextButton(onClick = onVoice, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.home_voice)) }
    }
}
