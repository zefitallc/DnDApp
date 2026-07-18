# TODO: DnDApp — План разработки

## Структура проекта (актуальная)

```
com.zef.dndapp/
├── MainActivity.kt
├── domain/
│   ├── model/
│   │   ├── AppState.kt               — Глобальное состояние (роль)
│   │   ├── SessionState.kt           — Сессия (игроки + данные + activeGraphId + isGameRunning)
│   │   ├── SessionSnapshot.kt        — Снэпшот сессии (save/load игры)
│   │   ├── Player.kt                 — Модель игрока (id, name)
│   │   ├── PlayerCharacterData.kt    — Runtime-данные листа персонажа (+ min/max maps)
│   │   ├── PlacedField.kt            — Позиция виджета на canvas
│   │   ├── UserRole.kt               — MASTER / PLAYER
│   │   ├── sheet/
│   │   │   ├── ValueDefinition.kt    — Определение значения (имя, тип, default, min, max)
│   │   │   └── VariableDef.kt        — Переменная внутри определения
│   │   └── node/
│   │       ├── Node.kt               — Узел графа
│   │       ├── NodeType.kt           — 24 типа узлов (+ SCRIPT)
│   │       ├── NodePort.kt           — Порт узла
│   │       ├── NodeConnection.kt     — Связь между портами
│   │       ├── NodeGraph.kt          — Граф = nodes + connections
│   │       ├── PortType.kt           — EXEC, NUMBER, TEXT, BOOL, ANY
│   │       ├── PortDirection.kt      — INPUT, OUTPUT
│   │       └── factory/
│   │           └── NodeFactory.kt    — Создание узлов с портами/параметрами
│   ├── dndscript/
│   │   ├── lexer/
│   │   │   ├── Token.kt              — 32 типа токенов (Python-style INDENT/DEDENT)
│   │   │   └── Lexer.kt              — Токенизация с отступами
│   │   ├── parser/
│   │   │   ├── AST.kt                — 11 statement, 16 expression типов
│   │   │   └── Parser.kt             — Рекурсивный спуск (412 строк)
│   │   ├── interpreter/
│   │   │   ├── Value.kt              — Runtime-значения (Number/String/Bool/List/Dict/Null)
│   │   │   ├── Environment.kt        — Scope chain
│   │   │   ├── DnDScriptContext.kt   — Bridge к игре (sheet, sheet_of, send)
│   │   │   ├── InterpreterException.kt
│   │   │   └── Interpreter.kt        — AST → выполнение (231 строка)
│   │   ├── compiler/
│   │   │   └── ScriptNodeCompiler.kt — @node/@on → ScriptDefinition
│   │   └── models/
│   │       └── ScriptDefinition.kt   — Разобранный скрипт
│   ├── interpreter/
│   │   ├── NodeExecutionContext.kt   — Контекст выполнения (+ debugMode, onBeforeNodeExecution, targetPlayerId, allPlayers)
│   │   ├── DebugCommand.kt           — STEP / CONTINUE / STOP
│   │   ├── ExecutionLog.kt           — Лог выполнения ноды
│   │   └── NodeGraphExecutor.kt      — Исполнитель графа (24 типа нод, per-node characterId, execScript)
│   └── repository/
│       ├── ValueRepository.kt        — Интерфейс для определений значений
│       ├── NodeRepository.kt         — Интерфейс для графов
│       ├── CharacterRepository.kt    — Интерфейс для персонажей
│       └── SessionRepository.kt      — Интерфейс для снэпшотов
├── data/
│   └── repository/
│       ├── ValueRepositoryImpl.kt    — JSON в filesDir/definitions/
│       ├── NodeRepositoryImpl.kt     — JSON в filesDir/graphs/
│       ├── CharacterRepositoryImpl.kt— JSON в filesDir/characters/
│       └── SessionRepositoryImpl.kt  — JSON в filesDir/sessions/
├── service/
│   └── MechanicsService.kt           — Foreground Service для механик
├── viewmodel/
│   ├── MainViewModel.kt              — AppState + SessionState + executor + min/max + game lifecycle + sessions
│   ├── NodeEditorViewModel.kt        — Редактор графа (CRUD графов, экспорт/импорт)
│   └── ValueEditorViewModel.kt       — Редактор определений значений
├── ui/
│   └── theme/
│       ├── Color.kt / Theme.kt / Type.kt
│       ├── navigation/
│       │   ├── Routes.kt
│       │   └── NavGraph.kt
│       └── screens/
│           ├── HomeScreen.kt
│           ├── ModeSelectScreen.kt
│           ├── MasterScreen.kt
│           ├── PlayerScreen.kt
│           ├── PlayerCharacterListScreen.kt
│           └── editor/
│               ├── NodeEditorScreen.kt              — Визуальный редактор графа + LogPanel + debug + SCRIPT context menu
│               ├── ValueListScreen.kt                — Список определений
│               ├── ValueEditorScreen.kt              — Редактор определения
│               ├── SheetViewerScreen.kt              — Просмотр/редактирование листа
│               ├── VariableEditDialog.kt             — Диалог редактирования переменной
│               ├── CharacterCanvasScreen.kt          — Obsidian-подобный canvas листа
│               └── DnDScriptEditorScreen.kt           — DnDScript IDE (редактор, консоль, запуск)
└── network/
    ├── ConnectionMode.kt                — LAN / NEARBY
    ├── server/
    │   └── GameServer.kt    — TCP сервер (порт 9999)
    ├── client/
    │   └── GameClient.kt    — TCP клиент
    ├── message/
    │   ├── GameMessage.kt   — data class (type, sender, content)
    │   └── MessageType.kt   — CHAT, DICE_ROLL, PLAYER_JOIN, PLAYER_LEAVE, CHARACTER_UPDATE, DEFINITIONS_LIST
    ├── protocol/
    │   └── JsonProtocol.kt  — JSON encode/decode
    ├── discovery/
    │   ├── DiscoveryServer.kt — UDP broadcast отправитель (порт 8888)
    │   ├── DiscoveryClient.kt — UDP broadcast слушатель
    │   └── NetworkUtils.kt
    ├── nearby/
    │   ├── NearbyServerHelper.kt     — Nearby Connections (master, P2P_STAR)
    │   └── NearbyClientHelper.kt     — Nearby Connections (player, discovery)
    └── model/
        └── ConnectionInfo.kt
```

---

## ✅ ЧТО УЖЕ СДЕЛАНО

### 1. Система нод (визуальный редактор + исполнитель)

#### 1.1 Редактор графа (`NodeEditorScreen.kt`)
- Холст с панорамированием, масштабированием
- Три режима: PAN / DRAG / CONNECT
- Добавление нод через меню "+ Нод" (отсортировано по русскому названию)
- Контекстное меню по долгому тапу для настройки нод
- Создание/удаление связей между портами (режим CONNECT, re-tap удаляет)
- Удаление нод
- **LogPanel** внизу — показывает лог выполнения (автоскролл)
- **Меню графов** (FilledTonalButton → DropdownMenu):
  - Список сохранённых графов
  - "💾 Сохранить" — сохраняет текущий граф
  - "📤 Экспорт JSON" — Share Intent
  - "📥 Импорт JSON" — file picker (OpenDocument)
  - "📋 Вставить из буфера" — вставка JSON из буфера обмена
  - Кнопка удаления графа (×) у каждого элемента
  - Long-press → диалог переименования
- **Debug mode** (июль 2026):
  - Step-by-step выполнение с подсветкой текущего узла (зелёная рамка)
  - Кнопки: Step / Continue / Stop
  - Вызов из NodeEditorScreen, управление через MainViewModel

#### 1.2 Исполнитель графа (`NodeGraphExecutor.kt`)
- `executeFromStart()` — запуск от START-нода
- `executeFromEvent()` — запуск от EVENT-нода с triggerValue
- Рекурсивный обход по EXEC-соединениям
- On-demand резолвинг входных данных (трассировка назад по соединениям)
- Защита от бесконечных циклов (MAX_EXECUTIONS_PER_NODE = 1000)
- **SHEET_FIELD**: поддержка min/max (чтение/запись через контекст)
- **Debug mode**: вызов `onBeforeNodeExecution(nodeId)` перед каждым узлом

| Тип ноды | Реализация |
|---|---|
| START | Запускает EXEC-выход |
| DICE_ROLL | Бросок дайса по формуле (1d20), передаёт результат |
| CONDITION | Ветвление: "да" / "нет" по BOOL-входу |
| COMPARE | Сравнение двух чисел (==, !=, >, <, >=, <=) |
| MATH | +, -, *, / |
| VARIABLE_SET | Сохраняет значение в переменную |
| VARIABLE_GET | Читает значение переменной |
| TEXT | Статический текст из параметра |
| OUTPUT | Выводит сообщение с подстановкой {value} |
| INPUT_FIELD | Читает поле персонажа через onFieldRead |
| RANDOM | Случайное число в диапазоне [мин, макс] |
| LOOP | Повтор тела N раз, затем "далее" |
| DELAY | Задержка через suspend delay() |
| BRANCH | Выбор ветки по индексу, fallback на "далее" |
| EVENT | Триггер извне (не запускается сам) |
| SHEET_FIELD | Читает/пишет поле персонажа (вход/запись/мин/макс) |
| MODIFIER | D&D модификатор: (value - 10) / 2 |
| ADVANTAGE | Бросок 2d20, выбор min/max |
| DICE_EXPRESSION | Полное выражение: 1d20+5-2d6 |
| CONCAT | Конкатенация строк A + B с разделителем |
| TABLE_LOOKUP | Поиск ключа в JSON-таблице |
| ABILITY_CHECK | Проверка характеристики: d20 + модификатор vs DC, ветки "успех"/"провал" |
| BUTTON | Кнопка в листе персонажа: условие (BOOL-вход) → EXEC-выход при нажатии |
| SCRIPT | DnDScript-код: выполняется через интерпретатор, порты из @node/@on |
 
#### 1.3 Интеграция (`MainViewModel.kt`)
- `currentGraph` — хранит текущий граф
- `executionLog` — StateFlow<List<ExecutionLog>> для UI
- `executeGraphFromStart(graph)` — запуск через viewModelScope
- `executeGraphWithCharacter(graph, playerId)` — запуск с привязкой к конкретному персонажу
- `debugGraphFromStart(graph)` — отладка
- `triggerEvents(fieldId, value)` — при изменении поля проверяет EVENT-ноды в currentGraph
- `triggerGameEvents(fieldId, value)` — при activeGraphId и isGameRunning выполняет EVENT-ноды активного графа
- `applyCharacterUpdate()` — теперь тоже вызывает triggerGameEvents
- `updateCharacterMin/Max` — обновление min/max значений полей

### 2. Листы персонажей → "Значения"

#### 2.1 Определения значений (ValueDefinition)
- **Замена**: вместо `SheetTemplate` / `SheetField` → `ValueDefinition` + `VariableDef`
- Модели: `ValueDefinition(name, variables, id)`, `VariableDef(id, name, type, default, min, max)`
- `VariableDef.id` авто-генерируется из `name` (lowercase, без спецсимволов, уникальный)
- `ValueListScreen` — список определений
- `ValueEditorScreen` — редактор определения (добавление/удаление/редактирование переменных)
- `VariableEditDialog` — диалог редактирования одной переменной
- `ValueRepositoryImpl` — JSON-персистентность в `filesDir/definitions/*.json`
- **Старые файлы удалены**: `SheetTemplate.kt`, `SheetField.kt`, `FieldType.kt`, `SheetRepository.*`, `SheetEditorViewModel.kt`

#### 2.2 Runtime-данные персонажа
- `SessionState.characterData: Map<String, PlayerCharacterData>`
- `PlayerCharacterData(playerId, templateId, fieldValues, fieldMin, fieldMax)`
- Обновление через `MainViewModel.updateCharacterField()`, `updateCharacterMin/Max()`
- Связь с графом: SHEET_FIELD читает/пишет через контекст (включая min/max)

#### 2.3 Персистентность персонажей
- `CharacterRepositoryImpl` — JSON в `filesDir/characters/*.json`
- Автосохранение при `updateCharacterField()` через `saveCharacter()`
- Методы: `load`, `save`, `listCharacterFiles`, `delete`
- `MainViewModel`: `createCharacterFromTemplate()` + load/save/delete

#### 2.4 Просмотр листа (`SheetViewerScreen.kt`)
- Отображает поля из определения со значениями из ViewModel
- TEXT, NUMBER, CHECKBOX — редактируемые
- DICE — кнопка броска
- Изменения сразу пишутся в characterData через `onValueChange`

### 3. Навигация
- Home → ModeSelect → Master / Player
- Маршруты переименованы: `VALUE_LIST`, `VALUE_EDITOR`, `NODE_EDITOR`, `SHEET_VIEWER`, `CHARACTER_CANVAS`
- **Старые файлы удалены**: устаревшие экраны/вью-модели

### 4. Сеть

#### 4.1 Базовая инфраструктура
- UDP discovery: сервер шлёт "DND_HOST" на порт 8888, клиент слушает
- TCP: сервер на порту 9999, клиент подключается
- Сообщения в JSON: GameMessage(type, sender, content)
- Типы: CHAT, DICE_ROLL, PLAYER_JOIN, PLAYER_LEAVE, CHARACTER_UPDATE, DEFINITIONS_LIST

#### 4.2 Фиксы
- Сервер хранит список клиентов, корректная рассылка
- Broadcast/stop/disconnect lifecycle
- Пермишены (интернет)
- Таймаут 5 секунд

### 5. Персистентность графов
- `NodeRepositoryImpl` — JSON в `filesDir/graphs/*.json`
- `NodeEditorViewModel`: `newGraph()`, `loadGraph()`, `saveGraph()`, `deleteGraph()`, `renameGraph()`
- `exportGraphJson()` / `importGraphFromJson()` — экспорт/импорт
- Graph list: DropdownMenu с сохранёнными графами, кнопка удаления, long-press rename

### 6. Canvas-лист персонажа

#### 6.1 Модели
- `PlacedField` — позиция (x, y), размер (customWidth/customHeight), variableId
- `PlayerCharacterData.placedFields: List<PlacedField>`
- `MainViewModel.availableDefinitions`

#### 6.2 CharacterCanvasScreen
- Obsidian-подобный canvas: свободное расположение, цветовая кодировка секций
- Типы виджетов: Заголовок, Текст, Значения
- Drag по пустому месту — панорамирование
- Drag по виджету — перемещение
- Тап — диалог редактирования
- Долгий тап — контекстное меню "Удалить"

#### 6.3 Определения от мастера → игрок
- `DEFINITIONS_LIST` — новое сетевое сообщение
- Мастер передаёт определения при `PLAYER_JOIN`

### 7. Master — управление игрой (июль 2026)

#### 7.1 Запуск/остановка игры
- `SessionState` — `activeGraphId: String?` и `isGameRunning: Boolean`
- `MainViewModel.setActiveGraph(graphId)`, `startGame()`, `stopGame()`
- `startGame()`: загружает активный граф, выполняет START-узел, запускает Foreground Service
- `stopGame()`: отменяет выполнение, останавливает службу
- `triggerGameEvents()` — автоматический запуск EVENT-нодов активного графа при изменении любого поля (включая получения по сети)

#### 7.2 Foreground Service
- `MechanicsService.kt` — Foreground Service с каналом `mechanics_channel`
- Уведомление «Игровые механики активны» (START_STICKY)
- Предотвращает убийство процесса при сворачивании

#### 7.3 UI (MasterScreen.kt)
- Выпадающий список выбора активного графа из сохранённых
- Кнопки "Запустить игру" / "Остановить игру"
- Индикатор состояния
- **"Сохранить игру"** — диалог ввода названия → снэпшот сессии
- **"Загрузить игру"** — список снэпшотов (дата/время), тап для загрузки, кнопка удаления

#### 7.4 Сохранение/загрузка сессии
- `SessionSnapshot(id, name, timestamp, players, characterData, activeGraphId)`
- `SessionRepository` — JSON в `filesDir/sessions/*.json`
- `loadSession(id)` — восстанавливает players + characterData + activeGraphId
- `saveSession(name)` — создаёт снэпшот из текущего состояния

### 8. Графы — экспорт/импорт
- **Экспорт**: Share Intent → любой мессенджер/файл
- **Импорт**: file picker (ActivityResultContracts.OpenDocument)
- **Импорт из буфера обмена**: "📋 Вставить из буфера" — читает JSON из clipboard

### 9. GitHub
- Репозиторий: `git@github.com:zefitallc/DnDApp.git`
- Ветка: `test`
- SSH-аутентификация (без токенов в проекте)

### 10. Per-node привязка к персонажу

#### 10.1 Убран выбор персонажа из тулбара редактора
- Кнопка "Персонаж" удалена из строки с Run / Графы / +Нод
- Run теперь просто запускает граф через `onExecuteGraph(graph)`

#### 10.2 SHEET_FIELD — выбор персонажа в контекстном меню
- В диалоге настройки ноды SHEET_FIELD добавлен выбор "Персонаж:"
- Опции: «Все» (по умолчанию) + список доступных игроков
- Выбор сохраняется в `node.params["characterId"]`

#### 10.3 NodeExecutionContext — targetPlayerId
- Добавлено поле `targetPlayerId: String?` для идентификации текущего персонажа выполнения

#### 10.4 NodeGraphExecutor — проверка per-node characterId
- Метод `isNodeApplicableToCharacter(context, node)` проверяет `params["characterId"]`
- Если `characterId` выставлен на конкретного игрока, а выполнение идёт для другого — нода пропускает чтение/запись полей (exec-цепочка продолжается)
- Проверка добавлена в SHEET_FIELD, INPUT_FIELD, ABILITY_CHECK

#### 10.5 Game mode — выполнение для всех персонажей
- `startGame()` — запускает граф последовательно для каждого персонажа
- `triggerGameEvents()` — выполняет EVENT-ноды для каждого персонажа
- Каждый получает отдельный `NodeExecutionContext` со своим `targetPlayerId`

### 11. BUTTON — кнопка в листе персонажа

#### 11.1 Новый тип ноды
- `NodeType.BUTTON` — добавляет кнопку под виджетами в SheetViewerScreen
- Порты: EXEC «вход», BOOL «условие» → EXEC «нажата»
- Параметр `label` — текст кнопки (редактируется в контекстном меню редактора)

#### 11.2 Выполнение
- `NodeGraphExecutor.execButton()` — при получении EXEC-сигнала, если условие = true (или не подключено), проход на EXEC-выход
- `MainViewModel.executeButtonClick()` — проверяет условие, запускает цепочку от выхода «нажата» (с targetPlayerId для привязки к персонажу)

#### 11.3 UI (SheetViewerScreen.kt)
- `ButtonDef` data class (id, label)
- Блок «Действия» под полями персонажа с кнопками
- `NavGraph.kt` собирает BUTTON-ноды из `currentGraph`

### 12. Google Nearby Connections — альтернатива TCP/UDP

#### 12.1 Архитектура
- `ConnectionMode` — enum LAN / NEARBY, выбор через FilterChip в MasterScreen и PlayerScreen
- При смене режима сервер/клиент перезапускается

#### 12.2 NearbyServerHelper (Master)
- `startAdvertising()` — рекламирует себя как эндпоинт (P2P_STAR)
- `stopAdvertising()` — остановка
- `acceptConnection()` — при входящем соединении принимает + запускает приём сообщений

#### 12.3 NearbyClientHelper (Player)
- `startDiscovery()` — ищет сервер
- `sendMessage()` — отправка JSON (весь старый протокол поверх Nearby)
- `disconnect()` — отключение

#### 12.4 Интеграция
- `MasterScreen.kt` — FilterChip для выбора режима, `rememberLauncherForActivityResult` для Location-пермишенов
- `PlayerScreen.kt` — FilterChip для выбора режима, автоподключение
- Пермишены: `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT` (Android 12+), `ACCESS_FINE_LOCATION` (Android 11-)
- Зависимость: `com.google.android.gms:play-services-nearby:19.3.0`

### 13. DnDScript — встраиваемый язык игровых механик

#### 13.1 Язык (Lexer + Parser + AST)
- **Token.kt** — 32 типа токенов, Python-style INDENT/DEDENT
- **Lexer.kt** — токенизация с учётом отступов, обработка строк, чисел, дайсов, комментариев
- **AST.kt** — 11 statement (Assign, If, For, While, FuncDef, NodeDef, EventDef, Return, TableDef, AssignOp, Expression) и 16 expression (Binary, Unary, Number, String, Bool, Null, Ident, Dice, Call, MethodCall, Sheet, SheetOf, Interpolation, Range, List, Dict)
- **Parser.kt** — рекурсивный спуск (412 строк), поддержка всех конструкций

#### 13.2 Интерпретатор
- **Value.kt** — система runtime-значений: Number, String, Bool, List, Dict, Null + UserFunc, NativeFunc, NativeGameObj
- **Environment.kt** — цепочка областей видимости (scope chain)
- **DnDScriptContext.kt** — bridge к игре: sheet(), sheet_of(), send(), output(), game object
- **Builtins.kt** — 22 встроенные функции (dice, modifier, advantage, random, lookup, split/join и т.д.)
- **Interpreter.kt** — eval всех AST-узлов (231 строка)

#### 13.3 Интеграция с графами
- `NodeType.SCRIPT` — новый 24-й тип узла
- `NodeFactory.portsForCode()` — динамическая генерация портов из @node/@on
- `ScriptNodeCompiler.kt` — компиляция исходного кода в ScriptDefinition
- `NodeGraphExecutor.execScript()` — выполнение DnDScript в контексте ноды
- `NodeExecutionContext.allPlayers` — передача всех игроков в скрипт
- `MainViewModel.createContext()` — передача `onFieldWriteToPlayer` для sheet_of()

#### 13.4 UI
- Контекстное меню SCRIPT-ноды: многострочный редактор кода (monospace)
- Динамическое обновление портов при вводе кода (с try-catch от ошибок парсинга)
- Выбор персонажа (characterId) в контекстном меню SCRIPT-ноды
- **DnDScriptEditorScreen.kt** — отдельный IDE-экран:
  - Monospace-редактор с placeholder
  - ▶ Выполнить — запуск кода, вывод в консоль (токены, AST, результат)
  - 💾 Сохранить — создание SCRIPT-ноды в графе
  - ❓ Справка — структурированная документация с секциями и блоками кода
  - Консоль (40% экрана) с автоскроллом
- **DnDS.md** — полная спецификация языка (437 строк)

#### 13.5 Где лежат файлы DnDScript

| Файл | Путь |
|------|------|
| Спецификация | `DnDs.md` |
| Лексер | `domain/dndscript/lexer/Token.kt`, `Lexer.kt` |
| Парсер | `domain/dndscript/parser/AST.kt`, `Parser.kt` |
| Интерпретатор | `domain/dndscript/interpreter/*.kt` |
| Компилятор | `domain/dndscript/compiler/ScriptNodeCompiler.kt` |
| Модели | `domain/dndscript/models/ScriptDefinition.kt` |
| IDE | `ui/theme/screens/editor/DnDScriptEditorScreen.kt` |

### 14. Canvas — закрепление виджетов + покраска

#### 14.1 Закрепление виджетов через контекстное меню
- Pin-режим: закреплённый виджет не перетаскивается при панорамировании экрана
- Контекстное меню по долгому тапу

#### 14.2 Покраска виджета (9 цветов)
- В контекстном меню вкладка с выбором из 9 цветов
- Цвет текста автоматически инвертируется (жёлтый ↔ фиолетовый, чёрный ↔ белый и т.д.)

---

## ❌ ЧТО ОСТАЛОСЬ (по приоритетам)

### 🔴 Приоритет 1: Master — управление игрой

#### [ ] Просмотр листов игроков мастером
- **Экран**: модальное окно в MasterScreen
- **Отображать**: список игроков → выбрать → CharacterCanvasScreen (read-only или editable)

### 🟠 Приоритет 2: Локации

#### [ ] Система локаций
- **Модель**: `Location.kt` (id, name, backgroundImage?, mechanics[], npcs[], players[], items[])
- **Репозиторий**: LocationRepository (JSON или спрайты)
- **UI**: редактор локаций — загрузка спрайтов/рисование
- **Привязка**: к локации можно привязать механики (NodeGraph), NPC, персонажей, предметы
- **Карта**: отображение под листом персонажа в PlayerMode (затемнённая)

### 🟢 Приоритет 3: NPC, предметы, инвентарь

#### [ ] Шаблоны NPC
- **Модель**: NpcTemplate (id, name, stats[], skills[], ...)
- **UI**: редактор NPC

#### [ ] Система предметов
- **Модель**: Item (id, name, description, type, modifiers[])
- **UI**: редактор предметов

#### [ ] Инвентарь игрока
- **Экран**: `InventoryScreen.kt`
- **Кнопка**: "Инвентарь" в нижней панели PlayerMode
- **Функция**: список предметов, экипировка, использование

### 🔵 Приоритет 4: Окна игрока

#### [ ] Нижняя панель навигации (PlayerMode)
- **Компонент**: BottomNavigationBar с кнопками:
  - Лист характеристик (main)
  - Инвентарь
  - Способности/навыки
  - Оружие (бросок атаки + выбор способности)

#### [ ] Окно способностей/навыков
- **Экран**: `AbilitiesScreen.kt`

#### [ ] Окно оружия
- **Экран**: `WeaponsScreen.kt`
- **Функция**: список оружия, кнопка атаки (бросок дайса + модификатор)

### 🟣 Приоритет 5: Улучшения

#### [ ] Режим броска дайса RealLife
- В `приложение.md`: "можно будет выбирать между виртуальным и RealLife"
- RealLife = физический кубик, приложение только показывает результат ввода

#### [ ] Список ID игроков (Master)
- Сейчас просто текст в MasterScreen
- Сделать структурированный список с копированием ID, статусом подключения

---

## Архитектурные заметки

### Поток данных (текущий)
```
UI → ViewModel (StateFlow) → Domain Model → ViewModel → UI
Сеть → ViewModel → Domain Model → ViewModel → UI
```

### Поток выполнения графа
```
Run → MainViewModel.executeGraphFromStart(graph)
  → NodeGraphExecutor.executeFromStart(context)
    → рекурсивный обход по EXEC → resolveInput → execNode
      → onFieldRead / onFieldWrite / onFieldReadMin/Max / onFieldWriteMin/Max
        → MainViewModel.characterData
          → SessionState → UI
```

### Поток игровых механик
```
Мастер → Старт игры → MainViewModel.startGame()
  → загружает активный граф из NodeRepository
  → для каждого персонажа:
    → NodeGraphExecutor.executeFromStart(context with targetPlayerId)
  → MechanicsService (Foreground Service)
Любое изменение поля персонажа → triggerGameEvents(fieldId, value)
  → загружает активный граф
  → ищет EVENT-ноды с совпадающим fieldId
  → для каждого персонажа:
    → NodeGraphExecutor.executeFromEvent(context with targetPlayerId, eventNodeId, value)
  → внутри executor: isNodeApplicableToCharacter() проверяет node.params["characterId"]
```

### Как добавить новый тип ноды
1. Добавить в `NodeType.kt` enum
2. Добавить порты и параметры по умолчанию в `NodeFactory.kt`
3. Реализовать логику в `NodeGraphExecutor.kt` (добавить case в when)
4. Если нужно UI для настройки — добавить секцию в `NodeEditorScreen.kt` (контекстное меню)
5. Если нода отображается в листе персонажа — добавить рендер в `SheetViewerScreen.kt` и разбор нод в `NavGraph.kt`

### Где лежат ключевые файлы

| Файл                   | Путь |
|------------------------|---|
| Главная активность     | `MainActivity.kt` |
| Навигация              | `ui/theme/navigation/NavGraph.kt` |
| Модели нод             | `domain/model/node/*.kt` |
| Фабрика нод            | `domain/model/node/factory/NodeFactory.kt` |
| Редактор графа         | `ui/theme/screens/editor/NodeEditorScreen.kt` |
| Исполнитель графа      | `domain/interpreter/NodeGraphExecutor.kt` |
| Контекст выполнения    | `domain/interpreter/NodeExecutionContext.kt` |
| ViewModel редактора    | `viewmodel/NodeEditorViewModel.kt` |
| DnDScript IDE          | `ui/theme/screens/editor/DnDScriptEditorScreen.kt` |
| DnDScript лексер       | `domain/dndscript/lexer/Lexer.kt` |
| DnDScript парсер       | `domain/dndscript/parser/Parser.kt` |
| DnDScript интерпретатор| `domain/dndscript/interpreter/Interpreter.kt` |
| DnDScript компилятор   | `domain/dndscript/compiler/ScriptNodeCompiler.kt` |
| Спецификация DnDScript | `DnDs.md` |
| Main ViewModel         | `viewmodel/MainViewModel.kt` |
| Foreground Service     | `service/MechanicsService.kt` |
| Определения значений | `domain/model/sheet/ValueDefinition.kt` |
| Редактор значений      | `ui/theme/screens/editor/ValueEditorScreen.kt` |
| Просмотр листа         | `ui/theme/screens/editor/SheetViewerScreen.kt` |
| Canvas листа           | `ui/theme/screens/editor/CharacterCanvasScreen.kt` |
| ViewModel значений     | `viewmodel/ValueEditorViewModel.kt` |
| Репозиторий значений   | `data/repository/ValueRepositoryImpl.kt` |
| Репозиторий графов     | `data/repository/NodeRepositoryImpl.kt` |
| Репозиторий персонажей | `data/repository/CharacterRepositoryImpl.kt` |
| Репозиторий снэпшотов  | `data/repository/SessionRepositoryImpl.kt` |
| Master экран           | `ui/theme/screens/MasterScreen.kt` |
| Player экран           | `ui/theme/screens/PlayerScreen.kt` |
| Режим сети             | `network/ConnectionMode.kt` |
| Nearby-сервер          | `network/nearby/NearbyServerHelper.kt` |
| Nearby-клиент          | `network/nearby/NearbyClientHelper.kt` |
| Сервер (TCP)           | `network/server/GameServer.kt` |
| Клиент (TCP)           | `network/client/GameClient.kt` |
| Этот файл              | **TODO.md** |

### Команда сборки
```bash
cd C:\Users\bogov\AndroidStudioProjects\DnDApp
.\gradlew.bat assembleDebug
```