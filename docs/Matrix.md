# Соответствие заданию по исходному коду

|№|Требование|Проверяемый сценарий и файл|
|---|---|---|
|1|SDK, Kotlin, значок|app/build.gradle.kts, AndroidManifest.xml, logo.xml. Импорт проекта и запуск|
|2|Условия, циклы, функции|Engine.rank и Opinion.validate. Пробовать оценки вне шкалы в тестах|
|3|ООП, коллекции, CRUD|Engine.kt ArrayList, HashMap, HashSet. EditorActivity mutableListOf, добавление и правка|
|4|Activity, Intent|MainActivity.editor → EditorActivity, extras id и review|
|5|Внешние Intent|Page.details, поиск трейлера, ссылки, ACTION_SEND|
|6|Жизненный цикл|TracedActivity, Logcat CineMind, поворот при вводе семи оценок|
|7|Базовые элементы|film.xml RelativeLayout, page.xml LinearLayout, Widgets.field и MaterialButton|
|8|ConstraintLayout|main.xml, границы контейнера и нижней навигации|
|9|ListView|Browse → компактный вид → CompactAdapter с изображением и заголовком|
|10|AppCompat и меню|TracedActivity, tabs.xml, BottomNavigationView|
|11|Фрагменты|MainActivity.tab, Browse, Page|
|12|Master–Detail|MainActivity.open, от smallestScreenWidthDp 600 правая панель|
|13|Транзакции и вложенность|add Splash, replace разделов, remove правой панели, addToBackStack, Stats внутри Profile|
|14|Material и темы|film.xml, Widgets.button, values-night, смена темы|
|15|RecyclerView|CardAdapter.Holder, DiffUtil, submitList при поиске|
|16|Хранилище|CinemaDb, CinemaDao, Repository, Room migration 1→2, DataStore|
|17|GitHub и Play|.gitignore и раздел публикации README. Подпись для публикации и выпуск не выполнялись|

Матрица описывает реализацию. Поведение на устройстве требует отдельной проверки.
