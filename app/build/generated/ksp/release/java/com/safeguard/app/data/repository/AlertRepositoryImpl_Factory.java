package com.safeguard.app.data.repository;

import com.safeguard.app.data.local.db.dao.AlertSessionDao;
import com.safeguard.app.data.local.db.dao.ChannelResultDao;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import javax.inject.Provider;

@ScopeMetadata("javax.inject.Singleton")
@QualifierMetadata
@DaggerGenerated
@Generated(
    value = "dagger.internal.codegen.ComponentProcessor",
    comments = "https://dagger.dev"
)
@SuppressWarnings({
    "unchecked",
    "rawtypes",
    "KotlinInternal",
    "KotlinInternalInJava"
})
public final class AlertRepositoryImpl_Factory implements Factory<AlertRepositoryImpl> {
  private final Provider<AlertSessionDao> alertSessionDaoProvider;

  private final Provider<ChannelResultDao> channelResultDaoProvider;

  public AlertRepositoryImpl_Factory(Provider<AlertSessionDao> alertSessionDaoProvider,
      Provider<ChannelResultDao> channelResultDaoProvider) {
    this.alertSessionDaoProvider = alertSessionDaoProvider;
    this.channelResultDaoProvider = channelResultDaoProvider;
  }

  @Override
  public AlertRepositoryImpl get() {
    return newInstance(alertSessionDaoProvider.get(), channelResultDaoProvider.get());
  }

  public static AlertRepositoryImpl_Factory create(
      Provider<AlertSessionDao> alertSessionDaoProvider,
      Provider<ChannelResultDao> channelResultDaoProvider) {
    return new AlertRepositoryImpl_Factory(alertSessionDaoProvider, channelResultDaoProvider);
  }

  public static AlertRepositoryImpl newInstance(AlertSessionDao alertSessionDao,
      ChannelResultDao channelResultDao) {
    return new AlertRepositoryImpl(alertSessionDao, channelResultDao);
  }
}
