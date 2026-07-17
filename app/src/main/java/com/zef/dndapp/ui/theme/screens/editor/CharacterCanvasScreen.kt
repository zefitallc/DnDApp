package com.zef.dndapp.ui.theme.screens.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zef.dndapp.viewmodel.MainViewModel
import kotlin.math.roundToInt

private const val HEADER_PREFIX = "__header_"
private const val TEXT_PREFIX = "__text_"

private data class SectionColor(val header: Color, val border: Color, val bg: Color)

private val sectionColors = listOf(
    SectionColor(Color(0xFF7B61FF), Color(0xFF7B61FF), Color(0xFF1A1A2E)),
    SectionColor(Color(0xFFFF6969), Color(0xFFFF6969), Color(0xFF2E1A1A)),
    SectionColor(Color(0xFF4A90D9), Color(0xFF4A90D9), Color(0xFF1A1A2E)),
    SectionColor(Color(0xFF50C878), Color(0xFF50C878), Color(0xFF1A2E1A)),
    SectionColor(Color(0xFFE5A050), Color(0xFFE5A050), Color(0xFF2E2E1A)),
    SectionColor(Color(0xFFFF85C8), Color(0xFFFF85C8), Color(0xFF2E1A2E)),
    SectionColor(Color(0xFF64FFDA), Color(0xFF64FFDA), Color(0xFF1A2E2E)),
    SectionColor(Color(0xFFD4E157), Color(0xFFD4E157), Color(0xFF2E2E1A)),
    SectionColor(Color(0xFFFFF176), Color(0xFFFFF176), Color(0xFF3E2E0A))
)

private fun Color.luminance(): Double = 0.299 * red + 0.587 * green + 0.114 * blue

private fun Color.textForBackground(): Color =
    if (luminance() > 0.5) Color(0xFF1A1A2E) else Color(0xFFF5F5F5)

private fun Color.darkerBg(): Color {
    val f = 0.15f
    return Color((red * (1 - f)).coerceIn(0f, 1f), (green * (1 - f)).coerceIn(0f, 1f), (blue * (1 - f)).coerceIn(0f, 1f), alpha)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CharacterCanvasScreen(
    mainViewModel: MainViewModel,
    characterPlayerId: String,
    onBack: () -> Unit
) {
    val availableDefs by mainViewModel.availableDefinitions.collectAsState()
    val sessionState by mainViewModel.sessionState.collectAsState()
    val characterData = sessionState.characterData[characterPlayerId]

    var selectedDefId by remember { mutableStateOf<String?>(characterData?.definitionId?.ifBlank { null }) }
    var showAddMenu by remember { mutableStateOf(false) }
    var canvasOffset by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var showDefPicker by remember { mutableStateOf(selectedDefId == null) }
    var contextMenuVarId by remember { mutableStateOf<String?>(null) }
    var editingTextVarId by remember { mutableStateOf<String?>(null) }
    var editTextValue by remember { mutableStateOf("") }

    val selectedDefinition = availableDefs.find { it.id == selectedDefId }
    val placedFields = characterData?.placedFields ?: emptyList()
    val fieldValues = characterData?.fieldValues ?: emptyMap()
    var uuidCounter by remember { mutableStateOf(0) }

    fun addWidget(variableId: String, value: String) {
        val cx = if (canvasSize.width > 0) (canvasSize.width / 2f) - canvasOffset.x else 100f
        val cy = if (canvasSize.height > 0) (canvasSize.height / 2f) - canvasOffset.y else 100f
        mainViewModel.addPlacedField(characterPlayerId, variableId, cx, cy)
        mainViewModel.updateCharacterField(characterPlayerId, selectedDefId ?: "", variableId, value)
    }

    fun defaultWidthFor(isH: Boolean, isT: Boolean): Float = when {
        isH -> 220f; isT -> 260f; else -> 180f
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Лист персонажа", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = { TextButton(onClick = onBack) { Text("← Назад") } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF252540)).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Набор:", color = Color.White, fontSize = 14.sp)
                TextButton(onClick = { showDefPicker = true }, modifier = Modifier.height(36.dp)) {
                    Text(selectedDefinition?.name ?: "Выбрать...", fontSize = 14.sp, color = Color.White)
                }
                DropdownMenu(expanded = showDefPicker, onDismissRequest = { showDefPicker = false }) {
                    if (availableDefs.isEmpty()) {
                        DropdownMenuItem(text = { Text("Нет доступных наборов") }, onClick = { showDefPicker = false })
                    } else {
                        availableDefs.forEach { def ->
                            val isActive = def.id == selectedDefId
                            DropdownMenuItem(
                                text = { Text(def.name, fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal) },
                                onClick = {
                                    if (characterData == null) mainViewModel.createCharacterWithId(characterPlayerId, def, def.name)
                                    else if (selectedDefId != def.id) mainViewModel.updateCharacterDefinition(characterPlayerId, def.id)
                                    selectedDefId = def.id; showDefPicker = false
                                }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xFF1E1E2E)).padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    FilledTonalButton(onClick = { showAddMenu = true }, modifier = Modifier.height(32.dp)) { Text("+ Элемент", fontSize = 12.sp) }
                    DropdownMenu(expanded = showAddMenu, onDismissRequest = { showAddMenu = false }) {
                        DropdownMenuItem(text = { Text("Заголовок", fontWeight = FontWeight.Bold) }, onClick = {
                            if (selectedDefId == null) selectedDefId = availableDefs.firstOrNull()?.id
                            uuidCounter++; addWidget("${HEADER_PREFIX}$uuidCounter", "Новый раздел"); showAddMenu = false
                        })
                        DropdownMenuItem(text = { Text("Текст") }, onClick = {
                            if (selectedDefId == null) selectedDefId = availableDefs.firstOrNull()?.id
                            uuidCounter++; addWidget("${TEXT_PREFIX}$uuidCounter", "текст..."); showAddMenu = false
                        })
                        if (selectedDefId != null) {
                            HorizontalDivider()
                            val availableVars = selectedDefinition?.variables?.filter { v -> placedFields.none { it.variableId == v.id } } ?: emptyList()
                            if (availableVars.isEmpty()) {
                                DropdownMenuItem(text = { Text("Все значения уже на листе") }, onClick = { showAddMenu = false })
                            } else {
                                availableVars.forEach { variable ->
                                    DropdownMenuItem(text = { Text(variable.name) }, onClick = { addWidget(variable.id, variable.defaultValue); showAddMenu = false })
                                }
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds().onSizeChanged { canvasSize = it }
                    .background(Color(0xFF1E1E2E))
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            canvasOffset = Offset(canvasOffset.x + dragAmount.x, canvasOffset.y + dragAmount.y)
                        }
                    }
            ) {
                placedFields.forEachIndexed { idx, placed ->
                    val colorIdx = if (placed.colorIndex in sectionColors.indices) placed.colorIndex else idx % sectionColors.size
                    val sc = sectionColors[colorIdx]
                    val isCustomColor = placed.colorIndex >= 0
                    val bgColor = if (isCustomColor) sc.border.darkerBg() else sc.bg
                    val textColor = Color.White
                    val borderColor = if (isCustomColor) sc.border else sc.border.copy(alpha = 0.5f)
                    val inputBorderColor = sc.border

                    val isHeader = placed.variableId.startsWith(HEADER_PREFIX)
                    val isText = placed.variableId.startsWith(TEXT_PREFIX)
                    val isValue = !isHeader && !isText

                    val displayLabel = if (isHeader || isText) fieldValues[placed.variableId] ?: ""
                    else selectedDefinition?.variables?.find { it.id == placed.variableId }?.name ?: placed.variableId

                    val displayValue = if (isValue) {
                        val v = selectedDefinition?.variables?.find { it.id == placed.variableId }
                        fieldValues[placed.variableId] ?: v?.defaultValue ?: ""
                    } else ""

                    val defW = defaultWidthFor(isHeader, isText)
                    val wDp = if (placed.customWidth > 0f) placed.customWidth else defW
                    val hDp = if (placed.customHeight > 0f) placed.customHeight else 0f

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(
                                if (placed.isPinned) placed.x.roundToInt()
                                else (canvasOffset.x + placed.x).roundToInt(),
                                if (placed.isPinned) placed.y.roundToInt()
                                else (canvasOffset.y + placed.y).roundToInt()
                            ) }
                            .width(wDp.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(wDp.dp)
                                .then(if (hDp > 0f) Modifier.height(hDp.dp) else Modifier.wrapContentHeight())
                                .background(bgColor, RoundedCornerShape(8.dp))
                                .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (isHeader || isText) {
                                            editTextValue = fieldValues[placed.variableId] ?: ""
                                            editingTextVarId = placed.variableId
                                        }
                                    },
                                    onLongClick = { contextMenuVarId = placed.variableId }
                                )
                                .pointerInput(placed.variableId, placed.isPinned) {
                                    if (!placed.isPinned) {
                                        detectDragGestures(
                                            onDragStart = { },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                mainViewModel.movePlacedField(characterPlayerId, placed.variableId, dragAmount.x, dragAmount.y)
                                            }
                                        )
                                    }
                                }
                        ) {
                            Column(modifier = Modifier.padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 8.dp)) {
                                if (placed.isPinned) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("📌", fontSize = 10.sp)
                                        Spacer(Modifier.width(4.dp))
                                        if (isHeader) {
                                            Text(displayLabel, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = textColor)
                                        } else if (isText) {
                                            Text(displayLabel, fontSize = 12.sp, color = textColor, softWrap = true)
                                        }
                                    }
                                } else {
                                    if (isHeader) {
                                        Text(displayLabel, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = textColor)
                                    } else if (isText) {
                                        Text(displayLabel, fontSize = 12.sp, color = textColor, softWrap = true)
                                    }
                                }
                                if (isValue) {
                                    val variable = selectedDefinition?.variables?.find { it.id == placed.variableId }
                                    Text(displayLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                                    Spacer(Modifier.height(4.dp))
                                    val isNumeric = variable?.type == "int" || variable?.type == "number"
                                    OutlinedTextField(
                                        value = displayValue,
                                        onValueChange = { newValue ->
                                            if (selectedDefId != null) mainViewModel.updateCharacterField(characterPlayerId, selectedDefId!!, placed.variableId, newValue)
                                        },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        textStyle = MaterialTheme.typography.bodyMedium,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = inputBorderColor,
                                            unfocusedBorderColor = inputBorderColor.copy(alpha = 0.3f),
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            cursorColor = Color.White
                                        ),
                                        keyboardOptions = KeyboardOptions(keyboardType = if (isNumeric) KeyboardType.Number else KeyboardType.Text)
                                    )
                                    val range = buildString {
                                        if (variable != null) {
                                            if (variable.min.isNotBlank()) append("мин: ${variable.min}")
                                            if (variable.min.isNotBlank() && variable.max.isNotBlank()) append(" ")
                                            if (variable.max.isNotBlank()) append("макс: ${variable.max}")
                                        }
                                    }
                                    if (range.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(range, fontSize = 10.sp, color = textColor.copy(alpha = 0.5f))
                                    }
                                }
                            }
                        }

                        if (contextMenuVarId == placed.variableId) {
                            var showColorPicker by remember { mutableStateOf(false) }
                            DropdownMenu(expanded = true, onDismissRequest = { contextMenuVarId = null }) {
                                if (isHeader || isText) {
                                    DropdownMenuItem(text = { Text("Изменить текст") }, onClick = { editTextValue = fieldValues[placed.variableId] ?: ""; editingTextVarId = placed.variableId; contextMenuVarId = null })
                                    HorizontalDivider()
                                }
                                DropdownMenuItem(
                                    text = { Text(if (placed.isPinned) "📌 Открепить" else "📌 Закрепить") },
                                    onClick = { mainViewModel.togglePinPlacedField(characterPlayerId, placed.variableId); contextMenuVarId = null }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(text = { Text("🎨 Цвет") }, onClick = { showColorPicker = true })
                                if (showColorPicker) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text("Выберите цвет:", fontSize = 12.sp)
                                        Spacer(Modifier.height(8.dp))
                                        val cols = 3
                                        sectionColors.chunked(cols).forEach { row ->
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                row.forEachIndexed { ri, scolor ->
                                                    val cIdx = sectionColors.indexOf(scolor)
                                                    val isSelected = colorIdx == cIdx
                                                    Box(
                                                        modifier = Modifier
                                                            .size(28.dp)
                                                            .background(scolor.border, RoundedCornerShape(4.dp))
                                                            .border(if (isSelected) 2.dp else 0.dp, if (isSelected) Color.White else Color.Transparent, RoundedCornerShape(4.dp))
                                                            .clickable {
                                                                mainViewModel.setPlacedFieldColor(characterPlayerId, placed.variableId, if (isSelected) -1 else cIdx)
                                                                contextMenuVarId = null
                                                            }
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(6.dp))
                                        }
                                    }
                                }
                                HorizontalDivider()
                                DropdownMenuItem(text = { Text("Удалить", color = MaterialTheme.colorScheme.error) }, onClick = { mainViewModel.removePlacedField(characterPlayerId, placed.variableId); contextMenuVarId = null })
                            }
                        }
                    }
                }

                when {
                    selectedDefId == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Выберите набор значений вверху", color = Color(0xFFB0BEC5), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    }
                    placedFields.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Нажмите «+ Элемент» чтобы добавить поля на лист", color = Color(0xFFB0BEC5), fontSize = 14.sp)
                    }
                }
            }

            if (placedFields.isNotEmpty() && selectedDefId != null) {
                Row(Modifier.fillMaxWidth().background(Color(0xFF1E1E2E)).padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.Center) {
                    Text("Долгое нажатие → закрепить / цвет / удалить", fontSize = 10.sp, color = Color(0xFFB0BEC5).copy(alpha = 0.4f))
                }
            }
        }
    }

    editingTextVarId?.let { vid ->
        AlertDialog(
            onDismissRequest = { editingTextVarId = null },
            title = { Text("Редактировать текст") },
            text = { OutlinedTextField(value = editTextValue, onValueChange = { editTextValue = it }, modifier = Modifier.fillMaxWidth(), minLines = 2) },
            confirmButton = { Button(onClick = { mainViewModel.updateCharacterField(characterPlayerId, selectedDefId ?: "", vid, editTextValue); editingTextVarId = null }) { Text("Готово") } },
            dismissButton = { TextButton(onClick = { editingTextVarId = null }) { Text("Отмена") } }
        )
    }
}


