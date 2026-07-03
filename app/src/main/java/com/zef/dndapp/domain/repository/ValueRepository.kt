package com.zef.dndapp.domain.repository

import com.zef.dndapp.domain.model.sheet.ValueDefinition

interface ValueRepository {
    suspend fun saveDefinition(def: ValueDefinition)
    suspend fun getDefinition(id: String): ValueDefinition?
    suspend fun getAllDefinitions(): List<ValueDefinition>
    suspend fun deleteDefinition(id: String)
}
