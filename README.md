Коч братанские плагини миникрафт

## UHCPlugin 2.5.0 — командный UHC (Paper 1.21.11 и 26.3)

Один и тот же код, две сборки: под Paper 1.21.11 (Java 21) и под Paper 26.3 (Java 25).

### Команды

| Команда | Права | Что делает |
|---|---|---|
| `/uhcstart <команд> <чел. в команде> [random]` | `uhc.admin` | Запуск игры: команды, телепорт на спавн, граница 50, фазы. `random` — сразу раскидать игроков случайно |
| `/uhcshuffle [команд] [чел. в команде]` | `uhc.admin` | Случайно распределить всех онлайн по командам; без аргументов — перемешать по уже созданным |
| `/uhcjoin <название команды>` | — | Вступить в свою команду |
| `/uhcend` | `uhc.admin` | Завершить игру (титул + фейерверки) |
| `/uhctotem <количество>` | `uhc.totem` | Выдать недостающие тотемы бессмертия |
| `/uhcpotion strenght on\|off` | `uhc.potion` | Запретить / разрешить зелья силы |

### Автодополнение (Tab)

У всех команд есть подсказки по Tab:

- `/uhcpotion <Tab>` → `strenght`; `/uhcpotion strenght <Tab>` → `on`, `off`
- `/uhcstart <Tab>` → `1…10` для количества команд, `1…20` для человек в команде, дальше `random`
- `/uhcshuffle <Tab>` → `1…10` (команд), затем `1…20` (человек в команде)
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

### Лут и скорборд

Золотые яблоки падают чаще обычного:

- сундуки бастионов (`treasure`, `other`, `bridge`, `hoglin_stable`) — сверху обычного
  содержимого докладывается 1–3 яблока;
- листва (тег `LEAVES`, любая) — яблоко с шансом ~15% вместо ванильных 0.5%, и при поломке,
  и при гниении листвы.

Крутится в `plugins/UHCPlugin/config.yml`, секция `loot` (правки — после рестарта сервера):

```yaml
loot:
  bastion-golden-apples:
    enabled: true
    extra-min: 1
    extra-max: 3
  leaf-apples:
    enabled: true
    chance: 0.15
```

Таймер фазы, состав команд со счётом, живые, убийства и смерти висят в скорборде справа:
панель создаётся на `/uhcstart` и снимается на `/uhcend`. В action bar ничего не выводится —
раньше таймер и статистика затирали друг друга.

### Сборка

Две линии, переключение через `-PmcTarget`:

```
gradlew.bat build -PmcTarget=1.21.11    -> build/libs/UHCPlugin-2.5.0-1.21.11.jar  (Java 21)
gradlew.bat build -PmcTarget=26.3       -> build/libs/UHCPlugin-2.5.0-26.3.jar     (Java 25)
```

Без `-PmcTarget` собирается 1.21.11. Нужный jar — в папку `plugins/` сервера, второй ставить не надо.

Тестовый сервер: `gradlew.bat runServer` (скачает Paper нужной версии сам).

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
├── commands/                      uhcstart, uhcshuffle, uhcjoin, uhcend, uhctotem, uhcpotion
├── listeners/                     DeathListener, PotionRestrictionListener
└── managers/                      TeamManager, StatsManager, PhaseManager, PotionRuleManager,
                                   SidebarManager, LootManager (лут + листва)
src/main/resources/                plugin.yml, config.yml
src/test/java/ru/example/uhc/      CommandTabCompletionTest, SmokeTest
```
