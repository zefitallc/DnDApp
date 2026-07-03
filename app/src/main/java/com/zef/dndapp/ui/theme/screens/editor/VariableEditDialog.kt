package com.zef.dndapp.ui.theme.screens.editor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zef.dndapp.domain.model.sheet.VariableDef

private val varTypes = listOf("string", "int", "float", "bool")

@Composable
fun VariableEditDialog(
    variable: VariableDef,
    onDismiss: () -> Unit,
    onSave: (VariableDef) -> Unit
) {
    var name by remember { mutableStateOf(variable.name) }
    var type by remember { mutableStateOf(variable.type) }
    var defaultVal by remember { mutableStateOf(variable.defaultValue) }
    var minStr by remember { mutableStateOf(variable.min) }
    var maxStr by remember { mutableStateOf(variable.max) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Редактировать значение") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Тип:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    varTypes.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t) }
                        )
                    }
                }

                OutlinedTextField(
                    value = defaultVal,
                    onValueChange = { defaultVal = it },
                    label = { Text("Значение по умолчанию") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = when (type) {
                        "int", "float" -> KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        else -> KeyboardOptions.Default
                    }
                )

                if (type == "int" || type == "float") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = minStr,
                            onValueChange = { minStr = it },
                            label = { Text("Мин. (необяз.)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxStr,
                            onValueChange = { maxStr = it },
                            label = { Text("Макс. (необяз.)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        variable.copy(
                            name = name.ifBlank { variable.name },
                            type = type,
                            defaultValue = defaultVal,
                            min = minStr,
                            max = maxStr
                        )
                    )
                }
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}
