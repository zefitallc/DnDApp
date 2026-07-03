# TODO: DnDApp — План разработки

## Структура проекта (актуальная)

```
com.zef.dndapp/
├── MainActivity.kt
├── domain/
│   ├── model/
│   │   ├── AppState.kt               — Глобальное состояние (роль)
│   │   ├── SessionState.kt           — Сессия (игроки + данные персонажей)
│   │   ├── Player.kt                 — Модель игрока (id, name)
│   │   ├── PlayerCharacterData.kt    — Runtime-данные листа персонажа (+ min/max maps)
│   │   ├── UserRole.kt               — MASTER / PLAYER
│   │   ├── sheet/
│   │   │   ├── ValueDefinition.kt    — Определение значения (имя, тип, default, min, max)
│   │   │   └── VariableDef.kt        — Переменная внутри определения (id → auto-gen)
│   │   └── node/
│   │       ├── Node.kt               — Узел графа
│   │       ├── NodeType.kt           — 17 типов узлов
│   │       ├── NodePort.kt           — Порт узла
│   │       ├── NodeConnection.kt     — Связь между портами
│   │       ├── NodeGraph.kt          — Граф = nodes + connections
│   │       ├── PortType.kt           — EXEC, NUMBER, TEXT, BOOL, ANY
│   │       ├── PortDirection.kt      — INPUT, OUTPUT
│   │       └── factory/
│   │           └── NodeFactory.kt    — Создание узлов с портами/параметрами
│   ├── interpreter/
│   │   ├── NodeExecutionContext.kt   — Контекст выполнения графа (min/max callbacks)
│   │   └── NodeGraphExecutor.kt      — Исполнитель графа (рекурсивный обход)
│   └── repository/
│       ├── ValueRepository.kt        — Интерфейс для определений значений
│       ├── NodeRepository.kt         — Интерфейс для графов
│       └── CharacterRepository.kt    — Интерфейс для персонажей
├── data/
│   └── repository/
│       ├── ValueRepositoryImpl.kt    — JSON в filesDir/definitions/
│       ├── NodeRepositoryImpl.kt     — JSON в filesDir/graphs/
│       └── CharacterRepositoryImpl.kt— JSON в filesDir/characters/
├── viewmodel/
│   ├── MainViewModel.kt              — AppState + SessionState + executor + min/max
│   ├── NodeEditorViewModel.kt        — Редактор графа (CRUD графов)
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
│           └── editor/
│               ├── NodeEditorScreen.kt              — Визуальный редактор графа + LogPanel
│               ├── ValueListScreen.kt                — Список определений
│               ├── ValueEditorScreen.kt              — Редактор определения
│               ├── SheetViewerScreen.kt              — Просмотр/редактирование листа
│               ├── VariableEditDialog.kt             — Диалог редактирования переменной
│               ├── CharacterCanvasScreen.kt          — Obsidian-подобный canvas листа
│               └── PlayerCharacterListScreen.kt      — Список персонажей игрока
└── network/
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
    └── model/
        └── ConnectionInfo.kt
```

---

## ✅ ЧТО УЖЕ СДЕЛАНО

### 1. Система нод (визуальный редактор + исполнитель)

#### 1.1 Редактор графа (`NodeEditorScreen.kt`)
- Холст с панорамированием, масштабированием
- Три режима: PAN / DRAG / CONNECT
- Добавление нод через меню "+ Нод"
- Контекстное меню по долгому тапу для настройки нод (MATH, COMPARE, LOOP, DELAY, BRANCH, EVENT, SHEET_FIELD, MODIFIER, VARIABLE_SET, VARIABLE_GET, TEXT)
- Создание/удаление связей между портами (режим CONNECT, re-tap удаляет)
- Удаление нод
- **LogPanel** внизу — показывает лог выполнения (автоскролл)
- **Фикс лэйаута** (июль 2026):
  - Убран Box-обёртка и `Modifier.align` из LogPanel
  - TopAppBar: только title + back (без actions — кнопки перенесены в список туду)
  - `padding(padding)` восстановлен на Column (без него контент не виден — под TopAppBar/statusBar)
  - Баланс скобок: 172 `{` / 172 `}`
  - Сборка `assembleDebug` успешна

#### 1.2 Исполнитель графа (`NodeGraphExecutor.kt`)
- `executeFromStart()` — запуск от START-нода
- `executeFromEvent()` — запуск от EVENT-нода с triggerValue
- Рекурсивный обход по EXEC-соединениям
- On-demand резолвинг входных данных (трассировка назад по соединениям)
- Защита от бесконечных циклов (MAX_EXECUTIONS_PER_NODE = 1000)
- **SHEET_FIELD**: поддержка min/max (чтение/запись через контекст)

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

#### 1.3 Интеграция (`MainViewModel.kt`)
- `currentGraph` — хранит текущий граф
- `executionLog` — StateFlow<List<ExecutionLog>> для UI
- `executeGraphFromStart(graph)` — запуск через viewModelScope
- `triggerEvents(fieldId, value)` — при изменении поля проверяет EVENT-ноды в currentGraph
- Вызов `triggerEvents` автоматически из `updateCharacterField()`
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
- Автосохранение при `updateCharacterField()` через `autoSaveJob`
- Методы: `load`, `save`, `listCharacterFiles`, `delete`
- `MainViewModel`: `createCharacterFromTemplate()` + load/save/delete

#### 2.4 Просмотр листа (`SheetViewerScreen.kt`)
- Отображает поля из определения со значениями из ViewModel
- TEXT, NUMBER, CHECKBOX — редактируемые
- DICE — кнопка броска
- Изменения сразу пишутся в characterData через `onValueChange`

### 3. Навигация
- Home → ModeSelect → Master / Player
- Маршруты переименованы: `VALUE_LIST`, `VALUE_EDITOR`, `NODE_EDITOR`, `SHEET_VIEWER`
- Аргументы маршрутов: templateId → definitionId, playerId
- **Старые файлы удалены**: устаревшие экраны/вью-модели

### 4. Сеть

#### 4.1 Базовая инфраструктура
- UDP discovery: сервер шлёт "DND_HOST" на порт 8888, клиент слушает
- TCP: сервер на порту 9999, клиент подключается
- Сообщения в JSON: GameMessage(type, sender, content)
- Типы: CHAT, DICE_ROLL, PLAYER_JOIN, PLAYER_LEAVE, CHARACTER_UPDATE

#### 4.2 Фиксы (июнь 2026)
- Сервер хранит список клиентов, корректная рассылка
- Broadcast/stop/disconnect lifecycle
- Пермишены (интернет)
- Таймаут 5 секунд

### 5. Персистентность графов
- `NodeRepositoryImpl` — JSON в `filesDir/graphs/*.json`
- `NodeEditorViewModel`: `newGraph()`, `loadGraph()`, `saveGraph()`, `deleteGraph()`
- Graph list: FilledTonalButton + DropdownMenu с сохранёнными графами
- **Фикс** (июль 2026): убран вложенный `clickable`, `Row` заменён на `DropdownMenuItem` + `IconButton`

### 6. Canvas-лист персонажа (июль 2026)

#### 6.1 Модели
- `PlacedField` — позиция (x, y), размер (customWidth/customHeight), variableId
- `PlayerCharacterData.placedFields: List<PlacedField>` — список размещённых виджетов
- `MainViewModel.availableDefinitions` — наборы определений от мастера

#### 6.2 CharacterCanvasScreen
- Obsidian-подобный canvas: свободное расположение виджетов, цветовая кодировка секций (6 цветов)
- Типы виджетов: **Заголовок** (редактируемый), **Текст** (редактируемый), **Значения** (из набора мастера, с OutlinedTextField)
- Drag по пустому месту — панорамирование канваса (canvasOffset)
- Drag по виджету — перемещение
- Тап на заголовке/тексте — диалог редактирования
- Долгий тап — контекстное меню "Удалить"
- Зум/scale и resize-хендлы — удалены (были баги)
- Новые виджеты создаются по центру видимого вьюпорта

#### 6.3 Определения от мастера → игрок
- `DEFINITIONS_LIST` — новое сетевое сообщение
- Мастер передаёт определения при `PLAYER_JOIN`
- `PlayerScreen` получает и сохраняет через `setAvailableDefinitions`
- `MasterScreen`: кнопка "Тест персонажа" → CharacterCanvasScreen с локальными определениями

#### 6.4 Персистентность
- `saveCharacter` — синхронный (runBlocking вместо viewModelScope.launch), исключает race condition с deleteCharacter
- `deleteCharacter` — удаление из памяти + JSON файла
- `PlayerCharacterListScreen` — список персонажей (имя из fieldValues), долгий тап → удаление с подтверждением

#### 6.5 Сеть
- `CHARACTER_UPDATE` ретранслируется через `server.broadcast`
- `PlayerScreen` отправляет CHARACTER_UPDATE при изменении полей (фильтр self-messages)
- `MainViewModel`: `setCharacterUpdateListener` / `applyCharacterUpdate(json)`
- `applyCharacterUpdate` не вызывает `onCharacterUpdateSend` (избежание циклов)

---

## ❌ ЧТО ОСТАЛОСЬ (по приоритетам)

### 🔴 Приоритет 1: UI редактора механик — завершение

#### [ ] Вернуть кнопки Графы / Run / +Нод в тело экрана
- Сейчас TopAppBar: только title + back (actions удалены)
- Нужно: Row с кнопками между TopAppBar и mode chips (или над canvas)
- Run → `onExecuteGraph(graph)`
- +Нод → `showAddMenu = true` → DropdownMenu
- Графы → `showGraphList = true` → DropdownMenu

#### [ ] Протестировать лэйаут на устройстве / эмуляторе
- Проверить, что контент не уезжает вниз
- Проверить, что LogPanel виден и корректен
- Проверить режимы PAN / DRAG / CONNECT

### 🟠 Приоритет 2: Master — управление игрой

#### [x] Синхронизация CHARACTER_UPDATE по сети
- **Server**: при получении CHARACTER_UPDATE рассылать всем клиентам
- **Client**: при изменении characterData отправлять CHARACTER_UPDATE
- **ViewModel**: `setCharacterUpdateListener` / `applyCharacterUpdate` в MainViewModel
- **Master UI**: обновляет characterData при получении CHARACTER_UPDATE

#### [x] Определения мастера → игрок (DEFINITIONS_LIST)
- Передаются при PLAYER_JOIN, сохраняются через `setAvailableDefinitions`

#### [ ] Просмотр листов игроков мастером
- **Экран**: модальное окно в MasterScreen
- **Отображать**: список игроков → выбрать → CharacterCanvasScreen (read-only или editable)

#### [x] Экран создания персонажа (PlayerMode)
- **Экран**: canvas-лист после выбора набора определений
- **Сценарий**: игрок выбирает набор → создаётся персонаж → открывается canvas

#### [x] Список персонажей (PlayerMode)
- **Экран**: PlayerCharacterListScreen
- **Функция**: показать сохранённых персонажей, долгий тап → удаление
- **Данные**: хранить локально в JSON (CharacterRepository)

### 🟡 Приоритет 3: Локации

#### [ ] Система локаций
- **Модель**: `Location.kt` (id, name, backgroundImage?, mechanics[], npcs[], players[], items[])
- **Репозиторий**: LocationRepository (JSON или спрайты)
- **UI**: редактор локаций — загрузка спрайтов/рисование
- **Привязка**: к локации можно привязать механики (NodeGraph), NPC, персонажей, предметы
- **Карта**: отображение под листом персонажа в PlayerMode (затемнённая)

### 🟢 Приоритет 4: NPC, предметы, инвентарь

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

### 🔵 Приоритет 5: Окна игрока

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

### ⚪ Приоритет 6: Улучшения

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

### Как добавить новый тип ноды
1. Добавить в `NodeType.kt` enum
2. Добавить порты и параметры по умолчанию в `NodeFactory.kt`
3. Реализовать логику в `NodeGraphExecutor.kt` (добавить case в when)
4. Если нужно UI для настройки — добавить секцию в `NodeEditorScreen.kt` (контекстное меню)

### Где лежат ключевые файлы

| Файл | Путь |
|---|---|
| Главная активность | `MainActivity.kt` |
| Навигация | `ui/theme/navigation/NavGraph.kt` |
| Модели нод | `domain/model/node/*.kt` |
| Фабрика нод | `domain/model/node/factory/NodeFactory.kt` |
| Редактор графа | `ui/theme/screens/editor/NodeEditorScreen.kt` |
| Исполнитель графа | `domain/interpreter/NodeGraphExecutor.kt` |
| Контекст выполнения | `domain/interpreter/NodeExecutionContext.kt` |
| ViewModel редактора | `viewmodel/NodeEditorViewModel.kt` |
| Main ViewModel | `viewmodel/MainViewModel.kt` |
| Определения значений | `domain/model/sheet/ValueDefinition.kt` |
| Редактор значений | `ui/theme/screens/editor/ValueEditorScreen.kt` |
| Просмотр листа | `ui/theme/screens/editor/SheetViewerScreen.kt` |
| ViewModel значений | `viewmodel/ValueEditorViewModel.kt` |
| Репозиторий значений | `data/repository/ValueRepositoryImpl.kt` |
| Репозиторий графов | `data/repository/NodeRepositoryImpl.kt` |
| Репозиторий персонажей | `data/repository/CharacterRepositoryImpl.kt` |
| Master экран | `ui/theme/screens/MasterScreen.kt` |
| Player экран | `ui/theme/screens/PlayerScreen.kt` |
| Сервер | `network/server/GameServer.kt` |
| Клиент | `network/client/GameClient.kt` |
| Этот файл | **TODO.md** |

### Команда сборки
```bash
cd C:\Users\bogov\AndroidStudioProjects\DnDApp
.\gradlew.bat assembleDebug
```
