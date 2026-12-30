package com.brahmadeo.supertonic.tts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.read.serif

/** EchoReaderTAT: the first screen of all: three ways to begin reading, none of them waits for a voice. */
@Composable
fun WelcomeScreen(onStories: () -> Unit, onCatalog: () -> Unit, onFile: () -> Unit, onVoice: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
                Text("Читайте по‑английски", style = serif(33, 40, cs.onSurface), modifier = Modifier.padding(top = 36.dp).semantics { heading() })
                Text("Книги под ваш запас слов. Перевод слова и фразы под пальцем. Живые голоса, которые читают без интернета.", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp, bottom = 26.dp))
                Way(Icons.Default.AutoStories, "Начать с коротких историй", "Адаптированные серии по три минуты, от уровня A1", strong = true, onStories)
                Way(Icons.AutoMirrored.Filled.MenuBook, "Выбрать книгу в каталоге", "Больше 1300 бесплатных книг. У каждой видно, сколько слов вы знаете", strong = false, onCatalog)
                Way(Icons.Default.FolderOpen, "Открыть свою книгу", "EPUB, FB2, PDF, TXT или субтитры SRT", strong = false, onFile)
                Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = cs.onSurfaceVariant)
                    Text("Голос для чтения вслух скачивается отдельно, один раз. Можно потом.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f).padding(start = 14.dp))
                    TextButton(onClick = onVoice) { Text("Выбрать") }
                }
            }
        }
    }
}

/** A way in: a sign, what it is, what is there. The first of them is the one to take when in doubt. */
@Composable
private fun Way(icon: ImageVector, title: String, line: String, strong: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme; val ink = if (strong) cs.onPrimary else cs.onSurface
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(24.dp)).background(if (strong) cs.primary else cs.surfaceContainerHigh).clickable(onClick = onClick).heightIn(min = 92.dp).padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).background(if (strong) cs.onPrimary.copy(alpha = 0.16f) else cs.surface, CircleShape), contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null, tint = if (strong) cs.onPrimary else cs.primary) }
        Column(Modifier.padding(start = 16.dp).weight(1f)) { Text(title, style = MaterialTheme.typography.titleMedium, color = ink); Text(line, style = MaterialTheme.typography.bodyMedium, color = if (strong) ink.copy(alpha = 0.9f) else cs.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp)) }
    }
}

/** Where a book comes from: the same three rows in an empty library and behind «+». */
@Composable
fun AddWays(onCatalog: () -> Unit, onFile: () -> Unit, onPaste: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        AddRow(Icons.AutoMirrored.Filled.MenuBook, "Каталог книг", "Больше 1300 бесплатных на английском, подобраны под ваш запас слов", onCatalog)
        AddRow(Icons.Default.FolderOpen, "Файл с телефона", "EPUB, FB2, FB3, PDF, TXT, субтитры SRT и VTT", onFile)
        if (onPaste != null) AddRow(Icons.Default.EditNote, "Свой текст", "Вставить статью или ссылку на неё", onPaste)
    }
}

@Composable
private fun AddRow(icon: ImageVector, title: String, line: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(26.dp))
        Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleMedium); Text(line, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }
    }
}

/** No voice yet: said where it is missed, not in the way of the reading. */
@Composable
fun VoiceCard(onChoose: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cs.secondaryContainer).clickable(onClick = onChoose).padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = cs.onSecondaryContainer)
        Column(Modifier.padding(start = 16.dp).weight(1f)) { Text("Книги можно слушать", style = MaterialTheme.typography.titleMedium, color = cs.onSecondaryContainer); Text("Голос скачивается один раз, от 105 МБ", style = MaterialTheme.typography.bodyMedium, color = cs.onSecondaryContainer) }
        Text("Выбрать", style = MaterialTheme.typography.labelLarge, color = cs.primary)
    }
}
