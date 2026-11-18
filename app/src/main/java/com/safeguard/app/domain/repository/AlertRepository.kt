package com.safeguard.app.domain.repository

import com.safeguard.app.domain.model.AlertSession
import com.safeguard.app.domain.model.ChannelResult
import kotlinx.coroutines.flow.Flow

interface AlertRepository {
    fun getAllSessionsFlow(): Flow<List<AlertSession>>
    suspend fun getActiveSession(): AlertSession?
    suspend fun getSessionById(id: Long): AlertSession?
    suspend fun createSession(session: AlertSession): Long
    suspend fun updateSession(session: AlertSession)

    fun getResultsForSessionFlow(sessionId: Long): Flow<List<ChannelResult>>
    fun getAllResultsFlow(): Flow<List<ChannelResult>>
    suspend fun logChannelResult(result: ChannelResult): Long
    suspend fun logChannelResults(results: List<ChannelResult>)
    suspend fun updateChannelResult(result: ChannelResult)
}
