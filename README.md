# CineMind 2.0

Исходники редизайна поверх версии 1.0. Сборка версии 2.0 ещё не подтверждена. Материалы docs, включая старые результаты тестов, относятся к версии 1.0.

Для обновления распакуйте проект отдельно от рабочей копии. Выберите прежний эмулятор и тот же ключ debug. Не удаляйте приложение и не очищайте его данные. Если нужна резервная копия дневника, выгрузите её в версии 1.0 до обновления. Обновление заполняет пустые поля исходного каталога один раз в транзакции Room. База cinema.db сохраняет версию 2.

Android Studio • com.cinemind.app • Kotlin / XML / Room. Состояние проверки описано в DEVELOPMENT_STATUS.md.

## Запуск на macOS Apple Silicon

Откройте в Android Studio через File → Open папку CineMind, где находится settings.gradle.kts. В SDK Manager установите Android SDK Platform 37.0, Build Tools 36.0.0 и Platform Tools. Для Gradle используйте JDK 21 или встроенный JBR. Целевой JVM bytecode 17. Gradle 9.6.0, AGP 9.4.1 и Kotlin 2.4.0 закреплены в проекте. Kotlin встроен в AGP. Требуется сеть для первой синхронизации.

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
chmod +x gradlew
python3 tools/check.py
./gradlew testDebugUnitTest assembleDebug
```

Wrapper JAR включён в проект. Скрипт bootstrap.py восстанавливает его при утере и сверяет SHA-256. Для запуска выберите app и один ARM64 AVD с API 35–37, затем Run. Минимум API 28. На Mac с 8 ГБ закройте лишние приложения и начните с 2 ГБ RAM для эмулятора. Не открывайте второй AVD одновременно. Вариант без MediaPipe собирается командой `./gradlew -PwithAi=false assembleDebug`. Для выбора такого варианта из IDE добавьте withAi=false в gradle.properties. Уберите его для полной версии.

При работающем эмуляторе выполните `./gradlew connectedDebugAndroidTest`. Первый запуск использует локальные данные. Оценка и просмотр независимы. Чтобы отметить повторный просмотр, снова нажмите «Добавить просмотр». Удаление фильма удаляет его личные связи. Подтверждайте удаление только для ненужных записей.

## TMDB

Токен необязателен. Без него работает поиск по локальным названиям, актёрам, жанрам и описаниям. Для первого показа фото нужен доступ к image.tmdb.org. Изображения повторно используются из кэша Coil, который может быть очищен системой. В разделе «О CineMind» есть атрибуция TMDB и логотип, загружаемый с Wikimedia Commons.

Для онлайн-поиска зарегистрируйтесь на https://www.themoviedb.org/settings/api и получите API Read Access Token. Вне проекта, в ~/.gradle/gradle.properties добавьте строку TMDB_READ_TOKEN со знаком равенства и значением без Bearer. Альтернатива для CI — переменная окружения с этим именем. Пересоберите приложение. Не публикуйте сборку с личным токеном. Из BuildConfig в APK его можно извлечь. Для публичного релиза организуйте доступ через защищённый посредник либо поставляйте вариант без ключа.

При наличии ключа запрос из каталога от двух символов отправляется в TMDB с задержкой 420 мс. Загружается первая страница search/movie. При открытии найденной картины загружаются титры, переводы, видео и метаданные. При отсутствии видео доступен поиск YouTube. Одинаковое английское название и год могут совпадать у разных картин.

### Данные

Исходные описания films.psv дополнены собственными краткими аннотациями RU и KK в cinema.json. Отдельного набора подтверждённых официальных казахских прокатных названий нет. При отсутствии названия на казахском используется оригинал. Имена приведены в кириллической записи в people.json. Для каждого фильма указан ID и путь к постеру. Для Spartacus и Ikiru до получения данных API кадр заменяет постер. 6 оценок оставлены пустыми, доступные значения являются снимком данных, а не текущим рейтингом. Популярность приближённо оценивается по числу голосов там, где оно известно.

Источники сверки метаданных и изображений

- https://huggingface.co/datasets/ada-datadruids/full_tmdb_movies_dataset
- https://huggingface.co/datasets/HenryWaltson/TMDB-IMDB-Movies-Dataset
- https://cinegraph.org/ и https://cinescout.dunnesquared.dev/ и https://butterflix.com/
- https://developer.themoviedb.org/docs/image-basics
- https://commons.wikimedia.org/wiki/File:Tmdb.new.logo.svg

## EmbeddingGemma 2

Используется MediaPipe Tasks Retrieval UniversalEmbedder 1.3.0. Целевая модель [EmbeddingGemma 2 Text 270M](https://huggingface.co/litert-community/embeddinggemma-2-text-270m-litert-lm). Проверьте условия модели и [Gemma Terms](https://ai.google.dev/gemma/terms), при необходимости примите их у поставщика. Скачайте файл .litertlm из Files and versions только из доверенного источника. Нельзя подставлять .gguf, произвольную .tflite или архив весов. Не включайте модель в Git и APK.

Перетащите файл в окно запущенного AVD, откройте Профиль → Настройки → Умный подбор фильмов → Выбрать скачанный файл → Downloads. Для пробы предпочтительно физическое ARM64-устройство. Импорт вычисляет SHA-256, выполняет пробное кодирование и только затем меняет активный файл. Проверьте счётчик индекса и сравните по смыслу запросы «память и время» и «дружба и природа». Конкретная выдача заранее не задаётся. При нехватке памяти остановите индексацию, удалите модель или используйте сборку без зависимости.

Файл модели хранится в noBackupFilesDir, векторы в Room. Переиндексация происходит после сохранения фильма и смены модели. Поиск с неполным индексом учитывает только обработанные записи. Без векторов семантический поиск отключён. Личный профиль строится из рейтингов, повторов и избранного. При отсутствии истории используется рейтинг источника либо разнообразие редких жанров. Код в Engine.kt.

## Резервирование и публикация

Сериализация JSON сохранена в Repository для совместимости. Пользовательский интерфейс 2.0 не содержит действий импорта и экспорта.

Для GitHub проверьте git status и .gitignore, включите результаты KSP app/schemas. Перед публикацией протестируйте восстановление и смену ориентации, проверьте требования к целевому API, доступность, права на контент, [атрибуцию TMDB](https://developer.themoviedb.org/docs/faq), конфиденциальность и Data safety. Выполните `./gradlew lintDebug bundleRelease`. В Android Studio выберите Generate Signed Bundle / APK → Android App Bundle. Ключ подписи держите отдельно. Сначала используйте внутренний трек Play Console.

## Справочные материалы

- [AGP](https://developer.android.com/build/releases/agp-9-4-0-release-notes) · [Gradle checksums](https://gradle.org/release-checksums/)
- [Room](https://developer.android.com/jetpack/androidx/releases/room) · [KSP](https://github.com/google/ksp/releases)
- [Universal Embedder](https://developers.google.com/edge/mediapipe/solutions/retrieval/universal_embedder/android)
- [TMDB Search](https://developer.themoviedb.org/docs/search-and-query-for-details)
- Материалы защиты в docs. HTML открывается локально в браузере. Диаграммы Mermaid отображаются на GitHub.
