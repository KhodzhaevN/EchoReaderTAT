# Мастерская: откуда берутся картинки приложения

Комнаты, дверь, сундук, медали и ткань обложек нарисованы в Blender его же языком Python: ни одной чужой картинки здесь нет.
Меняете число в сценарии, запускаете, и в приложении другая комната.

    pip install bpy numpy scipy pillow fonttools scikit-image
    cd tools/art && mkdir -p out/medal

| Что | Команда | Во что превращается |
|---|---|---|
| Зал | `python hall.py 1.0 44 torch,moon,day,torchB far out/H1` | `hall_*` |
| Кот у окна | `python hall.py 1.0 44 torch,moon,day,torchB near out/CAT` | `cat_*` |
| Стол, «Учёба» | `python desk.py 1.0 44 torch,moon,day,torchB out/DESK` | `desk_*` |
| Башня, «Каталог» | `python tower.py 1.0 44 torch,moon,day,torchB out/TOWER` | `tower_*` |
| Камин, «Книги» | `python hearth.py 1.0 44 torch,moon,day,torchB out/HEARTH` | `hearth_*` |
| Ниша, страница истории | `python niche.py 1.0 44 torch,moon,day,torchB out/NICHE` | `niche_*` |
| Дверь и сундук | `python door.py leaf 1.0 52`, `wall 1.0 40`, `chest 1.0 40 0,1,2,3,4,5,6,7,8,9` | `door_*`, `chest` |
| Медали | `python medal.py 48 1.0 FACE:HEX,COMMON:HEX,…` | `medal/*` |
| Ткань обложек | `python cover.py 48 1.0` | `cloth` |
| Пламя | `python flame2.py 40` | `fire` |
| Значок на экране телефона | `python icon.py 120 1.0`, потом `python icon_pack.py` | `res/mipmap-*`, картинка для магазина |

Первое число у комнат: доля полного размера (0.5 для пробы), второе: сколько лучей на точку. Посмотреть пробу рядом в трёх
светах: `python look.py out/H1 moon,torch,day`. Сложить готовое в приложение: `python pack_all.py rooms door chest medals`.

Каждая комната снята четыре раза: при луне, днём и при огне в двух местах. Приложение кладёт огонь поверх ночи и переливает
одну картинку огня в другую, поэтому тени качаются. Небо в окнах прозрачное: его рисует само приложение, с сегодняшней луной и
погодой. Где в картинке окно, пламя и полка, написано в `ui/art/Hall.kt`; эти числа печатает сам сценарий.

Шрифты готовит `fonts.py`.
