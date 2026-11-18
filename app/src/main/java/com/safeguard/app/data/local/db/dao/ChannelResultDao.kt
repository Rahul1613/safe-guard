package com.safeguard.app.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.safeguard.app.data.local.db.entity.ChannelResultEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChannelResultDao {
    @Query("SELECT * FROM channel_results WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun getResultsForSessionFlow(sessionId: Long): Flow<List<ChannelResultEntity>>

    @Query("SELECT * FROM channel_results ORDER BY timestamp DESC")
    fun getAllResultsFlow(): Flow<List<ChannelResultEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResult(result: ChannelResultEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResults(results: List<ChannelResultEntity>)

    @Update
    suspend fun updateResult(result: ChannelResultEntity)
}
