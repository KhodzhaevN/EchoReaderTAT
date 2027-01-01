package com.brahmadeo.supertonic.tts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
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
import com.brahmadeo.supertonic.tts.read.FireButton
import com.brahmadeo.supertonic.tts.ui.art.LivingHall

/** EchoReaderTAT: the first screen of all: the library itself, its torch is lit before one's eyes; three ways to begin, none of them waits for a voice. */
@Composable
fun WelcomeScreen(onStories: () -> Unit, onCatalog: () -> Unit, onFile: () -> Unit, onVoice: () -> Unit) {
    val cs = MaterialTheme.colorScheme; val conf = androidx.compose.ui.platform.LocalConfiguration.current; val scroll = rememberScrollState()
    Surface(Modifier.fillMaxSize(), color = cs.background) {
        Column(Modifier.verticalScroll(scroll), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(minOf(conf.screenWidthDp / 0.84f, maxOf(280f, conf.screenHeightDp * 0.58f)).dp)) {
                LivingHall(true, cs.background, Modifier.fillMaxSize(), scroll = { scroll.value.toFloat() })
                Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 22.dp)) {
                    Text("Читайте по-английски", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold), color = cs.onBackground, modifier = Modifier.semantics { heading() })
                    Text("Книги под ваш запас слов, перевод под пальцем и голоса, которым не нужен интернет.", style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp)) } }
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FireButton(onStories, Modifier.fillMaxWidth().padding(top = 22.dp)) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("Начать с коротких историй", style = MaterialTheme.typography.titleMedium); Text("Серии по три минуты, от уровня A1", style = MaterialTheme.typography.bodyMedium) } }
                Plaque("compass", "Выбрать книгу в каталоге", Modifier.fillMaxWidth(), onCatalog)
                Plaque("papers", "Открыть свою книгу", Modifier.fillMaxWidth(), onFile)
                Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = cs.onSurfaceVariant)
                    Text("Голос для чтения вслух скачивается отдельно, один раз. Можно потом.", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, modifier = Modifier.weight(1f).padding(start = 14.dp))
                    TextButton(onClick = onVoice) { Text("Выбрать") }
                }
            }
        }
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
