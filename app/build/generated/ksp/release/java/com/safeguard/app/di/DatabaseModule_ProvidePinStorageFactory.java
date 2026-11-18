package com.safeguard.app.di;

import com.safeguard.app.data.local.security.PinStorage;
import com.safeguard.app.data.local.security.SecurePinStorage;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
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
public final class DatabaseModule_ProvidePinStorageFactory implements Factory<PinStorage> {
  private final Provider<SecurePinStorage> securePinStorageProvider;

  public DatabaseModule_ProvidePinStorageFactory(
      Provider<SecurePinStorage> securePinStorageProvider) {
    this.securePinStorageProvider = securePinStorageProvider;
  }

  @Override
  public PinStorage get() {
    return providePinStorage(securePinStorageProvider.get());
  }

  public static DatabaseModule_ProvidePinStorageFactory create(
      Provider<SecurePinStorage> securePinStorageProvider) {
    return new DatabaseModule_ProvidePinStorageFactory(securePinStorageProvider);
  }

  public static PinStorage providePinStorage(SecurePinStorage securePinStorage) {
    return Preconditions.checkNotNullFromProvides(DatabaseModule.INSTANCE.providePinStorage(securePinStorage));
  }
}
