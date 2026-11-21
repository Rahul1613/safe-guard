package com.safeguard.app.di

import com.safeguard.app.data.repository.AlertRepositoryImpl
import com.safeguard.app.data.repository.ContactRepositoryImpl
import com.safeguard.app.data.repository.NearbyRepositoryImpl
import com.safeguard.app.data.repository.SettingsRepositoryImpl
import com.safeguard.app.domain.repository.AlertRepository
import com.safeguard.app.domain.repository.ContactRepository
import com.safeguard.app.domain.repository.NearbyRepository
import com.safeguard.app.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindContactRepository(
        impl: ContactRepositoryImpl
    ): ContactRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(
        impl: SettingsRepositoryImpl
    ): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindAlertRepository(
        impl: AlertRepositoryImpl
    ): AlertRepository

    @Binds
    @Singleton
    abstract fun bindNearbyRepository(
        impl: NearbyRepositoryImpl
    ): NearbyRepository
}
