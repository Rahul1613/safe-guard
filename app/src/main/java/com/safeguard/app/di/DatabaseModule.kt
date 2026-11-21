package com.safeguard.app.di

import android.content.Context
import androidx.room.Room
import com.safeguard.app.data.local.db.SafeGuardDatabase
import com.safeguard.app.data.local.db.dao.AlertSessionDao
import com.safeguard.app.data.local.db.dao.ChannelResultDao
import com.safeguard.app.data.local.db.dao.ContactDao
import com.safeguard.app.data.local.db.dao.NearbyPlaceDao
import com.safeguard.app.data.local.security.PinStorage
import com.safeguard.app.data.local.security.SecurePinStorage
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideSafeGuardDatabase(
        @ApplicationContext context: Context
    ): SafeGuardDatabase {
        return Room.databaseBuilder(
            context,
            SafeGuardDatabase::class.java,
            SafeGuardDatabase.DATABASE_NAME
        ).fallbackToDestructiveMigration().build()
    }

    @Provides
    fun provideContactDao(database: SafeGuardDatabase): ContactDao {
        return database.contactDao()
    }

    @Provides
    fun provideAlertSessionDao(database: SafeGuardDatabase): AlertSessionDao {
        return database.alertSessionDao()
    }

    @Provides
    fun provideChannelResultDao(database: SafeGuardDatabase): ChannelResultDao {
        return database.channelResultDao()
    }

    @Provides
    fun provideNearbyPlaceDao(database: SafeGuardDatabase): NearbyPlaceDao {
        return database.nearbyPlaceDao()
    }

    @Provides
    @Singleton
    fun providePinStorage(securePinStorage: SecurePinStorage): PinStorage {
        return securePinStorage
    }
}
