package com.zef.dndapp.ui.theme.screens.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zef.dndapp.domain.model.sheet.ValueDefinition
import com.zef.dndapp.viewmodel.ValueEditorViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValueListScreen(
    viewModel: ValueEditorViewModel,
    onEditDefinition: (String) -> Unit,
    onCreateCharacter: ((ValueDefinition) -> Unit)? = null
) {
    val definitions by viewModel.definitions.collectAsState()

    var showCreateDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Значения", fontWeight = FontWeight.SemiBold) }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Text("+ Новый набор")
            }
        }
    ) { padding ->

        if (definitions.isEmpty()) {

            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Нет наборов значений",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Нажми + чтобы создать набор значений",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }

        } else {

            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(definitions, key = { it.id }) { def ->
                    DefinitionCard(
                        definition = def,
                        onClick = { onEditDefinition(def.id) },
                        onDelete = { viewModel.deleteDefinition(def.id) },
                        onCreateCharacter = onCreateCharacter?.let { { it(def) } }
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateDefinitionDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name ->
                viewModel.createNew(name)
                showCreateDialog = false
                viewModel.currentDefinition.value.let {
                    if (it.id.isNotEmpty()) onEditDefinition(it.id)
                }
            }
        )
    }
}

@Composable
private fun DefinitionCard(
    definition: ValueDefinition,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onCreateCharacter: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(definition.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "${definition.variables.size} значений",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "id: ${definition.id.take(8)}…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
                if (definition.variables.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        definition.variables.take(4).forEach { v ->
                            SuggestionChip(
                                onClick = {},
                                label = {
                                    Text(
                                        "${v.name} (${v.type})",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                shape = RoundedCornerShape(6.dp)
                            )
                        }
                        if (definition.variables.size > 4) {
                            Text(
                                "+${definition.variables.size - 4}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onCreateCharacter != null) {
                    FilledTonalIconButton(onClick = onCreateCharacter) {
                        Text("+", fontWeight = FontWeight.Bold)
                    }
                }
                FilledTonalIconButton(onClick = onDelete) {
                    Text("✕", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun CreateDefinitionDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый набор значений") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Название набора") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onCreate(name.trim()) },
                enabled = name.isNotBlank()
            ) { Text("Создать") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}
