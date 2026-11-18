package com.safeguard.app.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.safeguard.app.data.local.db.entity.AlertSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AlertSessionDao {
    @Query("SELECT * FROM alert_sessions ORDER BY startedAt DESC")
    fun getAllSessionsFlow(): Flow<List<AlertSessionEntity>>

    @Query("SELECT * FROM alert_sessions WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActiveSession(): AlertSessionEntity?

    @Query("SELECT * FROM alert_sessions WHERE id = :id LIMIT 1")
    suspend fun getSessionById(id: Long): AlertSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: AlertSessionEntity): Long

    @Update
    suspend fun updateSession(session: AlertSessionEntity)
}
