package com.zef.dndapp.ui.theme.navigation

import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.zef.dndapp.domain.model.UserRole
import com.zef.dndapp.domain.model.sheet.ValueDefinition
import com.zef.dndapp.ui.theme.screens.*
import com.zef.dndapp.ui.theme.screens.editor.*
import com.zef.dndapp.viewmodel.MainViewModel
import com.zef.dndapp.viewmodel.NodeEditorViewModel
import com.zef.dndapp.viewmodel.ValueEditorViewModel
import java.util.UUID

@Composable
fun NavGraph() {
    val navController = rememberNavController()

    val mainViewModel: MainViewModel = viewModel()
    val valueEditorViewModel: ValueEditorViewModel = viewModel()
    val nodeEditorViewModel: NodeEditorViewModel = viewModel()

    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onStartClick = {
                    navController.navigate(Routes.MODE_SELECT)
                }
            )
        }

        composable(Routes.MODE_SELECT) {
            ModeSelectScreen(
                onMasterClick = {
                    mainViewModel.setRole(UserRole.MASTER)
                    navController.navigate(Routes.MASTER)
                },
                onPlayerClick = {
                    mainViewModel.setRole(UserRole.PLAYER)
                    navController.navigate(Routes.CHARACTER_LIST)
                }
            )
        }

        composable(Routes.MASTER) {
            val defs by valueEditorViewModel.definitions.collectAsState()
            val graphs by nodeEditorViewModel.savedGraphs.collectAsState()
            MasterScreen(
                mainViewModel = mainViewModel,
                definitions = defs,
                savedGraphs = graphs,
                onOpenValuesEditor = {
                    navController.navigate(Routes.VALUE_LIST)
                },
                onOpenNodeEditor = {
                    navController.navigate(Routes.NODE_EDITOR)
                },
                onCreateTestCharacter = { _, _ -> },
                onViewPlayerSheet = { playerId ->
                    val data = mainViewModel.sessionState.value.characterData[playerId]
                    if (data != null) {
                        mainViewModel.setAvailableDefinitions(defs)
                        navController.navigate(Routes.characterCanvas(playerId))
                    }
                },
                onTestCharacterCanvas = { playerId ->
                    mainViewModel.setAvailableDefinitions(defs)
                    navController.navigate(Routes.characterCanvas(playerId))
                },
                onSaveSeedDefinition = { def ->
                    valueEditorViewModel.saveArbitraryDefinition(def)
                }
            )
        }

        composable(
            route = Routes.PLAYER,
            arguments = listOf(navArgument("playerId") { type = NavType.StringType; defaultValue = "" })
        ) { backStackEntry ->
            val playerId = backStackEntry.arguments?.getString("playerId")?.ifBlank { null }
            PlayerScreen(mainViewModel = mainViewModel, characterPlayerId = playerId)
        }

        composable(Routes.CHARACTER_LIST) {
            val sessionState by mainViewModel.sessionState.collectAsState()
            val definitions by valueEditorViewModel.definitions.collectAsState()

            PlayerCharacterListScreen(
                characters = mainViewModel.getAllCharacters(),
                players = sessionState.players,
                definitions = definitions,
                onSelectCharacter = { data ->
                    navController.navigate(Routes.player(data.playerId))
                },
                onViewCharacter = { data ->
                    navController.navigate(Routes.characterCanvas(data.playerId))
                },
                onCreateCharacter = {
                    val newId = java.util.UUID.randomUUID().toString()
                    navController.navigate(Routes.characterCanvas(newId))
                },
                onDeleteCharacter = { playerId ->
                    mainViewModel.deleteCharacter(playerId)
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.VALUE_LIST) {
            ValueListScreen(
                viewModel = valueEditorViewModel,
                onEditDefinition = { defId ->
                    navController.navigate(Routes.valueEditor(defId))
                },
                onCreateCharacter = { definition ->
                    val character = mainViewModel.createCharacterFromTemplate(definition)
                    mainViewModel.setCurrentViewingDefinition(definition)
                    navController.navigate(Routes.sheetViewer(character.definitionId, character.playerId))
                }
            )
        }

        composable(
            route = Routes.VALUE_EDITOR,
            arguments = listOf(navArgument("defId") { type = NavType.StringType })
        ) { backStackEntry ->
            val defId = backStackEntry.arguments?.getString("defId") ?: return@composable
            ValueEditorScreen(
                definitionId = defId,
                viewModel = valueEditorViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.NODE_EDITOR) {
            val executionLog by mainViewModel.executionLog.collectAsState()
            val graph by nodeEditorViewModel.graph.collectAsState()
            val sessionState by mainViewModel.sessionState.collectAsState()
            val debugNodeId by mainViewModel.debugNodeId.collectAsState()
            val isDebugging by mainViewModel.isDebugging.collectAsState()
            val characters = sessionState.players.mapNotNull { player ->
                val data = sessionState.characterData[player.id]
                if (data != null) player.id to player.name else null
            }
            NodeEditorScreen(
                viewModel = nodeEditorViewModel,
                onBack = { navController.popBackStack() },
                executionLog = executionLog,
                onExecuteGraph = { g ->
                    mainViewModel.setCurrentGraph(g)
                    mainViewModel.executeGraphFromStart(g)
                },
                characters = characters,
                debugNodeId = debugNodeId,
                isDebugging = isDebugging,
                onDebugStep = { mainViewModel.debugStep() },
                onDebugContinue = { mainViewModel.debugContinue() },
                onDebugStop = { mainViewModel.debugStop() },
                onDebugGraph = { g ->
                    mainViewModel.setCurrentGraph(g)
                    mainViewModel.debugGraphFromStart(g)
                },
                onOpenDnDScriptEditor = {
                    navController.navigate(Routes.DNDSCRIPT_EDITOR)
                }
            )
        }

        composable(Routes.DNDSCRIPT_EDITOR) {
            DnDScriptEditorScreen(
                mainViewModel = mainViewModel,
                nodeEditorViewModel = nodeEditorViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.SHEET_VIEWER,
            arguments = listOf(
                navArgument("defId") { type = NavType.StringType },
                navArgument("playerId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val defId = backStackEntry.arguments?.getString("defId") ?: return@composable
            val playerId = backStackEntry.arguments?.getString("playerId") ?: return@composable

            val viewingDefinition by mainViewModel.currentViewingDefinition.collectAsState()
            val savedDefs by valueEditorViewModel.definitions.collectAsState()
            val sessionState by mainViewModel.sessionState.collectAsState()
            val playerData = sessionState.characterData[playerId]
            val currentGraph by mainViewModel.currentGraph.collectAsState()

            val definition = viewingDefinition?.takeIf { it.id == defId }
                ?: savedDefs.find { it.id == defId }
                ?: ValueDefinition(id = "", name = "Загрузка...", variables = emptyList())

            if (definition.id.isEmpty()) return@composable

            val buttonDefs = remember(currentGraph, playerId) {
                currentGraph?.let { graph ->
                    graph.nodes.filter { it.type == com.zef.dndapp.domain.model.node.NodeType.BUTTON }.map { node ->
                        com.zef.dndapp.ui.theme.screens.editor.ButtonDef(
                            nodeId = node.id,
                            label = node.params["label"] ?: "Действие",
                            enabled = true,
                            onClick = {
                                mainViewModel.executeButtonClick(graph, node.id, playerId)
                            }
                        )
                    }
                } ?: emptyList()
            }

            SheetViewerScreen(
                definition = definition,
                values = playerData?.fieldValues ?: emptyMap(),
                onValueChange = { fieldId, value ->
                    mainViewModel.updateCharacterField(playerId, defId, fieldId, value)
                },
                onBack = { navController.popBackStack() },
                buttons = buttonDefs
            )
        }

        composable(
            route = Routes.CHARACTER_CANVAS,
            arguments = listOf(navArgument("playerId") { type = NavType.StringType })
        ) { backStackEntry ->
            val playerId = backStackEntry.arguments?.getString("playerId") ?: return@composable
            CharacterCanvasScreen(
                mainViewModel = mainViewModel,
                characterPlayerId = playerId,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
