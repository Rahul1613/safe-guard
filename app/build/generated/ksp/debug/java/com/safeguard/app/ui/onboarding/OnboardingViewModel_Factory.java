package com.safeguard.app.ui.onboarding;

import com.safeguard.app.domain.pin.PinManager;
import com.safeguard.app.domain.repository.ContactRepository;
import com.safeguard.app.domain.repository.SettingsRepository;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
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
public final class OnboardingViewModel_Factory implements Factory<OnboardingViewModel> {
  private final Provider<ContactRepository> contactRepositoryProvider;

  private final Provider<SettingsRepository> settingsRepositoryProvider;

  private final Provider<PinManager> pinManagerProvider;

  public OnboardingViewModel_Factory(Provider<ContactRepository> contactRepositoryProvider,
      Provider<SettingsRepository> settingsRepositoryProvider,
      Provider<PinManager> pinManagerProvider) {
    this.contactRepositoryProvider = contactRepositoryProvider;
    this.settingsRepositoryProvider = settingsRepositoryProvider;
    this.pinManagerProvider = pinManagerProvider;
  }

  @Override
  public OnboardingViewModel get() {
    return newInstance(contactRepositoryProvider.get(), settingsRepositoryProvider.get(), pinManagerProvider.get());
  }

  public static OnboardingViewModel_Factory create(
      Provider<ContactRepository> contactRepositoryProvider,
      Provider<SettingsRepository> settingsRepositoryProvider,
      Provider<PinManager> pinManagerProvider) {
    return new OnboardingViewModel_Factory(contactRepositoryProvider, settingsRepositoryProvider, pinManagerProvider);
  }

  public static OnboardingViewModel newInstance(ContactRepository contactRepository,
      SettingsRepository settingsRepository, PinManager pinManager) {
    return new OnboardingViewModel(contactRepository, settingsRepository, pinManager);
  }
}
