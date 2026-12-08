package com.safeguard.app.data.local.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.safeguard.app.domain.model.Contact

@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val phone: String,
    val priority: Int,
    val telegramChatId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val isVerified: Boolean = false
) {
    fun toDomain(): Contact = Contact(
        id = id,
        name = name,
        phone = phone,
        priority = priority,
        telegramChatId = telegramChatId,
        createdAt = createdAt,
        isVerified = isVerified
    )

    companion object {
        fun fromDomain(contact: Contact): ContactEntity = ContactEntity(
            id = contact.id,
            name = contact.name,
            phone = contact.phone,
            priority = contact.priority,
            telegramChatId = contact.telegramChatId,
            createdAt = contact.createdAt,
            isVerified = contact.isVerified
        )
    }
}
