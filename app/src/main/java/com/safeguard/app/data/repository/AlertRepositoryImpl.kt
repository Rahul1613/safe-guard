package com.safeguard.app.data.repository

import com.safeguard.app.data.local.db.dao.AlertSessionDao
import com.safeguard.app.data.local.db.dao.ChannelResultDao
import com.safeguard.app.data.local.db.entity.AlertSessionEntity
import com.safeguard.app.data.local.db.entity.ChannelResultEntity
import com.safeguard.app.domain.model.AlertSession
import com.safeguard.app.domain.model.ChannelResult
import com.safeguard.app.domain.repository.AlertRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlertRepositoryImpl @Inject constructor(
    private val alertSessionDao: AlertSessionDao,
    private val channelResultDao: ChannelResultDao
) : AlertRepository {

    override fun getAllSessionsFlow(): Flow<List<AlertSession>> {
        return alertSessionDao.getAllSessionsFlow().map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun getActiveSession(): AlertSession? {
        return alertSessionDao.getActiveSession()?.toDomain()
    }

    override suspend fun getSessionById(id: Long): AlertSession? {
        return alertSessionDao.getSessionById(id)?.toDomain()
    }

    override suspend fun createSession(session: AlertSession): Long {
        return alertSessionDao.insertSession(AlertSessionEntity.fromDomain(session))
    }

    override suspend fun updateSession(session: AlertSession) {
        alertSessionDao.updateSession(AlertSessionEntity.fromDomain(session))
    }

    override fun getResultsForSessionFlow(sessionId: Long): Flow<List<ChannelResult>> {
        return channelResultDao.getResultsForSessionFlow(sessionId).map { list ->
            list.map { it.toDomain() }
        }
    }

    override fun getAllResultsFlow(): Flow<List<ChannelResult>> {
        return channelResultDao.getAllResultsFlow().map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun logChannelResult(result: ChannelResult): Long {
        return channelResultDao.insertResult(ChannelResultEntity.fromDomain(result))
    }

    override suspend fun logChannelResults(results: List<ChannelResult>) {
        channelResultDao.insertResults(results.map { ChannelResultEntity.fromDomain(it) })
    }

    override suspend fun updateChannelResult(result: ChannelResult) {
        channelResultDao.updateResult(ChannelResultEntity.fromDomain(result))
    }
}
