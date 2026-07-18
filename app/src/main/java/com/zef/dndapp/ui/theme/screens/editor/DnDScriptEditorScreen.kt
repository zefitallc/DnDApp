package com.zef.dndapp.ui.theme.screens.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zef.dndapp.domain.dndscript.interpreter.*
import com.zef.dndapp.domain.dndscript.lexer.Lexer
import com.zef.dndapp.domain.dndscript.parser.Parser
import com.zef.dndapp.domain.model.node.NodeType
import com.zef.dndapp.viewmodel.MainViewModel
import com.zef.dndapp.viewmodel.NodeEditorViewModel
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DnDScriptEditorScreen(
    mainViewModel: MainViewModel,
    nodeEditorViewModel: NodeEditorViewModel,
    onBack: () -> Unit
) {
    val sessionState by mainViewModel.sessionState.collectAsState()
    val graph by nodeEditorViewModel.graph.collectAsState()

    var code by remember { mutableStateOf("") }
    var consoleLines by remember { mutableStateOf(listOf("Добро пожаловать в DnDScript IDE. Напишите код и нажмите ▶ Выполнить.")) }
    var showHelp by remember { mutableStateOf(false) }

    if (showHelp) {
        DnDScriptHelpDialog(onDismiss = { showHelp = false })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("DnDScript IDE", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("← Назад") }
                },
                actions = {
                    FilledTonalButton(
                        onClick = {
                            runCode(code, sessionState, mainViewModel) { lines ->
                                consoleLines = lines
                            }
                        },
                        modifier = Modifier.height(30.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("▶", fontSize = 14.sp)
                    }
                    Spacer(Modifier.width(4.dp))
                    FilledTonalButton(
                        onClick = {
                            saveScript(code, graph, nodeEditorViewModel)
                            consoleLines = consoleLines + "✅ Код сохранён в SCRIPT-ноду графа."
                        },
                        modifier = Modifier.height(30.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("💾", fontSize = 14.sp)
                    }
                    Spacer(Modifier.width(4.dp))
                    FilledTonalButton(
                        onClick = { showHelp = true },
                        modifier = Modifier.height(30.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("❓", fontSize = 14.sp)
                    }
                    Spacer(Modifier.width(4.dp))
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color(0xFF1E1E2E))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.6f)
                    .padding(8.dp)
            ) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    modifier = Modifier.fillMaxSize(),
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        color = Color(0xFFD4D4D4)
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF569CD6),
                        unfocusedBorderColor = Color(0xFF3C3C3C),
                        cursorColor = Color(0xFF569CD6),
                        focusedContainerColor = Color(0xFF1E1E2E),
                        unfocusedContainerColor = Color(0xFF1E1E2E)
                    ),
                    placeholder = {
                        Text(
                            "@node my_action(target: player, level: number):\n    sheet(\"hp\", sheet(\"hp\") - level * 10)\n    output(\"done\")",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            color = Color(0xFF6A6A6A)
                        )
                    }
                )
            }

            HorizontalDivider(color = Color(0xFF3C3C3C))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.4f)
                    .background(Color(0xFF1A1A2E))
                    .padding(8.dp)
            ) {
                Text(
                    "Консоль:",
                    fontSize = 11.sp,
                    color = Color(0xFF808080),
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0D0D1A))
                        .padding(8.dp)
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = consoleLines.joinToString("\n"),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = Color(0xFFC0C0C0)
                    )
                }
            }
        }
    }
}

private fun runCode(
    code: String,
    sessionState: com.zef.dndapp.domain.model.SessionState,
    mainViewModel: MainViewModel,
    onResult: (List<String>) -> Unit
) {
    val lines = mutableListOf<String>()
    lines.add("> Выполнение кода...")
    lines.add("")

    if (code.isBlank()) {
        lines.add("⛔ Код пуст.")
        onResult(lines)
        return
    }

    try {
        val lexer = Lexer(code)
        val tokens = lexer.tokenize()
        lines.add("✓ Лексер: ${tokens.size} токенов")

        val parser = Parser(tokens)
        val program = parser.parse()
        lines.add("✓ Парсер: AST построен")

        val allPlayers = sessionState.characterData.mapValues { (pid, data) ->
            PlayerInfo(
                id = pid,
                name = sessionState.players.find { it.id == pid }?.name ?: pid.take(8),
                characterData = data
            )
        }

        val logBuffer = mutableListOf<String>()
        val ctx = DnDScriptContext(
            selfId = allPlayers.keys.firstOrNull() ?: "debug",
            allPlayers = allPlayers,
            onLog = { msg -> logBuffer.add(msg) },
            onFieldRead = { playerId, fieldId ->
                sessionState.characterData[playerId]?.fieldValues?.get(fieldId)
            },
            onFieldWrite = { playerId, fieldId, value ->
                allPlayers[playerId]?.let { playerInfo ->
                    val data = playerInfo.characterData
                    if (data != null) {
                        mainViewModel.updateCharacterField(playerId, data.definitionId, fieldId, value)
                    }
                }
            },
            onSend = { playerId, message ->
                logBuffer.add("[send → $playerId] $message")
            }
        )

        val interpreter = Interpreter(ctx)
        val result = interpreter.interpret(program)
        lines.add("✓ Интерпретация завершена")

        if (logBuffer.isNotEmpty()) {
            lines.add("")
            lines.add("── Вывод ──")
            lines.addAll(logBuffer)
        }
        lines.add("")
        lines.add("── Результат ──")
        lines.add(result.toString())
    } catch (e: Exception) {
        lines.add("")
        lines.add("⛔ Ошибка: ${e.message ?: e.javaClass.simpleName}")
    }

    onResult(lines)
}

private fun saveScript(
    code: String,
    currentGraph: com.zef.dndapp.domain.model.node.NodeGraph?,
    nodeEditorViewModel: NodeEditorViewModel
) {
    if (code.isBlank()) return
    if (currentGraph == null) return

    val scriptNodeId = UUID.randomUUID().toString()
    val (inputs, outputs) = com.zef.dndapp.domain.model.node.factory.NodeFactory.portsForCode(code)
    val scriptNode = com.zef.dndapp.domain.model.node.Node(
        id = scriptNodeId,
        type = NodeType.SCRIPT,
        label = "IDE-скрипт",
        inputs = inputs,
        outputs = outputs,
        params = mapOf("code" to code),
        x = 100f,
        y = 100f
    )

    val updatedGraph = currentGraph.copy(
        nodes = currentGraph.nodes + scriptNode
    )
    nodeEditorViewModel.setGraph(updatedGraph)
}

private val CodeBlockShape = RoundedCornerShape(6.dp)
private val CodeBg = Color(0xFF1A1A2E)
private val AccentColor = Color(0xFF569CD6)
private val SectionColor = Color(0xFF7B61FF)

@Composable
private fun CodeBlock(code: String) {
    Text(
        text = code,
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        color = Color(0xFFD4D4D4),
        lineHeight = 16.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(CodeBlockShape)
            .background(CodeBg)
            .border(1.dp, Color(0xFF3C3C3C), CodeBlockShape)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    )
}

@Composable
private fun HelpHeader(title: String, icon: String = "") {
    Spacer(Modifier.height(12.dp))
    Text(
        text = "${icon.ifEmpty { "" }}${if (icon.isEmpty()) "" else " "}$title",
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        color = SectionColor
    )
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun HelpSubheader(title: String) {
    Text(
        text = title,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = AccentColor,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
    )
}

@Composable
private fun HelpText(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        color = Color(0xFFE0E0E0),
        lineHeight = 18.sp,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

@Composable
private fun HelpBullet(text: String) {
    Row(modifier = Modifier.padding(vertical = 1.dp)) {
        Text("•  ", fontSize = 13.sp, color = AccentColor)
        Text(text, fontSize = 13.sp, color = Color(0xFFE0E0E0), lineHeight = 18.sp)
    }
}

@Composable
private fun HelpDivider() {
    HorizontalDivider(
        color = Color(0xFF3C3C3C),
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
private fun HelpInlineCode(text: String) {
    Text(
        text = text,
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        color = AccentColor
    )
}

@Composable
private fun HelpFuncTable(rows: List<Pair<String, String>>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CodeBlockShape)
            .background(CodeBg)
            .border(1.dp, Color(0xFF3C3C3C), CodeBlockShape)
            .padding(8.dp)
    ) {
        rows.forEachIndexed { i, (sig, desc) ->
            if (i > 0) {
                HorizontalDivider(
                    color = Color(0xFF2A2A3E),
                    modifier = Modifier.padding(vertical = 3.dp)
                )
            }
            Row {
                Text(
                    text = sig,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = Color(0xFFCE9178),
                    modifier = Modifier.widthIn(max = 180.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = desc,
                    fontSize = 12.sp,
                    color = Color(0xFFB0B0B0),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DnDScriptHelpDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("📖 DnDScript", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("✕", fontSize = 16.sp) }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(end = 4.dp)
            ) {
                HelpHeader("Основы")
                HelpText("DnDScript — Python-подобный язык для описания игровых механик. Полностью интегрирован с системой персонажей DnDApp.")

                HelpSubheader("Типы данных")
                HelpFuncTable(listOf<Pair<String, String>>(
                    "number" to "Целые и дробные: 42, 3.14, -7",
                    "string" to "Строки: \"привет\", 'мир'",
                    "bool" to "true / false",
                    "list" to "[1, 2, 3]",
                    "dict" to "{\"name\": \"Арагорн\"}",
                    "player" to "Ссылка на игрока (UUID или имя)"
                ))
                Spacer(Modifier.height(4.dp))
                CodeBlock("""level = 5
name = "Арагорн"
is_alive = true
items = ["меч", "щит"]
stats = {"str": 16, "dex": 14}""")

                HelpSubheader("Переменные и арифметика")
                CodeBlock("""hp = 100
level = level + 1
total = (strength - 10) / 2""")

                HelpSubheader("Условия")
                CodeBlock("""if hp <= 0:
    output("Без сознания!")
elif hp < 20:
    output("Тяжело ранен")
else:
    output("В порядке")""")

                HelpSubheader("Циклы")
                CodeBlock("""for i in 1..5:
    output("Бросок {i}: {1d20}")
for item in ["меч", "щит"]:
    output("Предмет: {item}")""")

                HelpSubheader("Функции")
                CodeBlock("""func attack_bonus(strength):
    return (strength - 10) / 2""")

                HelpDivider()
                HelpHeader("🎲 D&D-конструкции")
                HelpText("Нативные дайсы и D&D-функции прямо в коде.")
                CodeBlock("""roll = 1d20 + 5          # классика
damage = 2d6 + 1d4       # несколько дайсов
atk = modifier(18)       # → 4
adv = advantage(1d20)    # 2d20 берёт больший
dis = disadvantage(1d20) # 2d20 берёт меньший""")

                HelpDivider()
                HelpHeader("📋 sheet() / sheet_of() API")
                HelpSubheader("Свой лист — sheet()")
                HelpText("Чтение и запись полей персонажа, для которого выполняется код.")
                CodeBlock("""hp = sheet("HP")
sheet("HP", hp - damage)
sheet("status", "poisoned")""")

                HelpSubheader("Чужой лист — sheet_of()")
                HelpText("Чтение и запись полей любого игрока по ID или имени.")
                CodeBlock("""target_hp = sheet_of(target_id, "HP")
sheet_of(target_id, "HP", 50)
sheet_of("Арагорн", "status", "dead")""")
                HelpText("Поиск игрока: 1) UUID → ID  2) имя → game.player_id()  3) \"self\" → game.me")

                HelpDivider()
                HelpHeader("🎮 Объект game")
                HelpFuncTable(listOf<Pair<String, String>>(
                    "game.me" to "ID текущего self",
                    "game.players" to "Список ID всех игроков",
                    "game.player_name(id)" to "Имя игрока по ID",
                    "game.player_id(name)" to "ID игрока по имени"
                ))
                CodeBlock("""output("Мой ID: {game.me}")
for pid in game.players:
    name = game.player_name(pid)
    output("Игрок: {name}")""")

                HelpDivider()
                HelpHeader("⚡ Определение нод")
                HelpSubheader("@node — создаёт execute-порты")
                HelpText("Все идентификаторы, вызванные как name() внутри @node (кроме builtins), становятся execute-портами.")
                CodeBlock("""@node("Проверка ловкости")
func dex_check(dc: number):
    roll = 1d20 + modifier(sheet("DEX"))
    if roll >= dc:
        output("Успех!")
        success()       # → порт "успех"
    else:
        output("Провал!")
        fail()          # → порт "провал" """)

                HelpSubheader("@on — реакция на события")
                HelpText("Выполняется при изменении поля персонажа.")
                CodeBlock("""@on("HP", "changed")
def on_hp_change():
    output("HP: {sheet("HP")}")

@on("HP", "<= 0")
def on_ko():
    output("Нокаут!")
    sheet("status", "unconscious")""")

                HelpDivider()
                HelpHeader("📦 Встроенные функции")
                HelpFuncTable(listOf<Pair<String, String>>(
                    "output(text)" to "Вывод в лог",
                    "sheet(field)" to "Чтение своего поля",
                    "sheet(field, val)" to "Запись своего поля",
                    "sheet_of(t,f)" to "Чтение поля игрока",
                    "sheet_of(t,f,v)" to "Запись поля игрока",
                    "send(id, msg)" to "Сообщение игроку",
                    "dice(\"2d6+3\")" to "Бросок дайсов",
                    "modifier(v)" to "D&D модификатор",
                    "advantage(e)" to "С преимуществом",
                    "disadvantage(e)" to "С помехой",
                    "random(min,max)" to "Случайное число",
                    "lookup(t,k)" to "Поиск в таблице",
                    "split(s,sep)" to "Разделить строку",
                    "join(list,sep)" to "Соединить строку",
                    "number(s)" to "→ число",
                    "string(v)" to "→ строка",
                    "len(x)" to "Длина списка/строки",
                    "round(v) / floor(v)" to "Округление",
                    "abs(v)" to "Модуль",
                    "min(a,b) / max(a,b)" to "Мин/макс"
                ))

                HelpDivider()
                HelpHeader("📊 Таблицы и интерполяция")
                CodeBlock("table loot = \"\"\"\n1-5: медная монета\n6-15: серебряная\n16-20: золотая\"\"\"\nresult = lookup(loot, 1d20)\noutput(\"Вы получили: {result}\")")
                HelpText("Строковая интерполяция: {\"Урон: {1d8 + 3}\"}")

                HelpDivider()
                HelpHeader("🏗 Архитектура")
                CodeBlock("""domain/dndscript/
├── lexer/   — токены
├── parser/  — AST
├── interpreter/ — выполнение
├── compiler/ — @node → порты
└── models/""")

                Spacer(Modifier.height(8.dp))
            }
        },
        confirmButton = {}
    )
}
