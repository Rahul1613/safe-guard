package com.safeguard.app.di;

import com.safeguard.app.data.local.db.SafeGuardDatabase;
import com.safeguard.app.data.local.db.dao.ChannelResultDao;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import javax.inject.Provider;

@ScopeMetadata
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
public final class DatabaseModule_ProvideChannelResultDaoFactory implements Factory<ChannelResultDao> {
  private final Provider<SafeGuardDatabase> databaseProvider;

  public DatabaseModule_ProvideChannelResultDaoFactory(
      Provider<SafeGuardDatabase> databaseProvider) {
    this.databaseProvider = databaseProvider;
  }

  @Override
  public ChannelResultDao get() {
    return provideChannelResultDao(databaseProvider.get());
  }

  public static DatabaseModule_ProvideChannelResultDaoFactory create(
      Provider<SafeGuardDatabase> databaseProvider) {
    return new DatabaseModule_ProvideChannelResultDaoFactory(databaseProvider);
  }

  public static ChannelResultDao provideChannelResultDao(SafeGuardDatabase database) {
    return Preconditions.checkNotNullFromProvides(DatabaseModule.INSTANCE.provideChannelResultDao(database));
  }
}
