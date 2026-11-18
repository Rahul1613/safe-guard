package com.safeguard.app.di;

import com.safeguard.app.data.local.db.SafeGuardDatabase;
import com.safeguard.app.data.local.db.dao.AlertSessionDao;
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
public final class DatabaseModule_ProvideAlertSessionDaoFactory implements Factory<AlertSessionDao> {
  private final Provider<SafeGuardDatabase> databaseProvider;

  public DatabaseModule_ProvideAlertSessionDaoFactory(
      Provider<SafeGuardDatabase> databaseProvider) {
    this.databaseProvider = databaseProvider;
  }

  @Override
  public AlertSessionDao get() {
    return provideAlertSessionDao(databaseProvider.get());
  }

  public static DatabaseModule_ProvideAlertSessionDaoFactory create(
      Provider<SafeGuardDatabase> databaseProvider) {
    return new DatabaseModule_ProvideAlertSessionDaoFactory(databaseProvider);
  }

  public static AlertSessionDao provideAlertSessionDao(SafeGuardDatabase database) {
    return Preconditions.checkNotNullFromProvides(DatabaseModule.INSTANCE.provideAlertSessionDao(database));
  }
}
