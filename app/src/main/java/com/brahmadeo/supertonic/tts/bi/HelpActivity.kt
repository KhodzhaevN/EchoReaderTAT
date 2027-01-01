package com.brahmadeo.supertonic.tts.bi

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.brahmadeo.supertonic.tts.ui.theme.SupertonicTheme

/** EchoReaderTAT, «Справка»: the questions a new reader has, each answered in a few lines. */
class HelpActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(com.brahmadeo.supertonic.tts.utils.AppLanguage.wrap(newBase))
    companion object { fun intent(c: Context) = Intent(c, HelpActivity::class.java) }
    override fun onCreate(savedInstanceState: Bundle?) { enableEdgeToEdge(); super.onCreate(savedInstanceState); setContent { SupertonicTheme { HelpScreen { finish() } } } }
}

internal class Help(val ask: String, val answer: String)
internal val HELP = listOf(
    Help("Как перевести слово или фразу", "Коснитесь слова: внизу появится карточка со значением, которое подходит именно к этой фразе, и с разбором грамматики. Коснитесь другого слова, и карточка сменится.\n\nУдерживайте фразу: откроется её перевод целиком. Оттуда же её можно повторить, сохранить, отправить или спросить о ней ИИ."),
    Help("Что написано над словами", "Это перевод слова, которое вы вряд ли знаете, именно в этой фразе. Слова подбираются по вашему запасу.\n\nПосле трёх встреч подсказка закрывается полоской: коснитесь слова и выберите, что оно значит. Ещё две встречи, и она исчезает: слово вы уже узнаёте сами. Забытому слову подсказка возвращается.\n\nВключить, убрать или сделать чаще: меню библиотеки, «Перевод и слова». В сериях то же самое под кнопкой «Aa»."),
    Help("Что подчёркнуто пунктиром", "Это фразовый глагол или устойчивое выражение: слова, которые вместе значат не то, что по отдельности. Give это «давать», а give up это «сдаться». Пунктир стоит и тогда, когда слова разорваны: «He picked it up».\n\nКоснитесь любого из слов: карточка покажет значение всего выражения в этой фразе. Знаете его, нажмите «Ещё», «Знаю это выражение», и пунктир исчезнет.\n\nУбрать отметки или отмечать все подряд: меню библиотеки, «Перевод и слова». Главные фразовые глаголы с упражнением лежат в «Учёбе», раздел «Слова»."),
    Help("Кто этот герой", "Коснитесь имени в тексте. Карточка покажет, где герой появился, что о нём сказано и где он был в последний раз. Всё это только из прочитанного: чего вы ещё не знаете, там не будет.\n\nКоснитесь фразы в карточке, чтобы перевести её."),
    Help("Как включить перевод под абзацем", "На странице чтения коснитесь пустого места, чтобы появились кнопки, и нажмите значок перевода. Удерживайте этот значок, чтобы выбрать: показывать перевод всегда или закрывать до касания.\n\nПеревод бывает только в ленте. Если включены страницы, на время перевода текст станет лентой."),
    Help("Пропали кнопки на странице", "Коснитесь поля, промежутка между абзацами или строчки с процентами внизу справа. Ещё одно касание уберёт кнопки.\n\nЕсли удобнее, чтобы касание текста показывало кнопки, а слово переводилось двойным, выключите «Переводить слово одним касанием» в настройках перевода."),
    Help("Где взять книги", "Комната «Каталог»: больше 1300 книг на английском, у которых в России истекли права. Для каждой посчитано, сколько слов вы знаете. Над списком уровни от A1 до C2 и жанры, их можно сочетать: жанры сужают список («Детективы» и «Рассказы» вместе), уровни складываются. Если книги там нет, поиск продолжится в Project Gutenberg.\n\nСвой файл добавляется в комнате «Книги», кнопка «+»: EPUB, FB2, FB3, PDF, TXT, а ещё субтитры SRT, VTT и ASS. Субтитры превращаются в обычный текст: фразы склеены, время убрано."),
    Help("Что значит «знакомо 93 % слов»", "Программа берёт ваш запас слов и считает, какая часть текста в него попадает. Для чтения без усилий нужно около 98 %, а с переводом под рукой хватает 90 %.\n\nЗапас определяет проверка: в зале, под полкой с историями. Она занимает полторы минуты. Потом число уточняется само, пока вы читаете истории."),
    Help("Как слушать книгу", "Нажмите динамик на панели чтения. Первый раз программа предложит скачать голос, дальше он работает без интернета.\n\nПока голос читает, звучащее предложение подсвечено и в книге, и в переводе. Коснитесь слова, и голос подождёт. Кнопка повтора на панели гоняет одну фразу по кругу, второе нажатие делает её медленнее. Таймер сна и скорость в шестерёнке."),
    Help("Как учить слова", "Нажмите «В словарик» в карточке слова. Слово вместе с фразой попадёт в «Учёбу», последнюю комнату внизу экрана: карточки покажут его сегодня, завтра, через 3, 7, 14, 30 и 60 дней.\n\nВ «Словах» всё можно найти, исправить, удалить и выгрузить таблицей для Anki. Если установлен ContexTAT, словарь у них общий."),
    Help("Кто переводит и что уходит в интернет", "Значение слова берётся из словаря внутри программы, без интернета. Чтобы выбрать подходящее значение и перевести фразу или абзац, нужен переводчик.\n\nПо умолчанию предложения уходят в Google, а без сети переводит сам телефон. Не хотите ничего отправлять, выберите «Только телефон». Можно подключить DeepL, Яндекс или ИИ по своему ключу. Ключи хранятся только в телефоне и не попадают в резервную копию."),
    Help("Картинки движутся. Можно остановить?", "Огонь, снег за окном и блеск обложек живут, только пока экран включён и программа перед глазами. Если на телефоне включена экономия заряда или отключены анимации, всё замирает само.\n\nВыключатель «Живые картинки»: меню «Ещё» в зале, «Настройки», «Оформление». Ночной зал виден в тёмной теме, дневной в светлой: её выбирают там же."),
    Help("История под вас", "Это одна из дверей зала. Выберите жанр и, если хочется, напишите, о чём история. ИИ сочинит рассказ с вашими словами из словарика, а программа посчитает, сколько слов в нём вы знаете, и попросит написать проще, если вышло трудно. Нужен ключ ИИ."),
    Help("Зачем нужен ИИ и где взять ключ", "ИИ объясняет, что во фразе трудного, разбирает грамматику, пересказывает проще и отвечает на ваш вопрос. Остальное работает без него.\n\nКлюч выдаёт сайт сервиса: DeepSeek платный, у OpenRouter есть бесплатные модели с дневным ограничением. Ключ вводится в настройках перевода. Фраза и абзац вокруг неё уходят в выбранный сервис."),
    Help("Как настроить страницу", "Кнопка «Аа»: бумага, размер, свой шрифт из файла TTF или OTF, поля, расстояние между строк, яркость, лента или страницы. Там же «чтение глазами»: всё, кроме звучащей фразы, становится бледнее.\n\nПока вы читаете глазами, страницу листают кнопки громкости. Не нужно, выключите там же."),
    Help("Как перенести всё на другой телефон", "Меню библиотеки, «Копия чтения», «Сохранить копию». В копии места в книгах, слова, карточки, настройки перевода без ключей. Сами книги добавьте теми же файлами или снова из каталога: место найдётся само."),
    Help("Русские книги", "Читаются как раньше: голоса по ролям, ударения, словари ударений. Двойное касание слова открывает ударение, удержание фразы показывает, кто её говорит."))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HelpScreen(onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme; var open by rememberSaveable { mutableStateOf<String?>(null) }
    Scaffold(topBar = { TopAppBar(title = { Text("Справка") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") } }) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            items(HELP, key = { it.ask }) { h -> val on = open == h.ask
                Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().clickable(onClickLabel = if (on) "Свернуть" else "Развернуть") { open = if (on) null else h.ask }) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { Text(h.ask, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(end = 12.dp)); Icon(if (on) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, contentDescription = null, tint = cs.onSurfaceVariant) }
                    if (on) Text(h.answer, style = MaterialTheme.typography.bodyLarge, color = cs.onSurface, modifier = Modifier.padding(start = 20.dp, end = 28.dp, bottom = 18.dp))
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.6f)) } } }
    }
}
