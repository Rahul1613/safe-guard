package com.safeguard.app.data.local.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.safeguard.app.domain.model.ChannelResult
import com.safeguard.app.domain.model.ChannelType
import com.safeguard.app.domain.model.DeliveryStatus

@Entity(
    tableName = "channel_results",
    foreignKeys = [
        ForeignKey(
            entity = AlertSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"])]
)
data class ChannelResultEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sessionId: Long,
    val channel: String,
    val contactId: Long? = null,
    val status: String,
    val error: String? = null,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun toDomain(): ChannelResult = ChannelResult(
        id = id,
        sessionId = sessionId,
        channel = runCatching { ChannelType.valueOf(channel) }.getOrDefault(ChannelType.SMS),
        contactId = contactId,
        status = runCatching { DeliveryStatus.valueOf(status) }.getOrDefault(DeliveryStatus.FAILED),
        error = error,
        timestamp = timestamp
    )

    companion object {
        fun fromDomain(result: ChannelResult): ChannelResultEntity = ChannelResultEntity(
            id = result.id,
            sessionId = result.sessionId,
            channel = result.channel.name,
            contactId = result.contactId,
            status = result.status.name,
            error = result.error,
            timestamp = result.timestamp
        )
    }
}
