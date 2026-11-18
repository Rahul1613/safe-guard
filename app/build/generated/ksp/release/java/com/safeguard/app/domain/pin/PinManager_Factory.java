package com.safeguard.app.domain.pin;

import com.safeguard.app.data.local.security.PinStorage;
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
public final class PinManager_Factory implements Factory<PinManager> {
  private final Provider<PinStorage> storageProvider;

  public PinManager_Factory(Provider<PinStorage> storageProvider) {
    this.storageProvider = storageProvider;
  }

  @Override
  public PinManager get() {
    return newInstance(storageProvider.get());
  }

  public static PinManager_Factory create(Provider<PinStorage> storageProvider) {
    return new PinManager_Factory(storageProvider);
  }

  public static PinManager newInstance(PinStorage storage) {
    return new PinManager(storage);
  }
}
