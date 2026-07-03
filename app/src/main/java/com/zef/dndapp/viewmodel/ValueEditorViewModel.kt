package com.zef.dndapp.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zef.dndapp.data.repository.ValueRepositoryImpl
import com.zef.dndapp.domain.model.sheet.VariableDef
import com.zef.dndapp.domain.model.sheet.ValueDefinition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class ValueEditorViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = ValueRepositoryImpl(application)

    private val _definitions = MutableStateFlow<List<ValueDefinition>>(emptyList())
    val definitions: StateFlow<List<ValueDefinition>> = _definitions

    private val _currentDefinition = MutableStateFlow(ValueDefinition(id = "", name = "", variables = emptyList()))
    val currentDefinition: StateFlow<ValueDefinition> = _currentDefinition

    private val _editingVariable = MutableStateFlow<VariableDef?>(null)
    val editingVariable: StateFlow<VariableDef?> = _editingVariable

    private val _saved = MutableStateFlow(false)
    val saved: StateFlow<Boolean> = _saved

    init {
        loadDefinitions()
    }

    private fun loadDefinitions() {
        viewModelScope.launch {
            _definitions.value = repository.getAllDefinitions()
        }
    }

    fun createNew(name: String) {
        _currentDefinition.value = ValueDefinition(
            id = UUID.randomUUID().toString(),
            name = name,
            variables = listOf(
                VariableDef(id = "имя", name = "Имя", defaultValue = "Персонаж")
            )
        )
        _saved.value = false
    }

    fun loadDefinition(id: String) {
        viewModelScope.launch {
            repository.getDefinition(id)?.let {
                _currentDefinition.value = it
                _saved.value = true
            }
        }
    }

    fun addVariable() {
        val def = _currentDefinition.value
        val newVar = VariableDef(
            id = UUID.randomUUID().toString().take(8),
            name = "",
            type = "int",
            defaultValue = "0",
            min = "",
            max = ""
        )
        _currentDefinition.value = def.copy(variables = def.variables + newVar)
        _editingVariable.value = newVar
        _saved.value = false
    }

    private fun idFromName(name: String, existingIds: List<String>): String {
        val base = name.lowercase().replace(Regex("[^a-zа-я0-9]"), "").take(32)
        if (base.isEmpty()) return UUID.randomUUID().toString().take(8)
        var id = base
        var counter = 0
        while (id in existingIds) {
            counter++
            id = "$base$counter"
        }
        return id
    }

    fun updateVariable(variable: VariableDef) {
        val def = _currentDefinition.value
        _currentDefinition.value = def.copy(
            variables = def.variables.map { if (it.id == variable.id) variable else it }
        )
        _editingVariable.value = null
        _saved.value = false
    }

    fun saveArbitraryDefinition(definition: ValueDefinition) {
        viewModelScope.launch {
            repository.saveDefinition(definition)
            loadDefinitions()
        }
    }

    fun removeVariable(varId: String) {
        val def = _currentDefinition.value
        _currentDefinition.value = def.copy(
            variables = def.variables.filter { it.id != varId }
        )
        _saved.value = false
    }

    fun moveVariableUp(varId: String) {
        val def = _currentDefinition.value
        val vars = def.variables.toMutableList()
        val index = vars.indexOfFirst { it.id == varId }
        if (index > 0) {
            val temp = vars[index]
            vars[index] = vars[index - 1]
            vars[index - 1] = temp
            _currentDefinition.value = def.copy(variables = vars)
            _saved.value = false
        }
    }

    fun moveVariableDown(varId: String) {
        val def = _currentDefinition.value
        val vars = def.variables.toMutableList()
        val index = vars.indexOfFirst { it.id == varId }
        if (index < vars.size - 1) {
            val temp = vars[index]
            vars[index] = vars[index + 1]
            vars[index + 1] = temp
            _currentDefinition.value = def.copy(variables = vars)
            _saved.value = false
        }
    }

    fun save() {
        viewModelScope.launch {
            repository.saveDefinition(_currentDefinition.value)
            _saved.value = true
            loadDefinitions()
        }
    }

    fun deleteDefinition(id: String) {
        viewModelScope.launch {
            repository.deleteDefinition(id)
            loadDefinitions()
        }
    }

    fun setEditingVariable(variable: VariableDef?) {
        _editingVariable.value = variable
    }
}
