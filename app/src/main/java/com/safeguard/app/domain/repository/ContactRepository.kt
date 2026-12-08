package com.safeguard.app.domain.repository

import com.safeguard.app.domain.model.Contact
import kotlinx.coroutines.flow.Flow

interface ContactRepository {
    fun getAllContactsFlow(): Flow<List<Contact>>
    suspend fun getAllContacts(): List<Contact>
    suspend fun getContactById(id: Long): Contact?
    fun getContactCountFlow(): Flow<Int>
    suspend fun getContactCount(): Int
    suspend fun saveContact(contact: Contact): Long
    suspend fun saveContacts(contacts: List<Contact>)
    suspend fun updateContact(contact: Contact)
    suspend fun deleteContact(contact: Contact)
    suspend fun deleteContactById(id: Long)
    suspend fun setContactVerified(id: Long, isVerified: Boolean)
}
