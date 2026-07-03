package com.zef.dndapp.domain.repository

import com.zef.dndapp.domain.model.SessionSnapshot

interface SessionRepository {
    suspend fun saveSnapshot(snapshot: SessionSnapshot)
    suspend fun getSnapshot(id: String): SessionSnapshot?
    suspend fun getAllSnapshots(): List<SessionSnapshot>
    suspend fun deleteSnapshot(id: String)
}
