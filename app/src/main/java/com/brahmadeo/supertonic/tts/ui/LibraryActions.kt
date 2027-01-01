package com.brahmadeo.supertonic.tts.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.R
import com.brahmadeo.supertonic.tts.utils.RecentBook

/** The top of «Книги»: the last book, where new ones come from, and a voice if there is none yet. */
@Composable
internal fun LibraryActions(empty: Boolean, last: RecentBook?, title: String?, tick: Int, onResume: () -> Unit, onCatalog: () -> Unit, onOpen: () -> Unit, onPaste: () -> Unit, voiced: Boolean, onVoice: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val full = Modifier.widthIn(max = 560.dp).fillMaxWidth()
        if (empty) {
            Text("Добавить книгу", style = MaterialTheme.typography.titleLarge, modifier = full.padding(start = 20.dp, top = 16.dp, bottom = 4.dp).semantics { heading() })
            AddWays(onCatalog, onOpen, onPaste, full)
        } else if (last != null && title != null) ContinueCard(last, title, tick, onResume)     // (new books come from «+» and from the next room)
        if (!voiced) VoiceCard(onVoice, full.padding(horizontal = 20.dp, vertical = 10.dp))
        else if (!empty) TextButton(onClick = onVoice, modifier = Modifier.heightIn(min = 44.dp)) { Text(stringResource(R.string.home_voice)) }
    }
}
