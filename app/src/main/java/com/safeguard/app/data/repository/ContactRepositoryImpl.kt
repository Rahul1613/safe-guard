package com.safeguard.app.data.repository

import com.safeguard.app.data.local.db.dao.ContactDao
import com.safeguard.app.data.local.db.entity.ContactEntity
import com.safeguard.app.domain.model.Contact
import com.safeguard.app.domain.repository.ContactRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContactRepositoryImpl @Inject constructor(
    private val contactDao: ContactDao
) : ContactRepository {

    override fun getAllContactsFlow(): Flow<List<Contact>> {
        return contactDao.getAllContactsFlow().map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun getAllContacts(): List<Contact> {
        return contactDao.getAllContacts().map { it.toDomain() }
    }

    override suspend fun getContactById(id: Long): Contact? {
        return contactDao.getContactById(id)?.toDomain()
    }

    override fun getContactCountFlow(): Flow<Int> {
        return contactDao.getContactCountFlow()
    }

    override suspend fun getContactCount(): Int {
        return contactDao.getContactCount()
    }

    override suspend fun saveContact(contact: Contact): Long {
        return contactDao.insertContact(ContactEntity.fromDomain(contact))
    }

    override suspend fun saveContacts(contacts: List<Contact>) {
        contactDao.insertContacts(contacts.map { ContactEntity.fromDomain(it) })
    }

    override suspend fun updateContact(contact: Contact) {
        contactDao.updateContact(ContactEntity.fromDomain(contact))
    }

    override suspend fun deleteContact(contact: Contact) {
        contactDao.deleteContact(ContactEntity.fromDomain(contact))
    }

    override suspend fun deleteContactById(id: Long) {
        contactDao.deleteContactById(id)
    }

    override suspend fun setContactVerified(id: Long, isVerified: Boolean) {
        contactDao.setContactVerified(id, isVerified)
    }
}
