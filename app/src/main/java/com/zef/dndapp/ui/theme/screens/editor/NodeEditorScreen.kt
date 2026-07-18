package com.zef.dndapp.ui.theme.screens.editor

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntSize
import com.zef.dndapp.domain.interpreter.ExecutionLog
import com.zef.dndapp.domain.model.node.*
import com.zef.dndapp.viewmodel.NodeEditorViewModel
import kotlin.math.roundToInt

private val NODE_WIDTH = 180.dp
private val HEADER_HEIGHT = 36.dp
private val PORT_HEIGHT = 28.dp
private val PORT_RADIUS = 7.dp

private enum class EditorMode(val label: String) {
    PAN("Камера"),
    DRAG("Ноды"),
    CONNECT("Связи")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NodeEditorScreen(
    viewModel: NodeEditorViewModel,
    onBack: () -> Unit,
    executionLog: List<ExecutionLog> = emptyList(),
    onExecuteGraph: (NodeGraph) -> Unit = {},
    characters: List<Pair<String, String>> = emptyList(),
    debugNodeId: String? = null,
    isDebugging: Boolean = false,
    onDebugStep: () -> Unit = {},
    onDebugContinue: () -> Unit = {},
    onDebugStop: () -> Unit = {},
    onDebugGraph: (NodeGraph) -> Unit = {},
    onOpenDnDScriptEditor: () -> Unit = {}
) {
    val graph by viewModel.graph.collectAsState()
    val selectedNodeId by viewModel.selectedNodeId.collectAsState()
    val connectingPort by viewModel.connectingPort.collectAsState()
    val savedGraphs by viewModel.savedGraphs.collectAsState()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val importContract = ActivityResultContracts.OpenDocument()
    val importLauncher = rememberLauncherForActivityResult(importContract) { uri: android.net.Uri? ->
        if (uri != null) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                val json = inputStream?.bufferedReader()?.readText() ?: return@rememberLauncherForActivityResult
                inputStream?.close()
                val success = viewModel.importGraphFromJson(json)
                if (!success) {
                    android.widget.Toast.makeText(context, "Ошибка импорта: некорректный JSON", android.widget.Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                android.widget.Toast.makeText(context, "Ошибка импорта: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    var showAddMenu by remember { mutableStateOf(false) }
    var showGraphList by remember { mutableStateOf(false) }
    var showHelpForNode by remember { mutableStateOf<NodeType?>(null) }
    var canvasOffset by remember { mutableStateOf(Offset.Zero) }
    var scale by remember { mutableStateOf(1f) }
    var draggedNodeId by remember { mutableStateOf<String?>(null) }
    var contextMenuNodeId by remember { mutableStateOf<String?>(null) }
    var editorMode by remember { mutableStateOf(EditorMode.DRAG) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var renameDialogGraphId by remember { mutableStateOf<String?>(null) }
    var renameDialogText by remember { mutableStateOf("") }

    val density = LocalDensity.current
    val nodeW = with(density) { NODE_WIDTH.toPx() }
    val headerH = with(density) { HEADER_HEIGHT.toPx() }
    val portH = with(density) { PORT_HEIGHT.toPx() }
    val portPaddingPx = with(density) { 2.dp.toPx() }
    val portRadiusPx = with(density) { PORT_RADIUS.toPx() }
    val portOffsetX = portPaddingPx + portRadiusPx
    val portHitRadiusPx = with(density) { 16.dp.toPx() }
    val portHitRadiusSq = portHitRadiusPx * portHitRadiusPx

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("Редактор механик", style = MaterialTheme.typography.titleMedium)
                },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("← Назад") }
                }
            )
        }
    ) { padding ->

        val nodeColors = graph.nodes.associate { n -> n.id to Color(n.type.color) }
        val portTypeColors = PortType.entries.associate { pt -> pt to Color(pt.color) }

        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isDebugging) Color(0xFF1B3A1B) else Color(0xFF252540))
                    .fillMaxWidth()
                    .background(if (isDebugging) Color(0xFF1B3A1B) else Color(0xFF252540))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isDebugging) {
                    Text(
                        "🐞 Отладка",
                        color = Color(0xFF81C784),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    FilledTonalButton(
                        onClick = onDebugStep,
                        modifier = Modifier.height(26.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFF43A047)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("▶ Шаг", fontSize = 11.sp)
                    }
                    FilledTonalButton(
                        onClick = onDebugContinue,
                        modifier = Modifier.height(26.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFF2E7D32)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("▶▶ Продолжить", fontSize = 11.sp)
                    }
                    FilledTonalButton(
                        onClick = onDebugStop,
                        modifier = Modifier.height(26.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFC62828)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("■ Стоп", fontSize = 11.sp)
                    }
                } else {
                    EditorMode.entries.forEach { mode ->
                        FilterChip(
                            selected = editorMode == mode,
                            onClick = { editorMode = mode },
                            label = { Text(mode.label, fontSize = 11.sp) },
                            modifier = Modifier.height(26.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = when (mode) {
                                    EditorMode.PAN -> Color(0xFF4A90D9)
                                    EditorMode.DRAG -> Color(0xFF7B61FF)
                                    EditorMode.CONNECT -> Color(0xFFE5A050)
                                },
                                selectedLabelColor = Color.White
                            )
                        )
                    }

                    FilledTonalButton(
                        onClick = onOpenDnDScriptEditor,
                        modifier = Modifier.height(26.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("DnDScript IDE", fontSize = 11.sp)
                    }

                    Spacer(Modifier.weight(1f))

                    FilterChip(
                        selected = false,
                        onClick = { onDebugGraph(graph) },
                        label = { Text("🐞 Debug", fontSize = 11.sp) },
                        modifier = Modifier.height(26.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color(0xFF1B5E20)
                        )
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E1E2E))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = { scale = (scale / 1.5f).coerceIn(0.3f, 3f) },
                    modifier = Modifier.height(36.dp)
                ) {
                    Text("-", fontSize = 16.sp)
                }
                Text(
                    "${(scale * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFB0BEC5)
                )
                FilledTonalButton(
                    onClick = { scale = (scale * 1.5f).coerceIn(0.3f, 3f) },
                    modifier = Modifier.height(36.dp)
                ) {
                    Text("+", fontSize = 16.sp)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E1E2E))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = { onExecuteGraph(graph) },
                    modifier = Modifier.height(36.dp)
                ) {
                    Text("▶ Run", fontSize = 14.sp)
                }

                Box {
                    FilledTonalButton(
                        onClick = { showGraphList = true },
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("Графы", fontSize = 14.sp)
                    }
                    DropdownMenu(
                        expanded = showGraphList,
                        onDismissRequest = { showGraphList = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("+ Новый граф", fontWeight = FontWeight.Bold) },
                            onClick = {
                                viewModel.newGraph()
                                showGraphList = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("💾 Сохранить") },
                            onClick = {
                                viewModel.saveGraph()
                                showGraphList = false
                            }
                        )
                        HorizontalDivider()

                        if (savedGraphs.isEmpty()) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "(нет сохранённых графов)",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                onClick = { }
                            )
                        }

                        savedGraphs.forEach { g ->
                            val isCurrent = g.id == graph.id
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .combinedClickable(
                                                onClick = {
                                                    viewModel.loadGraph(g.id)
                                                    showGraphList = false
                                                },
                                                onLongClick = {
                                                    renameDialogGraphId = g.id
                                                    renameDialogText = g.name
                                                }
                                            ),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            g.name,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                viewModel.deleteGraph(g.id)
                                                showGraphList = false
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Text("✕", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                },
                                onClick = {
                                    viewModel.loadGraph(g.id)
                                    showGraphList = false
                                }
                            )
                        }

                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("📤 Экспорт JSON") },
                            onClick = {
                                val json = viewModel.exportGraphJson()
                                val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(android.content.Intent.EXTRA_TEXT, json)
                                    putExtra(android.content.Intent.EXTRA_SUBJECT, graph.name)
                                }
                                context.startActivity(android.content.Intent.createChooser(sendIntent, "Экспорт графа"))
                                showGraphList = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("📥 Импорт JSON") },
                            onClick = {
                                importLauncher.launch(arrayOf("application/json", "*/*"))
                                showGraphList = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("📋 Вставить из буфера") },
                            onClick = {
                                val text = clipboardManager.getText()?.text
                                if (text != null && viewModel.importGraphFromJson(text)) {
                                    android.widget.Toast.makeText(context, "Граф вставлен из буфера", android.widget.Toast.LENGTH_SHORT).show()
                                } else {
                                    android.widget.Toast.makeText(context, "Ошибка: в буфере нет валидного JSON графа", android.widget.Toast.LENGTH_LONG).show()
                                }
                                showGraphList = false
                            }
                        )
                    }

                }

                Spacer(Modifier.weight(1f))

                Box {
                    FilledTonalButton(
                        onClick = { showAddMenu = true },
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("+ Нод", fontSize = 14.sp)
                    }
                    DropdownMenu(
                        expanded = showAddMenu,
                        onDismissRequest = { showAddMenu = false }
                    ) {
                        val sortedTypes = NodeType.entries.sortedBy { it.displayName }
                        sortedTypes.forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type.displayName) },
                                onClick = {
                                    val cx = if (canvasSize.width > 0) ((canvasSize.width / 2f) - canvasOffset.x) / scale else 100f
                                    val cy = if (canvasSize.height > 0) ((canvasSize.height / 2f) - canvasOffset.y) / scale else 100f
                                    viewModel.addNode(type, cx, cy)
                                    showAddMenu = false
                                }
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .onSizeChanged { canvasSize = it }
                    .background(Color(0xFF1E1E2E))
                    .pointerInput(editorMode) {
                        detectTapGestures(
                            onTap = { tapOffset ->
                                val adjX = (tapOffset.x - canvasOffset.x) / scale
                                val adjY = (tapOffset.y - canvasOffset.y) / scale

                                if (editorMode == EditorMode.CONNECT) {
                                    var tappedPort: Triple<String, String, Boolean>? = null
                                    for (node in graph.nodes) {
                                        for (i in node.inputs.indices) {
                                            val px = node.x + portOffsetX
                                            val py = node.y + headerH + portH / 2 + i * portH
                                            val dx = adjX - px
                                            val dy = adjY - py
                                            if (dx * dx + dy * dy < portHitRadiusSq) {
                                                tappedPort = Triple(node.id, node.inputs[i].id, false)
                                            }
                                        }
                                        for (i in node.outputs.indices) {
                                            val px = node.x + nodeW - portOffsetX
                                            val py = node.y + headerH + portH * node.inputs.size + portH / 2 + i * portH
                                            val dx = adjX - px
                                            val dy = adjY - py
                                            if (dx * dx + dy * dy < portHitRadiusSq) {
                                                tappedPort = Triple(node.id, node.outputs[i].id, true)
                                            }
                                        }
                                    }
                                    if (tappedPort != null) {
                                        val (nId, pId, _) = tappedPort
                                        if (connectingPort != null) {
                                            viewModel.completeConnection(nId, pId)
                                        } else {
                                            viewModel.startConnection(nId, pId)
                                        }
                                    } else {
                                        if (connectingPort != null) viewModel.cancelConnection()
                                    }
                                } else if (editorMode == EditorMode.DRAG) {
                                    var tappedNode: String? = null
                                    for (node in graph.nodes) {
                                        val nx = canvasOffset.x + node.x * scale
                                        val ny = canvasOffset.y + node.y * scale
                                        val w = nodeW * scale
                                        val h = (headerH + portH * (node.inputs.size + node.outputs.size)) * scale
                                        if (tapOffset.x in nx..(nx + w) && tapOffset.y in ny..(ny + h)) {
                                            tappedNode = node.id
                                            break
                                        }
                                    }
                                    if (tappedNode != null) {
                                        viewModel.selectNode(tappedNode)
                                    } else {
                                        viewModel.selectNode(null)
                                    }
                                }
                            },
                            onLongPress = { tapOffset ->
                                if (editorMode == EditorMode.DRAG) {
                                    for (node in graph.nodes) {
                                        val nx = canvasOffset.x + node.x * scale
                                        val ny = canvasOffset.y + node.y * scale
                                        val w = nodeW * scale
                                        val h = (headerH + portH * (node.inputs.size + node.outputs.size)) * scale
                                        if (tapOffset.x in nx..(nx + w) && tapOffset.y in ny..(ny + h)) {
                                            contextMenuNodeId = node.id
                                            viewModel.selectNode(node.id)
                                            break
                                        }
                                    }
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(0.3f, 3f)
                            scale = newScale
                            canvasOffset = Offset(
                                canvasOffset.x + pan.x,
                                canvasOffset.y + pan.y
                            )
                        }
                    }
                    .pointerInput(editorMode) {
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                if (editorMode == EditorMode.PAN) {
                                    draggedNodeId = null
                                } else if (editorMode == EditorMode.DRAG) {
                                    val adjX = (startOffset.x - canvasOffset.x) / scale
                                    val adjY = (startOffset.y - canvasOffset.y) / scale
                                    draggedNodeId = null
                                    for (node in graph.nodes) {
                                        val nx = node.x
                                        val ny = node.y
                                        val w = nodeW
                                        val h = headerH + portH * (node.inputs.size + node.outputs.size)
                                        if (adjX in nx..(nx + w) && adjY in ny..(ny + h)) {
                                            draggedNodeId = node.id
                                            break
                                        }
                                    }
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                if (editorMode == EditorMode.PAN) {
                                    canvasOffset += dragAmount
                                } else if (editorMode == EditorMode.DRAG) {
                                    val id = draggedNodeId
                                    if (id != null) {
                                        viewModel.moveNode(id, dragAmount.x / scale, dragAmount.y / scale)
                                    }
                                }
                            },
                            onDragEnd = { draggedNodeId = null },
                            onDragCancel = { draggedNodeId = null }
                        )
                    }
                    .graphicsLayer(scaleX = scale, scaleY = scale)
            ) {
                graph.connections.forEach { conn ->
                    val fromNode = graph.nodes.find { it.id == conn.fromNodeId }
                    val toNode = graph.nodes.find { it.id == conn.toNodeId }
                    if (fromNode != null && toNode != null) {
                        val outIdx = fromNode.outputs.indexOfFirst { it.id == conn.fromPortId }
                        val inIdx = toNode.inputs.indexOfFirst { it.id == conn.toPortId }
                        if (outIdx >= 0 && inIdx >= 0) {
                            val x1 = canvasOffset.x + fromNode.x + nodeW - portOffsetX
                            val y1 = canvasOffset.y + fromNode.y + headerH + portH * fromNode.inputs.size + portH / 2 + outIdx * portH
                            val x2 = canvasOffset.x + toNode.x + portOffsetX
                            val y2 = canvasOffset.y + toNode.y + headerH + portH / 2 + inIdx * portH

                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val dx = (x2 - x1).coerceAtLeast(100f)
                                val path = Path().apply {
                                    moveTo(x1, y1)
                                    cubicTo(x1 + dx / 2, y1, x2 - dx / 2, y2, x2, y2)
                                }
                                drawPath(path, Color(0xFFB0BEC5), style = Stroke(width = 2.5f))
                            }
                        }
                    }
                }

                graph.nodes.forEach { node ->
                    val nodeX = canvasOffset.x + node.x
                    val nodeY = canvasOffset.y + node.y
                    val color = nodeColors[node.id] ?: Color.Gray
                    val isDebugNode = node.id == debugNodeId

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(nodeX.roundToInt(), nodeY.roundToInt()) }
                            .width(NODE_WIDTH)
                            .shadow(if (isDebugNode) 12.dp else 4.dp, RoundedCornerShape(10.dp))
                            .then(
                                if (isDebugNode) Modifier.border(3.dp, Color(0xFF43A047), RoundedCornerShape(10.dp))
                                else Modifier
                            )
                            .background(
                                MaterialTheme.colorScheme.surface,
                                RoundedCornerShape(10.dp)
                            )
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(HEADER_HEIGHT)
                                    .background(color, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    node.label,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            node.inputs.forEachIndexed { i, port ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(PORT_HEIGHT)
                                        .padding(start = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(PORT_RADIUS * 2)
                                            .clip(CircleShape)
                                            .background(portTypeColors[port.portType] ?: Color.Gray)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        port.label,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (node.inputs.isNotEmpty() && node.outputs.isNotEmpty()) {
                                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            }

                            node.outputs.forEachIndexed { i, port ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(PORT_HEIGHT)
                                        .padding(end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Text(
                                        port.label,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(PORT_RADIUS * 2)
                                            .clip(CircleShape)
                                            .background(portTypeColors[port.portType] ?: Color.Gray)
                                    )
                                }
                            }

                            if (node.params.isNotEmpty()) {
                                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                    node.params.forEach { (key, value) ->
                                        Text(
                                            "$key: $value",
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                        )
                                    }
                                }
                            }
                        }

                        if (selectedNodeId == node.id) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(Color.Transparent, RoundedCornerShape(10.dp))
                                    .border(2.dp, color, RoundedCornerShape(10.dp))
                            )
                        }
                    }
                }

                val pulseTransition = rememberInfiniteTransition()
                val pulseScale by pulseTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = 1.6f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(600, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "portPulse"
                )

                connectingPort?.let { (fromNodeId, fromPortId) ->
                    val fromNode = graph.nodes.find { it.id == fromNodeId }
                    if (fromNode != null) {
                        val isOutput = fromNode.outputs.any { it.id == fromPortId }
                        val idx = if (isOutput)
                            fromNode.outputs.indexOfFirst { it.id == fromPortId }
                        else
                            fromNode.inputs.indexOfFirst { it.id == fromPortId }
                        if (idx >= 0) {
                            val px = if (isOutput) canvasOffset.x + fromNode.x + nodeW - portOffsetX else canvasOffset.x + fromNode.x + portOffsetX
                            val py = if (isOutput) canvasOffset.y + fromNode.y + headerH + portH * fromNode.inputs.size + portH / 2 + idx * portH else canvasOffset.y + fromNode.y + headerH + portH / 2 + idx * portH
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset((px - 12f).toInt(), (py - 12f).toInt()) }
                                    .size(24.dp)
                                    .graphicsLayer(scaleX = pulseScale, scaleY = pulseScale)
                                    .clip(CircleShape)
                                    .background(Color(0xFFB0BEC5).copy(alpha = 0.6f))
                            )
                        }
                    }
                }

                if (connectingPort != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            "1. Тапни на выходной порт (○ справа) → 2. Тапни на входной порт (○ слева другого нода)",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                contextMenuNodeId?.let { nodeId ->
                    val node = graph.nodes.find { it.id == nodeId } ?: return@let
                    val nx = canvasOffset.x + node.x
                    val ny = canvasOffset.y + node.y

                    Box(
                        modifier = Modifier
                            .offset { IntOffset((nx + nodeW / 2).roundToInt(), (ny + headerH / 2).roundToInt()) }
                    ) {
                        DropdownMenu(
                            expanded = true,
                            onDismissRequest = { contextMenuNodeId = null }
                        ) {
                            if (node.type == NodeType.MATH) {
                                val ops = listOf("+", "-", "*", "/")
                                Text(
                                    "Оператор:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                ops.forEach { op ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                op,
                                                fontWeight = if (node.params["operator"] == op) FontWeight.Bold else FontWeight.Normal,
                                                color = if (node.params["operator"] == op) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            viewModel.updateNodeParam(nodeId, "operator", op)
                                            contextMenuNodeId = null
                                        }
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.DICE_ROLL) {
                                Text(
                                    "Дайс:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                listOf("1d4", "1d6", "1d8", "1d10", "1d12", "1d20", "1d100").forEach { dice ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                dice,
                                                fontWeight = if (node.params["formula"] == dice) FontWeight.Bold else FontWeight.Normal,
                                                color = if (node.params["formula"] == dice) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            viewModel.updateNodeParam(nodeId, "formula", dice)
                                            contextMenuNodeId = null
                                        }
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.COMPARE) {
                                val ops = listOf("==", "!=", ">", "<", ">=", "<=")
                                Text(
                                    "Оператор:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                ops.forEach { op ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                op,
                                                fontWeight = if (node.params["operator"] == op) FontWeight.Bold else FontWeight.Normal,
                                                color = if (node.params["operator"] == op) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            viewModel.updateNodeParam(nodeId, "operator", op)
                                            contextMenuNodeId = null
                                        }
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.LOOP) {
                                Text(
                                    "Число повторов:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                listOf("1", "2", "3", "5", "10", "20").forEach { c ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                c,
                                                fontWeight = if (node.params["count"] == c) FontWeight.Bold else FontWeight.Normal,
                                                color = if (node.params["count"] == c) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            viewModel.updateNodeParam(nodeId, "count", c)
                                            contextMenuNodeId = null
                                        }
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.DELAY) {
                                Text(
                                    "Секунд:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                listOf("0.5", "1", "2", "3", "5", "10").forEach { s ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                s,
                                                fontWeight = if (node.params["seconds"] == s) FontWeight.Bold else FontWeight.Normal,
                                                color = if (node.params["seconds"] == s) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            viewModel.updateNodeParam(nodeId, "seconds", s)
                                            contextMenuNodeId = null
                                        }
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.BRANCH) {
                                Text(
                                    "Число веток:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                listOf("2", "3", "4", "5", "6", "8").forEach { c ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "$c ветки",
                                                fontWeight = if (node.params["branches"] == c) FontWeight.Bold else FontWeight.Normal,
                                                color = if (node.params["branches"] == c) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            viewModel.updateBranchCount(nodeId, c.toInt())
                                            contextMenuNodeId = null
                                        }
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.EVENT) {
                                Text(
                                    "Поле листа:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = node.params["fieldId"] ?: "",
                                        onValueChange = { viewModel.updateNodeParam(nodeId, "fieldId", it) },
                                        label = { Text("ID поля") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.MODIFIER) {
                                Text(
                                    "Характеристика:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                listOf("str", "dex", "con", "int", "wis", "cha").forEach { stat ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stat.uppercase(),
                                                fontWeight = if (node.params["stat"] == stat) FontWeight.Bold else FontWeight.Normal,
                                                color = if (node.params["stat"] == stat) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            viewModel.updateNodeParam(nodeId, "stat", stat)
                                            contextMenuNodeId = null
                                        }
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.SHEET_FIELD) {
                                Text(
                                    "Значение:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = node.params["fieldId"] ?: "",
                                        onValueChange = { viewModel.updateNodeParam(nodeId, "fieldId", it) },
                                        label = { Text("ID значения") },
                                        placeholder = { Text("напр. mana, hp") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Text(
                                    "Персонаж:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val currentCharId = node.params["characterId"] ?: "all"
                                val options = buildList {
                                    add("all" to "Все")
                                    addAll(characters.map { it.first to it.second })
                                }
                                options.forEach { (id, label) ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                label,
                                                fontWeight = if (currentCharId == id) FontWeight.Bold else FontWeight.Normal,
                                                color = if (currentCharId == id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            viewModel.updateNodeParam(nodeId, "characterId", id)
                                            contextMenuNodeId = null
                                        }
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.VARIABLE_SET) {
                                Text(
                                    "Переменная:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = node.params["varName"] ?: "",
                                        onValueChange = { viewModel.updateNodeParam(nodeId, "varName", it) },
                                        label = { Text("Имя") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val defVal = node.params["defaultValue"] ?: ""
                                    OutlinedTextField(
                                        value = defVal,
                                        onValueChange = { viewModel.updateNodeParam(nodeId, "defaultValue", it) },
                                        label = { Text("Значение по умолч.") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        trailingIcon = {
                                            Text(
                                                detectType(defVal),
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.VARIABLE_GET) {
                                Text(
                                    "Переменная:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = node.params["varName"] ?: "",
                                        onValueChange = { viewModel.updateNodeParam(nodeId, "varName", it) },
                                        label = { Text("Имя") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.TEXT) {
                                Text(
                                    "Текст:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    val textVal = node.params["value"] ?: ""
                                    OutlinedTextField(
                                        value = textVal,
                                        onValueChange = { viewModel.updateNodeParam(nodeId, "value", it) },
                                        label = { Text("Значение") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        trailingIcon = {
                                            Text(
                                                detectType(textVal),
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.INPUT_FIELD) {
                                Text(
                                    "ID значения:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = node.params["fieldId"] ?: "",
                                        onValueChange = { viewModel.updateNodeParam(nodeId, "fieldId", it) },
                                        label = { Text("ID поля") },
                                        placeholder = { Text("напр. mana, hp") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.OUTPUT) {
                                Text(
                                    "Шаблон вывода:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = node.params["message"] ?: "",
                                        onValueChange = { viewModel.updateNodeParam(nodeId, "message", it) },
                                        label = { Text("Сообщение") },
                                        placeholder = { Text("result: {value}") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.ADVANTAGE) {
                                Text(
                                    "Режим:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                listOf("advantage" to "Преимущество", "disadvantage" to "Помеха").forEach { (key, label) ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                label,
                                                fontWeight = if (node.params["type"] == key) FontWeight.Bold else FontWeight.Normal,
                                                color = if (node.params["type"] == key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            viewModel.updateNodeParam(nodeId, "type", key)
                                            contextMenuNodeId = null
                                        }
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.DICE_EXPRESSION) {
                                Text(
                                    "Выражение:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = node.params["formula"] ?: "",
                                        onValueChange = { viewModel.updateNodeParam(nodeId, "formula", it) },
                                        label = { Text("Формула") },
                                        placeholder = { Text("напр. 2d6+3, d20+5") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.CONCAT) {
                                Text(
                                    "Разделитель:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = node.params["separator"] ?: " ",
                                        onValueChange = { viewModel.updateNodeParam(nodeId, "separator", it) },
                                        label = { Text("Разделитель") },
                                        placeholder = { Text("пробел по умолчанию") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.TABLE_LOOKUP) {
                                Text(
                                    "Таблица (JSON):",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = node.params["table"] ?: "",
                                        onValueChange = { viewModel.updateNodeParam(nodeId, "table", it) },
                                        label = { Text("JSON таблица") },
                                        placeholder = { Text("{\"ключ\":\"значение\"}") },
                                        singleLine = false,
                                        minLines = 3,
                                        maxLines = 6,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.BUTTON) {
                                Text(
                                    "Надпись на кнопке:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = node.params["label"] ?: "Действие",
                                        onValueChange = { viewModel.updateNodeParam(nodeId, "label", it) },
                                        label = { Text("Текст") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.SCRIPT) {
                                Text(
                                    "Редактор DnDScript:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = node.params["code"] ?: "",
                                        onValueChange = { viewModel.updateScriptCode(nodeId, it) },
                                        label = { Text("Код на DnDScript") },
                                        minLines = 6,
                                        maxLines = 20,
                                        textStyle = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                            fontSize = 11.sp
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "Порты обновятся автоматически. Синтаксис: см. DnDs.md",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                }
                                HorizontalDivider()

                                Text(
                                    "Персонаж:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val currentCharId = node.params["characterId"] ?: "all"
                                val options = buildList {
                                    add("all" to "Все")
                                    addAll(characters.map { it.first to it.second })
                                }
                                options.forEach { (id, label) ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                label,
                                                fontWeight = if (currentCharId == id) FontWeight.Bold else FontWeight.Normal,
                                                color = if (currentCharId == id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            viewModel.updateNodeParam(nodeId, "characterId", id)
                                            contextMenuNodeId = null
                                        }
                                    )
                                }
                                HorizontalDivider()
                            }

                            if (node.type == NodeType.ABILITY_CHECK) {
                                Text(
                                    "Характеристика:",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                listOf("str", "dex", "con", "int", "wis", "cha").forEach { stat ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                stat.uppercase(),
                                                fontWeight = if (node.params["stat"] == stat) FontWeight.Bold else FontWeight.Normal,
                                                color = if (node.params["stat"] == stat) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            viewModel.updateNodeParam(nodeId, "stat", stat)
                                            contextMenuNodeId = null
                                        }
                                    )
                                }
                                HorizontalDivider()
                            }

                            DropdownMenuItem(
                                text = { Text("ℹ Помощь") },
                                onClick = {
                                    showHelpForNode = node.type
                                }
                            )

                            DropdownMenuItem(
                                text = { Text("Удалить нод", color = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    viewModel.removeNode(nodeId)
                                    contextMenuNodeId = null
                                }
                            )
                        }
                    }
                }
            }

            showHelpForNode?.let { type ->
                AlertDialog(
                    onDismissRequest = { showHelpForNode = null },
                    title = { Text(nodeHelpTitle(type), fontWeight = FontWeight.Bold) },
                    text = {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 4.dp)
                        ) {
                            Text(nodeHelpBody(type), fontSize = 13.sp, lineHeight = 20.sp)
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showHelpForNode = null }) {
                            Text("Понятно")
                        }
                    }
                )
            }

            if (executionLog.isNotEmpty()) {
                LogPanel(log = executionLog)
            }
        }

        if (renameDialogGraphId != null) {
            AlertDialog(
                onDismissRequest = { renameDialogGraphId = null },
                title = { Text("Переименовать граф") },
                text = {
                    OutlinedTextField(
                        value = renameDialogText,
                        onValueChange = { renameDialogText = it },
                        label = { Text("Название") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        renameDialogGraphId?.let { id ->
                            viewModel.renameGraph(id, renameDialogText)
                        }
                        renameDialogGraphId = null
                    }) {
                        Text("Переименовать")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { renameDialogGraphId = null }) {
                        Text("Отмена")
                    }
                }
            )
        }
    }
}

private fun detectType(value: String): String = when {
    value.toIntOrNull() != null -> "Int"
    value.toDoubleOrNull() != null -> "Float"
    value.lowercase() in listOf("true", "false") -> "Boolean"
    else -> "String"
}

private fun nodeHelpTitle(type: NodeType): String = when (type) {
    NodeType.SHEET_FIELD -> "Поле листа — как работает"
    NodeType.EVENT -> "Событие — как работает"
    NodeType.START -> "Старт — как работает"
    NodeType.OUTPUT -> "Вывод — как работает"
    NodeType.INPUT_FIELD -> "Поле ввода — как работает"
    NodeType.VARIABLE_SET -> "Задать переменную — как работает"
    NodeType.VARIABLE_GET -> "Получить переменную — как работает"
    NodeType.TEXT -> "Текст — как работает"
    NodeType.DICE_ROLL -> "Бросок дайса — как работает"
    NodeType.MATH -> "Математика — как работает"
    NodeType.COMPARE -> "Сравнение — как работает"
    NodeType.CONDITION -> "Условие — как работает"
    NodeType.LOOP -> "Повтор — как работает"
    NodeType.DELAY -> "Задержка — как работает"
    NodeType.BRANCH -> "Ветвление — как работает"
    NodeType.RANDOM -> "Случайное число — как работает"
    NodeType.MODIFIER -> "Модификатор — как работает"
    NodeType.ADVANTAGE -> "Преимущество/Помеха — как работает"
    NodeType.DICE_EXPRESSION -> "Выражение дайсов — как работает"
    NodeType.CONCAT -> "Конкатенация — как работает"
    NodeType.TABLE_LOOKUP -> "Поиск по таблице — как работает"
    NodeType.ABILITY_CHECK -> "Проверка характеристики — как работает"
    NodeType.BUTTON -> "Кнопка — как работает"
    NodeType.SCRIPT -> "Скрипт — как работает"
}

private fun nodeHelpBody(type: NodeType): String = when (type) {
    NodeType.SHEET_FIELD -> """
        Читает и записывает поля листа персонажа.

        Входы (слева):
        • вход (exec) — запуск нода
        • запись (any) — значение для записи в поле
        • уст.мин (число) — установить минимум поля
        • уст.макс (число) — установить максимум поля

        Выходы (справа):
        • далее (exec) — срабатывает после выполнения
        • чтение (any) — текущее значение поля
        • мин (число) — текущий минимум поля
        • макс (число) — текущий максимум поля

        Как работает:
        • Если к входу «запись» НИЧЕГО НЕ ПОДКЛЮЧЕНО — нод только читает поле.
        • Если к входу «запись» есть соединение — нод читает поле, записывает в него новое значение и идёт дальше.
        • «уст.мин» и «уст.макс» работают так же: есть соединение → установить, нет → пропустить.
        • Выходы «чтение», «мин», «макс» заполняются ВСЕГДА, даже если была запись.

        Пример 1 — прочитать HP и проверить условие:
        START → SHEET_FIELD(«hp») → CONDITION(«hp > 0») → да/нет

        Пример 2 — нанести урон:
        START → SHEET_FIELD читает «hp» → MATH(«hp» - «урон»)
        → SHEET_FIELD записывает результат обратно в «hp» → OUTPUT

        Пример 3 — установить максимум маны = уровень × 5:
        START → SHEET_FIELD читает «уровень» → MATH(«уровень» × 5)
        → SHEET_FIELD записывает в «макс_мана» → OUTPUT
    """.trimIndent()

    NodeType.EVENT -> """
        Срабатывает АВТОМАТИЧЕСКИ при изменении указанного поля листа.
        Не требует exec-соединения на вход — у него вообще нет входов.

        Выходы:
        • сработало (exec) — сигнал при изменении поля
        • значение (any) — новое значение поля

        Как работает:
        • Укажите ID поля в контекстном меню.
        • Когда это поле меняется (через SHEET_FIELD, холст или редактор листа) — нод срабатывает.
        • Выход «значение» сразу содержит новое значение поля — можно подключать к MATH, COMPARE, OUTPUT.
        • Каждый раз создаётся ЧИСТЫЙ контекст (все временные переменные сбрасываются).
        • Важно: граф должен быть запущен хотя бы раз, чтобы EVENT «активировался».

        Пример 1 — авто-расчёт модификатора при изменении силы:
        EVENT(«str») сработало → SHEET_FIELD читает «str» → MODIFIER
        → SHEET_FIELD записывает результат в «str_mod»

        Пример 2 — логгировать каждое изменение HP:
        EVENT(«hp») сработало → OUTPUT(«HP изменилось на {value}»)

        Пример 3 — проверка смерти при опустошении HP:
        EVENT(«hp») сработало → CONDITION(«hp» <= 0) → да: OUTPUT(«Персонаж без сознания»)
    """.trimIndent()

    NodeType.START -> """
        Точка входа в граф. С него начинается выполнение.
        В графе может быть ТОЛЬКО ОДИН нод Старт.

        Выходы:
        • выход (exec) — запускает подключенные ноды

        При нажатии «Run» выполнение начинается именно с этого нода,
        затем последовательно идёт по exec-соединениям.

        Пример — простейшая цепочка:
        START → DICE_ROLL → OUTPUT(«Выпало: {value}»)

        Пример — ветвление:
        START → SHEET_FIELD(«hp») → CONDITION(«hp» > 0)
        → да: OUTPUT(«Жив»)
        → нет: OUTPUT(«Мёртв»)
    """.trimIndent()

    NodeType.OUTPUT -> """
        Выводит сообщение в консоль (лог) внизу экрана.
        Используется для отладки и показа результатов игроку.

        Входы:
        • вход (exec) — запуск нода
        • значение (any) — данные для вывода

        В контекстном меню можно задать шаблон сообщения.
        Используйте {value} — вместо него подставится значение с порта «значение».

        Если порт «значение» никуда не подключён — подставится пустая строка.

        Пример 1 — простое сообщение:
        шаблон: «Бросок: {value}»

        Пример 2 — отладка формулы:
        шаблон: «Итоговый урон = {value}»

        Пример 3 — вывод без значения (просто текст):
        шаблон: «Бой начинается!» (порт «значение» можно не подключать)

        Пример 4 — полный сценарий:
        START → DICE_ROLL(1d20) → MATH(результат + 5)
        → OUTPUT(шаблон: «Атака: {value}»)
    """.trimIndent()

    NodeType.INPUT_FIELD -> """
        Читает значение поля персонажа и отдаёт его на выход.
        Не требует exec-сигнала — это ПАССИВНЫЙ источник данных.
        Срабатывает только когда другой нод запрашивает его значение через соединение.

        Выходы:
        • значение (any) — текущее значение поля

        В контекстном меню укажите ID поля (должен совпадать с ID переменной в наборе значений).

        Отличие от SHEET_FIELD:
        INPUT_FIELD — не имеет exec-портов, не пишет, не умеет в мин/макс.
        SHEET_FIELD — полноценный нод с exec-цепочкой, записью и мин/макс.
        INPUT_FIELD удобен когда нужно просто «подтащить» значение поля в формулу,
        не встраиваясь в exec-поток.

        Пример — чтение HP для расчёта без exec-цепочки:
        MATH(INPUT_FIELD(«hp») + INPUT_FIELD(«бонус»)) → результат → OUTPUT
        (MATH сам запросит значения у INPUT_FIELD при необходимости)
    """.trimIndent()

    NodeType.VARIABLE_SET -> """
        Сохраняет значение во временную переменную.
        Переменная живёт только пока выполняется граф — при следующем запуске всё сбрасывается.

        Входы:
        • вход (exec) — запуск нода
        • значение (any) — данные для сохранения

        Выходы:
        • выход (exec) — срабатывает после сохранения

        В контекстном меню укажите имя переменной.

        Зачем нужно:
        • сохранить промежуточный результат, чтобы использовать его позже в графе
        • передать значение из одной ветки CONDITION/BRANCH в другую
        • накопить сумму в цикле

        Пример — накопление урона в бою:
        START → LOOP(3)
          тело: DICE_ROLL(1d8) → MATH(VARIABLE_GET(«урон») + результат)
          → VARIABLE_SET(«урон», новое значение)
        далее: OUTPUT(«Итоговый урон: {value}») подключен к VARIABLE_GET(«урон»)
    """.trimIndent()

    NodeType.VARIABLE_GET -> """
        Читает значение временной переменной, сохранённой через VARIABLE_SET.
        Если переменная не была задана — возвращает пустую строку.

        Выходы:
        • значение (any) — сохранённые данные

        В контекстном меню укажите имя переменной (должно совпадать с VARIABLE_SET).

        Пример — прочитать сохранённую сумму:
        VARIABLE_GET(«сумма») → OUTPUT(«Итого: {value}»)
    """.trimIndent()

    NodeType.TEXT -> """
        Просто возвращает заданный текст (или число).
        Полезен как источник константы.

        Выходы:
        • текст (text) — указанное значение

        В контекстном меню можно изменить текст.

        Нод автоматически определяет тип содержимого (Int, Float, Boolean, String)
        и показывает его справа от поля ввода.

        Пример 1 — константа для формулы:
        TEXT(«10») → MATH(A + B) вместе с INPUT_FIELD(«уровень»)

        Пример 2 — подпись для OUTPUT:
        TEXT(«Победа!») → OUTPUT

        Пример 3 — булево значение для CONDITION:
        TEXT(«true») → CONDITION(условие) → да/нет
    """.trimIndent()

    NodeType.DICE_ROLL -> """
        Симулирует бросок дайсов.

        Входы:
        • вход (exec) — запуск броска

        Выходы:
        • выход (exec) — срабатывает после броска
        • результат (число) — выпавшее значение (сумма всех кубиков)

        Формула: XdY, где X — количество кубиков, Y — количество граней.
        Доступные формулы в меню: 1d4, 1d6, 1d8, 1d10, 1d12, 1d20, 1d100.
        Можно ввести свою формулу (например 3d6).

        Пример 1 — проверка атаки:
        START → DICE_ROLL(1d20) → CONDITION(результат >= 15)
        → да: OUTPUT(«Попадание!»)
        → нет: OUTPUT(«Промах»)

        Пример 2 — урон огненным шаром:
        START → DICE_ROLL(8d6) → OUTPUT(«Урон: {value}»)
        → SHEET_FIELD(«hp») запись = SHEET_FIELD(«hp») чтение - результат

        Пример 3 — проверка характеристики:
        START → DICE_ROLL(1d20) → MATH(результат + INPUT_FIELD(«str_mod»))
        → OUTPUT(«Проверка силы: {value}»)
    """.trimIndent()

    NodeType.MATH -> """
        Выполняет математическую операцию над двумя числами.

        Входы:
        • A (число) — первый операнд
        • B (число) — второй операнд

        Выходы:
        • результат (число) — A оператор B

        Оператор выбирается в контекстном меню: +, -, *, /.
        Если порт не подключён — используется 0.

        Пример 1 — сложение:
        MATH(A = HP, B = 10, оператор +) → новый HP

        Пример 2 — расчёт урона с сопротивлением (÷2):
        MATH(A = урон, B = 2, оператор /) → уменьшенный урон

        Пример 3 — уровень персонажа:
        MATH(A = опыт, B = 100, оператор /) → OUTPUT(«Уровень: {value}»)
    """.trimIndent()

    NodeType.COMPARE -> """
        Сравнивает два числа и возвращает true/false.
        Результат можно подать на вход «условие» нода CONDITION.

        Входы:
        • A (число) — первое число
        • B (число) — второе число

        Выходы:
        • результат (bool) — true/false

        Операторы: ==, !=, >, <, >=, <=
        Если порт не подключён — используется 0.

        Пример 1 — проверка HP:
        COMPARE(A = INPUT_FIELD(«hp»), B = 0, оператор >)
        → CONDITION(условие) → да: OUTPUT(«Жив»), нет: OUTPUT(«Мёртв»)

        Пример 2 — сравнение бросков:
        COMPARE(A = DICE_ROLL, B = DICE_ROLL, оператор >)
        → CONDITION → да/нет (кто выше бросил)

        Пример 3 — достаточно ли опыта:
        COMPARE(A = INPUT_FIELD(«опыт»), B = 1000, оператор >=)
        → CONDITION → да: OUTPUT(«Повышение уровня!»)
    """.trimIndent()

    NodeType.CONDITION -> """
        Ветвление по булевому условию (true/false).

        Входы:
        • вход (exec) — запуск
        • условие (bool) — true/false

        Выходы:
        • да (exec) — если условие true
        • нет (exec) — если условие false

        Всегда срабатывает ровно одна ветка.

        Пример 1 — проверка HP:
        START → SHEET_FIELD(«hp») → CONDITION(«hp» > 10)
        → да: OUTPUT(«Здоров»)
        → нет: OUTPUT(«Ранен»)

        Пример 2 — критический удар:
        DICE_ROLL(1d20) → CONDITION(результат == 20)
        → да: SHEET_FIELD(«урон») × 2
        → нет: обычный урон

        Пример 3 — выбор заклинания:
        INPUT_FIELD(«уровень») → COMPARE(>= 5) → CONDITION
        → да: OUTPUT(«Огненный шар!»)
        → нет: OUTPUT(«Волшебная стрела»)
    """.trimIndent()

    NodeType.LOOP -> """
        Повторяет действия заданное количество раз.

        Входы:
        • вход (exec) — запуск
        • счётчик (число) — количество повторов

        Выходы:
        • тело (exec) — выполняется N раз (подключите сюда то, что нужно повторить)
        • далее (exec) — выполняется один раз после завершения цикла

        Если счётчик = 0 или отрицательный — «тело» не выполняется,
        управление сразу переходит на «далее».

        Пример 1 — нанести урон 3 раза:
        LOOP(3) тело → DICE_ROLL(1d6) → SHEET_FIELD(«hp») запись = HP - урон
        далее → OUTPUT(«Атака завершена»)

        Пример 2 — накопление суммы:
        LOOP(5) тело → DICE_ROLL(1d10) → VARIABLE_SET(«сумма»)
        далее → OUTPUT(«Итог: {value}») ← от VARIABLE_GET(«сумма»)

        Пример 3 — множественные проверки:
        LOOP(счётчик = INPUT_FIELD(«атаки»)) тело → DICE_ROLL → CONDITION(>= КД)
        → да: OUTPUT(«Попадание #{счётчик}»)
    """.trimIndent()

    NodeType.DELAY -> """
        Приостанавливает выполнение графа на заданное число секунд.
        Полезен для анимаций, поэтапных событий, «напряжённой паузы».

        Входы:
        • вход (exec) — запуск

        Выходы:
        • далее (exec) — после задержки

        В контекстном меню выберите количество секунд (0.5 — 10).

        Пример 1 — драматическая пауза:
        OUTPUT(«Земля дрожит...») → DELAY(2) → OUTPUT(«Появляется дракон!»)

        Пример 2 — поэтапный урон:
        DELAY(1) → SHEET_FIELD(«hp») запись = HP - 5 → DELAY(1)
        → SHEET_FIELD(«hp») запись = HP - 5 → OUTPUT(«Отравление прошло»)
    """.trimIndent()

    NodeType.BRANCH -> """
        Ветвление по числовому индексу.
        Выбирает ОДНУ из нескольких веток в зависимости от значения на входе «индекс».

        Входы:
        • вход (exec) — запуск
        • индекс (число) — номер ветки (0, 1, 2...)

        Выходы:
        • ветка 0 (exec) — срабатывает если индекс = 0
        • ветка 1 (exec) — если индекс = 1
        • ... (количество настраивается: 2–8 веток)
        • далее (exec) — если индекс выходит за пределы (например индекс = 5, а веток всего 3)

        Количество веток настраивается в контекстном меню.
        При изменении числа веток существующие соединения к выжившим веткам сохраняются.

        Отличие от CONDITION:
        CONDITION — бинарный выбор по true/false.
        BRANCH — выбор одного из N вариантов по числу.

        Пример 1 — заклинания по уровню:
        INPUT_FIELD(«уровень_ячейки») → BRANCH(4 ветки)
        → ветка 0(уровень 0): OUTPUT(«Заговор»)
        → ветка 1(уровень 1): OUTPUT(«Волшебная стрела»)
        → ветка 2(уровень 2): OUTPUT(«Огненный шар»)
        → ветка 3(уровень 3): OUTPUT(«Сотворение»)

        Пример 2 — таблица случайных встреч:
        DICE_ROLL(1d6) → BRANCH(6 веток)
        → ветка 0: OUTPUT(«Гоблины»)
        → ветка 1: OUTPUT(«Волки»)
        → ...

        Пример 3 — меню выбора:
        INPUT_FIELD(«выбор_игрока») → BRANCH
        → ветка 0: осмотреть комнату
        → ветка 1: открыть сундук
        → ветка 2: пойти дальше
        → далее: OUTPUT(«Некорректный выбор»)
    """.trimIndent()

    NodeType.RANDOM -> """
        Генерирует случайное целое число в заданном диапазоне [мин, макс].

        Входы:
        • вход (exec) — запуск
        • мин (число) — минимальное значение (включительно)
        • макс (число) — максимальное значение (включительно)

        Выходы:
        • выход (exec) — после генерации
        • результат (число) — случайное число

        Если порты не подключены — мин = 0, макс = 100.

        Пример 1 — случайное количество монет:
        RANDOM(мин = 10, макс = 100) → OUTPUT(«Найдено {value} монет»)

        Пример 2 — случайная встреча:
        RANDOM(мин = 1, макс = 20) → BRANCH(20 веток)

        Пример 3 — случайный урон:
        RANDOM(мин = 2, макс = 12) → SHEET_FIELD(«hp») запись = HP - результат
    """.trimIndent()

    NodeType.MODIFIER -> """
        Вычисляет модификатор характеристики по правилам D&D 5e.
        Формула: (значение - 10) / 2, округлённое вниз (floor).

        Входы:
        • вход (exec) — запуск
        • значение (число) — значение характеристики (8, 10, 14, 18...)

        Выходы:
        • далее (exec) — после вычисления
        • модификатор (число) — вычисленный мод (от -5 до +10)

        Пример 1 — модификатор силы:
        SHEET_FIELD(«str») чтение → MODIFIER
        → модификатор → SHEET_FIELD(«str_mod») запись

        Пример 2 — бросок атаки с модификатором:
        DICE_ROLL(1d20) → MATH(результат + модификатор)
        → OUTPUT(«Атака: {value}»)

        Пример 3 — проверка скрытности:
        DICE_ROLL(1d20) → MATH(результат + INPUT_FIELD(«dex_mod»))
        → CONDITION(>= СЛ) → да/нет
    """.trimIndent()

    NodeType.ADVANTAGE -> """
        Бросает 2d20 и выбирает лучший (преимущество) или худший (помеха).
        Базовая механика D&D 5e для ситуаций, когда обстоятельства помогают или мешают.

        Входы:
        • вход (exec) — запуск броска

        Выходы:
        • далее (exec) — после броска
        • результат (число) — выбранный бросок (лучший при преимуществе, худший при помехе)
        • бросок1 (число) — первый бросок (для отладки или логики)
        • бросок2 (число) — второй бросок (для отладки или логики)

        В контекстном меню выберите режим: «преимущество» или «помеха».

        Пример 1 — атака с преимуществом:
        ADVANTAGE(преимущество) → MATH(результат + модификатор)
        → COMPARE(>= КД) → CONDITION → да: OUTPUT(«Попадание!»)

        Пример 2 — спасбросок с помехой:
        ADVANTAGE(помеха) → MATH(результат + модификатор)
        → COMPARE(>= СЛ) → CONDITION → да/нет

        Пример 3 — проверка с преимуществом от благословения:
        ADVANTAGE → OUTPUT(«Бросок 1: {value}») от бросок1
        → OUTPUT(«Бросок 2: {value}») от бросок2
        → OUTPUT(«Итог: {value}») от результат
    """.trimIndent()

    NodeType.DICE_EXPRESSION -> """
        Бросает дайсы по произвольной формуле.
        В отличие от «Бросок дайса» поддерживает сложные выражения.

        Входы:
        • вход (exec) — запуск броска

        Выходы:
        • далее (exec) — после броска
        • результат (число) — сумма всех бросков и чисел

        Поддерживаемые форматы:
        • d20 — 1 двадцатигранник (без числа — значит 1)
        • 2d6 — 2 шестигранника
        • d20+5 — 1d20 + 5
        • 3d6+2d8+4 — 3d6 + 2d8 + 4
        • d20-2 — 1d20 - 2
        • 2d6+3 — 2d6 + 3

        Пробелы игнорируются.

        Пример 1 — урон огненным шаром:
        DICE_EXPRESSION(«8d6») → OUTPUT(«Урон: {value}»)

        Пример 2 — проверка атаки с бонусом:
        DICE_EXPRESSION(«d20+5») → CONDITION(>= КД) → да/нет

        Пример 3 — урон двуручным мечом:
        DICE_EXPRESSION(«2d6+3») → SHEET_FIELD(«hp») запись = HP - результат
    """.trimIndent()

    NodeType.CONCAT -> """
        Склеивает две строки (или значения) в одну с разделителем.
        Позволяет собрать осмысленное сообщение из нескольких частей.

        Входы:
        • вход (exec) — запуск
        • A (any) — первая часть
        • B (any) — вторая часть

        Выходы:
        • далее (exec) — после конкатенации
        • результат (text) — склеенная строка

        Разделитель настраивается в контекстном меню (по умолчанию пробел).
        Если A и B пусты — результат пустая строка.

        Пример 1 — собрать фразу:
        TEXT(«Урон:») + DICE_ROLL(2d6) → CONCAT
        → OUTPUT(«{value}») → «Урон: 9»

        Пример 2 — имя и класс:
        INPUT_FIELD(«имя») + INPUT_FIELD(«класс») → CONCAT(разделитель « — »)
        → OUTPUT(«{value}») → «Бродяга — Воин»

        Пример 3 — результат проверки:
        TEXT(«Проверка силы:») + MATH(d20 + модификатор) → CONCAT
        → OUTPUT(«{value}») → «Проверка силы: 17»
    """.trimIndent()

    NodeType.TABLE_LOOKUP -> """
        Ищет значение в JSON-таблице по ключу.
        Позволяет реализовать таблицы заклинаний, бонуса мастерства, цен и т.д.

        Входы:
        • вход (exec) — запуск
        • ключ (any) — ключ для поиска (строка)

        Выходы:
        • далее (exec) — после поиска
        • значение (any) — найденное значение (или ключ, если не найдено)

        Таблица задаётся в контекстном меню как JSON-объект:
        {"1":"Заговор","2":"Волшебная стрела","3":"Огненный шар"}

        Если ключ не найден в таблице — возвращается сам ключ.

        Пример 1 — бонус мастерства по уровню:
        TABLE_LOOKUP(таблица: {"1":2,"2":2,"3":2,"4":3,"5":3,"6":4,"7":4,"8":4,"9":5,"10":6})
        ключ = INPUT_FIELD(«уровень»)
        → значение → MATH(бросок + значение)

        Пример 2 — название заклинания по уровню ячейки:
        TABLE_LOOKUP(таблица: {"0":"Заговор","1":"Волшебная стрела","2":"Огненный шар","3":"Сотворение"})
        ключ = INPUT_FIELD(«ячейка»)
        → значение → OUTPUT(«Заклинание: {value}»)

        Пример 3 — таблица цен:
        TABLE_LOOKUP(таблица: {"меч":15,"щит":10,"зелье":50})
        ключ = TEXT(«меч»)
        → значение → OUTPUT(«Цена: {value} золотых»)
    """.trimIndent()

    NodeType.ABILITY_CHECK -> """
        Полная проверка характеристики D&D 5e в одном ноде.
        Читает значение характеристики, вычисляет модификатор,
        бросает d20, суммирует и сравнивает с DC.

        Входы:
        • вход (exec) — запуск
        • DC (число) — сложность (Target Number)

        Выходы:
        • успех (exec) — если d20 + мод >= DC
        • провал (exec) — если d20 + мод < DC
        • бросок (число) — итоговый результат (d20 + мод)

        В контекстном меню выберите характеристику: str, dex, con, int, wis, cha.
        Значение характеристики читается из поля персонажа с ID, равным названию стата.
        Если поле не найдено — используется 10.

        Пример 1 — проверка силы (DC 15):
        ABILITY_CHECK(str, DC = 15) → успех: OUTPUT(«Успех!»)
        → провал: OUTPUT(«Провал»)

        Пример 2 — проверка скрытности:
        ABILITY_CHECK(dex, DC = 12) → успех: OUTPUT(«Вас не заметили»)
        → провал: OUTPUT(«Вас заметили»)

        Пример 3 — проверка убеждения с преимуществом:
        ADVANTAGE → MATH(результат + модификатор от MODIFIER(INPUT_FIELD(«cha»)))
        → COMPARE(>= DC) → CONDITION → да/нет
        (Или используйте ABILITY_CHECK(cha) для простого случая)
    """.trimIndent()

    NodeType.BUTTON -> """
        Добавляет кнопку в лист персонажа под виджетами.
        Кнопка запускает цепочку действий при нажатии игроком.

        Входы:
        • вход (exec) — для прохода сквозь нод (если нужно)
        • условие (bool) — условие видимости/активации кнопки.
          Если порт никуда не подключён — кнопка всегда активна.
          Если подключён — кнопка активна только когда условие = true.

        Выходы:
        • нажата (exec) — срабатывает, когда игрок нажал кнопку
          (и условие выполнено)

        В контекстном меню можно изменить текст кнопки (параметр «label»).

        Пример 1 — простая кнопка лечения:
        BUTTON(«Лечение») нажата → SHEET_FIELD(«hp») запись = HP + 10

        Пример 2 — кнопка с условием (трата EXP):
        COMPARE(EXP >= 10) → условие → BUTTON(«Повысить уровень»)
        нажата → VARIABLE_SET(exp = exp - 10) → SHEET_FIELD(«уровень») запись = уровень + 1

        Пример 3 — покупка, если хватает денег:
        COMPARE(gold >= 50) → условие → BUTTON(«Купить меч»)
        нажата         → SHEET_FIELD(«gold») запись = gold - 50
        → SHEET_FIELD(«inventory») запись = «меч»
    """.trimIndent()

    NodeType.SCRIPT -> """
        Выполняет Python-подобный код на DnDScript.

        Входы:
        • вход (exec) — запуск скрипта
        • дополнительные входы — параметры @node-функций (создаются автоматически)

        Выходы:
        • exec-порты, определённые вызовами в коде @node-функции

        Пример:
        @node("Проверка")
        func check(dc: number):
            roll = 1d20 + modifier(sheet("DEX"))
            if roll >= dc:
                success()
            else:
                fail()

        Синтаксис: см. DnDs.md
    """.trimIndent()
}

@Composable
private fun LogPanel(log: List<ExecutionLog>, modifier: Modifier = Modifier) {
    val scrollState = rememberScrollState()
    LaunchedEffect(log.size) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(150.dp)
            .background(Color(0xFF1A1A2E))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            log.forEach { entry ->
                Text(
                    text = "[${entry.nodeLabel}] ${entry.message}",
                    fontSize = 10.sp,
                    color = Color(0xFFB0BEC5),
                    lineHeight = 14.sp
                )
            }
        }
    }
}