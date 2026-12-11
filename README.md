Коч братанские плагини миникрафт

## UHCPlugin 2.3.1 — командный UHC (Paper 1.21.11, Java 21)

### Команды

| Команда | Права | Что делает |
|---|---|---|
| `/uhcstart <команд> <чел. в команде>` | `uhc.admin` | Запуск игры: команды, телепорт на спавн, граница 50, фазы |
| `/uhcjoin <название команды>` | — | Вступить в свою команду |
| `/uhcend` | `uhc.admin` | Завершить игру (титул + фейерверки) |
| `/uhctotem <количество>` | `uhc.totem` | Выдать недостающие тотемы бессмертия |
| `/uhcpotion strenght on\|off` | `uhc.potion` | Запретить / разрешить зелья силы |

### Автодополнение (Tab)

У всех команд есть подсказки по Tab:

- `/uhcpotion <Tab>` → `strenght`; `/uhcpotion strenght <Tab>` → `on`, `off`
- `/uhcstart <Tab>` → `1…10` для количества команд, `1…20` для человек в команде
- `/uhcjoin <Tab>` → названия созданных команд (`Красные`, `Синие`, …)
- `/uhctotem <Tab>` → `1…8`

### `/uhcpotion strenght on|off`

- `on` — **запрет включён**: зелья силы нельзя использовать (выпить, кинуть);
- `off` — запрет выключен, зелья силы снова работают;
- без аргументов — показать текущее состояние и подсказку.

Блокируются все виды зелий силы: обычные (`strength`), длинные (`long_strength`),
усиленные (`strong_strength`) — и все их формы: обычные, взрывные (splash) и
туманные (lingering). Зелья со своим эффектом силы тоже считаются зельем силы.
В момент запрета зелье не тратится: игрок получает сообщение «§cЗелья силы запрещены
в этой игре.», а зелье остаётся в руке.

В подсказках по Tab показывается только `strenght`. Если ввести вручную,
парсер всё равно примет `strength` и `сила`; состояние (`on`/`off`, `enable`/`disable`,
`true`/`false`, `вкл`/`выкл`) — без учёта регистра.

Настройка хранится в `plugins/UHCPlugin/config.yml`:

```yaml
potions:
  strength-blocked: false
```

Значение сохраняется при переключении командой, переживает рестарт сервера и
не сбрасывается на `/uhcstart`.

### Сборка

```
gradlew.bat build
```

Готовый плагин: `build/libs/UHCPlugin-2.3.1.jar` → в папку `plugins/` сервера.

Тестовый сервер: `gradlew.bat runServer` (скачает Paper 1.21.11 сам).

### Тесты

```
gradlew.bat test
```

JUnit 5 проверяет автодополнение всех команд и наличие всех команд в `plugin.yml`
(сервер для тестов не нужен — используется API Paper из classpath).

**Windows + путь с кириллицей.** Gradle пишет classpath воркера в `@argfile` в UTF-8,
а JVM читает его в системной кодировке, из-за чего `gradlew test` падает с
`ClassNotFoundException` ([gradle#30304](https://github.com/gradle/gradle/issues/30304)).
Обход — запустить демон в кодировке Windows:

```
gradlew.bat test --no-daemon "-Dorg.gradle.jvmargs=-Xmx2G -XX:MaxMetaspaceSize=512m -Dfile.encoding=windows-1251"
```

### Структура

```
src/main/java/ru/example/uhc/
├── UHCPlugin.java                 главный класс, регистрация всего
├── commands/                      uhcstart, uhcjoin, uhcend, uhctotem, uhcpotion
├── listeners/                     DeathListener, PotionRestrictionListener
└── managers/                      TeamManager, StatsManager, PhaseManager, PotionRuleManager
src/main/resources/                plugin.yml, config.yml
src/test/java/ru/example/uhc/      CommandTabCompletionTest, SmokeTest
```
