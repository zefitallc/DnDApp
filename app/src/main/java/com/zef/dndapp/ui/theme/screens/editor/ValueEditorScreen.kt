package com.zef.dndapp.ui.theme.screens.editor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zef.dndapp.domain.model.sheet.VariableDef
import com.zef.dndapp.viewmodel.ValueEditorViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValueEditorScreen(
    definitionId: String,
    viewModel: ValueEditorViewModel,
    onBack: () -> Unit
) {
    val definition by viewModel.currentDefinition.collectAsState()
    val editingVariable by viewModel.editingVariable.collectAsState()

    LaunchedEffect(definitionId) {
        viewModel.loadDefinition(definitionId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(definition.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${definition.variables.size} значений",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("← Назад") }
                },
                actions = {
                    FilledTonalButton(
                        onClick = { viewModel.save() },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
                    ) { Text("Сохранить") }
                }
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = { viewModel.addVariable() }
                ) {
                    Text("+ Добавить значение")
                }
            }

            HorizontalDivider(thickness = 0.5.dp)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    Text(
                        "Переменные",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                items(definition.variables, key = { it.id }) { variable ->
                    VariableCard(
                        variable = variable,
                        onEdit = { viewModel.setEditingVariable(variable) },
                        onRemove = { viewModel.removeVariable(variable.id) },
                        onMoveUp = { viewModel.moveVariableUp(variable.id) },
                        onMoveDown = { viewModel.moveVariableDown(variable.id) }
                    )
                }

                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }

    editingVariable?.let { variable ->
        VariableEditDialog(
            variable = variable,
            onDismiss = { viewModel.setEditingVariable(null) },
            onSave = { viewModel.updateVariable(it) }
        )
    }
}

@Composable
private fun VariableCard(
    variable: VariableDef,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.width(28.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                IconButton(onClick = onMoveUp, modifier = Modifier.size(28.dp)) {
                    Text("▲", style = MaterialTheme.typography.labelSmall)
                }
                IconButton(onClick = onMoveDown, modifier = Modifier.size(28.dp)) {
                    Text("▼", style = MaterialTheme.typography.labelSmall)
                }
            }

            Spacer(Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f).padding(vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        variable.name.ifBlank { "(без имени)" },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SuggestionChip(
                        onClick = {},
                        label = { Text(variable.type, style = MaterialTheme.typography.labelSmall) },
                        shape = RoundedCornerShape(6.dp)
                    )
                    Text(
                        "id: ${variable.id}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "= ${variable.defaultValue.ifBlank { "—" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (variable.min.isNotBlank()) {
                        SuggestionChip(
                            onClick = {},
                            label = { Text("мин ${variable.min}", style = MaterialTheme.typography.labelSmall) },
                            shape = RoundedCornerShape(6.dp)
                        )
                    }
                    if (variable.max.isNotBlank()) {
                        SuggestionChip(
                            onClick = {},
                            label = { Text("макс ${variable.max}", style = MaterialTheme.typography.labelSmall) },
                            shape = RoundedCornerShape(6.dp)
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                    Text("✎", style = MaterialTheme.typography.titleSmall)
                }
                IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
                    Text("✕", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
