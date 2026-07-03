package com.zef.dndapp.ui.theme.screens.editor

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zef.dndapp.domain.model.Player
import com.zef.dndapp.domain.model.PlayerCharacterData
import com.zef.dndapp.domain.model.sheet.ValueDefinition

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PlayerCharacterListScreen(
    characters: List<PlayerCharacterData>,
    players: List<Player>,
    definitions: List<ValueDefinition>,
    onSelectCharacter: (PlayerCharacterData) -> Unit,
    onViewCharacter: (PlayerCharacterData) -> Unit,
    onCreateCharacter: () -> Unit,
    onDeleteCharacter: (String) -> Unit,
    onBack: () -> Unit
) {
    var deleteTarget by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Мои персонажи", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("← Назад") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            if (characters.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "Нет сохранённых персонажей",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(characters, key = { it.playerId }) { data ->
                        val player = players.find { it.id == data.playerId }
                        val def = definitions.find { it.id == data.definitionId }
                        val charName = player?.name
                            ?: data.fieldValues["имя"]
                            ?: data.fieldValues["name"]
                            ?: "Персонаж"

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .combinedClickable(
                                    onClick = { onSelectCharacter(data) },
                                    onLongClick = { deleteTarget = data.playerId }
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        charName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                    if (def != null) {
                                        Text(
                                            "Шаблон: ${def.name}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        "ID: ${data.playerId.take(8)}...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                }
                                TextButton(onClick = { onViewCharacter(data) }) {
                                    Text("Лист")
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onCreateCharacter,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("+ Создать персонажа", fontSize = 16.sp)
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    deleteTarget?.let { pid ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Удалить персонажа?") },
            text = { Text("Персонаж будет удалён без возможности восстановления.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCharacter(pid)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Отмена") }
            }
        )
    }
}
