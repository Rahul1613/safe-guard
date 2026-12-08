package com.safeguard.app.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.domain.model.AlertSession
import com.safeguard.app.domain.model.CancelledBy

@Entity(tableName = "alert_sessions")
data class AlertSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val level: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val trackingToken: String,
    val cancelledBy: String
) {
    fun toDomain(): AlertSession = AlertSession(
        id = id,
        level = runCatching { AlertLevel.valueOf(level) }.getOrDefault(AlertLevel.LEVEL_1),
        startedAt = startedAt,
        endedAt = endedAt,
        trackingToken = trackingToken,
        cancelledBy = runCatching { CancelledBy.valueOf(cancelledBy) }.getOrDefault(CancelledBy.NONE)
    )

    companion object {
        fun fromDomain(session: AlertSession): AlertSessionEntity = AlertSessionEntity(
            id = session.id,
            level = session.level.name,
            startedAt = session.startedAt,
            endedAt = session.endedAt,
            trackingToken = session.trackingToken,
            cancelledBy = session.cancelledBy.name
        )
    }
}
