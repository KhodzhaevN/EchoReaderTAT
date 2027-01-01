package com.brahmadeo.supertonic.tts.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.read.FireButton
import com.brahmadeo.supertonic.tts.read.Fit
import com.brahmadeo.supertonic.tts.read.ReadStore
import com.brahmadeo.supertonic.tts.read.fitColor
import com.brahmadeo.supertonic.tts.ui.art.ClothCover
import com.brahmadeo.supertonic.tts.ui.art.Fire
import com.brahmadeo.supertonic.tts.ui.art.PictureCover
import com.brahmadeo.supertonic.tts.ui.art.place
import com.brahmadeo.supertonic.tts.utils.BookPositions
import com.brahmadeo.supertonic.tts.utils.BookProgress
import com.brahmadeo.supertonic.tts.utils.EbookManager
import com.brahmadeo.supertonic.tts.utils.RecentBook
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/** A book of the library as it stands on a shelf: its own picture, or a binding made of its name. */
@Composable
internal fun LibraryCover(path: String, title: String, width: Dp, modifier: Modifier = Modifier, share: Float = 0f) {
    val c = LocalContext.current; var cover by remember(path) { mutableStateOf(BookProgress.cachedCover(path)) }
    LaunchedEffect(path) { if (cover == null) cover = BookProgress.cover(c, path) }
    val img = remember(cover) { cover?.asImageBitmap() }; val who = remember(path) { EbookManager.author(c, path).orEmpty() }
    if (img != null) PictureCover(img, title, modifier.width(width), share) else ClothCover(title, who.substringAfterLast(' '), modifier.width(width), live = width >= 90.dp, share = share)
}

/** How much of a book is read, 0…1 (its chapters are counted once, then kept); null — not opened yet. */
@Composable
internal fun readShare(path: String, tick: Int): Float? {
    val c = LocalContext.current; var share by remember(path, tick) { mutableStateOf(BookProgress.savedShare(c, path)) }
    LaunchedEffect(path, tick) { if (share == null && BookPositions.get(c, File(path).name) != null) { BookProgress.lengths(c, path); share = BookProgress.savedShare(c, path) } }
    return share
}

/** A thread that has burnt down to where one is: the end of it glows. */
@Composable
internal fun BurntLine(share: Float, modifier: Modifier = Modifier) { val cs = MaterialTheme.colorScheme
    androidx.compose.foundation.Canvas(modifier.height(6.dp)) { val h = 3.dp.toPx(); val y = (size.height - h) / 2; val x = size.width * share.coerceIn(0f, 1f)
        drawRoundRect(cs.outlineVariant, Offset(0f, y), Size(size.width, h), CornerRadius(h / 2)); if (x > 1f) { drawRoundRect(Brush.horizontalGradient(listOf(Fire.EMBER.copy(alpha = 0.55f), Fire.FLAME), 0f, x), Offset(0f, y), Size(x, h), CornerRadius(h / 2)); drawCircle(Brush.radialGradient(listOf(Fire.FLAME.copy(alpha = 0.7f), Color.Transparent), Offset(x, size.height / 2), h * 2.6f), h * 2.6f, Offset(x, size.height / 2)); drawCircle(Fire.HEART, h * 0.62f, Offset(x, size.height / 2)) } } }

/** A book is opened as a book is: it comes up, its cover goes round, and there is the place it was left at. */
@Composable
private fun rememberOpen(path: String, title: String, quote: String?, spot: com.brahmadeo.supertonic.tts.ui.art.Place, go: () -> Unit): () -> Unit {
    val opener = com.brahmadeo.supertonic.tts.ui.art.LocalOpener.current; val live = com.brahmadeo.supertonic.tts.ui.art.rememberLive()
    return { if (!live || opener == null) go() else if (opener.now == null) opener.now = com.brahmadeo.supertonic.tts.ui.art.Opening(spot.at, if (quote.isNullOrBlank()) title else "", listOfNotNull(quote?.trim()?.takeIf { it.isNotEmpty() }), BookFont.size.floatValue.toInt(), { m -> LibraryCover(path, title, 260.dp, m) }, leaves = true, then = go) }
}

/** The last book: large, with where it was left and one button. */
@Composable
internal fun ContinueCard(book: RecentBook, title: String, tick: Int, onGo: () -> Unit) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; val share = readShare(book.path, tick); val pos = remember(book.path, tick) { BookPositions.get(c, File(book.path).name) }; val who = remember(book.path) { EbookManager.author(c, book.path) }
    val spot = remember { com.brahmadeo.supertonic.tts.ui.art.Place() }; val open = rememberOpen(book.path, title, pos?.quote, spot, onGo)
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
        LibraryCover(book.path, title, 116.dp, Modifier.place(spot))
        Column(Modifier.weight(1f).padding(start = 20.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (who != null) Text(who, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (pos != null && pos.quote.isNotBlank()) Text("«" + pos.quote.trim().take(90) + "…»", style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
            share?.let { Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) { BurntLine(it, Modifier.weight(1f)); Text("${Math.round(it * 100)} %", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp)) } }
            FireButton(open, Modifier.fillMaxWidth().padding(top = 12.dp)) { Text("Продолжить", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** A book in the list: its cover, its name, how it suits the reader, how much is read. [counting] — the words are counted one book after another. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BookRow(book: RecentBook, title: String, tick: Int, known: Int, counting: Mutex, onOpen: () -> Unit, onHold: () -> Unit, actions: @Composable RowScope.() -> Unit) {
    val c = LocalContext.current; val cs = MaterialTheme.colorScheme; val share = readShare(book.path, tick); val pos = remember(book.path, tick) { BookPositions.get(c, File(book.path).name) }
    val mix by produceState(ReadStore.ownMix(c, book.path), book.path) { if (value == null && !com.brahmadeo.supertonic.tts.utils.BookSession.isPdf(book.path)) value = try { counting.withLock { ReadStore.countOwn(c, book.path) } } catch (e: CancellationException) { throw e } catch (_: Exception) { null } }
    val spot = remember { com.brahmadeo.supertonic.tts.ui.art.Place() }; val open = rememberOpen(book.path, title, pos?.quote, spot, onOpen)
    Row(Modifier.fillMaxWidth().combinedClickable(onClick = open, onLongClick = onHold).padding(start = 20.dp, end = 6.dp, top = 11.dp, bottom = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        LibraryCover(book.path, title, 68.dp, Modifier.place(spot), share = share ?: 0f)
        Column(Modifier.weight(1f).padding(start = 18.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize * 1.08f, lineHeight = MaterialTheme.typography.titleMedium.lineHeight), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(if (pos != null && pos.quote.isNotBlank()) "«" + pos.quote.trim().take(60) + "…»" else EbookManager.author(c, book.path) ?: EbookManager.readableTitle(EbookManager.originalName(c, book.path))?.takeIf { it != title } ?: "Ещё не открыта", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            mix?.takeIf { it.total > 0 }?.share(known)?.let { s -> Text("${Math.round(s * 100)} % слов знакомо", maxLines = 1, style = MaterialTheme.typography.labelLarge, color = fitColor(Fit.of(s))) }
            share?.let { Row(Modifier.padding(top = 3.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) { BurntLine(it, Modifier.weight(1f)); Text(String.format(java.util.Locale.getDefault(), "%.1f %%", it * 100f), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp)) } }
        }
        actions()
    }
}
