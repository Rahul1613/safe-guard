package com.safeguard.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.safeguard.app.data.local.db.dao.AlertSessionDao
import com.safeguard.app.data.local.db.dao.ChannelResultDao
import com.safeguard.app.data.local.db.dao.ContactDao
import com.safeguard.app.data.local.db.dao.NearbyPlaceDao
import com.safeguard.app.data.local.db.entity.AlertSessionEntity
import com.safeguard.app.data.local.db.entity.ChannelResultEntity
import com.safeguard.app.data.local.db.entity.ContactEntity
import com.safeguard.app.data.local.db.entity.NearbyPlaceEntity

@Database(
    entities = [
        ContactEntity::class,
        AlertSessionEntity::class,
        ChannelResultEntity::class,
        NearbyPlaceEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SafeGuardDatabase : RoomDatabase() {
    abstract fun contactDao(): ContactDao
    abstract fun alertSessionDao(): AlertSessionDao
    abstract fun channelResultDao(): ChannelResultDao
    abstract fun nearbyPlaceDao(): NearbyPlaceDao

    companion object {
        const val DATABASE_NAME = "safeguard_database.db"
    }
}
