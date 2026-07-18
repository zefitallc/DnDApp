# DnDScript — язык игровых механик для DnDApp

**DnDScript** — встраиваемый Python-подобный язык для описания игровых механик.  
Сочетает простоту Python с D&D-специфичными конструкциями: нативные дайсы, модификаторы, доступ к листу персонажа.

---

## 1. Философия

- Читается как Python — минимальный синтаксис
- D&D из коробки — `1d20 + 5`, `modifier(16)`, `advantage(1d20)`
- Работает с существующей системой — через `NodeType.SCRIPT`
- Создаёт execute-порты автоматически из `@node`-функций
- Реагирует на изменения полей через `@on`-декораторы

---

## 2. Типы данных

| Тип | Пример | Описание |
|-----|--------|---------|
| `number` | `42` `3.14` `-7` | Целые и дробные |
| `string` | `"привет"` `'мир'` | Строки |
| `bool` | `true` `false` | Логические |
| `list` | `[1, 2, 3]` | Упорядоченные списки |
| `dict` | `{"name": "Арагорн"}` | Словари |
| `null` | `null` | Отсутствие значения |
| `player` | (выбор из UI) | Ссылка на игрока (UUID) |

```python
level = 5
name = "Арагорн"
is_alive = true
items = ["меч", "щит", "зелье"]
stats = {"str": 16, "dex": 14}
nothing = null
```

---

## 3. Базовый синтаксис

### 3.1 Переменные и арифметика

```python
hp = 100
level = level + 1
total = (strength - 10) / 2
```

### 3.2 Условия

```python
if hp <= 0:
    output("Без сознания!")
elif hp < 20:
    output("Тяжело ранен")
else:
    output("В порядке")
```

### 3.3 Циклы

```python
for i in 1..5:
    output("Бросок {i}: {1d20}")

items = ["зелье", "меч"]
for item in items:
    output("Предмет: {item}")
```

### 3.4 Функции

```python
func attack_bonus(strength):
    return (strength - 10) / 2
```

---

## 4. D&D-конструкции

### 4.1 Нативные дайсы

```python
# Python: random.randint(1, 20) + 3
# DnDScript:
roll = 1d20 + 3          # классика
damage = 2d6 + 1d4       # несколько дайсов
quick = d20 + 5          # d20 = 1d20
```

### 4.2 D&D-функции

```python
atk_bonus = modifier(18)         # -> 4: (18 - 10) / 2
roll = advantage(1d20)           # 2d20, берёт больший
roll = disadvantage(1d20)        # 2d20, берёт меньший
```

---

## 5. sheet() и sheet_of() — API ⭐

### 5.1 Свой лист — `sheet()`

```python
# Чтение
hp = sheet("HP")
name = sheet("char_name")

# Запись
sheet("HP", hp - damage)           # sheet(поле, значение)
sheet("status", "poisoned")
```

**`sheet()` всегда работает с self — игроком, в контексте которого выполняется код.**

### 5.2 Чужой лист — `sheet_of()`

```python
# Чтение
target_hp = sheet_of(target_id, "HP")
ac = sheet_of("Арагорн", "AC")     # имя → ID через game.player_id()

# Запись
sheet_of(target_id, "HP", 50)      # sheet_of(игрок, поле, значение)
sheet_of("Арагорн", "status", "dead")
```

### 5.3 Как `sheet_of()` находит игрока

1. Если `target` — валидный UUID → используется как ID
2. Если `target` — имя → `game.player_id(name)` находит ID по всем игрокам
3. Если `target = "self"` → `game.me`

### 5.4 Полный пример сражения

```python
@node("Огненный шар")
func fireball(target_name: player, level: number):
    caster = game.me
    damage = level * 1d6

    # Урон цели
    hp = sheet_of(target_name, "HP")
    sheet_of(target_name, "HP", hp - damage)
    send(target_name, "{caster} наносит {damage} урона огнём!")

    # Урон всем остальным (splash)
    for pid in game.players:
        if pid != target_name and pid != caster:
            splash = damage / 2
            cur = sheet_of(pid, "HP")
            sheet_of(pid, "HP", cur - splash)
            send(pid, "Вас задело! -{splash} HP")
    done()
```

---

## 6. Объект `game`

Доступен в любом скрипте. Содержит информацию об игроках и текущем контексте.

| Выражение | Тип | Описание |
|-----------|-----|----------|
| `game.me` | `string` | ID текущего self |
| `game.players` | `list` | Список ID всех игроков |
| `game.player_name(id)` | `string` | Имя игрока по ID |
| `game.player_id(name)` | `string` | ID игрока по имени |

```python
# Проверка: кто я?
output("Мой ID: {game.me}")

# Список всех
for pid in game.players:
    name = game.player_name(pid)
    output("Игрок: {name} ({pid})")

# Резолв по имени
aragorn_id = game.player_id("Арагорн")
```

---

## 7. Контекст выполнения (Кто `self`?)

| Сценарий | `self` |
|----------|--------|
| Мастер нажал "Run" в редакторе | мастер (специальный контекст) |
| `startGame()` → граф для Игрока1 | Игрок1 |
| `startGame()` → граф для Игрока2 | Игрок2 |
| Игрок нажал кнопку в листе | этот игрок |
| `@on("HP", "changed")` сработал у Игрока3 | Игрок3 |
| `sheet_of(target, ...)` | target (переопределяет self для этого вызова) |

Передаётся через `NodeExecutionContext`:

```kotlin
class NodeExecutionContext(
    val targetPlayerId: String?,          // self
    val allPlayers: Map<String, PlayerInfo>,  // все игроки
    ...
)

data class PlayerInfo(
    val id: String,
    val name: String,
    val characterData: PlayerCharacterData?
)
```

---

## 8. Определение нод через DnDScript ⭐

### 8.1 `@node` — создаёт execute-порты

```python
@node("Проверка ловкости")
func dex_check(dc: number):
    roll = 1d20 + modifier(sheet("DEX"))
    if roll >= dc:
        output("Успех!")
        success()       # execute-порт "успех"
    else:
        output("Провал!")
        fail()          # execute-порт "провал"
```

**Автоматически создаются:**
- INPUT: EXEC «вход», NUMBER «DC»
- OUTPUT: EXEC «успех», EXEC «провал»

Все идентификаторы, вызванные как `name()` внутри `@node`-функции (кроме builtins и переменных), становятся execute-портами.

### 8.2 `@on` — реакция на события

```python
@on("HP", "changed")
def on_hp_change():
    hp = sheet("HP")
    max_hp = sheet("max_HP")
    output("HP: {hp}/{max_hp}")

@on("HP", "<= 0")
def on_ko():
    output("Нокаут!")
    sheet("status", "unconscious")
```

### 8.3 Параметр типа `player`

Если параметр функции — `player`, в редакторе появляется выпадающий список с именами игроков:

```python
@node("Лечение")
func heal(target: player, amount: number):
    cur = sheet_of(target, "HP")
    max_hp = sheet_of(target, "max_HP")
    new_hp = min(cur + amount, max_hp)
    sheet_of(target, "HP", new_hp)
    send(target, "Вас вылечили на {new_hp - cur} HP")
    applied()
```

---

## 9. Встроенные функции

| Функция | Сигнатура | Описание |
|---------|-----------|---------|
| `output` | `output(text)` | Вывод в лог |
| `sheet` | `sheet(field)` → `any` | Чтение своего поля |
| `sheet` | `sheet(field, value)` | Запись своего поля |
| `sheet_of` | `sheet_of(target, field)` → `any` | Чтение поля другого игрока |
| `sheet_of` | `sheet_of(target, field, value)` | Запись поля другого игрока |
| `send` | `send(playerId, msg)` | Отправить сообщение игроку |
| `dice` | `dice(expr)` → `number` | Бросок по строке "2d6+3" |
| `modifier` | `modifier(value)` → `number` | D&D модификатор |
| `advantage` | `advantage(expr)` → `number` | Бросок с преимуществом |
| `disadvantage` | `disadvantage(expr)` → `number` | Бросок с помехой |
| `random` | `random(min, max)` → `number` | Случайное число |
| `lookup` | `lookup(table, key)` → `string` | Поиск в таблице |
| `split` | `split(text, sep)` → `list` | Разделить строку |
| `join` | `join(list, sep)` → `string` | Соединить список |
| `number` | `number(text)` → `number` | Преобразовать в число |
| `string` | `string(value)` → `string` | Преобразовать в строку |
| `len` | `len(list)` → `number` | Длина |
| `round` | `round(value)` → `number` | Математическое округление |
| `floor` | `floor(value)` → `number` | Округление вниз |
| `abs` | `abs(value)` → `number` | Модуль числа |
| `min` | `min(a, b)` → `number` | Минимум |
| `max` | `max(a, b)` → `number` | Максимум |

---

## 10. Таблицы (random tables)

```python
table loot = """
1-5: медная монета (1d10)
6-15: серебряная монета (1d6)
16-19: золотая монета (1d4)
20: магический предмет
"""

result = lookup(loot, 1d20)
output("Вы получили: {result}")
```

---

## 11. Строковая интерполяция

```python
name = "Арагорн"
output("{name}: HP {hp}/{max_hp}")     # "Арагорн: HP 35/50"
output("Урон: {1d8 + 3}")               # "Урон: 7"
sheet_of(target, "HP") -= damage         # составное присваивание
```

---

## 12. Архитектура

```
domain/dndscript/
├── lexer/
│   ├── Token.kt              — enum TokenType + data class Token
│   └── Lexer.kt              — токенизация с отступами
├── parser/
│   ├── AST.kt                — interface Expr, Stmt
│   └── Parser.kt             — рекурсивный спуск
├── interpreter/
│   ├── Value.kt              — runtime-значения
│   ├── Environment.kt        — области видимости
│   ├── Builtins.kt           — встроенные функции
│   ├── DnDScriptContext.kt   — связь с MainViewModel
│   └── Interpreter.kt        — AST → выполнение
├── compiler/
│   └── ScriptNodeCompiler.kt — @node/@on → NodeType.SCRIPT
└── models/
    └── ScriptDefinition.kt   — разобранный скрипт
```

### Режимы работы

1. **Только ноды** — текущий режим
2. **Только DnDScript** — код без визуального редактора
3. **Ноды + DnDScript** — нода `SCRIPT` с кодом внутри

---

## 13. Грамматика

```
program      → statement*
statement    → assignment | if_stmt | for_stmt | while_stmt
             → func_def | node_def | event_def | return_stmt
             → table_def | expr

assignment   → IDENT "=" expr
if_stmt      → "if" expr ":" block
               ("elif" expr ":" block)*
               ("else" ":" block)?
for_stmt     → "for" IDENT "in" expr ":" block
while_stmt   → "while" expr ":" block
func_def     → "func" IDENT "(" params? ")" ":" block
node_def     → "@node" "(" STRING ")" func_def
event_def    → "@on" "(" STRING "," STRING ")" func_def
return_stmt  → "return" expr?
table_def    → "table" IDENT "=" STRING

block        → INDENT statement+ DEDENT

expr         → or_expr
or_expr      → and_expr ("or" and_expr)*
and_expr     → not_expr ("and" not_expr)*
not_expr     → "not" not_expr | comparison
comparison   → addition (("==" | "!=" | ">" | "<" | ">=" | "<=") addition)*
addition     → term (("+" | "-") term)*
term         → unary (("*" | "/" | "//" | "%") unary)*
unary        → ("-" | "!")* primary
primary      → NUMBER | STRING | BOOL | "null" | IDENT
             → dice_expr | func_call | list_literal | dict_literal
             → sheet_access | interpolation | range | "(" expr ")"

dice_expr    → INT? "d" INT ("+" INT)?

func_call    → IDENT "(" args? ")"
             → IDENT "." IDENT "(" args? ")"     # game.player_name(id)

sheet_access → "sheet" "(" expr ("," expr)? ")"
             → "sheet_of" "(" expr ("," expr)+ ")"

interpolation → "{" expr "}"
range        → expr ".." expr
list_literal → "[" (expr ("," expr)*)? "]"
dict_literal → "{" (STRING ":" expr ("," STRING ":" expr)*)? "}"

params       → IDENT (":" type)? ("," IDENT (":" type)?)*
args         → expr ("," expr)*
type         → "number" | "string" | "bool" | "list" | "dict" | "player"
```

---

## 14. План реализации

### Этап 1: База
- [x] `Token.kt` — типы токенов
- [x] `Lexer.kt` — токенизация с INDENT/DEDENT
- [x] `AST.kt` — все узлы
- [x] `Parser.kt` — рекурсивный спуск

### Этап 2: Интерпретатор
- [x] `Value.kt` — runtime-значения
- [x] `Environment.kt` — scope chain
- [x] `Builtins.kt` — все встроенные функции
- [x] `DnDScriptContext.kt` — bridge к игре
- [x] `Interpreter.kt` — eval всех узлов

### Этап 3: Интеграция с графами
- [x] `NodeType.SCRIPT` в `NodeType.kt`
- [x] Порты в `NodeFactory.kt`
- [x] `ScriptNodeCompiler.kt` — разбор @node/@on
- [x] Выполнение SCRIPT в `NodeGraphExecutor.kt`

### Этап 4: UI
- [ ] Контекстное меню SCRIPT-ноды (текстовое поле)
- [ ] dropdown для player-параметров
- [ ] Подсветка синтаксиса (базовая)
- [ ] Сообщения об ошибках
