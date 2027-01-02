package com.brahmadeo.supertonic.tts

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.fillMaxWidth
import kotlinx.coroutines.sync.withLock
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.Toc
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.ui.theme.SupertonicTheme
import com.brahmadeo.supertonic.tts.utils.EbookManager
import com.brahmadeo.supertonic.tts.utils.RecentBook

class EbookLibraryActivity : ComponentActivity() {
    // 1.88: the app's own language on Android 12 and older
    override fun attachBaseContext(newBase: android.content.Context) =
        super.attachBaseContext(com.brahmadeo.supertonic.tts.utils.AppLanguage.wrap(newBase))


    companion object {
        /** 3.15: a book to open at once (a file sent to the app); "Back" from it leads to the library. */
        const val EXTRA_OPEN = "open_book"
        /** Opened as the app's home screen (MainActivity): "Back" leaves the app. */
        const val EXTRA_HOME = "library_home"
        /** In the result: the user left the home library — the app closes. */
        const val EXTRA_EXIT = "library_exit"
        /** EchoReaderTAT: the stories at once (the first run): they are the first room anyway. */
        const val EXTRA_STORIES = "library_stories"
        /** Which room is open first: 0 — «Зал», 1 — «Книги», 2 — «Каталог», 3 — «Учёба». */
        const val EXTRA_TAB = "room"
        internal val DOORS = listOf("dungeon-gate" to "Зал", "bookshelf" to "Книги", "compass" to "Каталог", "stars-stack" to "Учёба")
    }

    private val isHome get() = intent.getBooleanExtra(EXTRA_HOME, false)

    /** The screen's own tasks (importing a book), ended with it. */
    private val uiScope = kotlinx.coroutines.MainScope()

    /** EchoReaderTAT: the words of the books are counted one book after another. */
    private val counting = kotlinx.coroutines.sync.Mutex()

    /** Bumped on every return to the library: the books, their places and shares are read again. */
    private val resumeTick = androidx.compose.runtime.mutableIntStateOf(0)

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
        val sync = com.brahmadeo.supertonic.tts.utils.PlaceSync
        val auto = com.brahmadeo.supertonic.tts.utils.AutoBackup
        // the automatic copy — after the places of the other devices have come
        if (sync.folder(this) != null) uiScope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { sync.exchange(this@EbookLibraryActivity) }
            resumeTick.intValue++
            auto.maybe(this@EbookLibraryActivity)
        } else auto.maybe(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        uiScope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
    }

    private fun leave() {
        if (isHome) setResult(RESULT_CANCELED, Intent().putExtra(EXTRA_EXIT, true))
        finish()
    }

    private val ebookOutlineLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            setResult(RESULT_OK, result.data)
            finish()
        }
    }

    /** EchoReaderTAT, «Читать»: comes back with a story to be heard in the player, or with a wish to add a book. */
    private val readLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val d = r.data ?: return@registerForActivityResult
        val read = com.brahmadeo.supertonic.tts.read.ReadActivity
        val book = d.getStringExtra(read.RESULT_BOOK)
        if (book != null) openBook(book) else if (d.getBooleanExtra(read.RESULT_PICK, false)) ebookPickerLauncher.launch(arrayOf("*/*"))
    }

    /** EchoReaderTAT, «Каталог»: comes back with a book brought from there. */
    private val catalogLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringExtra(com.brahmadeo.supertonic.tts.catalog.CatalogActivity.RESULT_PATH)?.let { openBook(it) } }

    private val ebookPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            // copying and converting a book takes seconds: in the background (it froze the library)
            Toast.makeText(this, getString(R.string.book_opening), Toast.LENGTH_SHORT).show()
            uiScope.launch {
                val localPath = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    try { EbookManager.importBook(this@EbookLibraryActivity, it) } catch (e: Exception) { null }
                }
                if (localPath != null) openBook(localPath)
                else Toast.makeText(this@EbookLibraryActivity, getString(R.string.book_open_failed), Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** The folder looked through for new books (Android's folder picker; the right to read it is kept). */
    private val folderTick = androidx.compose.runtime.mutableIntStateOf(0)
    private val folderLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) { com.brahmadeo.supertonic.tts.utils.BookFolder.set(this, uri); folderTick.intValue++ }
    }

    /** 2.07: books from the folder that could not be copied (shown with «Повторить»). */
    private var folderFailed by androidx.compose.runtime.mutableStateOf<List<com.brahmadeo.supertonic.tts.utils.BookFolder.Found>>(emptyList())

    /**
     * Books from the folder copied in and put in the library (they were copied but not listed — the
     * library got a book only when it was opened); those that failed are given back.
     */
    private suspend fun addFromFolder(add: List<com.brahmadeo.supertonic.tts.utils.BookFolder.Found>):
            List<com.brahmadeo.supertonic.tts.utils.BookFolder.Found> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val bf = com.brahmadeo.supertonic.tts.utils.BookFolder
            val ok = ArrayList<com.brahmadeo.supertonic.tts.utils.BookFolder.Found>()
            val bad = ArrayList<com.brahmadeo.supertonic.tts.utils.BookFolder.Found>()
            // the first one found goes on top of the library, as it was in the folder's list
            for (f in add.reversed()) {
                val path = try { EbookManager.importBook(this@EbookLibraryActivity, f.uri) } catch (e: Exception) { null }
                if (path == null) { bad.add(0, f); continue }
                EbookManager.addBook(this@EbookLibraryActivity,
                    f.name.replace(Regex("""(?i)(\.(fb2|fb3|epub|pdf|txt|srt|vtt|ass))?(\.zip)?$"""), "").trim().ifEmpty { f.name }, path)
                ok.add(f)
            }
            bf.markSeen(this@EbookLibraryActivity, ok)
            bad
        }

    // 2.41: the reading copy (places, quotes with notes, books' voices, characters, stresses, dictionary)
    private val backupSave = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) Toast.makeText(this, if (com.brahmadeo.supertonic.tts.utils.ReadingBackup.save(this, uri))
            "Копия сохранена. На другом телефоне: Библиотека → значок копии → «Восстановить из копии»." else "Не удалось сохранить копию.",
            Toast.LENGTH_LONG).show()
    }
    private val backupOpen = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        val r = com.brahmadeo.supertonic.tts.utils.ReadingBackup.restore(this, uri)
        Toast.makeText(this, if (r == null) "Это не копия TeraTTS." else
            "Восстановлено: мест в книгах ${r.places}, цитат ${r.quotes}, слов словаря ${r.words}, прочих настроек ${r.other}. " +
                "Книги добавьте те же файлы — место найдётся само.", Toast.LENGTH_LONG).show()
    }

    /** The user's own shelf picture (a .9.png shelf, as AlReader's skins, or any picture of the wall). */
    private val shelfSkinLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null && !com.brahmadeo.supertonic.tts.utils.Skins.importShelf(this, uri))
            Toast.makeText(this, getString(R.string.skin_bad_picture), Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        com.brahmadeo.supertonic.tts.utils.ReadingTools.load(this)
        com.brahmadeo.supertonic.tts.utils.NoAutofill.apply(this)
        if (savedInstanceState == null) intent.getStringExtra(EXTRA_OPEN)?.let { openBook(it) }
        com.brahmadeo.supertonic.tts.bi.Bi.load(this)
        // the first time after the update: the days in a row counted by minutes and by the torch become one
        val app = applicationContext; if (savedInstanceState == null && isHome) Thread { try { com.brahmadeo.supertonic.tts.utils.GoalCoach.stats(app) } catch (e: Exception) { android.util.Log.w("Read", "streak: ${e.message}") } }.start()
        setContent {
            SupertonicTheme {
                com.brahmadeo.supertonic.tts.ui.UpdateDialogHost()
                com.brahmadeo.supertonic.tts.ui.CommonDictAskHost()
                com.brahmadeo.supertonic.tts.ui.art.WithOpener { if (isHome) Shell() else { com.brahmadeo.supertonic.tts.ui.AchPopHost(); Books(null) { catalogLauncher.launch(com.brahmadeo.supertonic.tts.catalog.CatalogActivity.intent(this)) } } }
            }
        }
    }

    /** The keys of the volume turn the pages of a story here too. */
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean = com.brahmadeo.supertonic.tts.ui.PageKeys.key(this, event) || super.dispatchKeyEvent(event)
    /** The words looked up go on to the common dictionary with ContexTAT. */
    override fun onStop() { super.onStop(); com.brahmadeo.supertonic.tts.utils.ContexLink.soon(this, force = true) }

    @Composable
    private fun Books(bottom: androidx.compose.ui.unit.Dp?, onCatalog: () -> Unit) = LibraryScreen(onBack = { leave() }, onOpenNew = { ebookPickerLauncher.launch(arrayOf("*/*")) }, onBookClick = { openBook(it.path) }, onTocClick = { openBook(it.path, toContents = true) }, bottom = bottom ?: 0.dp, onCatalog = onCatalog)

    /** EchoReaderTAT, 5.0: the app's first screen — four rooms of the library, and a bar with their doors. «Зал» has its own screens, one over another: then the bar goes away. */
    @Composable
    private fun Shell() {
        val act = this@EbookLibraryActivity; val scope = androidx.compose.runtime.rememberCoroutineScope()
        var tab by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(intent.getIntExtra(EXTRA_TAB, 0)) }
        val stack = androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("hall") }; var turns by remember { androidx.compose.runtime.mutableIntStateOf(0) }; val deep = tab == 0 && stack.value != "hall"
        com.brahmadeo.supertonic.tts.ui.AchPopHost(hold = tab == 0 && com.brahmadeo.supertonic.tts.read.reading(stack.value))
        // the system's «Back»: to the hall first, then out of the app
        androidx.activity.compose.BackHandler(enabled = !deep) { if (tab != 0) tab = 0 else leave() }
        val d = androidx.compose.ui.platform.LocalDensity.current; val bar = 74.dp + with(d) { androidx.compose.foundation.layout.WindowInsets.navigationBars.getBottom(d).toDp() }; val dive = remember { androidx.compose.animation.core.Animatable(0f) }
        var tools by remember { mutableStateOf(false) }; var interpreter by remember { mutableStateOf(false) }; if (interpreter) com.brahmadeo.supertonic.tts.bi.TranslationSheet(true, onDismiss = { interpreter = false })
        val holder = androidx.compose.runtime.saveable.rememberSaveableStateHolder(); val live = com.brahmadeo.supertonic.tts.ui.art.rememberLive()
        androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Box(Modifier.fillMaxSize()) {
            androidx.compose.animation.AnimatedContent(tab, transitionSpec = {
                // the rooms stand side by side: one goes to the left or to the right of the last
                val way = if (targetState > initialState) 1 else -1
                if (!live) (androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None)
                else ((fadeIn(tween(240, 40)) + slideInHorizontally(tween(320, easing = com.brahmadeo.supertonic.tts.ui.theme.Motion.EaseOut)) { way * it / 7 }) togetherWith (fadeOut(tween(160)) + slideOutHorizontally(tween(320, easing = com.brahmadeo.supertonic.tts.ui.theme.Motion.EaseOut)) { -way * it / 10 }))
            }, label = "room", modifier = Modifier.fillMaxSize()) { t -> holder.SaveableStateProvider(t) { when (t) {
                0 -> com.brahmadeo.supertonic.tts.read.ReadScreens(stack, resumeTick.intValue + turns, { turns++ }, onLeave = { stack.value = "hall" }, onListen = { s -> scope.launch { com.brahmadeo.supertonic.tts.read.storyBook(act, s)?.let { openBook(it) } } }, onPick = { ebookPickerLauncher.launch(arrayOf("*/*")) }) { nav, n ->
                    com.brahmadeo.supertonic.tts.read.HallScreen(nav, n, home = true, bottom = bar, dive = dive) {
                        Box { com.brahmadeo.supertonic.tts.read.GlassTool(Icons.Default.MoreVert, "Ещё") { tools = true }
                            DropdownMenu(expanded = tools, onDismissRequest = { tools = false }) {
                                DropdownMenuItem(text = { Text("Гирлянда года") }, leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) }, onClick = { tools = false; startActivity(com.brahmadeo.supertonic.tts.ui.YearActivity.intent(act)) })
                                if (com.brahmadeo.supertonic.tts.read.HookWidget.canPin(act)) DropdownMenuItem(text = { Text("Виджет на главный экран") }, leadingIcon = { Icon(Icons.Default.Widgets, contentDescription = null) }, onClick = { tools = false
                                    if (!com.brahmadeo.supertonic.tts.read.HookWidget.pin(act)) android.widget.Toast.makeText(act, "Удерживайте пустое место на главном экране и выберите «Виджеты»", android.widget.Toast.LENGTH_LONG).show() })
                                DropdownMenuItem(text = { Text("Перевод и слова") }, leadingIcon = { Icon(Icons.Default.Translate, contentDescription = null) }, onClick = { tools = false; interpreter = true })
                                DropdownMenuItem(text = { Text("Свой текст") }, leadingIcon = { Icon(Icons.Default.EditNote, contentDescription = null) }, onClick = { tools = false; setResult(RESULT_CANCELED); finish() })
                                DropdownMenuItem(text = { Text("Справка") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null) }, onClick = { tools = false; startActivity(com.brahmadeo.supertonic.tts.bi.HelpActivity.intent(act)) })
                                DropdownMenuItem(text = { Text(getString(R.string.lexicon_title)) }, leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) }, onClick = { tools = false; startActivity(Intent(act, LexiconActivity::class.java)) })
                            } } } }
                1 -> Box(Modifier.padding(bottom = bar)) { Books(0.dp) { tab = 2 } }
                2 -> Box(Modifier.padding(bottom = bar)) { com.brahmadeo.supertonic.tts.catalog.CatalogScreen(onBack = null, onOpen = { openBook(it) }, onTest = { stack.value = "hall\ntest"; tab = 0 }, onStory = { stack.value = "hall\nstory:${it.id}"; tab = 0 }) }
                else -> Box(Modifier.padding(bottom = bar)) { LearnScreen(0, onBack = null) }
            } } }
            // the bar goes down when one goes into a book or into another screen of the hall
            val shown by androidx.compose.animation.core.animateFloatAsState(if (deep) 0f else 1f, tween(260, easing = com.brahmadeo.supertonic.tts.ui.theme.Motion.EaseOut), label = "bar")
            if (shown > 0f) com.brahmadeo.supertonic.tts.ui.art.HomeBar(DOORS, tab, { tab = it }, Modifier.align(Alignment.BottomCenter).graphicsLayer { translationY = size.height * (1f - shown * (1f - dive.value)) })
        } }
    }

    private fun openBook(path: String, toContents: Boolean = false) {
        val intent = Intent(this, EbookOutlineActivity::class.java).apply {
            putExtra(EbookOutlineActivity.EXTRA_URI, path)
            // a book read before opens at its place, as in reading apps; the list icon — its contents
            putExtra(EbookOutlineActivity.EXTRA_CONTINUE, !toContents)
        }
        ebookOutlineLauncher.launch(intent)
    }

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
    @Composable
    fun LibraryScreen(
        onBack: () -> Unit,
        onOpenNew: () -> Unit,
        onBookClick: (RecentBook) -> Unit,
        onTocClick: (RecentBook) -> Unit = {},
        bottom: androidx.compose.ui.unit.Dp = 0.dp,
        onCatalog: () -> Unit = {}
    ) {
        var recentBooks by remember { mutableStateOf(EbookManager.getRecentBooks(this@EbookLibraryActivity)) }
        // back in the library (from a book, the contents, a new book): the list and places as they are now
        val tick = resumeTick.intValue
        LaunchedEffect(tick) { recentBooks = EbookManager.getRecentBooks(this@EbookLibraryActivity) }
        // the book whose menu is open, the one being renamed, the one asked about deleting
        var menuFor by remember { mutableStateOf<String?>(null) }
        var renaming by remember { mutableStateOf<RecentBook?>(null) }
        var deleting by remember { mutableStateOf<RecentBook?>(null) }
        val ctx = this@EbookLibraryActivity
        val untitled = getString(R.string.library_untitled)
        fun titleOf(book: RecentBook) = EbookManager.displayTitle(ctx, book) ?: untitled
        var extra by remember { mutableStateOf<String?>(null) }
        var interpreter by remember { mutableStateOf(false) }
        if (interpreter) com.brahmadeo.supertonic.tts.bi.TranslationSheet(true, onDismiss = { interpreter = false })
        extra?.let { page ->
            com.brahmadeo.supertonic.tts.ui.ReaderExtras(page,
                remember(recentBooks) { recentBooks.associate { java.io.File(it.path).name to titleOf(it) } },
                { resumeTick.intValue++ }, { extra = null })
        }
        // a list or a shelf of covers (the button above switches, the choice is kept)
        var view by remember { mutableStateOf(com.brahmadeo.supertonic.tts.ui.LibraryView.get(ctx)) }
        // EchoReaderTAT: the reader's folders: the one open (null — all the books), the book being put into one
        val folders = com.brahmadeo.supertonic.tts.utils.BookFolders
        var folderNames by remember(tick) { mutableStateOf(folders.all(ctx)) }
        var folder by remember { mutableStateOf<String?>(null) }
        var moving by remember { mutableStateOf<RecentBook?>(null) }
        // EchoReaderTAT: a book looked for by its name; «+» — the ways a book comes here
        var seek by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
        var adding by remember { mutableStateOf(false) }
        val voiced = remember(tick) { com.brahmadeo.supertonic.tts.utils.AssetManager.isReady(ctx) }
        val inFolder = remember(recentBooks, folder, folderNames, moving, seek) { val f = folder?.takeIf { it in folderNames }; val q = seek?.trim().orEmpty()
            (if (f == null) recentBooks else recentBooks.filter { folders.of(ctx, it.path) == f }).let { l -> if (q.isEmpty()) l else l.filter { titleOf(it).contains(q, true) } } }
        val known = remember(tick) { com.brahmadeo.supertonic.tts.read.ReadStore.known(ctx) }
        fun paste() { setResult(RESULT_CANCELED); finish() }
        if (adding) androidx.compose.material3.ModalBottomSheet(onDismissRequest = { adding = false }) { com.brahmadeo.supertonic.tts.ui.AddWays(
            onCatalog = { adding = false; onCatalog() }, onFile = { adding = false; onOpenNew() }, onPaste = { adding = false; paste() }, modifier = Modifier.padding(bottom = 28.dp)) }
        moving?.let { book ->
            com.brahmadeo.supertonic.tts.ui.FolderDialog(titleOf(book), folderNames, folders.of(ctx, book.path),
                onPick = { folders.put(ctx, book.path, it); moving = null },
                onNew = { n -> folders.add(ctx, n)?.let { folders.put(ctx, book.path, it); folderNames = folders.all(ctx) }; moving = null },
                onDismiss = { moving = null })
        }
        val folderRow: @Composable () -> Unit = {
            com.brahmadeo.supertonic.tts.ui.FolderRow(folderNames, folder?.takeIf { it in folderNames },
                onPick = { folder = it },
                onNew = { n -> folder = folders.add(ctx, n); folderNames = folders.all(ctx) },
                onRename = { old, new -> folders.rename(ctx, old, new); folderNames = folders.all(ctx); folder = new.trim().take(40).takeIf { it in folderNames } ?: folder },
                onRemove = { folders.remove(ctx, it); folderNames = folders.all(ctx); folder = null })
        }
        // books in the user's folder not in the library yet: offered once
        val bf = com.brahmadeo.supertonic.tts.utils.BookFolder
        var found by remember { mutableStateOf<List<com.brahmadeo.supertonic.tts.utils.BookFolder.Found>>(emptyList()) }
        val fTick = folderTick.intValue
        LaunchedEffect(tick, fTick) {
            found = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { bf.scan(ctx) }
        }
        if (found.isNotEmpty()) {
            val chosen = remember(found) { androidx.compose.runtime.mutableStateListOf<Boolean>().apply { repeat(found.size) { add(true) } } }
            AlertDialog(
                onDismissRequest = { },
                title = { Text(getString(R.string.folder_new_books, bf.label(ctx) ?: "")) },
                text = {
                    LazyColumn(modifier = Modifier.height(300.dp)) {
                        items(found.size) { i ->
                            Row(verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.combinedClickable(onClick = { chosen[i] = !chosen[i] })) {
                                androidx.compose.material3.Checkbox(checked = chosen[i], onCheckedChange = { chosen[i] = it })
                                Text(found[i].name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val add = found.filterIndexed { i, _ -> chosen[i] }
                        // the ones not wanted are not offered again; the wanted ones — once in the library
                        bf.markSeen(ctx, found.filterIndexed { i, _ -> !chosen[i] })
                        found = emptyList()
                        if (add.isNotEmpty()) {
                            Toast.makeText(ctx, getString(R.string.folder_adding, add.size), Toast.LENGTH_SHORT).show()
                            uiScope.launch { folderFailed = addFromFolder(add) ; recentBooks = EbookManager.getRecentBooks(ctx) }
                        }
                    }) { Text(getString(R.string.folder_add)) }
                },
                dismissButton = {
                    TextButton(onClick = { bf.markSeen(ctx, found); found = emptyList() }) { Text(getString(R.string.folder_skip)) }
                }
            )
        }

        // 2.07: books from the folder that could not be added: said, and tried again on a tap
        val failed = folderFailed
        if (failed.isNotEmpty()) {
            AlertDialog(
                onDismissRequest = { folderFailed = emptyList() },
                title = { Text(getString(R.string.folder_failed_title, failed.size)) },
                text = {
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(failed.size) { i -> Text(failed[i].name, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        folderFailed = emptyList()
                        uiScope.launch { folderFailed = addFromFolder(failed); recentBooks = EbookManager.getRecentBooks(ctx) }
                    }) { Text(getString(R.string.folder_retry)) }
                },
                dismissButton = { TextButton(onClick = { folderFailed = emptyList() }) { Text(getString(R.string.cancel_action)) } }
            )
        }

        // 3.5: the automatic copy is offered once, when there is something to keep
        var askCopy by remember(tick) { mutableStateOf(com.brahmadeo.supertonic.tts.utils.AutoBackup.ask(ctx)) }
        if (askCopy && found.isEmpty() && failed.isEmpty()) {
            fun answer(on: Boolean) {
                com.brahmadeo.supertonic.tts.utils.AutoBackup.setOn(ctx, on)
                askCopy = false
                if (on) com.brahmadeo.supertonic.tts.utils.AutoBackup.maybe(ctx)
            }
            AlertDialog(
                onDismissRequest = { },
                title = { Text(getString(R.string.auto_copy_title)) },
                text = { Text(getString(R.string.auto_copy_ask)) },
                confirmButton = { TextButton(onClick = { answer(true) }) { Text(getString(R.string.auto_copy_yes)) } },
                dismissButton = { TextButton(onClick = { answer(false) }) { Text(getString(R.string.auto_copy_no)) } }
            )
        }

        renaming?.let { book ->
            var name by remember(book.path) { mutableStateOf(EbookManager.displayTitle(ctx, book) ?: "") }
            AlertDialog(
                onDismissRequest = { renaming = null },
                title = { Text(getString(R.string.library_rename)) },
                text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
                confirmButton = {
                    TextButton(enabled = name.isNotBlank(), onClick = {
                        EbookManager.renameBook(ctx, book.path, name)
                        recentBooks = EbookManager.getRecentBooks(ctx)
                        renaming = null
                    }) { Text(getString(R.string.ok)) }
                },
                dismissButton = { TextButton(onClick = { renaming = null }) { Text(getString(R.string.cancel_action)) } }
            )
        }
        deleting?.let { book ->
            AlertDialog(
                onDismissRequest = { deleting = null },
                title = { Text(getString(R.string.library_delete_title)) },
                text = { Text(getString(R.string.library_delete_message, titleOf(book))) },
                confirmButton = {
                    TextButton(onClick = {
                        EbookManager.removeBook(ctx, book.path)
                        recentBooks = EbookManager.getRecentBooks(ctx)
                        deleting = null
                    }) { Text(getString(R.string.delete)) }
                },
                dismissButton = { TextButton(onClick = { deleting = null }) { Text(getString(R.string.cancel_action)) } }
            )
        }

        com.brahmadeo.supertonic.tts.ui.art.RoomPage(com.brahmadeo.supertonic.tts.ui.art.HEARTH, if (isHome) "Книги" else getString(R.string.library_title), if (recentBooks.isEmpty()) "Ваша полка пока пуста" else com.brahmadeo.supertonic.tts.read.form(recentBooks.size, "книга", "книги", "книг") + " на вашей полке",
            onBack = if (isHome) null else onBack,
            tools = {
                        if (recentBooks.size > 5) com.brahmadeo.supertonic.tts.read.GlassTool(if (seek == null) Icons.Default.Search else Icons.Default.Close, if (seek == null) "Найти книгу" else "Закрыть поиск") { seek = if (seek == null) "" else null }
                        // (from another screen of the app: «Учёба» has no door of its own there)
                        if (!isHome) com.brahmadeo.supertonic.tts.read.GlassTool(Icons.Default.School, "Учёба: карточки и прогресс") { startActivity(android.content.Intent(ctx, com.brahmadeo.supertonic.tts.LearnActivity::class.java)) }
                        // …and everything else by its name in one menu (there were six pictures without a word)
                        var menu by remember { mutableStateOf(false) }; var part by remember { mutableStateOf("") }
                        val shelf = view == com.brahmadeo.supertonic.tts.ui.LibraryView.SHELF
                        Box {
                            com.brahmadeo.supertonic.tts.read.GlassTool(Icons.Default.MoreVert, "Ещё") { part = ""; menu = true }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) { when (part) {
                                "" -> {
                                    DropdownMenuItem(text = { Text(getString(if (shelf) R.string.library_view_list else R.string.library_view_shelf)) },
                                        leadingIcon = { Icon(if (shelf) Icons.Default.ViewAgenda else Icons.Default.GridView, contentDescription = null) }, onClick = {
                                            menu = false
                                            view = if (shelf) com.brahmadeo.supertonic.tts.ui.LibraryView.LIST else com.brahmadeo.supertonic.tts.ui.LibraryView.SHELF
                                            com.brahmadeo.supertonic.tts.ui.LibraryView.set(ctx, view)
                                        })
                                    // the shelf's look: the user's own skin or the app's wood
                                    if (shelf) DropdownMenuItem(text = { Text(getString(R.string.shelf_skin)) }, leadingIcon = { Icon(Icons.Default.Palette, contentDescription = null) }, onClick = { part = "skin" })
                                    // the folder looked through for new books (Download, the card…)
                                    DropdownMenuItem(text = { Text(getString(R.string.folder_title)) }, leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
                                        onClick = { if (bf.folder(ctx) == null) { menu = false; folderLauncher.launch(null) } else part = "folder" })
                                    androidx.compose.material3.HorizontalDivider()
                                    for (page in listOf("Все цитаты", "Статистика", "Что пропускать", "Синхронизация"))
                                        DropdownMenuItem(text = { Text(page) }, onClick = { menu = false; extra = page })
                                    // 2.41: the reading copy — to another phone or just to keep
                                    DropdownMenuItem(text = { Text("Копия чтения") }, leadingIcon = { Icon(Icons.Default.SettingsBackupRestore, contentDescription = null) }, onClick = { part = "copy" })
                                    androidx.compose.material3.HorizontalDivider()
                                    // your own text (the old main screen) and the settings
                                    if (!isHome) DropdownMenuItem(text = { Text(getString(R.string.library_paste_text)) }, leadingIcon = { Icon(androidx.compose.material.icons.Icons.Default.EditNote, contentDescription = null) },
                                        onClick = { menu = false; setResult(RESULT_CANCELED); finish() })
                                    DropdownMenuItem(text = { Text("Перевод и слова") }, leadingIcon = { Icon(Icons.Default.Translate, contentDescription = null) }, onClick = { menu = false; interpreter = true })
                                    DropdownMenuItem(text = { Text("Справка") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null) }, onClick = { menu = false; startActivity(com.brahmadeo.supertonic.tts.bi.HelpActivity.intent(ctx)) })
                                    DropdownMenuItem(text = { Text(getString(R.string.lexicon_title)) }, leadingIcon = { Icon(androidx.compose.material.icons.Icons.Default.Settings, contentDescription = null) },
                                        onClick = { menu = false; startActivity(Intent(this@EbookLibraryActivity, LexiconActivity::class.java)) })
                                }
                                "skin" -> {
                                    DropdownMenuItem(text = { Text(getString(R.string.shelf_skin_pick)) },
                                        onClick = { menu = false; shelfSkinLauncher.launch(arrayOf("image/*")) })
                                    if (com.brahmadeo.supertonic.tts.utils.Skins.version.intValue >= 0 && com.brahmadeo.supertonic.tts.utils.Skins.hasShelf(ctx))
                                        DropdownMenuItem(text = { Text(getString(R.string.shelf_skin_default)) },
                                            onClick = { menu = false; com.brahmadeo.supertonic.tts.utils.Skins.removeShelf(ctx) })
                                }
                                "folder" -> {
                                    Text(getString(R.string.folder_watching, bf.label(ctx) ?: ""), style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                                    DropdownMenuItem(text = { Text(getString(R.string.folder_other)) },
                                        onClick = { menu = false; folderLauncher.launch(null) })
                                    DropdownMenuItem(text = { Text(getString(R.string.folder_stop)) },
                                        onClick = { menu = false; bf.clear(ctx); folderTick.intValue++ })
                                }
                                "copy" -> {
                                    Text("Места в книгах, цитаты и заметки, голоса книг, ударения, словарь, статистика", style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                                    DropdownMenuItem(text = { Text("Сохранить копию…") }, onClick = {
                                        menu = false
                                        backupSave.launch("TeraTTS-копия-" + java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()) + ".json")
                                    })
                                    DropdownMenuItem(text = { Text("Восстановить из копии…") }, onClick = {
                                        menu = false
                                        backupOpen.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*"))
                                    })
                                    // 3.5: by itself, once a day, into Download/TeraTTS
                                    val auto = com.brahmadeo.supertonic.tts.utils.AutoBackup
                                    if (auto.available()) {
                                        var autoOn by remember { mutableStateOf(auto.on(ctx)) }
                                        fun toggle() {
                                            autoOn = !autoOn
                                            auto.setOn(ctx, autoOn)
                                            askCopy = false
                                            if (autoOn) auto.maybe(ctx)
                                        }
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(getString(R.string.auto_copy_title))
                                                    val at = auto.lastAt(ctx)
                                                    Text(when {
                                                        !autoOn -> getString(R.string.auto_copy_off)
                                                        auto.failed(ctx) -> getString(R.string.auto_copy_failed)
                                                        at == 0L -> getString(R.string.auto_copy_where)
                                                        else -> getString(R.string.auto_copy_last, java.text.DateFormat.getDateTimeInstance(
                                                            java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(at)))
                                                    }, style = MaterialTheme.typography.labelSmall)
                                                }
                                            },
                                            trailingIcon = { androidx.compose.material3.Checkbox(checked = autoOn, onCheckedChange = { toggle() }) },
                                            onClick = { toggle() })
                                    }
                                }
                            } }
                        }
            }
        ) { Box(Modifier.fillMaxSize()) { val paddingValues = PaddingValues(0.dp)
            val home: (@Composable () -> Unit)? = if (!isHome) null else ({
                var latest by remember(recentBooks, tick) { mutableStateOf<RecentBook?>(null) }
                LaunchedEffect(recentBooks, tick) {
                    val snapshot = recentBooks
                    latest = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        snapshot.mapNotNull { book ->
                            val file = java.io.File(book.path)
                            val pos = com.brahmadeo.supertonic.tts.utils.BookPositions.get(ctx, file.name)
                            if (pos != null && file.isFile) book to pos.time else null
                        }.maxByOrNull { it.second }?.first
                    }
                }
                val last = latest
                com.brahmadeo.supertonic.tts.ui.LibraryActions(
                    empty = recentBooks.isEmpty(),
                    last = last,
                    title = last?.let { titleOf(it) },
                    tick = tick,
                    onResume = { if (last != null) onBookClick(last) },
                    onCatalog = onCatalog,
                    onOpen = onOpenNew,
                    onPaste = { paste() },
                    voiced = voiced,
                    onVoice = { if (voiced) startActivity(Intent(ctx, LexiconActivity::class.java).putExtra("page", "voice")) else startActivity(MainActivity.voice(ctx)) }
                )
            })
            if (recentBooks.isEmpty() && home != null) {
                LazyColumn(Modifier.fillMaxSize().padding(paddingValues)) { item { home() } }
            } else if (recentBooks.isEmpty()) {
                // EchoReaderTAT: no books of one's own yet — there is what to read all the same
                Column(Modifier.fillMaxSize().padding(paddingValues)) {
                    Text("Добавить книгу", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 4.dp))
                    com.brahmadeo.supertonic.tts.ui.AddWays(onCatalog = onCatalog, onFile = onOpenNew, onPaste = { paste() })
                }
            } else if (view == com.brahmadeo.supertonic.tts.ui.LibraryView.SHELF) {
                com.brahmadeo.supertonic.tts.ui.BookShelf(
                    books = inFolder,
                    titleOf = { titleOf(it) },
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    onOpen = onBookClick,
                    onToc = onTocClick,
                    onRename = { renaming = it },
                    onDelete = { deleting = it },
                    labels = com.brahmadeo.supertonic.tts.ui.ShelfLabels(getString(R.string.player_toc),
                        getString(R.string.library_rename), getString(R.string.delete)),
                    refresh = tick,
                    onFolder = { moving = it },
                    header = { androidx.compose.material3.Surface { Column { home?.invoke(); folderRow() } } }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    val q = seek
                    if (q != null) item { val f = remember { androidx.compose.ui.focus.FocusRequester() }
                        OutlinedTextField(q, { seek = it }, placeholder = { Text("Название книги") }, singleLine = true, leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(f)); LaunchedEffect(Unit) { try { f.requestFocus() } catch (_: Exception) { } } }
                    else if (home != null) item { home() }
                    // EchoReaderTAT: no wish to read today? Just one minute (the hardest part is to start)
                    recentBooks.firstOrNull()?.takeIf { q == null }?.let { last ->
                        item {
                            // (only two numbers from the settings: nothing slow on the screen's thread)
                            val today = remember(tick) { com.brahmadeo.supertonic.tts.utils.GoalCoach.minutesOn(ctx, java.time.LocalDate.now()) }
                            val goal = remember(tick) { com.brahmadeo.supertonic.tts.Cards.goal(ctx) }
                            // (one who reads in episodes has a small step of his own: the next room)
                            if (today < goal && !com.brahmadeo.supertonic.tts.read.ReadStore.started(ctx)) com.brahmadeo.supertonic.tts.ui.OneMinuteCard(
                                title = titleOf(last),
                                line = if (today == 0) "Цель на сегодня — $goal мин. Начните с одной." else "Сегодня $today из $goal мин — ещё чуть-чуть.",
                                onGo = {
                                    com.brahmadeo.supertonic.tts.utils.OneMinute.start(ctx, 1)
                                    onBookClick(last)
                                })
                        }
                    }
                    item { folderRow() }
                    if (inFolder.isEmpty()) item { Text(if (q != null) "Такой книги здесь нет." else "Папка пока пуста. Откройте меню книги и выберите «В папку…».", style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) }
                    items(inFolder, key = { it.path }) { book ->
                        com.brahmadeo.supertonic.tts.ui.BookRow(book, titleOf(book), tick, known, counting, onOpen = { onBookClick(book) }, onHold = { menuFor = book.path }) {
                            Box {
                                IconButton(onClick = { menuFor = book.path }) { Icon(Icons.Default.MoreVert, contentDescription = getString(R.string.library_actions), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                                DropdownMenu(expanded = menuFor == book.path, onDismissRequest = { menuFor = null }) {
                                    DropdownMenuItem(text = { Text(getString(R.string.player_toc)) }, leadingIcon = { Icon(Icons.Default.Toc, contentDescription = null) }, onClick = { menuFor = null; onTocClick(book) })
                                    // EchoReaderTAT: the book's funny achievements
                                    DropdownMenuItem(text = { Text("Медали книги") }, onClick = { menuFor = null; startActivity(android.content.Intent(ctx, com.brahmadeo.supertonic.tts.LearnActivity::class.java).putExtra("tab", 2)) })
                                    DropdownMenuItem(text = { Text("В папку…") }, onClick = { menuFor = null; moving = book })
                                    DropdownMenuItem(text = { Text(getString(R.string.library_rename)) }, onClick = { menuFor = null; renaming = book })
                                    DropdownMenuItem(text = { Text(getString(R.string.delete)) }, onClick = { menuFor = null; deleting = book })
                                }
                            }
                        }
                    }
                }
            }
            if (recentBooks.isNotEmpty()) FloatingActionButton(onClick = { adding = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp), containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) { Icon(Icons.Default.Add, contentDescription = "Добавить книгу") }
        } }
    }
}
