# TeraTTS for Android — компоненты и лицензии

- Приложение: форк Supertonic TTS (DevGitPit → davnozdu), GPL-3.0. Изменения TeraTTS — тоже GPL-3.0.
- Голосовая модель TeraTTSv2 (TeraSpace) — не входит в APK, скачивается при первом запуске
  с Hugging Face (TeraSpace/TeraTTSv2, зафиксированная версия). Права — у авторов модели.
- Голоса Supertonic 3 (Supertone, OpenRAIL-M) — скачиваются с Hugging Face при первом запуске.
- Разрешатель омографов silero-stress v1.5 (Silero Team, MIT) — app/src/main/assets/homosolver,
  сконвертирован в ONNX.
- Разрешатель омографов RUAccent turbo3.1 (ruaccent/accentuator, Den4ikAI, MIT) — по желанию
  (настройка «Омографы по RUAccent»), скачивается с выпуска models-ruaccent-v1 этого репозитория;
  модель сжата до 8 бит, словарь омографов и токенизатор — из пакета RUAccent.
- Словари ударений автора форка — на основе RUAccent (MIT) / словаря Зализняка.
- Голос «Малёк Ванёк» (Tiny Vanya, region23/tiny-vanya v0.4.12; основан на tiny-voca, n4ze3m) — не входит
  в APK, скачивается при выборе с выпуска models-vanya-v1 этого репозитория (графы ONNX сжаты до 8 бит,
  таблица произношений). Код — Apache-2.0; веса и таблица ударений — лицензия Dialogs OpenRAIL: использовать
  можно, в том числе в продукте, с ограничениями её раздела 2 (они переходят ко всем, кому передаётся модель);
  тексты лицензий приложены к выпуску. Словарь «ё» — RUAccent (MIT).
- eSpeak NG 1.52.0 (GPL-3.0) — libespeak-ng.so, собирается из исходников при сборке APK
  (tools/vanya/build-espeak-android.sh); его русские данные скачиваются вместе с голосом «Малёк Ванёк».
- Шрифты Alegreya и Alegreya Sans (Huerta Tipográfica, SIL Open Font License 1.1) — app/src/main/res/font: заголовки, страницы книг и весь
  интерфейс. Оставлены нужные буквы, выровнена высота строки (tools/art/fonts.py); тексты лицензий — app/src/main/assets/licenses/Alegreya-OFL.txt
  и AlegreyaSans-OFL.txt.
- Шрифты PT Serif и PT Sans (ParaType, SIL Open Font License 1.1) — app/src/main/res/font, настройка
  «Встроенный шрифт» в «Аа»; текст лицензии — app/src/main/assets/licenses/PT-OFL.txt.
- Таблица форм слов для словарей без интернета (app/src/main/assets/dict/lemmas.bin, делает tools/gen_lemmas.py) — из словаря
  OpenCorpora (opencorpora.org, CC BY-SA 3.0; через pymorphy3, MIT), отобраны слова из списка wordfreq (CC BY-SA 4.0).
  Сама таблица — CC BY-SA 4.0.
- Быстрый Pocket: библиотеки ptts (Phonon, gradium-ai/xn-ptts) и xn (Laurent Mazare), MIT/Apache-2.0, с небольшими
  дополнениями — rust-pocketq/vendor.
- Рисунки на медалях (app/src/main/assets/ach/icons.txt) — game-icons.net, CC BY 3.0 (creativecommons.org/licenses/by/3.0).
  Авторы: Lorc, Delapouite, Skoll, John Colburn, Caro Asercion и другие. Взяты только контуры, координаты округлены.
- Частоты и формы слов (app/src/main/assets/read/ranks.txt) — по wordfreq (CC BY-SA 4.0) и таблицам форм spaCy (MIT); сам список — CC BY-SA 4.0.
- Истории (app/src/main/assets/read/stories) — «Последний автобус», «Лифт едет вниз», «Ночной поезд» и «Требование 17» написаны для приложения, остальные пересказаны
  по произведениям, перешедшим в общественное достояние: Саки, О. Генри, У. У. Джейкобс, О. Уайльд, А. Конан Дойл, Р. Коннелл, Б. Стокер, Э. По,
  Г. Уэллс, Ч. Диккенс, Ф. Стоктон.
- Книги целиком (app/src/main/assets/read/books) — тексты Standard Ebooks (standardebooks.org), общественное достояние, правка издания — CC0 1.0. Порезаны на серии,
  редкие слова заменены простыми (tools/make_books.py, tools/simple_words.txt).
- Каталог (app/src/main/assets/catalog/books.tsv, ru.tsv, about.tsv; делает tools/make_catalog.py) — список книг Standard Ebooks с описаниями издания (CC0 1.0), подсчёт слов
  сделан по их текстам и ranks.txt. Русские названия и описания написаны для приложения. Сами книги в APK не входят: скачиваются с GitHub (github.com/standardebooks) по выбору читателя.
  Показаны книги, у авторов и переводчиков которых в России истекли права (70 лет после смерти).
- Project Gutenberg (gutenberg.org) — поиск и скачивание по выбору читателя. Заголовок и лицензия Gutenberg из текста убираются, название в книге не используется.
- Словарь (app/src/main/assets/read/dict.txt) — из английского Викисловаря (en.wiktionary.org, CC BY-SA 3.0) через open-dsl-dict/wiktionary-dict, с отбором, порядком значений
  и ручными правками (tools/make_dict.py, tools/dict_fix.txt). Сам файл — CC BY-SA 3.0.
- Список частых английских слов (app/src/main/assets/ach/common_en.txt) — отобран из wordfreq (CC BY-SA 4.0); сам список — CC BY-SA 4.0.
- Картинки комнат, двери, сундука, медалей и ткани (app/src/main/assets/art) — свои: нарисованы в Blender сценариями из tools/art. Фигуры на
  медалях и обложках — те же контуры game-icons.net.
