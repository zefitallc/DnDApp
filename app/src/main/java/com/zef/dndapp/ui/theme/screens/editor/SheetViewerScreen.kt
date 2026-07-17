package com.zef.dndapp.ui.theme.screens.editor

import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zef.dndapp.domain.model.sheet.VariableDef
import com.zef.dndapp.domain.model.sheet.ValueDefinition

data class ButtonDef(
    val nodeId: String,
    val label: String,
    val enabled: Boolean,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetViewerScreen(
    definition: ValueDefinition,
    values: Map<String, String>,
    onValueChange: (fieldId: String, value: String) -> Unit,
    onBack: () -> Unit = {},
    buttons: List<ButtonDef> = emptyList()
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(definition.name, style = MaterialTheme.typography.titleMedium)
                },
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            definition.variables.forEach { variable ->
                VariableField(
                    variable = variable,
                    value = values[variable.id] ?: variable.defaultValue,
                    onValueChange = { onValueChange(variable.id, it) }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (buttons.isNotEmpty()) {
                Spacer(modifier = Modifier.height(24.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Действия",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                buttons.forEach { button ->
                    Button(
                        onClick = button.onClick,
                        enabled = button.enabled,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(button.label)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun VariableField(
    variable: VariableDef,
    value: String,
    onValueChange: (String) -> Unit
) {
    Column {
        Text(
            text = variable.name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
            )
            Spacer(modifier = Modifier.width(8.dp))
            val range = buildString {
                if (variable.min.isNotBlank()) append("мин: ${variable.min}")
                if (variable.min.isNotBlank() && variable.max.isNotBlank()) append(" ")
                if (variable.max.isNotBlank()) append("макс: ${variable.max}")
            }
            if (range.isNotBlank()) {
                Text(
                    text = range,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
