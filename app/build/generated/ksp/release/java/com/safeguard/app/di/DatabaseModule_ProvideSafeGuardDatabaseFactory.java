package com.safeguard.app.di;

import android.content.Context;
import com.safeguard.app.data.local.db.SafeGuardDatabase;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import javax.inject.Provider;

@ScopeMetadata("javax.inject.Singleton")
@QualifierMetadata("dagger.hilt.android.qualifiers.ApplicationContext")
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
public final class DatabaseModule_ProvideSafeGuardDatabaseFactory implements Factory<SafeGuardDatabase> {
  private final Provider<Context> contextProvider;

  public DatabaseModule_ProvideSafeGuardDatabaseFactory(Provider<Context> contextProvider) {
    this.contextProvider = contextProvider;
  }

  @Override
  public SafeGuardDatabase get() {
    return provideSafeGuardDatabase(contextProvider.get());
  }

  public static DatabaseModule_ProvideSafeGuardDatabaseFactory create(
      Provider<Context> contextProvider) {
    return new DatabaseModule_ProvideSafeGuardDatabaseFactory(contextProvider);
  }

  public static SafeGuardDatabase provideSafeGuardDatabase(Context context) {
    return Preconditions.checkNotNullFromProvides(DatabaseModule.INSTANCE.provideSafeGuardDatabase(context));
  }
}
