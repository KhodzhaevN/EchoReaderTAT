package com.brahmadeo.supertonic.tts.read

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.ui.AchPopHost
import com.brahmadeo.supertonic.tts.ui.theme.SupertonicTheme
import com.brahmadeo.supertonic.tts.utils.BookConverter
import com.brahmadeo.supertonic.tts.utils.BookFolders
import com.brahmadeo.supertonic.tts.utils.EbookManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * EchoReaderTAT, «Читать»: the hall of the dungeon, the stories by levels, the reader's own books in episodes.
 * Opened from the library; from the reminder and the widget — at the next episode at once ([EXTRA_GO]).
 */
class ReadActivity : ComponentActivity() {
    companion object {
        private const val EXTRA_GO = "go"
        private const val EXTRA_TEST = "test"
        private const val EXTRA_STORY = "story"
        /** One story's page: from the catalogue. */
        fun story(c: Context, id: String) = Intent(c, ReadActivity::class.java).putExtra(EXTRA_STORY, id).setAction("story:$id")
        /** The level test alone: from the catalogue. */
        fun test(c: Context) = Intent(c, ReadActivity::class.java).putExtra(EXTRA_TEST, true).setAction("test")
        /** In the result: a book to open in the player / a file to be picked. */
        const val RESULT_BOOK = "book"; const val RESULT_PICK = "pick"
        /** Where the adapted stories go when they are taken to the player. */
        const val FOLDER = "Адаптированная литература"
        fun intent(c: Context, go: Boolean = false) = Intent(c, ReadActivity::class.java).putExtra(EXTRA_GO, go).setAction(if (go) "go" else "hall")
    }
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(com.brahmadeo.supertonic.tts.utils.AppLanguage.wrap(newBase))

    /** The screens, one over another; kept through a turn of the screen. */
    private val stack = mutableStateOf("hall")

    override fun onCreate(s: Bundle?) {
        enableEdgeToEdge(); super.onCreate(s)
        stack.value = s?.getString("stack") ?: start(intent)
        // (the hints over words are set for the books and the stories together; here they were not read from the memory until a book was opened)
        com.brahmadeo.supertonic.tts.bi.Bi.load(this)
        // the first time after the update: the days in a row counted by minutes and by the torch become one
        val app = applicationContext; if (s == null) Thread { try { com.brahmadeo.supertonic.tts.utils.GoalCoach.stats(app) } catch (e: Exception) { android.util.Log.w("Read", "streak: ${e.message}") } }.start()
        val fromLibrary = callingActivity != null
        setContent { SupertonicTheme { AchPopHost(hold = stack.value.substringAfterLast('\n').let { it.startsWith("read:") || it.startsWith("again:") }); Screens(fromLibrary) } }
    }
    private fun start(i: Intent?): String { val key = ReadStore.current(this); return if (i?.getBooleanExtra(EXTRA_TEST, false) == true) "test" else if (i?.getStringExtra(EXTRA_STORY) != null) "story:" + i.getStringExtra(EXTRA_STORY) else if (i?.getBooleanExtra(EXTRA_GO, false) == true && key != null) "hall\nread:$key" else "hall" }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); if (i.getBooleanExtra(EXTRA_GO, false) && !stack.value.lines().last().startsWith("read:")) stack.value = start(i) }
    /** The words looked up go on to the common dictionary with ContexTAT. */
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean = com.brahmadeo.supertonic.tts.ui.PageKeys.key(this, event) || super.dispatchKeyEvent(event)
    override fun onStop() { super.onStop(); com.brahmadeo.supertonic.tts.utils.ContexLink.soon(this, force = true) }
    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putString("stack", stack.value) }

    @Composable
    private fun Screens(fromLibrary: Boolean) {
        var tick by remember { mutableIntStateOf(0) }; val scope = rememberCoroutineScope(); val all = stack.value.split('\n')
        fun go(r: String) { stack.value = stack.value + "\n" + r }
        fun back() { tick++; if (all.size > 1) stack.value = all.dropLast(1).joinToString("\n") else finish() }
        fun hall() { tick++; stack.value = "hall" }
        BackHandler { back() }
        val nav = Nav(::go, ::back, if (!fromLibrary) null else { s -> scope.launch { listen(s) } }, if (!fromLibrary) null else { { setResult(RESULT_OK, Intent().putExtra(RESULT_PICK, true)); finish() } })
        val r = all.last(); val arg = r.substringAfter(':', "")
        when (r.substringBefore(':')) {
            "hall" -> HallScreen(nav, tick)
            "shelf" -> ShelfScreen(nav, tick, whole = false)
            "whole" -> ShelfScreen(nav, tick, whole = true)
            "own" -> OwnScreen(nav, tick)
            "advice" -> AdviceScreen(nav)
            "tale" -> TaleScreen(nav, tick)
            "bag" -> BagScreen(nav, tick)
            "test" -> TestScreen(nav, onDone = { if (all.size == 1) finish() else hall() })
            "guard" -> GuardScreen(onClose = { hall() })
            "story" -> StoryScreen(arg, nav, tick)
            "again" -> Again(arg.substringBeforeLast(':'), arg.substringAfterLast(':').toIntOrNull() ?: 0, ::back)
            "read" -> Reading(arg, onClose = { hall() }, onGuard = { stack.value = "hall\nguard" }, onStory = { tick++; stack.value = "hall\nstory:${it.id}" })
        }
    }

    /** The story as a book of the library, opened in the player: the voice reads it with its characters' voices. */
    private suspend fun listen(s: Story) {
        val path = withContext(Dispatchers.IO) { try {
            val dir = File(filesDir, "ebooks").apply { mkdirs() }; val epub = File(dir, "story_${s.id}.epub")
            if (!epub.isFile) { val fb2 = File(cacheDir, "story_${s.id}.fb2"); fb2.writeText(StoryParser.fb2(s)); BookConverter.convert(fb2, "fb2", epub, s.title); fb2.delete() }
            EbookManager.addBook(this@ReadActivity, s.title, epub.absolutePath)
            BookFolders.add(this@ReadActivity, FOLDER)?.let { BookFolders.put(this@ReadActivity, epub.absolutePath, it) }
            epub.absolutePath
        } catch (e: Exception) { android.util.Log.w("Read", "listen", e); null } }
        if (path == null) Toast.makeText(this, "Не получилось подготовить книгу для плеера", Toast.LENGTH_LONG).show()
        else { setResult(RESULT_OK, Intent().putExtra(RESULT_BOOK, path)); finish() }
    }
}

/** An episode read before: the text alone, nothing is given for it again. */
@Composable
private fun Again(id: String, n: Int, onClose: () -> Unit) {
    val c = LocalContext.current; var x by remember { mutableStateOf<Pair<Piece, Words>?>(null) }
    LaunchedEffect(id, n) { ReadStore.again(c, id, n)?.let { x = it to ReadStore.words(c) } ?: onClose() }
    x?.let { (p, w) -> EpisodeScreen(p, w, onClose, null) }
}

/** The reading itself: an episode, what is behind its door, the next episode — until it is enough. */
@Composable
private fun Reading(key: String, onClose: () -> Unit, onGuard: () -> Unit, onStory: (Story) -> Unit) {
    val c = LocalContext.current; val scope = rememberCoroutineScope()
    var n by remember { mutableIntStateOf(0) }; var x by remember { mutableStateOf<Pair<Piece, Words>?>(null) }; var none by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf<Pair<ReadStore.Done, List<ReadStore.Looked>>?>(null) }; var then by remember { mutableStateOf<Pair<Story, Float>?>(null) }
    LaunchedEffect(key, n) { x = null; done = null; val p = ReadStore.piece(c, key); if (p == null) none = true else x = p to ReadStore.words(c) }
    val p = x; val d = done
    when {
        none -> Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
            Text("Дальше страниц нет", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text("Книга дочитана, или в файле не нашлось текста. Выберите другую в зале.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp))
            Button(onClose) { Text("Вернуться в зал") }
        }
        p == null -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        d != null -> RewardScreen(p.first, d.first, d.second, then, onNext = { n++ }, onGuard = onGuard, onStory = onStory, onEnough = onClose)
        else -> EpisodeScreen(p.first, p.second, onClose, onDone = { k, l -> scope.launch { val r = ReadStore.done(c, p.first, k, l); if (r.finished != null) then = ReadStore.forYou(c).firstOrNull { it.first.id != r.finished.id }; done = r to l } })
    }
}
